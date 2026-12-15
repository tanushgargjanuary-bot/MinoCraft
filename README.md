> **What this is:** Infrastructure-as-code, configuration templates, and a Java plugin for a cracked-mode Indian Minecraft 1.8 PvP server.
> **Who it's for:** Server operators studying automated backup, staging, and retention-plugin setups for legacy Minecraft servers.
> **Status:** Active server repository — 2026-12-15

---

# MinoCraft

Server-as-code for a cracked-mode Indian Minecraft PvP server targeting Minecraft 1.8.8/1.8.9.

## Project documentation

The project home, architecture, operational runbooks, deployment instructions, security model, release gates, engineering history and agent handoff are maintained in Notion:

**[MinoCraft — Project Home & Engineering Record](https://app.notion.com/4337855d70f181aaac04e62464df11cc)**

Read the Notion project home before changing, operating or releasing this repository. GitHub remains the source of truth for source code, configuration, tests, branches, commits and CI evidence.

## Repository map

- `AGENTS.md` — mandatory agent guardrails and Notion project entrypoint.
- `configs/server/` — server configuration templates and startup wrapper.
- `configs/plugins/` — plugin configuration fragments and runtime examples.
- `plugins/FairPlayRetention/` — Java 17 plugin source, Maven build and tests.
- `scripts/` — startup, maintenance, encrypted backup, CI smoke and staging E2E.
- `docker-compose.staging.yml` — disposable local/CI staging stack.

## Essential verification

```bash
cd plugins/FairPlayRetention
mvn --batch-mode --no-transfer-progress clean verify
cd ../..
bash -n configs/server/start.sh scripts/backup-encrypted.sh scripts/test-backup-encrypted.sh scripts/cron-maintenance.sh scripts/production-start.sh scripts/e2e-staging-test.sh scripts/ci-server-smoke.sh
bash scripts/test-backup-encrypted.sh
```

Docker staging E2E (after packaging):

```bash
FAIRPLAY_JAR=plugins/FairPlayRetention/target/FairPlayRetention.jar bash scripts/e2e-staging-test.sh
```

## Safety

- Never commit real tokens, passwords, webhook URLs, database credentials or private age identities.
- Never treat a cracked-mode Minecraft username as authenticated identity before AuthMe login.
- Never grant staff permissions based only on names or Discord display names.
- The backup script relies on an operator assertion that the server is stopped; verify Java has exited independently.
- CI plugin-load success is not live authentication/security proof.
- Production deployment requires completed live/recovery release gates and separate explicit owner approval.

**Release state is maintained in the Notion project home.** Do not infer production readiness from this repository entrypoint.
