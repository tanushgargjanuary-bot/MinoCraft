# Phase 3 operational security and staging

## Threat model and controls

### Cracked-mode identity and AuthMe

With online-mode=false, the Minecraft server does not authenticate Mojang identities. AuthMe is the identity boundary. Merge configs/plugins/AuthMe/security-overrides.yml into the generated AuthMeReloaded 5.6.0 configuration; it is not a complete replacement config. The fragment disables reusable IP sessions, enables ForceSingleSession, blocks unauthenticated chat and movement, requires registration/login before gameplay, and enables inventory and tab-completion protection.

The AuthMe 5.6.0 tagged generated configuration was checked directly: its inventory and tab-completion protections require **ProtocolLib** on the legacy build. Do not substitute PacketEvents based on newer AuthMe documentation. The fragment no longer includes sessionExpireOnIpChange, which is not present in the 5.6.0 generated schema. Confirm ProtocolLib is installed at a compatible pinned version and verify the settings are actually loaded by the plugin in staging.

The maxRegPerIp: 2 cap is per source IP and can block legitimate players behind shared NAT (households, schools, carrier-grade mobile networks). Treat it as a policy choice, not a universally safe default.

Do not grant staff permissions based on a Minecraft name, skin, Discord display name or chat claim. Require a fresh AuthMe login, verify the linked Discord account ID with an owner, then grant the relevant LuckPerms group. Keep operator access restricted to the owner account. Use unique high-entropy staff passwords; never share credentials.

### Discord delivery and rate limits

FairPlayRetention's webhook sender has a shared 4-request/second ceiling, allows one in-flight request, and uses bounded backoff when delivery fails. It deliberately drops messages instead of building an unbounded queue on a low-memory host. Therefore Discord audit delivery is best-effort, not a durable audit log. Keep server logs and database backups as the authoritative local records, and test 429/5xx/timeout behavior before launch. DiscordSRV console forwarding should be limited to errors; keep report and staff channels separate and private.

### Disk quota and backups

A 5 GB quota is not a backup strategy. Never keep the only backup on the same node as the world and database. Mount a separate/off-node backup destination, configure BACKUP_DIR and AGE_RECIPIENT, and store the age private identity offline. The encrypted backup includes server configuration, plugin data and player data; treat it as sensitive.

Run only after a clean stop:

```bash
SERVER_ROOT=/home/container \
SERVER_STOPPED=true \
BACKUP_DIR=/mnt/minocraft-backups \
AGE_RECIPIENT='age1...' \
bash /home/container/scripts/backup-encrypted.sh
```

The script requires an explicit operator-supplied stopped-state assertion; it cannot independently prove the Java process has exited. Set SERVER_STOPPED=true only after verifying a clean stop. It also requires an absolute destination outside the server root and on a separate filesystem, an age recipient and sufficient destination free space. It sets umask 077 so the temporary plaintext archive is owner-only, validates the tar.gz stream, rejects timestamp collisions, and publishes the encrypted archive atomically. It prunes old encrypted archives only after a new archive has been published. Restore tests must decrypt and extract into an isolated staging directory; do not test restore over production data.

Run the backup safety harness with bash scripts/test-backup-encrypted.sh. It uses a fake age command to test guardrails and file permissions; it does not validate cryptographic strength or replace a real encrypted backup/restore drill.

Routine scripts/cron-maintenance.sh only rotates old logs and preserves latest.log. It never prunes backups. Schedule backups during a maintenance window with the server fully stopped. If the backup volume is unavailable or full, the backup fails closed and the previous snapshots remain.

## Staff access checklist

1. Create individual AuthMe accounts for each staff member with unique passwords.
2. Link each staff member's Discord account using DiscordSRV's normal account-link flow.
3. An owner verifies the linked Discord account ID through DiscordSRV's linked-account data.
4. Grant only the minimum LuckPerms helper/moderator nodes. Helpers cannot kick/ban and are capped at 30-minute mutes; moderators are capped at 24-hour temporary mutes/bans. Keep fairplay.admin owner-only.
5. Keep the Discord link flow separate from the RequireLink-for-gameplay module. Do not enable global Discord linking as a shortcut for staff verification.
6. Remove LuckPerms staff nodes and invalidate the AuthMe password immediately when staff access is revoked.

## Staging gate

Use Docker staging with the exact PandaSpigot 1.8.8 build 226 and the exact production plugin JARs, including the pinned AuthMe 5.6.0 legacy JAR and compatible ProtocolLib build. The RCON secret must be supplied through STAGING_RCON_PASSWORD; do not use the compose fallback outside disposable local staging. Bind RCON to the staging container/network only. Run bash scripts/e2e-staging-test.sh and mvn clean verify before any production change.

Staging success does not authorize production deployment. Complete the Phase 3 checklist in docs/production-readiness.md, perform a restore drill, and have the owner review access controls before launch.
