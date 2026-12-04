# MinoCraft project state

**Updated:** 2026-12-04  
**Current work:** Phase 3 operational security and staging validation  
**Active branch:** phase-3/operational-readiness  
**Pull request:** [#4 — Phase 3: operational security and Docker staging E2E](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4)  
**Latest CI:** Workflow run 47325785671 passed all three jobs on PR head 9222e823596fdf8363ae5720b5fc546aa727de45.  
**Production status:** Not deployed. Do not merge or deploy until required authentication, backup/restore, quota, Discord failure, and owner-review gates pass.

## Project purpose and runtime

MinoCraft is a cracked Minecraft 1.8.8/1.8.9 Indian PvP server-as-code project. The intended runtime is PandaSpigot 1.8.8 build 226, Java 17, a 2 GiB shared node, and a 30-player cap. Production is configured with online-mode=false; AuthMe is therefore the authentication boundary for player and staff identities.

FairPlayRetention provides trial/grace access, daily ranked-play accounting in Asia/Kolkata time, LuckPerms group transitions, moderation guardrails, and Discord webhook notifications. Persistent state uses MySQL when a configured JDBC URL is supplied, otherwise embedded H2.

## Current implementation

- Pinned PandaSpigot build URL and SHA-256 verification in production/staging startup paths.
- FairPlayRetention Java 17 Maven project with unit tests and H2/MySQL storage support.
- GitHub Actions Maven build, PandaSpigot headless plugin-load smoke test, and Docker staging E2E.
- AuthMe 5.6.0 override matches the tagged generated config: reusable sessions disabled, ForceSingleSession enabled, unauthenticated chat/movement blocked, registration forced, inventory protected, and tab completion denied.
- AuthMe 5.6.0 legacy packet protections require ProtocolLib. ProtocolLib 5.4.0 is pinned by the official GitHub release asset and SHA-256 `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`; CI verifies the checksum and loads it alongside AuthMe on PandaSpigot 1.8.8 / Java 17. This establishes plugin-load compatibility, not live packet-behaviour correctness.
- maxRegPerIp=2 is a per-source-IP cap and can affect legitimate users behind shared NAT.
- Staff Discord linking procedure documented; owner must verify Discord account IDs before granting staff LuckPerms permissions.
- Discord webhook sender uses a shared request-start ceiling, one in-flight request, bounded backoff, and best-effort drop-on-overload behaviour. It is not a durable audit queue.
- Routine log maintenance preserves latest.log and never deletes backups.
- Encrypted backup script requires an explicit stopped-state assertion, a separate filesystem, an age recipient, and sufficient backup-volume space. Temporary plaintext archive permissions are restricted by umask 077; existing timestamp collisions are rejected.
- Backup safety test covers missing stopped-state assertion, same-filesystem and in-root destinations, encryption failure preservation, plaintext/archive permissions, archive contents, temporary-file cleanup, and retention ordering.

## Verification status

- Workflow run 47325785671 passed all three jobs on PR head 9222e823596fdf8363ae5720b5fc546aa727de45:
  - Maven tests and plugin packaging passed; artifact upload succeeded.
  - Shell syntax and encrypted-backup safety harness passed.
  - PandaSpigot 1.8.8 build 226 headless smoke passed: pinned server and ProtocolLib checksums verified, all nine configured plugin artifacts enabled, no plugin-load exceptions, and clean shutdown.
  - Docker staging E2E passed with AuthMe, ProtocolLib, H2-backed FairPlayRetention startup, RCON readiness, and LuckPerms supporter transition.
- The smoke test proves the configured plugin artifacts load on the pinned PandaSpigot build. It does not prove AuthMe's live pre-auth packet restrictions or real player-session behaviour.
- Docker staging E2E does not validate AuthMe's full live pre-auth behaviour or the complete production plugin set. Review of `scripts/e2e-staging-test.sh` also confirms it does not install `configs/plugins/AuthMe/security-overrides.yml`; it downloads AuthMe and ProtocolLib and checks plugin enablement, H2, RCON, and a LuckPerms transition only.
- The staging compose file publishes the Minecraft port, but the CI job's ephemeral runner is not a reachable two-client test environment. No live client validation has been performed.
- No production restore drill, same-public-IP AuthMe test, full staff-account review, 5 GB quota simulation, or Discord 429/timeout test has been evidenced.

## Active risks and owner gates

1. **Cracked identity:** AuthMe config and ProtocolLib dependency are pinned and load in CI, but the CI staging script does not apply the security override fragment. Effective-config verification and live pre-auth restrictions, packet protections, and session isolation still require validation with actual clients. Use `docs/authme-live-validation.md`.
2. **Staff compromise:** staff credentials must be unique; only the owner should retain operator/admin authority. Discord link identity must be checked by account ID, not display name.
3. **Best-effort Discord:** webhook overload/outage drops notifications. Preserve local logs and independent audit evidence; do not rely on Discord as the only staff audit record.
4. **Backup/restore:** the script cannot independently prove the server process is stopped; the operator's SERVER_STOPPED=true assertion must only be set after a confirmed clean stop. Private age identity must remain off-node. A real decrypt-and-restore drill is mandatory.
5. **Disk quota:** verify behaviour with a nearly full 5 GB node and ensure the backup destination is genuinely separate/off-node.
6. **Staging fidelity:** staging must use the exact production plugin JARs and private configuration. Current smoke/staging validation is not proof that every production plugin and secret-backed integration is correctly configured.

## Next actions

1. Apply the AuthMe override to the generated 5.6.0 config on a reachable staging server, verify effective values, and run `docs/authme-live-validation.md` with two clients behind the same public IP.
2. Run two clients behind the same public IP to test session isolation and registration cap side effects.
3. Validate staff role assignment and punishment limits with actual configured command aliases.
4. Execute an encrypted backup and isolated decrypt/restore drill using an off-node volume.
5. Exercise Discord 429, 5xx, timeout, and malformed response behaviour.
6. Simulate low disk space and confirm no last-known-good backup is deleted on backup failure.
7. Obtain owner review of AuthMe, LuckPerms, Discord, secrets, and recovery settings.
8. Only then consider merging PR #4. Production deployment requires a separate explicit owner decision.

## Source-of-truth notes

Source code, tests, workflow configuration, current Git state, live CI, and deployed configuration take precedence over this summary. A checklist item or documentation statement is not evidence that a test has passed.
