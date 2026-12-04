#!/usr/bin/env bash
set -Eeuo pipefail

# Pterodactyl cron command: bash /home/container/scripts/cron-maintenance.sh
ROOT="${SERVER_ROOT:-/home/container}"
LOG_DIR="${LOG_DIR:-$ROOT/logs}"

case "$LOG_DIR" in
  "$ROOT"/*) ;;
  *) echo "Refusing to operate outside SERVER_ROOT: $LOG_DIR" >&2; exit 1 ;;
esac
[[ -d "$ROOT" ]] || { echo "Server root not found: $ROOT" >&2; exit 1; }
command -v flock >/dev/null || { echo "flock is required" >&2; exit 1; }
exec 9>"$ROOT/.cleanup.lock"
flock -n 9 || { echo "Maintenance already running."; exit 0; }

# Keep the active log. Purge very old logs before compression so gzip does not
# refresh their mtime and accidentally extend retention.
if [[ -d "$LOG_DIR" ]]; then
  find "$LOG_DIR" -type f ! -name 'latest.log' -mmin +7200 -print -delete
  find "$LOG_DIR" -type f -name '*.log' ! -name 'latest.log' -mmin +1440 -print0 |
    while IFS= read -r -d '' file; do
      gzip -f -- "$file"
    done
  find "$LOG_DIR" -mindepth 1 -type d -empty -exec rmdir -- {} +
fi

# Never prune backups from the routine cron job. Run backup-encrypted.sh during
# a clean shutdown; that script prunes only after a new encrypted backup exists.
echo "Log maintenance complete. Backup retention is handled by backup-encrypted.sh."
