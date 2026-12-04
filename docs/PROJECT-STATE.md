# MinoCraft project state

**Updated:** 2026-12-04  
**Active branch:** `phase-3/operational-readiness`  
**Pull request:** [#4 — Phase 3 operational security and Docker staging E2E](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4)  
**Production:** Not deployed by this work.  
**Current release decision:** Hold. Final-head CI and live authentication, operational recovery and owner approval gates remain incomplete.

## Executive state

MinoCraft is a cracked-mode Minecraft 1.8.8/1.8.9 PvP server-as-code project. The current target is PandaSpigot 1.8.8 build 226, Java 17, a 2 GiB shared host, 1,300 MiB JVM heap and a 30-player cap. AuthMe is the identity boundary because `online-mode=false`.

The Phase 3 branch contains FairPlayRetention, pinned server/plugin dependencies, AuthMe/Discord/LuckPerms configuration fragments, CI smoke/staging workflows, encrypted backup and maintenance scripts, and operational documentation.

## Latest CI evidence

- Workflow [47333866222](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47333866222) on commit `7b506bf0ac207da2ca298d17ee7676c9507f3d93`: build passed; staging-e2e failed because the container log did not report ProtocolLib enablement; server-smoke was still running at the time of review.
- Workflow [47334676218](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47334676218) on an intermediate head: build passed; server-smoke and staging-e2e were cancelled when subsequent branch pushes superseded the run.
- Workflow [47335128171](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335128171) on another intermediate head: build passed; server-smoke and staging-e2e were cancelled by subsequent branch pushes.
- Workflow [47335341896](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335341896): build passed; staging-e2e failed on a false-negative plugin-enable assertion even though the log shows ProtocolLib enabled; server-smoke was still running when the branch was updated.
- The false negative came from `set -o pipefail` combined with `tail | grep -q`, where early grep exit can cause tail SIGPIPE. The staging script now searches log files directly. **This correction still needs a fresh full-workflow result on the current head.**
- Earlier workflow [47330137866](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47330137866) passed all jobs on commit `b96f2fa25ee088bf088e7bc178c562206a8ee97a`. It is historical evidence only, not proof for current branch head.

Always check GitHub Actions for the exact current PR head before treating CI as green.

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

## Unverified / blocking gates

1. Final branch-head CI: build, server-smoke and staging-e2e all green after the staging mount correction.
2. Effective AuthMe override applied and verified on reachable staging.
3. Live pre-auth movement/chat/commands/tab-completion/inventory/container tests.
4. Two-client same-public-IP session isolation and registration-cap side-effect test.
5. Full intended production plugin/config set staged together.
6. Discord 429/5xx/timeout/invalid-response failure drill.
7. Nearly-full 5 GB disk and backup-volume failure drill.
8. Real age-encrypted off-node backup and isolated decrypt/restore.
9. Owner review of AuthMe staff accounts, Discord IDs, LuckPerms, operator list, RCON, secrets and recovery.
10. 5/15/30 player load test and client compatibility matrix.

CI success is not evidence for these items. See [production-readiness.md](production-readiness.md) and [authme-live-validation.md](authme-live-validation.md).

## Current next-agent instruction

First fetch the latest branch head, PR metadata and workflow jobs. Confirm the staging correction on the exact head. If CI is green, continue with the external live security/recovery gates; do not infer that a plugin-load test proves AuthMe behaviour. If no staging host/two clients or off-node restore environment are available, report those gates as blocked. Do not deploy production without a separate explicit owner decision.

## Source of truth

Current source/config/scripts/tests and GitHub workflow evidence take precedence over this summary. Record any change in [WORKLOG.md](WORKLOG.md). A doc or checklist statement is not itself proof of runtime behaviour.
