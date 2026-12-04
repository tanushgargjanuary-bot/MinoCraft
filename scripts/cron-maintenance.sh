#!/usr/bin/env bash
set -Eeuo pipefail

# Pterodactyl cron command: bash /home/container/scripts/cron-maintenance.sh
ROOT="${SERVER_ROOT:-/home/container}"
LOG_DIR="${LOG_DIR:-$ROOT/logs}"
BACKUP_DIR="${BACKUP_DIR:-$ROOT/backups}"

for dir in "$LOG_DIR" "$BACKUP_DIR"; do
  case "$dir" in
    "$ROOT"/*) ;;
    *) echo "Refusing to operate outside SERVER_ROOT: $dir" >&2; exit 1 ;;
  esac
done

# Purge first: compressing an old file changes its mtime and would otherwise extend retention.
# latest.log is the active file and is always preserved.
if [[ -d "$LOG_DIR" ]]; then
  find "$LOG_DIR" -type f ! -name 'latest.log' -mmin +7200 -exec rm -f -- {} +
  find "$LOG_DIR" -type f -name '*.log' ! -name 'latest.log' -mmin +1440 -print0 |
    while IFS= read -r -d '' file; do
      gzip -f -- "$file"
    done
  find "$LOG_DIR" -mindepth 1 -type d -empty -exec rmdir -- {} +
fi

# Backups older than five days are intentionally purged to respect the 5GB quota.
if [[ -d "$BACKUP_DIR" ]]; then
  find "$BACKUP_DIR" -type f -mmin +7200 -exec rm -f -- {} +
  find "$BACKUP_DIR" -mindepth 1 -type d -empty -exec rmdir -- {} +
fi
