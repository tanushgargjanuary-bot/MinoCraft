# MinoCraft project state

**Updated:** 2026-12-04  
**Current work:** Phase 3 operational security and staging validation  
**Active branch:** phase-3/operational-readiness  
**Pull request:** [#4 — Phase 3: operational security and Docker staging E2E](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4)  
**Latest CI:** Workflow run 47322822073 passed all three jobs on PR head 1ca966acfbbe645230c2dd76e70d5c722dd51354.  
**Production status:** Not deployed. Do not merge or deploy until required authentication, backup/restore, quota, Discord failure, and owner-review gates pass.

## Project purpose and runtime

MinoCraft is a cracked Minecraft 1.8.8/1.8.9 Indian PvP server-as-code project. The intended runtime is PandaSpigot 1.8.8 build 226, Java 17, a 2 GiB shared node, and a 30-player cap. Production is configured with online-mode=false; AuthMe is therefore the authentication boundary for player and staff identities.

FairPlayRetention provides trial/grace access, daily ranked-play accounting in Asia/Kolkata time, LuckPerms group transitions, moderation guardrails, and Discord webhook notifications. Persistent state uses MySQL when a configured JDBC URL is supplied, otherwise embedded H2.

## Current implementation

- Pinned PandaSpigot build URL and SHA-256 verification in production/staging startup paths.
- FairPlayRetention Java 17 Maven project with unit tests and H2/MySQL storage support.
- GitHub Actions Maven build, server plugin-load smoke test, and Docker staging E2E.
- AuthMe 5.6.0 override matches the tagged generated config: reusable sessions disabled, ForceSingleSession enabled, unauthenticated chat/movement blocked, registration forced, inventory protected, and tab completion denied.
- AuthMe 5.6.0 legacy packet protections require ProtocolLib. ProtocolLib is not yet pinned/included in the server smoke, so those packet-level controls remain unverified.
- maxRegPerIp=2 is a per-source-IP cap and can affect legitimate users behind shared NAT.
- Staff Discord linking procedure documented; owner must verify Discord account IDs before granting staff LuckPerms permissions.
- Discord webhook sender uses a shared request-start ceiling, one in-flight request, bounded backoff, and best-effort drop-on-overload behaviour. It is not a durable audit queue.
- Routine log maintenance preserves latest.log and never deletes backups.
- Encrypted backup script requires an explicit stopped-state assertion, a separate filesystem, an age recipient, and sufficient backup-volume space. Temporary plaintext archive permissions are restricted by umask 077; existing timestamp collisions are rejected.
- Backup safety test covers missing stopped-state assertion, same-filesystem and in-root destinations, encryption failure preservation, plaintext/archive permissions, archive contents, temporary-file cleanup, and retention ordering.

## Verification status

- Workflow run 47322822073 passed all three jobs on exact PR head 1ca966acfbbe645230c2dd76e70d5c722dd51354:
  - Maven tests and plugin packaging passed; artifact upload succeeded.
  - Shell syntax and encrypted-backup safety harness passed.
  - PandaSpigot 1.8.8 build 226 smoke boot passed with the eight configured plugin artifacts loading and clean shutdown.
  - Docker staging E2E passed for H2 startup and LuckPerms supporter transition.
- CI does not currently include ProtocolLib. It therefore does not validate AuthMe's ProtocolLib-backed inventory/tab-completion restrictions.
- Docker staging E2E does not validate AuthMe's live pre-auth behaviour or the complete production plugin set.
- No production restore drill, same-public-IP AuthMe test, full staff-account review, 5 GB quota simulation, or Discord 429/timeout test has been evidenced.

## Active risks and owner gates

1. **Cracked identity:** AuthMe config has been checked against the exact 5.6.0 tagged schema, but live pre-auth restrictions and packet protections still require validation on the exact legacy JAR.
2. **ProtocolLib dependency:** identify and pin the correct Spigot-compatible ProtocolLib artifact for PandaSpigot 1.8.8/Java 17; add it to smoke/staging and prove it loads. Do not assume the Paper artifact is interchangeable with the Spigot compatibility artifact.
3. **Staff compromise:** staff credentials must be unique; only the owner should retain operator/admin authority. Discord link identity must be checked by account ID, not display name.
4. **Best-effort Discord:** webhook overload/outage drops notifications. Preserve local logs and independent audit evidence; do not rely on Discord as the only staff audit record.
5. **Backup/restore:** the script cannot independently prove the server process is stopped; the operator's SERVER_STOPPED=true assertion must only be set after a confirmed clean stop. Private age identity must remain off-node. A real decrypt-and-restore drill is mandatory.
6. **Disk quota:** verify behaviour with a nearly full 5 GB node and ensure the backup destination is genuinely separate/off-node.
7. **Staging fidelity:** staging must use the exact production plugin JARs and private configuration. A minimal plugin boot does not prove full stack compatibility.

## Next actions

1. Pin the Spigot-compatible ProtocolLib artifact that demonstrably supports PandaSpigot 1.8.8; include it in CI smoke and staging.
2. Verify AuthMe 5.6.0 packet protections and all unauthenticated action restrictions on the live staging stack.
3. Run two clients behind the same public IP to test session isolation and registration cap side effects.
4. Validate staff role assignment and punishment limits with actual configured command aliases.
5. Execute an encrypted backup and isolated decrypt/restore drill using an off-node volume.
6. Exercise Discord 429, 5xx, timeout, and malformed response behaviour.
7. Simulate low disk space and confirm no last-known-good backup is deleted on backup failure.
8. Obtain owner review of AuthMe, LuckPerms, Discord, secrets, and recovery settings.
9. Only then consider merging PR #4. Production deployment requires a separate explicit owner decision.

## Source-of-truth notes

Source code, tests, workflow configuration, current Git state, live CI, and deployed configuration take precedence over this summary. A checklist item or documentation statement is not evidence that a test has passed.
