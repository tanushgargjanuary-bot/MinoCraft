# MinoCraft project state

**Updated:** 2026-12-04  
**Active branch:** `phase-3/operational-readiness`  
**Pull request:** [#4 — Phase 3 operational security and Docker staging E2E](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4)  
**Production:** Not deployed by this work.  
**Current release decision:** Hold. Live authentication, operational recovery and owner approval gates remain incomplete.

## Executive state

MinoCraft is a cracked-mode Minecraft 1.8.8/1.8.9 PvP server-as-code project. The current target is PandaSpigot 1.8.8 build 226, Java 17, a 2 GiB shared host, 1,300 MiB JVM heap and a 30-player cap. AuthMe is the identity boundary because `online-mode=false`.

The Phase 3 branch contains FairPlayRetention, pinned server/plugin dependencies, AuthMe/Discord/LuckPerms configuration fragments, CI smoke/staging workflows, encrypted backup and maintenance scripts, and operational documentation.

## Latest verified automation

Workflow [47330137866](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47330137866) completed successfully on commit `b96f2fa25ee088bf088e7bc178c562206a8ee97a`. All three jobs passed:

- **build:** Maven tests/package, shell syntax and encrypted-backup safety harness; artifact upload succeeded.
- **server-smoke:** pinned PandaSpigot build and ProtocolLib checksums verified; nine configured plugin artifacts enabled; no plugin-load exceptions; clean shutdown.
- **staging-e2e:** AuthMe 5.6.0 legacy and ProtocolLib 5.4.0 loaded; H2-backed FairPlayRetention startup, RCON readiness and LuckPerms supporter transition passed.

This evidence is scoped to the exact workflow commit above. If branch head has moved, check GitHub Actions for a run on the current SHA before treating CI as current. Documentation-only commits may also trigger a fresh workflow.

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
- FairPlayRetention defaults to persistent H2; a nonblank MySQL URL is used when configured, and connection failure does not silently fall back.
- Discord webhook dispatch is asynchronous, rate-limited and best-effort. Messages may be dropped under backpressure/outage; it is not a durable audit queue.
- Backup script requires an operator-supplied `SERVER_STOPPED=true`, a separate filesystem and age recipient. Private age identity stays off-node.
- Routine cron preserves `latest.log` and does not prune backups.
- FAWE legacy is setup-only, not part of the production plugin runtime.

## Unverified / blocking gates

1. Effective AuthMe override applied and verified on reachable staging.
2. Live pre-auth movement/chat/commands/tab-completion/inventory/container tests.
3. Two-client same-public-IP session isolation and registration-cap side-effect test.
4. Full intended production plugin/config set staged together.
5. Discord 429/5xx/timeout/invalid-response failure drill.
6. Nearly-full 5 GB disk and backup-volume failure drill.
7. Real age-encrypted off-node backup and isolated decrypt/restore.
8. Owner review of AuthMe staff accounts, Discord IDs, LuckPerms, operator list, RCON, secrets and recovery.
9. 5/15/30 player load test and client compatibility matrix.

CI success is not evidence for these items. See [production-readiness.md](production-readiness.md) and [authme-live-validation.md](authme-live-validation.md).

## Current next-agent instruction

The owner is pausing active implementation and wants the repository left coherent for another agent. Do not start production operations. First re-check the branch head, PR status and CI; then follow [AGENT-HANDOFF.md](AGENT-HANDOFF.md). If no staging host/two clients are available, report the live AuthMe gate as blocked rather than substituting a config inspection or plugin-load test.

## Source of truth

Current source/config/scripts/tests and GitHub workflow evidence take precedence over this summary. Record any change in [WORKLOG.md](WORKLOG.md). A doc or checklist statement is not itself proof of runtime behaviour.
