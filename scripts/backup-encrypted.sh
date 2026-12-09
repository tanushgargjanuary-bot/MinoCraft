#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

# Run only during a clean shutdown/maintenance window. Backups contain credentials
# and player data; write only encrypted archives to an off-node mounted volume.
ROOT="${SERVER_ROOT:-/home/container}"
BACKUP_DIR="${BACKUP_DIR:-}"
AGE_RECIPIENT="${AGE_RECIPIENT:-}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-5}"
MIN_FREE_KB="${BACKUP_MIN_FREE_KB:-131072}"

[[ "${SERVER_STOPPED:-false}" == "true" ]] || {
  echo "Refusing backup: set SERVER_STOPPED=true only after the server has fully stopped." >&2
  exit 1
}
command -v age >/dev/null || { echo "age is required for encrypted backups." >&2; exit 1; }
command -v tar >/dev/null
command -v gzip >/dev/null
command -v flock >/dev/null
[[ -n "$AGE_RECIPIENT" ]] || { echo "AGE_RECIPIENT is required." >&2; exit 1; }
[[ -n "$BACKUP_DIR" && "$BACKUP_DIR" = /* ]] || {
  echo "BACKUP_DIR must be an absolute path on a separate/off-node volume." >&2
  exit 1
}
[[ "$RETENTION_DAYS" =~ ^[1-9][0-9]*$ ]] || { echo "Invalid BACKUP_RETENTION_DAYS." >&2; exit 1; }
[[ "$MIN_FREE_KB" =~ ^[0-9]+$ ]] || { echo "Invalid BACKUP_MIN_FREE_KB." >&2; exit 1; }

ROOT="$(cd "$ROOT" && pwd -P)"
mkdir -p "$BACKUP_DIR"
BACKUP_DIR="$(cd "$BACKUP_DIR" && pwd -P)"
case "$BACKUP_DIR/" in
  "$ROOT/"*) echo "Refusing backup destination inside server root." >&2; exit 1 ;;
esac
[[ "$BACKUP_DIR" != "$ROOT" ]] || { echo "Backup destination must not be server root." >&2; exit 1; }
ROOT_DEVICE="$(df -P "$ROOT" | awk 'END {print $1}')"
BACKUP_DEVICE="$(df -P "$BACKUP_DIR" | awk 'END {print $1}')"
[[ "$ROOT_DEVICE" != "$BACKUP_DEVICE" ]] || {
  echo "Refusing backup: destination is on the same filesystem as the game server." >&2
  exit 1
}

exec 9>"$ROOT/.backup.lock"
flock -n 9 || { echo "Backup already running." >&2; exit 1; }

# Estimate the uncompressed source size and require room for the temporary archive.
SOURCE_KB="$(du -sk --exclude=logs --exclude=backups --exclude=cache --exclude=.backup.lock "$ROOT" | awk '{print $1}')"
AVAILABLE_KB="$(df -Pk "$BACKUP_DIR" | awk 'END {print $4}')"
REQUIRED_KB=$((SOURCE_KB + MIN_FREE_KB))
if (( AVAILABLE_KB < REQUIRED_KB )); then
  echo "Insufficient backup-volume space: need at least ${REQUIRED_KB} KiB, have ${AVAILABLE_KB} KiB." >&2
  exit 1
fi

STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
FINAL="$BACKUP_DIR/minocraft-$STAMP.tar.gz.age"
PLAIN_TMP="$BACKUP_DIR/.minocraft-$STAMP.tar.gz.tmp"
ENCRYPTED_TMP="$BACKUP_DIR/.minocraft-$STAMP.age.tmp"
[[ ! -e "$FINAL" && ! -e "$PLAIN_TMP" && ! -e "$ENCRYPTED_TMP" ]] || {
  echo "Backup timestamp collision; refusing to overwrite an existing archive or temporary file." >&2
  exit 1
}
cleanup() { rm -f -- "$PLAIN_TMP" "$ENCRYPTED_TMP"; }
trap cleanup EXIT

tar -C "$ROOT" \
  --exclude='./logs' --exclude='./backups' --exclude='./cache' \
  --exclude='./.backup.lock' --exclude='./.cleanup.lock' \
  -czf "$PLAIN_TMP" .
gzip -t "$PLAIN_TMP"
age -r "$AGE_RECIPIENT" -o "$ENCRYPTED_TMP" "$PLAIN_TMP"
[[ -s "$ENCRYPTED_TMP" ]] || { echo "Encrypted archive is empty." >&2; exit 1; }
chmod 600 "$ENCRYPTED_TMP"
mv -- "$ENCRYPTED_TMP" "$FINAL"
rm -f -- "$PLAIN_TMP"
trap - EXIT

# Retention runs only after a new encrypted archive has been atomically published.
find "$BACKUP_DIR" -maxdepth 1 -type f -name 'minocraft-*.tar.gz.age' \
  -mtime "+$RETENTION_DAYS" -delete
echo "Encrypted backup created: $FINAL"
