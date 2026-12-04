# FairPlayRetention 0.3.0

Java 17 plugin targeting Spigot API 1.8.8 and LuckPerms API 5.4. It has no StrikePractice, Duels, or other PvP plugin API dependency.

## Runtime behavior

- Three-day grace period begins at the first recorded join. A temporary LuckPerms `trial_vip` group node expires at the stored first-join timestamp plus three days.
- After grace, online time is accumulated in daily buckets using `Asia/Kolkata`. Allowance resets at 00:00 IST.
- At 45 minutes, LuckPerms moves the player to `restricted`. The plugin never kicks the player. Configured ranked commands are intercepted; unranked play remains available.
- A paid pass expiry is stored as an absolute epoch-millisecond timestamp. Trusted payment/admin integrations call `setPassExpiry(UUID, expiryMillis)`.
- PvP combat timestamps are recorded for direct and projectile player damage. Configured staff moderation commands are blocked while either participant is inside the combat-lock window.
- Staff moderation command attempts and player reports are written to the local server log before best-effort Discord delivery. Control characters are stripped from audit messages to prevent log-line injection.
- `/report <player> <reason>` has a 60-second per-player cooldown. The player-facing response explicitly warns that Discord delivery is best-effort.
- `/howitworks` renders configured lines and `{funding_current}` / `{funding_target}` placeholders.

## Storage

HikariCP uses MySQL only when the selected private secrets file contains a nonblank `mysql-url`. A missing secrets file or blank URL selects persistent file-based H2 under the plugin data folder. Schema creation is automatic. A nonblank unsupported JDBC URL or unreachable MySQL endpoint fails startup; the plugin does not silently switch databases.

The H2 fallback is persistent embedded storage, not an in-memory test database. Back up the plugin data folder or MySQL database with the server stopped or with a database-consistent backup method.

## LuckPerms setup

Create groups `trial_vip`, `restricted`, and `supporter`. Run the reviewed commands in [configs/plugins/LuckPerms/setup-commands.txt](../../configs/plugins/LuckPerms/setup-commands.txt). Grant the ranked/rematch/spectate bypass nodes only to the trial and supporter groups; do not grant them to `default` or `restricted`.

The configured pass group defaults to `supporter`. The plugin's command `/fp grant <player> <days>` assigns that configured pass group. `fairplayretention.bypass` and `fairplay.admin` are owner/operator-level permissions.

## Configuration and secrets

- Runtime configuration is `plugins/FairPlayRetention/config.yml`; the repository file under `src/main/resources` is the packaged default.
- The plugin checks for `configs/plugins/FairPlayRetention/secrets.yml` relative to the server root first. If that file does not exist, it checks `plugins/FairPlayRetention/secrets.yml` in the plugin data folder. If both exist, the repository-root path takes precedence.
- Prefer one private secrets file only. If using the plugin data path, ensure no stale root-level secrets file shadows it.
- Copy [secrets.example.yml](../../configs/plugins/FairPlayRetention/secrets.example.yml) to the chosen private location, replace all placeholders, and restrict permissions (for example, mode 600). Never commit the real file.
- The plugin reads `mysql-url`, `mysql-username`, `mysql-password`, `discord-owner-webhook`, and `discord-staff-webhook`.
- Legacy environment variables `FAIRPLAY_OWNER_WEBHOOK` and `FAIRPLAY_STAFF_WEBHOOK` remain webhook fallbacks when the corresponding secret value is blank.
- A blank `mysql-url` selects H2. A nonblank but unreachable MySQL URL fails startup.

## Build and tests

```bash
mvn --batch-mode --no-transfer-progress clean verify
```

This runs the unit tests and packages the shaded `FairPlayRetention.jar`. GitHub Actions uploads the artifact from the tested commit.

## Limits and integration boundaries

- Gated command labels must match the commands registered by the chosen PvP plugin; this plugin has no PvP plugin API dependency.
- The pass API is an integration point, not a payment processor. A trusted payment/admin integration must call it only after payment verification.
- The funding meter reads configured current/target values; an external donation/payment system must update config if values should change automatically.
- The command event only intercepts player-issued commands; console-issued moderation commands are not blocked by player combat lockout.
- The default moderation audit list includes `ban`, `tempban`, `mute`, `tempmute`, `warn`, `kick` and `freeze`. Helper/moderator duration guards reject missing, invalid and zero-length durations; verify aliases and duration argument position against the exact installed moderation plugin. The guard does not understand arbitrary custom command syntaxes.
- Local audit records are written through the Bukkit plugin logger into the server log. Preserve and rotate those logs; they are not a tamper-proof external audit store.

## Webhook delivery semantics

Webhook dispatch uses one shared global ceiling of four request starts per second and permits one in-flight request. Messages arriving while the limiter is busy or during error backoff are dropped, not queued. Non-2xx responses trigger bounded exponential backoff; numeric `Retry-After` is honoured. Transport failures also back off. This is best-effort notification delivery, not a durable audit queue. Local server logs are written first and remain the immediate fallback when Discord delivery fails.
