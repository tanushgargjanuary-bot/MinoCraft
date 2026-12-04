# Agent handoff

**Purpose:** Give a new engineer or agent enough context to continue MinoCraft without relying on chat history.

## 1. Current repository state

- Repository: `tanushgargjanuary-bot/MinoCraft` (private).
- Active branch: `phase-3/operational-readiness`.
- Pull request: [#4 — Phase 3: operational security and Docker staging E2E](https://github.com/tanushgargjanuary-bot/MinoCraft/pull/4).
- PR status at last inspection: open, not merged.
- Production: not deployed by this work.
- Current implementation target: PandaSpigot 1.8.8 build 226, Java 17, 2 GiB node, 1,300 MiB heap, 30-player cap.
- Authentication mode: `online-mode=false`; AuthMe is mandatory identity boundary.
- Latest follow-up work: single-volume Docker staging mount, plugin JAR/descriptor/container visibility diagnostics, local audit logging, and moderation command coverage. Check exact branch head and CI before relying on these changes.

## 2. What is implemented

- FairPlayRetention Java 17 Maven plugin with unit tests, H2 default persistence and optional MySQL.
- PandaSpigot startup pin and checksum verification.
- CI: Maven package/tests, shell syntax, encrypted-backup safety harness, PandaSpigot headless plugin smoke, Docker staging E2E.
- AuthMe 5.6.0 security override fragment and ProtocolLib 5.4.0 release/checksum pin.
- DiscordSRV account-linking and console-forwarding override fragments.
- FairPlayRetention asynchronous Discord webhook controls with bounded backoff and drop-on-overload behaviour.
- FairPlayRetention writes report, moderation and pass-grant audit events to the local Bukkit server log before best-effort Discord delivery.
- Default moderation audit roots include ban, tempban, mute, tempmute, warn, kick and freeze; exact aliases/duration syntax still require validation against the installed moderation plugin.
- Encrypted off-node backup script and fail-closed safety harness.
- Maintenance scripts that preserve `latest.log` and do not prune backups.
- Operational runbooks and test plans.

## 3. Important compatibility pins

| Component | Pin | Evidence / caveat |
|---|---|---|
| PandaSpigot | 1.8.8 build 226 | SHA-256: `ac73146b275230cbd0612ef0f3d6b40333abd3182beae457cad5321efff6359b`; CI verifies in headless server smoke |
| AuthMeReloaded | 5.6.0 legacy | AuthMe generated schema checked; override remains a fragment |
| ProtocolLib | 5.4.0 | SHA-256: `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`; CI verifies official release asset |
| LuckPerms Bukkit | 5.4.145 | Downloaded by staging script |
| FairPlayRetention | source version 0.3.0 | Built by Maven in CI |

Other plugin versions appear in README and plugin notes. They still need exact artifact checksum and full production-stack validation before release.

## 4. Verified vs unverified

### Historical CI evidence

Workflow [47330137866](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47330137866) passed all three jobs on commit `b96f2fa25ee088bf088e7bc178c562206a8ee97a`:
- Maven/package, shell syntax and encrypted-backup safety harness.
- Headless PandaSpigot 226 smoke with nine configured artifacts enabled, no plugin-load exceptions and clean shutdown.
- Docker staging with AuthMe 5.6.0, ProtocolLib 5.4.0, H2 startup, RCON and LuckPerms supporter transition.

This is historical evidence only; later branch changes require new CI evidence.

### Most recent pre-fix CI findings

- Workflow [47333866222](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47333866222) on `7b506bf0ac207da2ca298d17ee7676c9507f3d93`: build passed, staging-e2e failed because ProtocolLib was not reported enabled in the container log; server-smoke was still running when reviewed.
- Workflow [47334676218](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47334676218) on an intermediate head: build passed; other jobs were cancelled by subsequent branch pushes.
- Workflow [47335128171](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335128171) on another intermediate head: build passed; other jobs were cancelled by subsequent branch pushes.
- Workflow [47335341896](https://github.com/tanushgargjanuary-bot/MinoCraft/actions/runs/47335341896): build passed; staging-e2e failed on a false-negative ProtocolLib enablement assertion even though the server log shows the plugin enabled; server-smoke was still running when the branch was updated.
- The false negative was caused by `set -o pipefail` combined with `tail | grep -q` (early grep exit can SIGPIPE tail). Staging now greps the log files directly. This fix needs a fresh full workflow on the exact latest branch head.

### Not verified / still release-blocking

- Effective AuthMe security override on a real staging instance.
- Live unauthenticated movement/chat/command/tab-completion/inventory/container protections.
- Same-account and separate-account behaviour across two clients sharing one public IP.
- Shared-NAT impact of `maxRegPerIp=2`.
- Complete production plugin/config set in staging.
- Discord webhook 429, 5xx, timeout and invalid-response behaviour under controlled tests.
- Nearly-full 5 GB quota behaviour.
- Real age-encrypted backup to an off-node volume and isolated decrypt/restore.
- Production staff identity/role review, operator list, private config and secrets audit.
- 5/15/30 player load and memory/TPS measurements.
- 1.8.8/1.8.9 and any ViaVersion client compatibility matrix.

Do not turn any item above into a passed result without actual evidence.

## 5. Recommended next actions

1. **Re-establish state:** fetch the latest branch head, PR #4 metadata, workflow status and diff against `main`. Confirm no external commits appeared after this handoff.
2. **Validate current head:** require build, server-smoke and staging-e2e all green on the exact current SHA. Inspect failure logs rather than treating a plugin-load assertion as sufficient.
3. **Validate the code path:** review local audit logging, moderation command aliases, and staging plugin directory visibility. Ensure the Bukkit server log is preserved by the host's log rotation/backup process.
4. **Make staging faithful:** use exact intended production plugin artifacts/configs; merge AuthMe security overrides into the generated AuthMe 5.6.0 config; verify effective values after restart.
5. **Run live AuthMe tests:** use `docs/authme-live-validation.md` with two disposable clients behind the same public IP. Record evidence and clean up accounts.
6. **Run operational failure drills:** Discord errors/rate limits, nearly full disk, off-node backup and real isolated restore.
7. **Complete owner access review:** AuthMe staff passwords, Discord account IDs, LuckPerms nodes, operator list, RCON, secrets and recovery access.
8. **Revisit release decision:** merge only after current-head CI is green, required release gates are evidenced and the owner explicitly approves. Production deployment is a separate decision.

## 6. How to run local checks

From repository root:

```bash
cd plugins/FairPlayRetention
mvn --batch-mode --no-transfer-progress clean verify
cd ../..
bash -n configs/server/start.sh scripts/backup-encrypted.sh scripts/test-backup-encrypted.sh scripts/cron-maintenance.sh scripts/production-start.sh scripts/e2e-staging-test.sh scripts/ci-server-smoke.sh
bash scripts/test-backup-encrypted.sh
```

For Docker staging, build the plugin first, then:

```bash
FAIRPLAY_JAR=plugins/FairPlayRetention/target/FairPlayRetention.jar \
  bash scripts/e2e-staging-test.sh
```

The staging script cleans up its disposable Docker container and temp files on exit. Review the script before use and do not run against production Docker resources. It now uses one temporary server-root bind mount with plugins under `plugins/`.

## 7. Operational facts agents must preserve

- AuthMe override file is a merge fragment, not a full config.
- ProtocolLib 5.4.0 is required for the AuthMe 5.6.0 legacy inventory/tab-completion protections.
- Registration cap is per-source-IP; shared-NAT users can be affected.
- Discord webhook delivery is best-effort and may drop events; local Bukkit server logs are the immediate audit record but are not tamper-proof.
- Backup script cannot independently verify server shutdown; `SERVER_STOPPED=true` is an operator assertion.
- Fake-age backup tests do not prove cryptographic integrity or restore viability.
- Staging success does not authorize production deployment.
