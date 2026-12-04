# MinoCraft work log

## 2026-12-04 — Current-head CI and AuthMe dependency review

- **CI:** Workflow run 47322822073 completed successfully on PR head 1ca966acfbbe645230c2dd76e70d5c722dd51354. Build (Maven tests/package, shell syntax, backup safety), PandaSpigot build 226 smoke, and Docker staging E2E all passed.
- **Interpretation:** The smoke job proves the configured eight plugin artifacts load on the pinned PandaSpigot build and the server shuts down cleanly. It does not prove AuthMe packet protections because ProtocolLib is not included. The Docker E2E proves H2 startup and the LuckPerms supporter transition only; it does not prove full production-stack or AuthMe behaviour.
- **ProtocolLib research:** Official ProtocolLib documentation distinguishes the Paper artifact from a Spigot compatibility artifact. The official Spigot resource lists Minecraft 1.8 among tested major versions, but the GitHub 5.4.0 release asset and build output are not enough to establish that the correct Spigot compatibility JAR has been pinned for this PandaSpigot stack. Do not silently substitute the Paper artifact.
- **Changes:** Updated project state with the successful run and explicit remaining dependency/test gates.
- **Not performed:** No production deploy, live AuthMe same-IP test, Discord outage/rate-limit drill, 5 GB quota simulation, or real age decrypt/restore drill.
- **Next:** Identify and pin the correct Spigot-compatible ProtocolLib artifact, add it to smoke/staging, then execute the remaining abuse and recovery tests.

## 2026-12-04 — AuthMe 5.6.0 schema verification and CI review

- **Scope:** Continue Phase 3 operational security review using DEVKIT engineering and security guidance.
- **Evidence:** Retrieved the generated configuration from the upstream AuthMe/AuthMeReloaded 5.6.0 tag. Confirmed the supported paths for sessions, restrictions, registration, ForceSingleSession, maxRegPerIp, and packet protections.
- **Finding:** The previous override included sessionExpireOnIpChange, which is absent from the 5.6.0 schema, and documentation incorrectly named PacketEvents. AuthMe 5.6.0's generated config states that inventory protection and tab-completion denial require ProtocolLib.
- **Changes:** Removed the unsupported key; set explicit unauthenticated chat/movement restrictions, ForceSingleSession, inventory protection, tab-completion denial, and registration.force; corrected runbook dependency guidance; documented shared-NAT implications of maxRegPerIp=2.
- **CI evidence:** Workflow run 47317800332 passed all three jobs on previous head b7af8a30ec44ec55f8c1984ef0d0ff940aa2823c. The subsequent run 47322822073 passed all three jobs on the corrected current head.
- **Remaining gap:** Current server-smoke does not include ProtocolLib, and Docker E2E does not exercise AuthMe pre-auth packet protections. ProtocolLib must be pinned to a proven 1.8.8-compatible Spigot artifact and included in CI/staging before this security control is considered tested.
- **Not performed:** No production deploy, live AuthMe same-IP test, Discord outage/rate-limit drill, 5 GB quota simulation, or real age decrypt/restore drill.
- **Next:** Pin ProtocolLib's Spigot compatibility artifact; extend smoke/staging; then execute the operational abuse and recovery tests.

## 2026-12-04 — Phase 3 operational security and DEVKIT-guided review

- **Scope:** Continue Phase 3 on phase-3/operational-readiness; apply DEVKIT's universal, cybersecurity, software engineering, and cloud/infrastructure rubrics.
- **Reference guidance:** Agent-Universal-Devkit AGENTS.md, docs/AGENT-OPERATING-MODEL.md, docs/REPOSITORY-GOVERNANCE.md, docs/SHARED-RESOURCE-ACCESS.md, rubrics/PROJECT-RUBRICS.md, and docs/CROSS-REPOSITORY-OPERATIONS.md. DEVKIT guidance is used as reference only; no DEVKIT files are copied or modified.
- **Changes:** Added umask 077 to encrypted backup creation so the temporary plaintext archive is owner-only; reject timestamp collisions rather than overwrite an existing archive/temp file; added scripts/test-backup-encrypted.sh with mocked encryption/filesystem boundaries covering fail-closed guards, preservation of previous backups after encryption failure, temporary-file cleanup, archive permissions/content, and retention ordering; wired the test and shell syntax checks into CI.
- **Continuity:** Added this project state and work log because the repository did not previously contain these canonical handoff records.
- **Verification:** An earlier workflow run showed Maven build/package success, but its server-smoke and staging-E2E jobs were cancelled when newer commits superseded it. The later run 47317800332 completed all three jobs on the recorded prior head; run 47322822073 passed all three jobs on the corrected head.
- **Limitations:** The backup script relies on an explicit operator-supplied SERVER_STOPPED=true assertion; it cannot prove the Java process is stopped. Fake encryption in the test is only a control-flow/permissions test, not a cryptographic validation. Real age encryption and isolated restore remain mandatory.
- **Next:** Continue with ProtocolLib compatibility pinning, same-IP AuthMe tests, full-plugin staging, Discord failure tests, quota simulation, and a real off-node decrypt/restore drill before any production decision.
