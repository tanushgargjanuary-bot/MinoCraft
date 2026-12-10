# MinoCraft project state

- **Updated:** 2026-12-09
- **Repository:** `main` contains Phases 1–3 (PRs [#1](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/1), [#2](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/2), [#4](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4) merged).
- **Completion pass:** open PRs [#3](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/3), [#5](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/5) and [#6](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/6) became conflicting with the Phase 3 merge, were reviewed, closed with their content ported (quantum TLS audit doc, dependabot/pre-commit standards, staging server-JAR checksum verification), and recorded in the work log.
- **Production:** Not deployed.
- **Current release decision:** Repository-side phases are complete. Production release remains on hold until the live security/recovery gates below have evidence and the owner explicitly approves.

## Executive state

MinoCraft is a cracked-mode Minecraft 1.8.8/1.8.9 PvP server-as-code project. The current target is PandaSpigot 1.8.8 build 226, Java 17, a 2 GiB shared host, 1,300 MiB JVM heap and a 30-player cap. AuthMe is the identity boundary because `online-mode=false`.

The repository contains FairPlayRetention, pinned server/plugin dependencies, AuthMe/Discord/LuckPerms configuration fragments, CI smoke/staging workflows, encrypted backup and maintenance scripts, and operational documentation.

## CI evidence (current)

- Workflow [47335769587](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335769587) on Phase 3 head `5111acf650e5d29c256af52b0b43d8e4d8dec923`: build, server-smoke and staging-e2e all passed (2026-12-04). That head was squash-merged to main as `4a533a9`.
- Workflow [48411875763](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48411875763) on main `4a533a9` after the Phase 3 merge: build, staging-e2e and server-smoke all passed (2026-12-09).
- PR #6's original workflow [48045867302](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48045867302) failed with a runner-level error before any step executed; a re-run on the same head passed build and server-smoke (2026-12-09).
- Workflow [48494350822](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48494350822) on main `564c821` after the Dependabot PRs #8–#16 (actions major bumps, maven plugin updates, HikariCP 7.1.0) were merged: build, staging-e2e and server-smoke all passed (2026-12-10).
- Older pre-fix and cancelled runs are historical detail; see [WORKLOG.md](WORKLOG.md). A green run is evidence only for the exact SHA and jobs it shows — re-check GitHub Actions before relying on any of the above for a newer commit.

## Compatibility pins

- PandaSpigot 1.8.8 build 226, SHA-256 `ac73146b275230cbd0612ef0f3d6b40333abd3182beae457cad5321efff6359b`.
- AuthMeReloaded 5.6.0 legacy.
- ProtocolLib 5.4.0 official release asset, SHA-256 `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`.
- LuckPerms Bukkit 5.4.145.
- Other plugin candidates are listed in README and per-plugin notes; full production-stack artifact checksums and compatibility remain release gates.

## Important implementation facts

- AuthMe override is a fragment to merge into the generated 5.6.0 config. Reusable sessions are disabled, ForceSingleSession enabled, unauthenticated chat/movement blocked, registration forced, inventory protected and tab completion denied.
- AuthMe 5.6.0 legacy inventory/tab-completion packet protections require ProtocolLib, not PacketEvents.
- `maxRegPerIp=2` is a per-source-IP cap and can block shared-NAT users.
- FairPlayRetention defaults to persistent H2; a nonblank MySQL URL is used when configured, and connection failure does not silently fall back to H2.
- FairPlayRetention writes reports and moderation/pass audit events to the local Bukkit server log before best-effort Discord delivery. Logs are not tamper-proof; preserve and back them up.
- The default moderation audit list includes `ban`, `tempban`, `mute`, `tempmute`, `warn`, `kick` and `freeze`. Validate aliases and duration argument position against the installed moderation plugin.
- Discord webhook dispatch is asynchronous, rate-limited and best-effort. Messages may be dropped under backpressure/outage; it is not a durable external audit queue.
- Backup script requires an operator-supplied `SERVER_STOPPED=true`, a separate filesystem and age recipient. Private age identity stays off-node.
- Routine cron preserves `latest.log` and does not prune backups.
- FAWE legacy is setup-only, not part of the production plugin runtime.
- Docker staging now downloads the pinned server JAR on the host, verifies its SHA-256 before container start and re-verifies `/data/server.jar` after boot; a manual compose stack must verify bytes independently.

## Release gates status

Evidenced:

1. Final-head CI: build, server-smoke and staging-e2e green on the merged Phase 3 content — workflows [47335769587](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335769587) and [48411875763](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48411875763). CI success still does not prove live behaviour.

Still open — each needs a reachable staging host, Minecraft clients, off-node storage or the owner:

2. Effective AuthMe override applied and verified on reachable staging.
3. Live pre-auth movement/chat/commands/tab-completion/inventory/container tests.
4. Two-client same-public-IP session isolation and registration-cap side-effect test.
5. Full intended production plugin/config set staged together.
6. Discord 429/5xx/timeout/invalid-response failure drill.
7. Nearly-full 5 GB disk and backup-volume failure drill.
8. Real age-encrypted off-node backup and isolated decrypt/restore.
9. Owner review of AuthMe staff accounts, Discord IDs, LuckPerms, operator list, RCON, secrets and recovery access.
10. 5/15/30 player load test and client compatibility matrix.

CI success is not evidence for items 2–10. See [production-readiness.md](production-readiness.md) and [authme-live-validation.md](authme-live-validation.md).

## Current next-agent instruction

Re-verify CI on the exact current head before relying on it, then work the open gates in order: reachable staging with the AuthMe override merged into the generated config, the two-client live validation plan in `docs/authme-live-validation.md`, the failure drills (Discord errors, disk quota, real off-node restore), the full production plugin set, the owner access review, and the load/client matrix. Record evidence per gate in `docs/production-readiness.md`. Do not deploy production without a separate explicit owner decision.

Dependabot PRs #8–#16 (github-actions major bumps, maven plugin updates, HikariCP 5.1.0 → 7.1.0) were merged on 2026-12-10, each green on its own head first; the final combined main state is evidenced by workflow [48494350822](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48494350822) on `564c821`. The HikariCP runtime/MySQL path is still covered by the open section D database gate and has not been exercised live.

## Source of truth

Current source/config/scripts/tests and GitHub workflow evidence take precedence over this summary. Record any change in [WORKLOG.md](WORKLOG.md). A doc or checklist statement is not itself proof of runtime behaviour.
