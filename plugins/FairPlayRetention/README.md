# FairPlayRetention 0.3.0

Java 17 plugin targeting Spigot API 1.8.8 and LuckPerms API 5.4. It has no StrikePractice, Duels, or other PvP plugin API dependency.

## Runtime behavior

- Three-day grace period begins at the first recorded join. A temporary LuckPerms `trial_vip` group node expires at the stored first-join timestamp plus three days.
- After grace, online time is accumulated in daily buckets using `Asia/Kolkata`. Allowance resets at 00:00 IST.
- At 45 minutes, LuckPerms moves the player to `restricted`. The plugin never kicks the player. Configured ranked commands are intercepted; unranked play remains available.
- A paid pass expiry is stored as an absolute epoch-millisecond timestamp. Payment/admin integrations call `setPassExpiry(UUID, expiryMillis)`.
- PvP combat timestamps are recorded for direct and projectile player damage. Staff /freeze, /mute, /warn and /kick are blocked when either participant is inside the configured combat-lock window.
- Staff moderation command attempts are sent asynchronously to `FAIRPLAY_STAFF_WEBHOOK`.
- `/report <player> <reason>` has a 60-second per-player cooldown and asynchronously posts to `FAIRPLAY_OWNER_WEBHOOK`.
- `/howitworks` renders the configured lines and `{funding_current}` / `{funding_target}` placeholders.

## Storage

HikariCP uses MySQL only when the private secrets file supplies a nonblank mysql-url. A missing secrets file or blank mysql-url automatically selects persistent file-based H2 under the plugin data folder. Schema creation is automatic. Player first-join timestamps, paid-pass expiry, and IST-day playtime counters are stored transactionally.

The H2 fallback is a persistent embedded database, not an in-memory test database. Back up the plugin data folder or MySQL database with the server stopped or a database-consistent backup method.

## LuckPerms setup

Create groups `trial_vip`, `restricted`, and `pass`. Grant the command-specific access nodes only to trial and paid-pass groups:

```text
/lp group trial_vip permission set fairplayretention.ranked true
/lp group trial_vip permission set fairplayretention.rematch true
/lp group trial_vip permission set fairplayretention.spectate true
/lp group pass permission set fairplayretention.ranked true
/lp group pass permission set fairplayretention.rematch true
/lp group pass permission set fairplayretention.spectate true
```

Do not grant these nodes to `default` or `restricted`. Daily free players are allowed by their stored allowance; after exhaustion, the nodes are absent and configured commands are blocked. `fairplayretention.bypass` is reserved for trusted operators.

## Configuration and secrets

- MySQL credentials and JDBC URL live in the private `plugins/FairPlayRetention/secrets.yml` file. Never put them in `config.yml` or commit them.
- Webhook URLs live in that same secrets file; the legacy environment variables remain supported as fallback.
- Edit `gated-commands`, `gated-permissions`, `combat.moderation-commands`, funding values and `howitworks.lines` in config.yml.

## Build and tests

`mvn --batch-mode clean verify` runs storage recovery, IST boundary and combat lockout tests and packages the shaded `FairPlayRetention.jar`. The GitHub Actions workflow uploads the same JAR as an artifact.

## Limits / integration boundaries

- This plugin intentionally does not integrate with a PvP plugin API. Gated command names must match the commands registered by the chosen PvP plugin.
- The pass API is an integration point, not a payment processor. A trusted payment provider/admin integration must call it after payment verification.
- The funding meter reads configured current/target values; an external donation/payment system must update config if the value should change automatically.
- The command event only intercepts player-issued commands; console-issued moderation commands are not blocked by player combat lockout.

## Phase 3 secrets and webhook controls

Copy `configs/plugins/FairPlayRetention/secrets.example.yml` to
`configs/plugins/FairPlayRetention/secrets.yml` (the repository-root path) or to the live plugin
data directory as `plugins/FairPlayRetention/secrets.yml`; the repository-root file takes priority.
Restrict access (for example, chmod 600). The plugin
reads `mysql-url`, `mysql-username`, `mysql-password`, `discord-owner-webhook`, and
`discord-staff-webhook` from this file. Missing secrets.yml or a blank mysql-url uses persistent
H2. A nonblank but unreachable MySQL URL fails startup rather than silently switching databases.
The legacy FAIRPLAY_OWNER_WEBHOOK and FAIRPLAY_STAFF_WEBHOOK environment variables remain webhook
fallbacks. Never commit the real secrets.yml.

Webhook dispatch has a global four-request-starts-per-second ceiling. Messages that arrive while
the limiter is busy or during error backoff are dropped, not queued. Non-2xx responses trigger
bounded exponential backoff (numeric Retry-After is honored); transport failures also back off.
