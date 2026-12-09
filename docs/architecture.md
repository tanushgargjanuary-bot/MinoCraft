# MinoCraft architecture

## Scope

MinoCraft is a single-server Minecraft PvP deployment targeting 1.8.8/1.8.9 clients. It deliberately avoids proxy/Redis complexity at this stage. The server runs cracked mode (`online-mode=false`), so authentication and permission boundaries must be explicit.

## Runtime baseline

| Concern | Intended value |
|---|---|
| Server | PandaSpigot 1.8.8 build 226 |
| Java | 17 |
| Host/container budget | 2 GiB memory |
| JVM heap | `-Xms1300M -Xmx1300M` |
| CPU | Shared node; staging compose caps at 2 CPUs |
| Player cap | 30 (target, not load-test evidence) |
| View distance | 5 in committed server template |
| Time zone | `Asia/Kolkata` |
| Daily allowance reset | 00:00 IST |

The 1,300 MiB heap leaves room for metaspace, direct buffers, thread stacks, JVM native allocations, filesystem cache and panel/OS overhead. It is a conservative starting configuration, not a guarantee of stable TPS or 30-player capacity. Measure heap, RSS, MSPT, TPS and OOM events on the actual host.

## Component responsibilities

- **PandaSpigot:** Minecraft server runtime and Bukkit/Spigot plugin host.
- **AuthMeReloaded:** authentication boundary for cracked-mode usernames. Its generated configuration is authoritative; repository overrides are merged into it.
- **ProtocolLib:** packet-level dependency required by AuthMe 5.6.0 legacy for inventory and tab-completion protections.
- **LuckPerms:** rank groups, inherited permissions and temporary group nodes.
- **FairPlayRetention:** grace/trial, IST daily ranked allowance, restricted-group transition, pass-expiry integration, moderation duration/combat guards and asynchronous Discord notifications.
- **DiscordSRV:** Minecraft/Discord account linking and configured channel forwarding.
- **ViaVersion / SkinsRestorer / GrimAC / spark:** compatibility, skins, anti-cheat and profiling respectively; exact versions must be tested as a complete stack.

FastAsyncWorldEdit legacy is setup-only for map preparation. It is not part of the lean live production plugin set for the 2 GiB host.

## FairPlayRetention flow

1. On first recorded join, store the first-join timestamp and assign the configured `trial_vip` group until first-join + 72 hours.
2. After grace expires, track online minutes in daily buckets using `Asia/Kolkata`.
3. Permit 45 free ranked minutes per IST day by default.
4. On exhaustion, transition to `restricted`; do not kick the player. Gate only configured ranked/rematch/spectate commands. Unranked play remains available.
5. A trusted payment/admin integration may call `setPassExpiry(UUID, expiryMillis)`. The plugin is not a payment processor.
6. Staff moderation commands are intercepted using configured command labels and expected duration token positions. Verify aliases and syntax against the exact installed moderation plugin.

The effective configuration lives in `plugins/FairPlayRetention/config.yml` on the server. The repository version is a template. Secrets are read from the private `secrets.yml` location described in the plugin README.

## Persistence

- Default: embedded file-based H2 under the FairPlayRetention plugin data directory.
- Optional: MySQL when `mysql-url` in the private secrets file is nonblank.
- A missing secrets file or blank JDBC URL selects H2.
- A nonblank but unreachable/invalid MySQL endpoint fails startup; it does not silently fall back to H2.
- Back up H2/plugin data with the server stopped, or use a database-consistent MySQL backup method.

AuthMe and LuckPerms storage are separate plugin concerns; configure their storage using their own generated config and verify recovery independently.

## Trust boundaries

- Before AuthMe login, a Minecraft username is not proof of identity.
- Staff permissions must be assigned only after fresh AuthMe authentication and owner verification of the linked Discord account ID.
- Keep operator access owner-only. Use LuckPerms least privilege for helpers/moderators.
- Discord webhooks are notification transport, not a durable audit database.
- Off-node encrypted backups are the recovery boundary; private age identity remains outside the game node.

## Deployment topology

Production is intended to run on a low-cost shared node/panel. The repository provides startup and maintenance scripts plus a disposable Docker staging stack. No production infrastructure, panel settings, live secrets, database endpoint or server address is stored in this repository.

## Evidence boundary

CI plugin-load and scripted staging tests establish that pinned artifacts load and selected commands complete in the tested environment. They do not establish live pre-auth packet enforcement, same-public-IP session isolation, full production plugin/config fidelity, player capacity, or recoverability. Those require the explicit gates in `docs/production-readiness.md`.
