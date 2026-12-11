# Local Docker staging

This stack is for disposable local/CI testing, not production hosting. It uses PandaSpigot 1.8.8 build 226 from the fixed build URL in `docker-compose.staging.yml`, where the expected hash is recorded as `PANDASPIGOT_SHA256`. The compose environment variable alone does not verify anything, so `scripts/e2e-staging-test.sh` downloads the artifact on the host, checks its SHA-256 before the container starts, and re-verifies `/data/server.jar` inside the container after boot; `scripts/ci-server-smoke.sh` performs the same checksum verification for the headless smoke path. A manual compose stack does not get this automatically — independently verify the downloaded JAR bytes against the pinned SHA-256 before treating a local run as reproducible. It is not a floating latest-build endpoint.

## Prerequisites

- Docker Engine and Docker Compose v2.
- Java 17 and Maven if building FairPlayRetention locally.
- `curl`, `unzip`, and `sha256sum` for the scripted test.
- Enough local disk and memory for a disposable server.
- Do not point these commands at production volumes or containers.

## Run the scripted staging E2E

From repository root:

```bash
cd plugins/FairPlayRetention
mvn --batch-mode --no-transfer-progress clean verify
cd ../..
FAIRPLAY_JAR=plugins/FairPlayRetention/target/FairPlayRetention.jar \
  bash scripts/e2e-staging-test.sh
```

The script downloads AuthMe 5.6.0 legacy, ProtocolLib 5.4.0, and LuckPerms 5.4.145; verifies ProtocolLib's SHA-256 and the plugin descriptors; places all plugin JARs under one disposable `/data` bind mount; starts PandaSpigot; verifies that the container can see the plugin files; checks AuthMe/ProtocolLib enablement, H2 startup, RCON readiness and a LuckPerms supporter transition; and removes its temporary container/files on exit.

The single `/data` bind mount is deliberate. Do not add a second overlapping `/data/plugins` bind mount: it can obscure the server data directory and make the plugin directory diverge from the test's host-side files.

RCON is container-internal in the compose file and should not be published to the host. The script has a disposable fallback RCON password for local CI only. Do not reuse it on a hosted environment.

## What this test does not prove

- It does not merge `configs/plugins/AuthMe/security-overrides.yml` into AuthMe's generated config.
- It does not connect a Minecraft client.
- It does not test pre-auth packet restrictions, inventory access, tab completion, session hijacking or shared-public-IP behaviour.
- It does not install every plugin intended for production.
- It does not prove production database, secrets, Discord or backup configuration.
- It does not prove 30-player performance.

Use [docs/authme-live-validation.md](../docs/authme-live-validation.md) on a reachable isolated staging server with two disposable clients for AuthMe validation.

## Manual local stack

For exploratory manual testing, create an isolated server directory and provide private environment variables:

```bash
export STAGING_SERVER_DIR="$PWD/staging/server"
mkdir -p "$STAGING_SERVER_DIR/plugins"
export STAGING_UID="$(id -u)"
export STAGING_GID="$(id -g)"
export STAGING_RCON_PASSWORD="$(openssl rand -hex 24)"
# Place disposable test plugin JARs in "$STAGING_SERVER_DIR/plugins".
docker compose -f docker-compose.staging.yml up -d
docker compose -f docker-compose.staging.yml logs -f
docker compose -f docker-compose.staging.yml down --remove-orphans
```

The compose file mounts the entire server directory as `/data`; Bukkit loads plugins from its `plugins/` child directory. Do not place real production secrets or player data in local staging.

On Windows PowerShell, `scripts/check-staging-logs.ps1` waits for the server ready marker and scans container logs for common plugin load errors. It is a coarse smoke check, not a complete plugin or security test.
