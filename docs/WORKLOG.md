# MinoCraft work log

## 2026-12-04 — Phase 3 operational security and DEVKIT-guided review

- **Scope:** Continue Phase 3 on `phase-3/operational-readiness`; apply DEVKIT's universal, cybersecurity, software engineering, and cloud/infrastructure rubrics.
- **Reference guidance:** Agent-Universal-Devkit `AGENTS.md`, `docs/AGENT-OPERATING-MODEL.md`, `docs/REPOSITORY-GOVERNANCE.md`, `docs/SHARED-RESOURCE-ACCESS.md`, `rubrics/PROJECT-RUBRICS.md`, and `docs/CROSS-REPOSITORY-OPERATIONS.md`. DEVKIT guidance is used as reference only; no DEVKIT files are copied or modified.
- **Changes:** Added `umask 077` to encrypted backup creation so the temporary plaintext archive is owner-only; reject timestamp collisions rather than overwrite an existing archive/temp file; added `scripts/test-backup-encrypted.sh` with mocked encryption/filesystem boundaries covering fail-closed guards, preservation of previous backups after encryption failure, temporary-file cleanup, archive permissions/content, and retention ordering; wired the test and shell syntax checks into CI.
- **Continuity:** Added this project state and work log because the repository did not previously contain these canonical handoff records.
- **Verification:** GitHub API confirmed the current PR branch and head at the time of update. An earlier workflow run showed Maven build/package success, but its server-smoke and staging-E2E jobs were cancelled when newer commits superseded it. The newly added backup test and CI changes have not yet been verified on the latest head.
- **Limitations:** The backup script relies on an explicit operator-supplied `SERVER_STOPPED=true` assertion; it cannot prove the Java process is stopped. Fake encryption in the test is only a control-flow/permissions test, not a cryptographic validation. Real age encryption and isolated restore remain mandatory.
- **Next:** Verify fresh CI on the current PR head; then run same-IP AuthMe tests, full-plugin staging, Discord failure tests, quota simulation, and a real off-node decrypt/restore drill before any production decision.

## 2026-12-04 — Documentation and handoff follow-up

- **Change:** Updated README and the Phase 3 runbook with backup safety-test instructions, the manual stopped-state trust boundary, and explicit staging/restore limitations. Added the DEVKIT-required project state and work log because neither existed on the branch.
- **Implementation commit:** `d023943f73f4bdd5cc83b25ce0c38af5f2bc6879` includes the backup permission fix, test harness, CI wiring, README and runbook changes. The subsequent continuity update is recorded in Git after that commit.
- **Verification:** No workflow run has yet been observed for the latest PR head. Prior Maven success was from an earlier head; the associated server smoke and Docker E2E were cancelled by concurrency after subsequent pushes.
- **Next:** Inspect fresh CI for the exact PR head before treating any checks as passed.
