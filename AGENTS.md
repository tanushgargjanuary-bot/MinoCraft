# Agent instructions

Read the canonical project context and operating documentation before making changes:

**[MinoCraft — Project Home & Engineering Record](https://app.notion.com/4337855d70f181aaac04e62464df11cc)**

GitHub remains authoritative for implementation: inspect the current branch, source, configs, tests, workflows, PRs and exact commit SHA. Notion is authoritative for the durable project brief, architecture, runbooks, decisions, release gates and handoff context.

## Non-negotiable safety boundaries

- Production is **not deployed** unless current owner-provided evidence proves otherwise.
- Do not deploy/restart production, rotate production secrets, alter live player data or change hosting/panel settings unless the owner explicitly requests that exact action.
- Repository or GitHub access does not imply live server access. Never claim live tests ran without the connection and output.
- Never force-push or rewrite shared history. Work on an assigned branch and use reviewable changes.
- A green workflow proves only the exact SHA and jobs shown by GitHub Actions.
- A checklist item is not proof. Record exact environment/version, test, result, evidence and limitations in the Notion project record.
- Never commit real credentials, tokens, webhook URLs, database secrets, age identities or server secrets.

## Engineering constraints

- Target: PandaSpigot 1.8.8 build 226, Java 17, 2 GiB container, 1,300 MiB heap, 30-player target.
- `online-mode=false` makes AuthMe the identity boundary; a username is not authentication.
- AuthMe 5.6.0 legacy inventory/tab protections require ProtocolLib.
- `configs/plugins/AuthMe/security-overrides.yml` is a fragment; merge into generated AuthMe config, never install as full config.
- `maxRegPerIp: 2` may block users sharing NAT.
- FairPlayRetention Discord delivery is best-effort and drops under backpressure; local logs are not tamper-proof audit storage.
- Backup script relies on operator-supplied `SERVER_STOPPED=true`; verify Java exited. Mocked `age` tests are not encryption or restore evidence.
- Do not deploy production without explicit owner approval after live security and recovery gates pass.

## Required validation

- Java: `cd plugins/FairPlayRetention && mvn --batch-mode --no-transfer-progress clean verify`.
- Run `bash -n` on changed shell scripts and the CI script set.
- Backup changes: `bash scripts/test-backup-encrypted.sh`.
- Staging/server/plugin changes: relevant CI smoke and Docker staging E2E; inspect logs.
- AuthMe security changes: generated effective config plus two-client live validation on isolated staging.
- Deployment/backup changes: disposable staging only, never production.

Update the Notion project record whenever implementation, evidence, risk, decision or next action changes.
