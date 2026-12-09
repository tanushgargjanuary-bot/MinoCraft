# MinoCraft

Server-as-code for a cracked-mode Indian Minecraft PvP server targeting Minecraft 1.8.8/1.8.9.

> **Current state:** Phases 1–3 are merged on `main`; the 2026-12-09 completion pass closed the remaining open PRs (#3, #5, #6) with their content ported. Production has not been deployed and the live security/recovery release gates are still open. This repository is not a one-click production installer. Read [the agent handoff](docs/AGENT-HANDOFF.md) and [project state](docs/PROJECT-STATE.md) before changing or operating it.

## Start here

1. **New agent / contributor:** read [AGENTS.md](AGENTS.md), then [docs/AGENT-HANDOFF.md](docs/AGENT-HANDOFF.md).
2. **Current status and verified evidence:** [docs/PROJECT-STATE.md](docs/PROJECT-STATE.md).
3. **Architecture and runtime boundaries:** [docs/architecture.md](docs/architecture.md).
4. **Local staging:** [staging/README.md](staging/README.md).
5. **Owner deployment procedure:** [docs/deployment.md](docs/deployment.md).
6. **Security operations:** [docs/phase-3-operations.md](docs/phase-3-operations.md).
7. **Release gates:** [docs/production-readiness.md](docs/production-readiness.md).
8. **Chronological engineering history:** [docs/WORKLOG.md](docs/WORKLOG.md).

## Repository map

| Path | Purpose |
|---|---|
| `AGENTS.md` | Mandatory instructions and safety boundaries for future agents |
| `configs/server/` | Server configuration templates and panel startup script |
| `configs/plugins/` | Plugin config fragments, examples and compatibility notes |
| `plugins/FairPlayRetention/` | Java 17 plugin source, Maven build and unit tests |
| `scripts/` | Production startup, maintenance, encrypted backup, CI smoke and staging E2E |
| `docker-compose.staging.yml` | Disposable local/CI staging stack |
| `docs/` | Architecture, deployment, security, state, handoff and readiness evidence |

## Intended runtime

- Minecraft: 1.8.8 server, with 1.8.9 client support to be validated.
- Server: PandaSpigot 1.8.8 build 226; SHA-256 is pinned in startup and CI scripts.
- Java: 17 for the server and FairPlayRetention runtime.
- Host target: shared 2 GiB node, 1,300 MiB JVM heap, maximum 30 players.
- Authentication: `online-mode=false`; AuthMe is the identity boundary.
- Permissions: LuckPerms Bukkit 5.4.145.
- Daily time zone: `Asia/Kolkata`; reset at 00:00 IST.
- Persistent FairPlayRetention storage: H2 by default; MySQL when a nonblank JDBC URL is configured in the private secrets file. A configured but unreachable MySQL endpoint fails startup; it does not silently fall back.

These are target settings, not proof that a 30-player load test or production deployment has passed.

## Runtime components

The intended gameplay/plugin candidates and exact upstream sources are listed below. A version pin is not, by itself, a compatibility or security approval.

| Component | Candidate pin | Role / qualification |
|---|---|---|
| PandaSpigot | 1.8.8 build 226 | [Build 226](https://downloads.hpfxd.com/v2/projects/pandaspigot/versions/1.8.8/builds/226/downloads/paperclip); SHA-256 checked by startup/CI |
| AuthMeReloaded | 5.6.0 legacy | [Official release](https://github.com/AuthMe/AuthMeReloaded/releases/tag/5.6.0); cracked-mode login boundary |
| ProtocolLib | 5.4.0 | [Official release](https://github.com/dmulloy2/ProtocolLib/releases/tag/5.4.0); required by AuthMe 5.6.0 for inventory/tab protections |
| LuckPerms Bukkit | 5.4.145 | [Bukkit release](https://modrinth.com/plugin/luckperms/version/v5.4.145-bukkit); rank and permission groups |
| SkinsRestorer | 15.12.6 | [Official release](https://github.com/SkinsRestorer/SkinsRestorer/releases/tag/15.12.6); skin support |
| ViaVersion | 5.12.3 | [Hangar release](https://hangar.papermc.io/ViaVersion/ViaVersion/versions/5.12.3/); additional client-version compatibility |
| GrimAC | 2.3.74 | [Official release](https://github.com/GrimAnticheat/Grim/releases/tag/v2.3.74); anti-cheat |
| DiscordSRV | 1.30.5 | [Official release](https://github.com/DiscordSRV/DiscordSRV/releases/tag/v1.30.5); Discord integration and staff account linking |
| spark | 1.10.119 | [Spigot version history](https://www.spigotmc.org/resources/spark.57242/history); profiling |
| FairPlayRetention | 0.3.0 in source | Built from this repository; daily ranked allowance, grace/pass groups, moderation guards and webhooks |
| FastAsyncWorldEdit legacy fork | source commit `d4fd5a1fec09e8a74e82f9193ec56346d6cb9a72` | [Pinned legacy source](https://github.com/RefineDevelopment/FastAsyncWorldEdit-Legacy/tree/d4fd5a1fec09e8a74e82f9193ec56346d6cb9a72); setup-only map preparation; do not run on the 2 GiB production host |

Upstream release/source links are recorded in the historical pin table in the repository history and the relevant plugin configuration notes. Before a release, verify the exact artifact URL, checksum, platform variant and license for every plugin. The CI server smoke loads a defined nine-artifact set; it is not a substitute for proving the entire final production plugin directory.

## FairPlayRetention

The plugin has no StrikePractice/Duels API dependency. Its configurable integration points are command names, LuckPerms groups/nodes, payment expiry callback and Discord webhooks.

- First-join grace: 72 hours in the `trial_vip` group.
- Daily free ranked allowance: 45 online minutes after grace, measured in IST.
- On exhaustion: move to `restricted`; do not kick the player.
- Ranked/rematch/spectate command gating is configured in `config.yml`.
- Paid pass expiry is an integration API, not a payment processor.
- Staff moderation guard enforces configured command/duration constraints; command syntax must match the exact installed moderation plugin.
- Reports and moderation audit events are written to the local server log before best-effort Discord delivery. Logs must be retained/backed up; they are not tamper-proof external audit storage. The outbound TLS posture of these webhook calls is recorded in [docs/quantum-readiness.md](docs/quantum-readiness.md).

See [FairPlayRetention README](plugins/FairPlayRetention/README.md) and [architecture](docs/architecture.md).

## Local verification

From repository root:

```bash
cd plugins/FairPlayRetention
mvn --batch-mode --no-transfer-progress clean verify
cd ../..
bash -n scripts/backup-encrypted.sh scripts/test-backup-encrypted.sh scripts/cron-maintenance.sh scripts/production-start.sh scripts/e2e-staging-test.sh scripts/ci-server-smoke.sh
bash scripts/test-backup-encrypted.sh
```

Docker staging E2E:

```bash
# Build/package first, then from repository root:
FAIRPLAY_JAR=plugins/FairPlayRetention/target/FairPlayRetention.jar \
  bash scripts/e2e-staging-test.sh
```

The E2E script expects Docker Compose and downloads pinned server/AuthMe/ProtocolLib/LuckPerms artifacts. It validates plugin enablement, H2 startup, RCON and a LuckPerms transition. It does **not** install the AuthMe security override fragment or connect Minecraft clients. Live AuthMe tests are documented in [docs/authme-live-validation.md](docs/authme-live-validation.md).

The backup harness uses a fake `age` executable. It tests fail-closed control flow and filesystem safety, not encryption correctness. A real off-node encrypted backup and isolated restore remain release gates.

## Non-negotiable safety boundaries

- Never commit real tokens, passwords, webhook URLs, database credentials, private age identities or server secrets.
- Never infer that cracked-mode usernames identify their owners before AuthMe login.
- Never grant staff permissions based only on Minecraft names or Discord display names.
- Never use the backup script against a running server; `SERVER_STOPPED=true` is an operator assertion, not an automatic process check.
- Never treat a CI plugin-load pass as live authentication/security proof.
- Never deploy production without a separate explicit owner decision after the release gates in [docs/production-readiness.md](docs/production-readiness.md) have recorded evidence.
