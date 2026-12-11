#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
COMPOSE=(docker compose -f docker-compose.staging.yml)
CONTAINER="minocraft-staging"
ARTIFACT="${FAIRPLAY_JAR:-$ROOT/artifacts/FairPlayRetention.jar}"
LUCKPERMS_URL="https://cdn.modrinth.com/data/Vebnzrzj/versions/cfNN7sys/LuckPerms-Bukkit-5.4.145.jar"
AUTHME_URL="https://github.com/AuthMe/AuthMeReloaded/releases/download/5.6.0/AuthMe-5.6.0-legacy.jar"
PROTOCOLLIB_URL="https://github.com/dmulloy2/ProtocolLib/releases/download/5.4.0/ProtocolLib.jar"
PROTOCOLLIB_SHA256="ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf"
WORK="$(mktemp -d)"
SERVER_DIR="$WORK/server"
PLUGIN_DIR="$SERVER_DIR/plugins"
LOG_FILE="$SERVER_DIR/logs/latest.log"
export STAGING_SERVER_DIR="$SERVER_DIR"
export STAGING_UID="$(id -u)"
export STAGING_GID="$(id -g)"
export STAGING_RCON_PASSWORD="${STAGING_RCON_PASSWORD:-minocraft-staging-rcon-only}"

cleanup() {
  local status=$?
  timeout 30s "${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1 || true
  rm -rf "$WORK"
  exit "$status"
}
trap cleanup EXIT INT TERM

rcon_command() {
  local command="$1"
  local attempts="${2:-5}"
  local attempt output
  for ((attempt = 1; attempt <= attempts; attempt++)); do
    if output="$(timeout 5s docker exec "$CONTAINER" rcon-cli --host 127.0.0.1 --port 25575 --password "$STAGING_RCON_PASSWORD" "$command" 2>&1)"; then
      printf '%s\n' "$output"
      return 0
    fi
    echo "RCON attempt $attempt/$attempts failed for: $command ($output)" >&2
    if (( attempt < attempts )); then sleep 1; fi
  done
  return 1
}

command -v docker >/dev/null || { echo "Docker is required." >&2; exit 1; }
docker compose version >/dev/null
bash -n scripts/production-start.sh scripts/cron-maintenance.sh scripts/e2e-staging-test.sh
docker compose -f docker-compose.staging.yml config -q
[[ -s "$ARTIFACT" ]] || { echo "Missing FairPlayRetention artifact: $ARTIFACT" >&2; exit 1; }

mkdir -p "$PLUGIN_DIR" "$SERVER_DIR/logs"
cp "$ARTIFACT" "$PLUGIN_DIR/FairPlayRetention.jar"
if [[ ! -s "$PLUGIN_DIR/LuckPerms.jar" ]]; then
  curl --fail --location --retry 3 --retry-delay 2 --silent --show-error \
    "$LUCKPERMS_URL" --output "$PLUGIN_DIR/LuckPerms.jar"
fi
curl --fail --location --retry 3 --retry-delay 2 --silent --show-error \
  "$AUTHME_URL" --output "$PLUGIN_DIR/AuthMe.jar"
curl --fail --location --retry 3 --retry-delay 2 --silent --show-error \
  "$PROTOCOLLIB_URL" --output "$PLUGIN_DIR/ProtocolLib.jar"
echo "$PROTOCOLLIB_SHA256  $PLUGIN_DIR/ProtocolLib.jar" | sha256sum --check -

# Download the pinned PandaSpigot build 226 artifact on the host and verify its
# bytes before the container starts. The compose PANDASPIGOT_SHA256 value is
# only a recorded pin; nothing in the compose file enforces it by itself.
SERVER_URL="https://downloads.hpfxd.com/v2/projects/pandaspigot/versions/1.8.8/builds/226/downloads/paperclip"
SERVER_SHA256="ac73146b275230cbd0612ef0f3d6b40333abd3182beae457cad5321efff6359b"
curl --fail --location --retry 3 --retry-delay 2 --silent --show-error \
  "$SERVER_URL" --output "$SERVER_DIR/server.jar"
echo "$SERVER_SHA256  $SERVER_DIR/server.jar" | sha256sum --check -

# Fail before starting Docker if an artifact is missing or its plugin descriptor
# does not declare the expected Bukkit plugin name.
for spec in "ProtocolLib:ProtocolLib.jar" "AuthMe:AuthMe.jar" "LuckPerms:LuckPerms.jar" "FairPlayRetention:FairPlayRetention.jar"; do
  plugin="${spec%%:*}"
  jar="${spec#*:}"
  [[ -s "$PLUGIN_DIR/$jar" ]] || { echo "Missing staging plugin JAR: $PLUGIN_DIR/$jar" >&2; exit 1; }
  descriptor="$(unzip -p "$PLUGIN_DIR/$jar" plugin.yml)"
  if ! grep -Eiq "^name:[[:space:]]*${plugin}[[:space:]]*$" <<<"$descriptor"; then
    echo "Unexpected or missing plugin.yml name in $jar (expected $plugin)." >&2
    exit 1
  fi
done

rm -f "$LOG_FILE"
"${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1 || true
echo "Starting pinned PandaSpigot staging container..."
started=$SECONDS
timeout 120s "${COMPOSE[@]}" up -d

ready=0
while (( SECONDS - started < 120 )); do
  if ! timeout 2s docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null | grep -qx true; then
    echo "Staging container exited or became unresponsive before startup completed." >&2
    docker logs "$CONTAINER" 2>&1 | tail -n 120 >&2 || true
    exit 1
  fi
  if timeout 2s docker exec "$CONTAINER" test -s /data/logs/latest.log 2>/dev/null &&
     timeout 2s docker exec "$CONTAINER" grep -q 'Done (' /data/logs/latest.log 2>/dev/null; then
    if (( SECONDS - started < 120 )); then
      ready=1
      break
    fi
  fi
  sleep 1
done
if [[ "$ready" -ne 1 ]]; then
  echo "FAIL: server did not reach Done within the strict 120-second deadline." >&2
  docker logs "$CONTAINER" 2>&1 | tail -n 160 >&2 || true
  exit 1
fi

# Re-verify the server JAR the container actually booted from. If the image
# re-downloaded the artifact, this catches a mismatch between the verified
# host-side bytes and the file inside the container.
if ! docker exec "$CONTAINER" sh -c "echo '$SERVER_SHA256  /data/server.jar' | sha256sum --check -"; then
  echo "FAIL: /data/server.jar inside the staging container does not match the pinned PandaSpigot build 226 SHA-256." >&2
  docker exec "$CONTAINER" ls -la /data/server.jar >&2 || true
  exit 1
fi

# Verify the nested plugin path is visible inside the server container. Keeping
# plugins under the single /data bind mount avoids overlapping Docker mounts.
for jar in ProtocolLib.jar AuthMe.jar LuckPerms.jar FairPlayRetention.jar; do
  if ! docker exec "$CONTAINER" test -s "/data/plugins/$jar"; then
    echo "FAIL: staging container cannot see /data/plugins/$jar." >&2
    docker exec "$CONTAINER" ls -la /data/plugins >&2 || true
    exit 1
  fi
done

if ! docker exec "$CONTAINER" grep -Fq "FairPlayRetention enabled. Storage: embedded H2" /data/logs/latest.log; then
  echo "FAIL: FairPlayRetention did not confirm embedded H2 startup." >&2
  docker exec "$CONTAINER" tail -n 160 /data/logs/latest.log >&2 || true
  exit 1
fi
for plugin in ProtocolLib AuthMe; do
  if ! docker exec "$CONTAINER" grep -Eiq "Enabling ${plugin}([[:space:]v]|$)" /data/logs/latest.log; then
    echo "FAIL: ${plugin} JAR is present but did not report successful Bukkit enablement." >&2
    echo "Plugin directory:" >&2
    docker exec "$CONTAINER" ls -lh /data/plugins >&2 || true
    echo "Plugin descriptor:" >&2
    docker exec "$CONTAINER" sh -c "unzip -p /data/plugins/${plugin}.jar plugin.yml 2>/dev/null | head -n 40" >&2 || true
    echo "Relevant startup log lines:" >&2
    docker exec "$CONTAINER" grep -Ein "ProtocolLib|AuthMe|Could not load|InvalidPlugin|Exception|Error occurred while enabling" /data/logs/latest.log | tail -n 100 >&2 || true
    docker exec "$CONTAINER" tail -n 160 /data/logs/latest.log >&2 || true
    exit 1
  fi
done

echo "Server ready with H2, AuthMe 5.6.0 and ProtocolLib 5.4.0; waiting for the RCON listener..."
if ! rcon_command "list" 12 >/dev/null; then
  echo "FAIL: RCON did not become ready after the server reached Done." >&2
  echo "Container state:" >&2
  docker inspect -f '{{.State.Status}} exit={{.State.ExitCode}} oom={{.State.OOMKilled}}' "$CONTAINER" >&2 || true
  echo "RCON listener socket state (port 25575 / hex 63E7):" >&2
  docker exec "$CONTAINER" sh -c 'grep -i ":63E7" /proc/net/tcp /proc/net/tcp6 || true' >&2 || true
  docker exec "$CONTAINER" tail -n 160 /data/logs/latest.log >&2 || true
  docker logs "$CONTAINER" 2>&1 | tail -n 80 >&2 || true
  exit 1
fi

echo "RCON ready; creating the test group and granting DummyPlayer..."
rcon_command "lp creategroup supporter" 5
rcon_command "fp grant DummyPlayer 30" 5

passed=0
transition_deadline=$((SECONDS + 30))
while (( SECONDS < transition_deadline )); do
  output="$(rcon_command "lp user DummyPlayer info" 2 2>&1 || true)"
  if (( SECONDS < transition_deadline )) && printf '%s\n' "$output" | grep -Eiq 'supporter'; then
    passed=1
    break
  fi
  if (( SECONDS < transition_deadline )) &&
     docker exec "$CONTAINER" grep -Fq "LuckPerms supporter group node saved for DummyPlayer" /data/logs/latest.log; then
    passed=1
    break
  fi
  sleep 1
done
if [[ "$passed" -ne 1 ]]; then
  echo "FAIL: DummyPlayer was not moved to supporter in LuckPerms." >&2
  printf '%s\n' "$output" >&2
  docker exec "$CONTAINER" tail -n 160 /data/logs/latest.log >&2 || true
  exit 1
fi

echo "PASS: AuthMe and ProtocolLib loaded; H2-backed grant command completed and LuckPerms reports DummyPlayer in supporter."
