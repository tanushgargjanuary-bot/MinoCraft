# Agent instructions

These instructions apply to every agent and automated contributor working in this repository.

## Mandatory reading order

1. [docs/AGENT-HANDOFF.md](docs/AGENT-HANDOFF.md) — current work context and next actions.
2. [docs/PROJECT-STATE.md](docs/PROJECT-STATE.md) — current branch, CI evidence, risks and release status.
3. [docs/architecture.md](docs/architecture.md) — runtime and component boundaries.
4. Relevant source/config/script files before proposing changes.
5. [docs/production-readiness.md](docs/production-readiness.md) before any release or operational claim.

The README is an index, not a substitute for these documents.

## Safety and authority

- Treat production as **not deployed** unless a current owner-provided source explicitly proves otherwise.
- Do not deploy, restart production, rotate production secrets, alter live player data, or change hosting/panel settings unless the owner explicitly requests that exact action. Merging open pull requests and deploying production are separate decisions.
- No live server access is implied by repository or GitHub access. Never claim a test was run on a reachable staging/production host unless the connection and test output are present.
- Work on the owner-assigned branch and open a pull request for review; the `phase-3/operational-readiness` branch was merged and retired. Do not force-push or rewrite shared history.
- Prefer small, reviewable commits. Update the project state and work log when repository behaviour, evidence, risks or next actions change.
- A green workflow is evidence only for the exact commit SHA and jobs shown by GitHub Actions. Re-check the current PR head before relying on old CI.
- A checklist item is not proof. Record the test, exact environment/version, result, evidence location and limitations.

## Engineering rules

- Target server: PandaSpigot 1.8.8 build 226, Java 17. Target host budget: 2 GiB container, 1,300 MiB heap, 30-player cap. Do not increase heap without measured memory evidence.
- `online-mode=false` means AuthMe is the identity boundary. Never treat player names as authenticated identity.
- AuthMe 5.6.0 legacy packet protections for inventory and tab completion require ProtocolLib. Do not replace ProtocolLib with PacketEvents without exact-release evidence.
- `configs/plugins/AuthMe/security-overrides.yml` is a fragment. Merge it into the generated AuthMe 5.6.0 config; never install it as the whole config.
- `maxRegPerIp: 2` is a per-source-IP cap and may block shared-NAT users. Do not silently change this policy.
- FairPlayRetention Discord delivery is best-effort and intentionally drops under backpressure; do not describe it as a durable queue or audit store.
- The backup script relies on the operator's `SERVER_STOPPED=true` assertion. Real encrypted restore is mandatory; mocked `age` tests are not cryptographic evidence.
- Keep secrets outside Git. Use example files only. Never print secrets into logs, commits, PRs or agent summaries.

## Required validation for changes

- Java: `cd plugins/FairPlayRetention && mvn --batch-mode --no-transfer-progress clean verify`.
- Shell: `bash -n` on every changed shell script and the CI script set.
- Backup changes: `bash scripts/test-backup-encrypted.sh`.
- Staging/server/plugin changes: run the relevant CI smoke and Docker staging E2E; inspect logs, not just exit status.
- AuthMe security changes: validate the generated effective config and use the two-client test plan in `docs/authme-live-validation.md` on isolated reachable staging.
- Deployment/backup changes: test in disposable staging; never use production as the test fixture.
- Re-read the diff and update docs/PROJECT-STATE.md plus docs/WORKLOG.md before handing off.

## Documentation conventions

- `README.md`: concise repository entry point and navigation.
- `docs/AGENT-HANDOFF.md`: actionable next-agent instructions.
- `docs/PROJECT-STATE.md`: current factual state and outstanding gates.
- `docs/WORKLOG.md`: append-only chronological engineering record.
- `docs/architecture.md`: stable runtime/component architecture, not a status log.
- `docs/phase-3-operations.md`: operational procedures and threat controls.
- `docs/production-readiness.md`: release gate checklist; unchecked means unverified.
- Do not duplicate changing status across multiple files unless one is explicitly a short pointer to the canonical state.
