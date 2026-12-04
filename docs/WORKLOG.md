## 2026-12-04 — AuthMe live-test coverage review

- **Repository inspection:** Reviewed `scripts/e2e-staging-test.sh`, `docker-compose.staging.yml`, `configs/plugins/AuthMe/security-overrides.yml`, and the staging runbook on `phase-3/operational-readiness`.
- **Finding:** The Docker E2E downloads AuthMe 5.6.0 legacy and ProtocolLib 5.4.0 and verifies plugin enablement, H2 startup, RCON readiness, and a LuckPerms transition. It does **not** merge or mount the AuthMe security override fragment and does not connect a Minecraft client. Therefore it cannot validate the configured pre-auth restrictions or same-account session isolation.
- **Staging constraint:** CI's ephemeral Docker runner is not a reachable two-client staging environment. The compose file publishes port 25565, but no external staging host or two-client test setup is configured in the repository.
- **Change:** Added `docs/authme-live-validation.md` with prerequisites, effective-config checks, a two-client test matrix, pass/fail criteria, and evidence requirements. Updated project state to distinguish plugin-load coverage from live AuthMe security validation.
- **Not performed:** No live player/client test, no production deployment, and no claim that AuthMe security behaviour has passed.
- **Next:** Apply the override to the generated AuthMe config on a reachable staging host, verify the effective settings, and execute the documented matrix using two clients behind the same public IP. Then continue Discord failure, disk-quota, and real encrypted restore drills.

# MinoCraft work log

## 2026-12-04 — ProtocolLib-integrated CI and staging verification

- **CI:** Workflow run 47325785671 completed successfully on PR head 9222e823596fdf8363ae5720b5fc546aa727de45. Build, server-smoke, and staging-e2e jobs all passed.
- **Server smoke:** PandaSpigot 1.8.8 build 226 SHA-256 and ProtocolLib 5.4.0 SHA-256 verified. All nine configured plugin artifacts enabled, no plugin-load exceptions were found, and the server shut down cleanly. The smoke job built spark from its pinned source revision.
- **Docker staging:** AuthMe 5.6.0 legacy and ProtocolLib 5.4.0 loaded; H2-backed FairPlayRetention startup, RCON readiness, and LuckPerms supporter transition passed.
- **ProtocolLib pin:** The official release metadata initially supplied an invalid 63-character digest. The downloaded official 5.4.0 release asset was hashed locally; the measured 64-character SHA-256 is `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`. CI now enforces this exact digest in both smoke and staging scripts.
- **RCON diagnosis:** An earlier staging attempt reported RCON connection refusal despite the server startup log announcing the listener. Added bounded readiness retries and failure diagnostics for container state, OOM status, listener sockets, and server/container logs. The subsequent staging run passed RCON readiness.
- **Interpretation:** These results prove the pinned server/plugin artifacts load and the scripted staging checks pass. They do not prove live AuthMe pre-auth packet restrictions, same-public-IP session isolation, complete production plugin/config fidelity, or production recovery.
- **Not performed:** No production deploy, live unauthenticated-player abuse test, same-IP test, Discord 429/5xx/timeout drill, 5 GB quota simulation, real age decrypt/restore drill, or owner staff-account review.
- **Next:** Perform live AuthMe and same-IP tests, then Discord failure, quota, backup/restore, and owner-review gates. Keep PR #4 open and production undeployed until evidence is complete.

## 2026-12-04 — AuthMe 5.6.0 schema verification and dependency review

- **Scope:** Continue Phase 3 operational security review using DEVKIT engineering and security guidance.
- **Evidence:** Retrieved the generated configuration from the upstream AuthMe/AuthMeReloaded 5.6.0 tag. Confirmed the supported paths for sessions, restrictions, registration, ForceSingleSession, maxRegPerIp, and packet protections.
- **Finding:** The previous override included sessionExpireOnIpChange, which is absent from the 5.6.0 schema, and documentation incorrectly named PacketEvents. AuthMe 5.6.0's generated config states that inventory protection and tab-completion denial require ProtocolLib.
- **Changes:** Removed the unsupported key; set explicit unauthenticated chat/movement restrictions, ForceSingleSession, inventory protection, tab-completion denial, and registration.force; corrected runbook dependency guidance; documented shared-NAT implications of maxRegPerIp=2.
- **CI evidence:** Workflow run 47317800332 passed all three jobs on previous head b7af8a30ec44ec55f8c1984ef0d0ff940aa2823c. The subsequent run 47322822073 passed all three jobs on the then-current head. Run 47325785671 now also passes all three jobs with ProtocolLib included.
- **Remaining gap:** CI verifies plugin loading and scripted staging flows, not live AuthMe pre-auth packet protections. Actual client testing remains required.
- **Not performed:** No production deploy, live AuthMe same-IP test, Discord outage/rate-limit drill, 5 GB quota simulation, or real age decrypt/restore drill.
- **Next:** Execute live AuthMe abuse/session tests and the remaining operational recovery checks.

## 2026-12-04 — Phase 3 operational security and DEVKIT-guided review

- **Scope:** Continue Phase 3 on phase-3/operational-readiness; apply DEVKIT's universal, cybersecurity, software engineering, and cloud/infrastructure rubrics.
- **Reference guidance:** Agent-Universal-Devkit AGENTS.md, docs/AGENT-OPERATING-MODEL.md, docs/REPOSITORY-GOVERNANCE.md, docs/SHARED-RESOURCE-ACCESS.md, rubrics/PROJECT-RUBRICS.md, and docs/CROSS-REPOSITORY-OPERATIONS.md. DEVKIT guidance is used as reference only; no DEVKIT files are copied or modified.
- **Changes:** Added umask 077 to encrypted backup creation so the temporary plaintext archive is owner-only; reject timestamp collisions rather than overwrite an existing archive/temp file; added scripts/test-backup-encrypted.sh with mocked encryption/filesystem boundaries covering fail-closed guards, preservation of previous backups after encryption failure, temporary-file cleanup, archive permissions/content, and retention ordering; wired the test and shell syntax checks into CI.
- **Continuity:** Added this project state and work log because the repository did not previously contain these canonical handoff records.
- **Verification:** An earlier workflow run showed Maven build/package success, but its server-smoke and staging-E2E jobs were cancelled when newer commits superseded it. The later run 47317800332 completed all three jobs on the recorded prior head; runs 47322822073 and 47325785671 subsequently passed all three jobs on their respective PR heads.
- **Limitations:** The backup script relies on an explicit operator-supplied SERVER_STOPPED=true assertion; it cannot prove the Java process is stopped. Fake encryption in the test is only a control-flow/permissions test, not a cryptographic validation. Real age encryption and isolated restore remain mandatory.
- **Next:** Continue with live AuthMe abuse/session tests, full-plugin staging, Discord failure tests, quota simulation, and a real off-node decrypt/restore drill before any production decision.
