# MinoCraft Operational Runbook Summary

> GitHub-resident summary of repository architecture, encrypted backup/restore, staging E2E, and MySQL 8.4 compatibility. Extended project history and release gates remain linked from [AGENTS.md](../AGENTS.md) and [README.md](../README.md).
>
> **Status:** Production is **not deployed** unless current owner-provided evidence proves otherwise. Repository checks prove only the exact GitHub Actions commit SHA and jobs executed.

## 1. Architecture & Target Runtime

| Component | Target / Pin | Source of Truth |
| --- | --- | --- |
| Server software | PandaSpigot 1.8.8 build 226 (SHA-256 `ac73146b275230cbd0612ef0f3d6b40333abd3182beae457cad5321efff6359b`) | [scripts/production-start.sh](../scripts/production-start.sh), [docker-compose.staging.yml](../docker-compose.staging.yml) |
| Runtime budget | Java 17, 2 GiB container, `1300M` heap (`-Xms1300M -Xmx1300M`, G1GC tuning), 30-player target | [scripts/production-start.sh](../scripts/production-start.sh), [AGENTS.md](../AGENTS.md) |
| Identity boundary | `online-mode=false`; **AuthMe 5.6.0 legacy** + **ProtocolLib 5.4.0** (SHA-256 `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`) | [configs/plugins/authme-storage.md](../configs/plugins/authme-storage.md), [scripts/e2e-staging-test.sh](../scripts/e2e-staging-test.sh) |
| Permissions | LuckPerms Bukkit 5.4.145 (plugin compiled against LuckPerms API `5.5`) | [configs/plugins/luckperms-storage.md](../configs/plugins/luckperms-storage.md), [plugins/FairPlayRetention/pom.xml](../plugins/FairPlayRetention/pom.xml) |
| Retention plugin | `FairPlayRetention` `0.3.0` (shaded `slf4j` + `HikariCP`, Spigot API `1.8.8-R0.1-SNAPSHOT`) | [plugins/FairPlayRetention/README.md](../plugins/FairPlayRetention/README.md), [plugins/FairPlayRetention/pom.xml](../plugins/FairPlayRetention/pom.xml) |
| Smoke-tested plugin set | ProtocolLib 5.4.0, LuckPerms 5.4.145, AuthMe 5.6.0 legacy, SkinsRestorer 15.12.6, ViaVersion 5.12.3, GrimAC 2.3.74, DiscordSRV 1.30.5, spark 1.10.119 (built from commit `368ba2fdcf38f256812d558ea81f62bd6f7a43cc`), FairPlayRetention | [scripts/ci-server-smoke.sh](../scripts/ci-server-smoke.sh) |

### FairPlayRetention Runtime Rules

- **Clock & allowance:** Fixed `Asia/Kolkata` timezone (`IndiaClock`). New players receive 3 grace days (`trial_vip`); after grace, free players receive 45 minutes of daily Ranked play resetting at 00:00 IST (`RetentionAccounting`). Unranked play stays available when moved to `restricted`.
- **Paid pass API:** `FairPlayRetention.setPassExpiry(UUID, long)` and `/fp grant <player> <days>` (console or `fairplay.admin`, bounded `1..3650` days) assign the configured `supporter` group.
- **Moderation guardrails:** Direct and projectile PvP hits trigger a 300-second combat lockout (`CombatLockout`). Helper/moderator punishment durations are bounded (`StaffDurationGuard`). Audit lines strip control characters and write to the local Bukkit log first; Discord webhooks are best-effort (shared 4 req/s ceiling, 1 in-flight, drops under backpressure).
- **Secrets precedence:** Checks `configs/plugins/FairPlayRetention/secrets.yml` relative to server root first, then `plugins/FairPlayRetention/secrets.yml`. Blank `mysql-url` selects persistent file-based H2 (`data/fairplay-retention`); a nonblank unsupported or unreachable URL fails startup rather than silently falling back. Template: [configs/plugins/FairPlayRetention/secrets.example.yml](../configs/plugins/FairPlayRetention/secrets.example.yml).
- **Storage schema (`UsageStore`):**
  - `fpr_players (uuid VARCHAR(36) PRIMARY KEY, first_join_ms BIGINT NOT NULL, pass_expiry_ms BIGINT NOT NULL DEFAULT 0)`
  - `fpr_daily (uuid VARCHAR(36) NOT NULL, day_key VARCHAR(10) NOT NULL, seconds BIGINT NOT NULL DEFAULT 0, PRIMARY KEY(uuid, day_key))`
  - `UsageStore.pruneDailyBefore(LocalDate cutoffDay)` deletes `fpr_daily` rows strictly older than `cutoffDay` using ISO-8601 `YYYY-MM-DD` comparison.

### Critical AuthMe Configuration Notes

- [configs/plugins/AuthMe/security-overrides.yml](../configs/plugins/AuthMe/security-overrides.yml) is a **fragment**, not a full config — merge it into AuthMe's generated config.
- `maxRegPerIp: 2` may block players behind shared NAT (households, schools, mobile carriers).
- Do not treat cracked-mode Minecraft usernames or Discord display names as authenticated identity.

## 2. Encrypted Backup & Restore

### Backup ([scripts/backup-encrypted.sh](../scripts/backup-encrypted.sh))

1. Stop the Minecraft server completely and independently confirm the Java process exited (`SERVER_STOPPED=true` is operator-supplied, not auto-verified).
2. Ensure `BACKUP_DIR` is an absolute path on a **different filesystem** outside `SERVER_ROOT`.
3. Provide the public `AGE_RECIPIENT` key and run:

   ```bash
   SERVER_STOPPED=true \
   SERVER_ROOT=/home/container \
   BACKUP_DIR=/mnt/offnode-backups \
   AGE_RECIPIENT="age1..." \
   BACKUP_RETENTION_DAYS=5 \
   bash scripts/backup-encrypted.sh
   ```

4. Safety guarantees built into the script: `umask 077`, `flock` lockfile (`.backup.lock`), free-space check (`source + BACKUP_MIN_FREE_KB`), `gzip -t` integrity check, `age -r` encryption, mode `600`, atomic `mv` publication, and retention deletion **only after** the new archive exists. Excludes `logs`, `backups`, `cache`, `.backup.lock`, and `.cleanup.lock`.
5. Routine log rotation runs separately via [scripts/cron-maintenance.sh](../scripts/cron-maintenance.sh) (deletes rotated logs older than 5 days, gzips logs older than 24 hours, never touches `latest.log` or backups).

### Restore Drill (Always Stage First)

Never restore directly over a live server or commit private `age` identities.

```bash
# Restore into an isolated disposable directory with the server stopped.
RESTORE_DIR="$(mktemp -d)"
age -d -i /path/to/private-age-identity.txt \
  -o "$RESTORE_DIR/restore.tar.gz" \
  /mnt/offnode-backups/minocraft-YYYYMMDDTHHMMSSZ.tar.gz.age
gzip -t "$RESTORE_DIR/restore.tar.gz"
tar -xzf "$RESTORE_DIR/restore.tar.gz" -C "$RESTORE_DIR/server"
```

After extraction, verify plugin data/config integrity, H2 or MySQL dump consistency, and startup in disposable staging before scheduling any cutover. Note: `scripts/test-backup-encrypted.sh` validates failure-safety guards with mocked `age` — it is **not** proof of real encryption or recovery.

## 3. Staging E2E & CI Verification

Workflow: [.github/workflows/build.yml](../.github/workflows/build.yml) (`permissions: contents: read`).

| Job | What It Verifies |
| --- | --- |
| `build` | Shell syntax (`bash -n`), backup failure-safety test (`scripts/test-backup-encrypted.sh`), Java 17 Maven `clean verify` (unit tests + H2 `UsageStoreTest` + shaded `FairPlayRetention.jar`). |
| `mysql-integration` | Real `mysql:8.4` service container (non-root ephemeral CI credentials, `MYSQL_RANDOM_ROOT_PASSWORD=yes`) running `MysqlIntegrationTest` over `HikariCP 7.1.0` + `mysql-connector-j 26.10.0`. |
| `server-smoke` | Headless PandaSpigot 226 boot with SHA-256 verification and all 9 pinned plugins enabled (including spark built from pinned source), followed by clean `stop`. |
| `staging-e2e` | Docker Compose ([docker-compose.staging.yml](../docker-compose.staging.yml)) boot with single `/data` bind mount, SHA-256 re-verification inside container, AuthMe/ProtocolLib/H2 startup, RCON readiness, and `/fp grant DummyPlayer 30` moving `DummyPlayer` into LuckPerms `supporter`. |

### Local Verification Commands

```bash
cd plugins/FairPlayRetention
mvn --batch-mode --no-transfer-progress clean verify
cd ../..
bash -n configs/server/start.sh scripts/backup-encrypted.sh scripts/test-backup-encrypted.sh scripts/cron-maintenance.sh scripts/production-start.sh scripts/e2e-staging-test.sh scripts/ci-server-smoke.sh
bash scripts/test-backup-encrypted.sh
FAIRPLAY_JAR=plugins/FairPlayRetention/target/FairPlayRetention.jar bash scripts/e2e-staging-test.sh
```

### What CI Staging E2E Does Not Prove

- Does **not** merge `configs/plugins/AuthMe/security-overrides.yml` into AuthMe's generated config.
- Does **not** connect Minecraft clients or verify pre-auth movement/inventory/tab/command blocking or shared-NAT behavior.
- Does **not** test live MySQL production backups, real Discord webhook delivery, real `age` restore drills, or 30-player TPS/GC load.

## 4. MySQL 8.4 Compatibility

- **Driver & pool:** `com.zaxxer:HikariCP:7.1.0` + `com.mysql:mysql-connector-j:26.10.0` (pool size 4, min idle 1, 10 s connection timeout, 5 s validation timeout).
- **Offline test isolation:** `MysqlIntegrationTest` is gated by `@EnabledIfEnvironmentVariable(named = "MINOCRAFT_TEST_MYSQL_JDBC_URL", matches = ".+")`, so offline `mvn clean verify` stays fast and H2-only.
- **What `mysql-integration` proves against real MySQL 8.4:**
  - Server version starts with `8.4.` and JDBC driver is `mysql-connector-j` (default `caching_sha2_password` auth / TLS negotiation).
  - Automatic schema initialization creates `fpr_players` and `fpr_daily` with expected columns.
  - Both `UsageStore.openWithUrl(...)` (the `secrets.yml` runtime path) and `UsageStore.open(...)` (default `serverTimezone=Asia/Kolkata` parameter branch) persist across pool restart and handle concurrent pool reuse.
  - `pruneDailyBefore(LocalDate)` deletes only strictly older ISO date buckets.
  - Non-`jdbc:mysql:` URLs fail fast with `SQLException`, non-positive `addDailySeconds` writes are ignored, and `Long.MAX_VALUE` overflow rolls back cleanly without corrupting stored rows.
- **Production JDBC checklist:** Always use a dedicated least-privilege MySQL user (never root), configure explicit TLS verification appropriate for the DB endpoint, and verify `serverTimezone=Asia/Kolkata` in `mysql-url`.

## 5. Known Documentation Gaps

- [staging/README.md](../staging/README.md) and [configs/plugins/authme-storage.md](../configs/plugins/authme-storage.md) reference `docs/authme-live-validation.md`, which is not currently tracked in this GitHub repository.
- Extended decision logs and release checklists remain in the external Notion project record linked from [AGENTS.md](../AGENTS.md).
