# MinoCraft work log

This is a chronological engineering record. New entries go at the top, below this introduction. Do not rewrite historical test outcomes; append corrections when new evidence supersedes them.

## 2026-12-10 — Dependabot follow-on PRs merged

- **Merged PRs #8–#16**, the nine Dependabot updates opened when the ported config landed: actions/upload-artifact 4→7, actions/checkout 4→7, actions/download-artifact 4→8, actions/setup-java 4→6, maven-resources-plugin 3.3.1→3.5.0, maven-jar-plugin 3.4.2→3.5.1, maven-compiler-plugin 3.13.0→3.16.0, maven-clean-plugin 3.4.0→3.5.0, and HikariCP 5.1.0→7.1.0.
- **Evidence:** every PR head had green build, server-smoke and staging-e2e before merge. Dependabot auto-rebased #11, #13 and #15 after adjacent-hunk conflicts; each rebased head was re-verified green before its merge. Final combined state: workflow [48494350822](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/48494350822) on main `564c821` passed build, staging-e2e and server-smoke.
- **Transient failures:** two staging-e2e runs (#11, #15) failed with exit code 1 during the initial nine-parallel-PR window (network contention; neither change touches that job). Both passed on re-run; log download was unavailable at diagnosis time (results-receiver EOF), so the exact flaking step was not captured.
- **Residual risk:** HikariCP 7.x is a major runtime-dependency bump. CI compiles and unit-tests it but does not exercise a live MySQL connection. The existing section D MySQL gate in production-readiness.md now applies to HikariCP 7.1.0 and remains open.
- **Also resolved:** the Node 20 / setup-java v4 deprecation annotations on earlier runs are addressed by the actions bumps.
- **Release decision:** unchanged — production undeployed; live gates still open.

## 2026-12-09 — Repository completion pass (Phases 1–3 merged; open PRs resolved)

- **Owner instruction:** The owner asked to complete the project after a status review. Treated as explicit authorization to merge the reviewed open PRs and finish all repository-side work. Production remains undeployed; live gates were not touched.
- **Merged PR #4 (Phase 3)** after confirming head `5111acf650e5d29c256af52b0b43d8e4d8dec923` had a fully green workflow (47335769587: build, server-smoke, staging-e2e). Squash-merged to main as `4a533a9`; the resulting main push workflow 48411875763 then passed all three jobs on 2026-12-09.
- **PR #6 (quantum TLS audit doc):** original workflow 48045867302 failed with a runner-level error before any step executed (empty step list); a re-run passed build and server-smoke. The branch conflicted with the Phase 3 README rewrite, so the content was ported (`docs/quantum-readiness.md` plus a README link) and the PR closed.
- **PR #5 (automated standards rollout):** conflicted with Phase 3's project-specific `AGENTS.md`. Ported `.pre-commit-config.yaml` unchanged and `.github/dependabot.yml` adapted for this repository (github-actions and maven ecosystems; the pip ecosystem was dropped because the repository contains no Python dependencies). The generic AGENTS.md was already superseded; PR closed.
- **PR #3 (docs alignment):** its factual fixes (1,300 MiB heap, pinned build-226 wording, staging checksum note) are substantively covered by Phase 3's doc reconciliation. One real gap remained: Docker staging recorded `PANDASPIGOT_SHA256` but nothing enforced it. Ported as a script fix instead of a doc-only fix: `scripts/e2e-staging-test.sh` now downloads the pinned paperclip on the host, verifies its SHA-256 before container start, and re-verifies `/data/server.jar` inside the container after boot; `staging/README.md` documents the verification boundary for manual stacks. PR closed.
- **State documentation:** README current-state pointer and safety boundary, AGENTS.md branch/merge guidance, AGENT-HANDOFF, PROJECT-STATE and production-readiness evidence entries updated. Production-readiness section A gates 1–2 checked with exact SHAs, run IDs, environment and date recorded.
- **Not performed:** no live AuthMe two-client test, Discord failure drill, disk-quota drill, real off-node encrypted restore, owner access review, load test or production deployment. Those gates require a reachable staging host, Minecraft clients, off-node storage or the owner.
- **Dependabot follow-on:** the ported `.github/dependabot.yml` took effect immediately and opened PRs #8–#16 (github-actions major bumps and maven/plugin updates) on 2026-12-09. They are routine maintenance, not part of the phases: review them individually. The GitHub Actions bumps are self-validated by CI running the PR's merged workflow; the HikariCP 5.1.0 → 7.1.0 major bump is a runtime dependency whose MySQL path CI does not exercise, so it needs owner review rather than blind merge.
- **Release decision:** repository-side Phases 1–3 are complete and merged; production deployment remains a separate explicit owner decision.

## 2026-12-04 — Repository review and follow-up hardening

- **CI regression:** Workflow 47333866222 on prior head `7b506bf0ac207da2ca298d17ee7676c9507f3d93` passed build but failed staging-e2e because the Docker staging server log did not report ProtocolLib enabled. The failure log did not include a useful plugin-specific exception; it only showed AuthMe and FairPlayRetention startup. The server-smoke job was still running at the time of inspection.
- **Staging correction:** Replaced overlapping `/data` and `/data/plugins` Docker bind mounts with one server-root `/data` mount and `plugins/` beneath it. Added host-side plugin descriptor validation, container-side JAR visibility checks and targeted startup diagnostics when ProtocolLib/AuthMe do not report enablement.
- **Moderation audit gap:** Added `ban`, `tempban` and `tempmute` to the default moderation audit/combat-lock command list. The staff-duration guard already recognized these roots, but the separate audit list omitted them.
- **Zero-duration bypass:** The duration parser previously accepted `0`, `0s` and `0m` as valid durations. If the moderation plugin interprets zero as permanent, that could bypass helper/moderator caps. The parser now rejects zero-length values and unit tests cover those cases.
- **CI assertion false negative:** Workflow 47335341896 showed ProtocolLib loading and enabling in the staging server log, but the job still failed. Under `set -o pipefail`, `tail | grep -q` can return nonzero when grep exits early and tail receives SIGPIPE. Changed readiness, H2, plugin-enable and grant-log checks to grep the log file directly; changed plugin descriptor validation to avoid a short-circuiting pipeline.
- **Local audit durability:** FairPlayRetention now writes report, moderation and pass-grant audit messages through the Bukkit logger before attempting best-effort Discord delivery. Control characters are stripped to prevent log-line injection. The report response no longer claims that Discord delivery definitely succeeded.
- **Documentation:** Updated staging instructions, plugin README, Phase 3 operations guide and root README to describe the single-volume staging layout, local audit-log semantics and actual moderation coverage.
- **CI evidence:** Workflow 47334676218 on the intermediate head passed build but its server-smoke and staging-e2e jobs were cancelled when later branch commits triggered a newer workflow. It is not a passing full-workflow result. A fresh workflow on the final post-fix head is required.
- **Not performed:** No live AuthMe two-client test, Discord outage drill, quota exhaustion simulation, real encrypted restore, owner access review or production deployment.
- **Release decision:** Hold merge until the final-head CI run is green and remaining live security/recovery gates are evidenced. Production deployment remains a separate owner decision.

## 2026-12-04 — Repository handoff and documentation coherence

- **Scope:** Prepare the Phase 3 branch for an orderly pause and transfer to another agent. No production or live-server operation.
- **Review:** Audited repository tree, README, architecture, deployment, Phase 3 operations, readiness checklist, project state, staging instructions, plugin notes, startup/backup/maintenance scripts and CI workflow.
- **Corrections:** Reconciled runtime docs to PandaSpigot 1.8.8 build 226 / Java 17 / 2 GiB host / 1,300 MiB heap / 30-player target; corrected staging documentation to match the pinned build URL; clarified generated plugin config vs repository fragments and FairPlayRetention's actual secrets lookup precedence; fixed stale/misleading test descriptions and corrected the configured pass group to `supporter`.
- **Startup consistency:** Converted `configs/server/start.sh` into a wrapper for the checksum-verifying `scripts/production-start.sh` and added the wrapper to CI shell syntax validation.
- **Version consistency:** Corrected the Maven project version from 0.2.0 to 0.3.0 to match `plugin.yml` and the plugin README; aligned the LuckPerms storage note with the configured `supporter` pass group.
- **Handoff:** Added root `AGENTS.md` and `docs/AGENT-HANDOFF.md` with mandatory reading order, safety boundaries, verification commands, current evidence and prioritized next work.
- **Navigation:** Reworked root README as the canonical entry point; clarified architecture, deployment, staging and production readiness docs.
- **Evidence:** Workflow 47330137866 passed build, server-smoke and staging-e2e on commit `b96f2fa25ee088bf088e7bc178c562206a8ee97a`. Subsequent handoff documentation, startup-wrapper and CI syntax-validation commits require checking CI on their resulting head SHA.
- **Not performed:** No live AuthMe client test, production deployment, Discord outage drill, 5 GB quota simulation, real encrypted restore or owner access review.
- **Release decision:** Keep PR #4 open/unmerged and production undeployed until all release gates have evidence and the owner explicitly approves.

## 2026-12-04 — AuthMe live-test coverage review

- **Repository inspection:** Reviewed `scripts/e2e-staging-test.sh`, `docker-compose.staging.yml`, `configs/plugins/AuthMe/security-overrides.yml`, and the staging runbook.
- **Finding:** Docker E2E downloads AuthMe 5.6.0 legacy and ProtocolLib 5.4.0 and verifies plugin enablement, H2 startup, RCON readiness and a LuckPerms transition. It does **not** merge or mount the AuthMe security override fragment and does not connect a Minecraft client. It cannot validate pre-auth restrictions or same-account session isolation.
- **Staging constraint:** CI's ephemeral Docker runner is not a reachable two-client staging environment. No external staging host or two-client setup is configured in the repository.
- **Change:** Added `docs/authme-live-validation.md` with prerequisites, effective-config checks, two-client test matrix, pass/fail criteria and evidence requirements.
- **Not performed:** No live player/client test, no production deployment, and no claim that AuthMe security behaviour has passed.

## 2026-12-04 — ProtocolLib-integrated CI and staging verification

- **CI:** Workflow run 47325785671 completed successfully on PR head `9222e823596fdf8363ae5720b5fc546aa727de45`. Build, server-smoke and staging-e2e jobs all passed.
- **Server smoke:** PandaSpigot 1.8.8 build 226 and ProtocolLib 5.4.0 SHA-256 values verified. Nine configured plugin artifacts enabled, no plugin-load exceptions, clean shutdown.
- **Docker staging:** AuthMe 5.6.0 legacy and ProtocolLib 5.4.0 loaded; H2-backed FairPlayRetention startup, RCON readiness and LuckPerms supporter transition passed.
- **ProtocolLib pin:** Official release metadata initially supplied an invalid 63-character digest. The official 5.4.0 release asset was hashed locally; measured 64-character SHA-256: `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`. CI enforces this exact digest.
- **RCON diagnosis:** Earlier staging attempt reported RCON connection refusal despite server startup log announcing the listener. Added bounded readiness retries and diagnostics for container state, OOM status, listener sockets and logs. Subsequent staging passed.
- **Limitations:** These results do not prove live AuthMe pre-auth packet restrictions, same-public-IP session isolation, complete production plugin/config fidelity or production recovery.

## 2026-12-04 — AuthMe 5.6.0 schema verification

- Checked the generated config from the upstream AuthMeReloaded 5.6.0 tag.
- Removed unsupported `sessionExpireOnIpChange`; corrected dependency documentation from PacketEvents to ProtocolLib.
- Configured reusable sessions disabled, ForceSingleSession enabled, unauthenticated chat/movement blocked, registration forced, inventory protection and tab-completion denial.
- Documented that `maxRegPerIp=2` is a shared-source-IP policy with potential NAT false positives.
- CI plugin-load checks do not replace live pre-auth and session tests.

## 2026-12-04 — Phase 3 backup and operations controls

- Added `umask 077` to encrypted backup creation so temporary plaintext archives are owner-only.
- Added timestamp-collision protection and backup safety harness for fail-closed guards, same-filesystem/in-root destinations, encryption failure preservation, permissions, archive contents, cleanup and retention ordering.
- Added routine maintenance behaviour that rotates logs, preserves `latest.log` and never prunes backups.
- Backup script depends on operator-supplied `SERVER_STOPPED=true`; it cannot prove the Java process has exited.
- Fake `age` in tests validates control flow/permissions only. Real age encryption and isolated restore remain mandatory.
