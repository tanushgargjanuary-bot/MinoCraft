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

cleanup() {
  local status=$?
  "${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1 || true
  rm -rf "$WORK"
  exit "$status"
}
trap cleanup EXIT INT TERM

command -v docker >/dev/null || { echo "Docker is required." >&2; exit 1; }
docker compose version >/dev/null
bash -n scripts/production-start.sh scripts/cron-maintenance.sh scripts/e2e-staging-test.sh
docker compose -f docker-compose.staging.yml config -q
[[ -s "$ARTIFACT" ]] || { echo "Missing FairPlayRetention artifact: $ARTIFACT" >&2; exit 1; }

mkdir -p "$PLUGIN_DIR" "$SERVER_DIR/logs"
# The itzg image runs as a non-root UID; grant its container user write access to temp mounts.
chmod 0777 "$WORK" "$PLUGIN_DIR" "$SERVER_DIR"
cp "$ARTIFACT" "$PLUGIN_DIR/FairPlayRetention.jar"
if [[ ! -s "$PLUGIN_DIR/LuckPerms.jar" ]]; then
  curl --fail --location --retry 3 --retry-delay 2 --silent --show-error \
    "$LUCKPERMS_URL" --output "$PLUGIN_DIR/LuckPerms.jar"
fi

rm -f "$LOG_FILE"
"${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1 || true
echo "Starting pinned PandaSpigot staging container..."
"${COMPOSE[@]}" up -d

# Hard deadline: do not wait longer than 120 seconds for the server's Done marker.
started=$SECONDS
ready=0
while (( SECONDS - started < 120 )); do
  if ! docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null | grep -qx true; then
    echo "Staging container exited before startup completed." >&2
    docker logs "$CONTAINER" 2>&1 | tail -n 120 >&2 || true
    exit 1
  fi
  if docker exec "$CONTAINER" test -s /data/logs/latest.log 2>/dev/null &&
     docker exec "$CONTAINER" tail -n 200 /data/logs/latest.log 2>/dev/null | grep -q 'Done ('; then
    ready=1
    break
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

echo "Server ready with H2; creating the test group and granting DummyPlayer..."
docker exec "$CONTAINER" rcon-cli "/lp creategroup supporter"
docker exec "$CONTAINER" rcon-cli "/fp grant DummyPlayer 30"

# /fp grant persists the pass and asynchronously updates LuckPerms. Poll briefly
# for that async transition rather than racing the command response.
passed=0
for _ in $(seq 1 30); do
  output="$(docker exec "$CONTAINER" rcon-cli "/lp user DummyPlayer info" 2>&1 || true)"
  if printf '%s\n' "$output" | grep -Eiq 'supporter'; then
    passed=1
    break
  fi
  sleep 1
done
if [[ "$passed" -ne 1 ]]; then
  echo "FAIL: DummyPlayer was not moved to supporter in LuckPerms." >&2
  printf '%s\n' "$output" >&2
  exit 1
fi

echo "PASS: H2-backed grant command completed and LuckPerms reports DummyPlayer in supporter."
