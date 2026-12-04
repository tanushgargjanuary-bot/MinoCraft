# Phase 3 operational security and staging

This runbook describes the security controls and operational procedures for the cracked-mode server. It is not evidence that the live tests have passed. Release status and evidence are tracked in [PROJECT-STATE.md](PROJECT-STATE.md) and [production-readiness.md](production-readiness.md).

## Cracked-mode identity and AuthMe

With `online-mode=false`, the Minecraft server does not authenticate Mojang identities. AuthMe is the identity boundary. Merge `configs/plugins/AuthMe/security-overrides.yml` into the generated AuthMeReloaded 5.6.0 config; it is not a complete replacement config.

The fragment disables reusable IP sessions, enables `ForceSingleSession`, blocks unauthenticated chat and movement, requires registration/login before gameplay, and enables inventory and tab-completion protection. AuthMe 5.6.0 legacy requires **ProtocolLib** for the inventory and tab-completion packet protections. Do not substitute PacketEvents based on newer AuthMe documentation. The fragment intentionally omits `sessionExpireOnIpChange`, which is not present in the 5.6.0 generated schema.

ProtocolLib 5.4.0 is pinned to the official GitHub release asset and SHA-256 checked by CI. This proves the artifact is the expected file and that it loads in the automated smoke/staging environments; it does not prove live packet behaviour. Apply the override to the generated config, restart, inspect effective values and run [the live two-client test plan](authme-live-validation.md).

`maxRegPerIp: 2` is a per-source-IP registration cap. It can block legitimate players behind household, school or carrier-grade NAT. Treat it as an explicit policy decision and revisit it if shared-IP players are expected.

Do not grant staff permissions based on a Minecraft name, skin, Discord display name or chat claim. Require fresh AuthMe login, verify the linked Discord account ID with an owner, then grant the minimum LuckPerms group. Keep operator access owner-only. Use unique high-entropy staff passwords; never share credentials.

## Discord delivery and local audit records

FairPlayRetention writes each report and staff-moderation audit event to the local Bukkit server log before attempting Discord delivery. Audit text has control characters stripped to prevent forged log lines. The log is therefore the immediate local record; preserve it with the server's normal log rotation and off-node backup process.

Webhook dispatch has a shared four-request-starts-per-second ceiling, allows one in-flight request and uses bounded backoff when delivery fails. It deliberately drops messages instead of building an unbounded queue on a low-memory host. Discord delivery is best-effort notification, not a durable audit queue. The local server log is not tamper-proof and is not a substitute for an external append-only audit system.

The default moderation audit roots include `ban`, `tempban`, `mute`, `tempmute`, `warn`, `kick` and `freeze`. Confirm these labels and the duration argument position against the exact installed moderation plugin; aliases and custom command syntax may differ.

Before launch, test 429, 5xx, timeout, transport failure and invalid webhook responses. Confirm DiscordSRV console forwarding excludes INFO/WARN and join/leave noise. Keep owner reports, staff audit, staff linking and console channels appropriately separated and private.

## Staff access lifecycle

1. Create an individual AuthMe account for each staff member with a unique high-entropy password.
2. Link their Discord account using DiscordSRV's normal account-link flow.
3. An owner verifies the linked Discord account **ID** through DiscordSRV linked-account data.
4. Grant only the minimum LuckPerms helper/moderator nodes. Verify actual punishment aliases and duration syntax against the installed moderation plugin.
5. Keep DiscordSRV's separate RequireLink-for-gameplay gate disabled unless an all-player linking policy is explicitly approved.
6. On revocation, remove LuckPerms staff nodes, invalidate the AuthMe password and review active sessions.
7. Keep only the owner as operator. Do not use shared staff accounts.

## Disk quota and encrypted backups

A 5 GB quota is not a backup strategy. Never keep the only backup on the same node/filesystem as the world and database. Mount a separate/off-node backup destination, configure `BACKUP_DIR` and `AGE_RECIPIENT`, and keep the age private identity offline.

The backup command is intentionally fail-closed:

```bash
SERVER_ROOT=/home/container \
SERVER_STOPPED=true \
BACKUP_DIR=/mnt/minocraft-backups \
AGE_RECIPIENT='age1...' \
bash /home/container/scripts/backup-encrypted.sh
```

Only set `SERVER_STOPPED=true` after independently verifying a clean stop and that the Java process has exited. The script cannot prove that assertion itself. It requires an absolute destination outside the server root and on a different filesystem, an age recipient and sufficient destination free space. It sets `umask 077`, validates the tar.gz stream, rejects timestamp collisions and publishes the encrypted archive atomically. It prunes old encrypted archives only after a new archive has been published.

The safety harness `bash scripts/test-backup-encrypted.sh` uses a fake `age` command to test guardrails and permissions. It does not validate encryption, key custody or restore viability. A real age-encrypted backup and isolated decrypt/restore are mandatory before release.

Routine `scripts/cron-maintenance.sh` rotates old logs and preserves `latest.log`. It never prunes backups. Do not use `scripts/cleanup.sh` as a database or backup retention tool.

## Staging procedure and limits

Use Docker staging with PandaSpigot 1.8.8 build 226, AuthMe 5.6.0 legacy and ProtocolLib 5.4.0. Review [staging/README.md](../staging/README.md) and `scripts/e2e-staging-test.sh` before running.

The current scripted E2E verifies plugin enablement, H2 startup, RCON readiness and a LuckPerms supporter transition. It does not apply the AuthMe security override fragment, connect a Minecraft client, validate the full production plugin set, or prove live pre-auth/session behaviour.

The RCON secret must be supplied through `STAGING_RCON_PASSWORD` for any non-disposable staging environment. The compose fallback is only for ephemeral local/CI use. RCON is not published to the host by the current compose file; do not expose it publicly.

Staging success does not authorize production deployment. Complete the release checklist, real restore drill and owner access review first. Merge and production deployment are separate decisions.
