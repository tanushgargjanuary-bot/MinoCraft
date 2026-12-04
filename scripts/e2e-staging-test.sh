#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
COMPOSE=(docker compose -f docker-compose.staging.yml)
CONTAINER="minocraft-staging"
ARTIFACT="${FAIRPLAY_JAR:-$ROOT/artifacts/FairPlayRetention.jar}"
LUCKPERMS_URL="https://cdn.modrinth.com/data/Vebnzrzj/versions/cfNN7sys/LuckPerms-Bukkit-5.4.145.jar"
WORK="$(mktemp -d)"
PLUGIN_DIR="$WORK/plugins"
SERVER_DIR="$WORK/server"
LOG_FILE="$SERVER_DIR/logs/latest.log"
export STAGING_PLUGINS_DIR="$PLUGIN_DIR"
export STAGING_SERVER_DIR="$SERVER_DIR"
export STAGING_UID="$(id -u)"
export STAGING_GID="$(id -g)"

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
    if output="$(timeout 5s docker exec "$CONTAINER" rcon-cli "$command" 2>&1)"; then
      printf '%s\\n' "$output"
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

rm -f "$LOG_FILE"
"${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1 || true
echo "Starting pinned PandaSpigot staging container..."
# The 120-second deadline includes image pull/container creation as well as server boot.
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
     timeout 2s docker exec "$CONTAINER" tail -n 200 /data/logs/latest.log 2>/dev/null | grep -q 'Done ('; then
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

if ! docker exec "$CONTAINER" tail -n 300 /data/logs/latest.log | grep -Fq "FairPlayRetention enabled. Storage: embedded H2"; then
  echo "FAIL: FairPlayRetention did not confirm embedded H2 startup." >&2
  docker exec "$CONTAINER" tail -n 160 /data/logs/latest.log >&2 || true
  exit 1
fi

echo "Server ready with H2; waiting for the RCON listener..."
rcon_ready=0
for _ in $(seq 1 15); do
  if timeout 2s docker exec "$CONTAINER" rcon-cli "list" >/dev/null 2>&1; then
    rcon_ready=1
    break
  fi
  sleep 1
done
if [[ "$rcon_ready" -ne 1 ]]; then
  echo "FAIL: RCON did not become ready after the server reached Done." >&2
  docker exec "$CONTAINER" tail -n 160 /data/logs/latest.log >&2 || true
  exit 1
fi

echo "RCON ready; creating the test group and granting DummyPlayer..."
# RCON executes server-console command syntax; omit the leading slash used in player chat.
rcon_command "lp creategroup supporter" 5
rcon_command "fp grant DummyPlayer 30" 5

# /fp grant persists the pass and asynchronously updates LuckPerms. Poll briefly
# for that async transition rather than racing the command response.
passed=0
transition_deadline=$((SECONDS + 30))
while (( SECONDS < transition_deadline )); do
  # Run the requested LuckPerms info query over RCON. Some builds do not return
  # LuckPerms' asynchronous formatted response in the one-shot RCON packet.
  output="$(rcon_command "lp user DummyPlayer info" 2 2>&1 || true)"
  if (( SECONDS < transition_deadline )) && printf '%s\n' "$output" | grep -Eiq 'supporter'; then
    passed=1
    break
  fi
  # The plugin completion marker is emitted only after saveUser persists the supporter node.
  if (( SECONDS < transition_deadline )) &&
     docker exec "$CONTAINER" tail -n 300 /data/logs/latest.log |
       grep -Fq "LuckPerms supporter group node saved for DummyPlayer"; then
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

echo "PASS: H2-backed grant command completed and LuckPerms reports DummyPlayer in supporter."
