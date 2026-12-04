#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="${SERVER_ROOT:-$(pwd)}"
LOG_DIR="$ROOT/logs"
KEEP_DAYS="${LOG_KEEP_DAYS:-3}"
LOCK_FILE="$ROOT/.cleanup.lock"
[[ -d "$ROOT" ]] || { echo "Server root not found: $ROOT" >&2; exit 1; }
command -v flock >/dev/null || { echo "flock is required" >&2; exit 1; }
exec 9>"$LOCK_FILE"
flock -n 9 || { echo "Cleanup already running"; exit 0; }

if [[ -d "$LOG_DIR" ]]; then
  find "$LOG_DIR" -type f \( -name '*.log' -o -name '*.log.gz' -o -name '*.txt' \) -mtime "+$KEEP_DAYS" -print -delete
fi

# Never delete playerdata or AuthMe accounts here.
# Run gzip/VACUUM only after a verified shutdown and a successful backup.
if [[ "${SERVER_STOPPED:-false}" == "true" && -f "$ROOT/server.log" ]]; then
  gzip -f "$ROOT/server.log"
fi
echo "Cleanup complete. SQLite maintenance is a separate offline, backed-up operation."
