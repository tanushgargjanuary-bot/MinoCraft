# MinoCraft project state

**Updated:** 2026-12-04  
**Current work:** Phase 3 operational security and staging validation  
**Active branch:** `phase-3/operational-readiness`  
**Pull request:** [#4 — Phase 3: operational security and Docker staging E2E](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4)  
**Last reviewed implementation commit:** `d023943f73f4bdd5cc83b25ce0c38af5f2bc6879` (subsequent commits update continuity records)  
**Production status:** Not deployed. Do not merge or deploy until required staging, authentication, backup/restore, and owner-review gates pass.

## Project purpose and runtime

MinoCraft is a cracked Minecraft 1.8.8/1.8.9 Indian PvP server-as-code project. The intended runtime is PandaSpigot 1.8.8 build 226, Java 17, a 2 GiB shared node, and a 30-player cap. Production is configured with `online-mode=false`; AuthMe is therefore the authentication boundary for player and staff identities.

FairPlayRetention provides trial/grace access, daily ranked-play accounting in Asia/Kolkata time, LuckPerms group transitions, moderation guardrails, and Discord webhook notifications. Persistent state uses MySQL when a configured JDBC URL is supplied, otherwise embedded H2.

## Current implementation

- Pinned PandaSpigot build URL and SHA-256 verification in production/staging startup paths.
- FairPlayRetention Java 17 Maven project with unit tests and H2/MySQL storage support.
- GitHub Actions Maven build, server plugin-load smoke test, and Docker staging E2E.
- AuthMe and DiscordSRV partial override fragments; these must be merged into generated plugin configs, not copied as complete replacements.
- AuthMe reusable sessions disabled in the documented override to reduce same-NAT session inheritance risk. Exact key compatibility and unauthenticated action restrictions remain staging gates.
- Staff Discord linking procedure documented; owner must verify Discord account IDs before granting staff LuckPerms permissions.
- Discord webhook sender uses a shared request-start ceiling, one in-flight request, bounded backoff, and best-effort drop-on-overload behaviour. It is not a durable audit queue.
- Routine log maintenance preserves `latest.log` and never deletes backups.
- Encrypted backup script requires an explicit stopped-state assertion, a separate filesystem, an age recipient, and sufficient backup-volume space. Temporary plaintext archive permissions are restricted by `umask 077`; existing timestamp collisions are rejected.
- Backup safety test covers missing stopped-state assertion, same-filesystem and in-root destinations, encryption failure preservation, plaintext/archive permissions, archive contents, temporary-file cleanup, and retention ordering.
- README and Phase 3 runbook document the test command, limitations of fake encryption, and the manual stopped-state assertion.

## Current verification status

- Maven unit tests and plugin packaging passed on an earlier PR head, but that run's server-smoke and staging-E2E jobs were cancelled after newer commits arrived. Do not treat those jobs as passing.
- The current PR head is newer than the last observed workflow run. Confirm fresh CI results against the exact current head before merge.
- The backup test and shell syntax checks were added to CI in the latest commits; no result for the current head has been verified yet.
- No production restore drill, same-public-IP AuthMe test, full staff-account review, 5 GB quota simulation, or Discord 429/timeout test has been evidenced yet.

## Active risks and owner gates

1. **Cracked identity:** Minecraft usernames are not authenticated by Mojang in offline mode. AuthMe config and pre-auth restrictions must be tested on the exact pinned release.
2. **Staff compromise:** staff credentials must be unique; only the owner should retain operator/admin authority. Discord link identity must be checked by account ID, not display name.
3. **Best-effort Discord:** webhook overload/outage drops notifications. Preserve local logs and independent audit evidence; do not rely on Discord as the only staff audit record.
4. **Backup/restore:** the script cannot independently prove the server process is stopped; the operator's `SERVER_STOPPED=true` assertion must only be set after a confirmed clean stop. Private age identity must remain off-node. A real decrypt-and-restore drill is mandatory.
5. **Disk quota:** verify behaviour with a nearly full 5 GB node and ensure the backup destination is genuinely separate/off-node.
6. **Staging fidelity:** staging must use the exact production plugin JARs and private configuration. A minimal plugin boot does not prove full stack compatibility.
7. **AuthMe schema:** confirm override key paths against the generated AuthMeReloaded 5.6.0 config before deployment.

## Next actions

1. Wait for and inspect CI on the current PR head: Maven, shell/backup tests, PandaSpigot smoke, and Docker staging E2E.
2. Fix any failing tests before proceeding.
3. Run staging abuse tests: same-public-IP session isolation and all pre-auth interaction restrictions.
4. Validate staff role assignment and punishment limits with actual configured command aliases.
5. Execute an encrypted backup and isolated decrypt/restore drill using an off-node volume.
6. Exercise Discord 429, 5xx, timeout, and malformed response behaviour.
7. Simulate low disk space and confirm no last-known-good backup is deleted on backup failure.
8. Obtain owner review of AuthMe, LuckPerms, Discord, secrets, and recovery settings.
9. Only then consider merging PR #4. Production deployment requires a separate explicit owner decision.

## Source-of-truth notes

Source code, tests, workflow configuration, current Git state, live CI, and deployed configuration take precedence over this summary. A checklist item or documentation statement is not evidence that a test has passed.
