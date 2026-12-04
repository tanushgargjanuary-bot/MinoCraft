#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SCRIPT="$ROOT/scripts/backup-encrypted.sh"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
FAKEBIN="$TMP/fakebin"
SERVER="$TMP/server"
BACKUPS="$TMP/backups"
mkdir -p "$FAKEBIN" "$SERVER/logs" "$SERVER/cache" "$SERVER/plugins/FairPlayRetention" "$BACKUPS"
printf 'fixture-config\n' > "$SERVER/server.properties"
printf 'sensitive-secret-fixture\n' > "$SERVER/plugins/FairPlayRetention/secrets.yml"
printf 'active-log-fixture\n' > "$SERVER/logs/latest.log"
printf 'cache-fixture\n' > "$SERVER/cache/generated.dat"

cat > "$FAKEBIN/age" <<'AGE'
#!/usr/bin/env bash
set -Eeuo pipefail
[[ "${FAKE_AGE_FAIL:-0}" != "1" ]] || exit 42
output=""
input=""
while (($#)); do
  case "$1" in
    -r) shift 2 ;;
    -o) output="$2"; shift 2 ;;
    *) input="$1"; shift ;;
  esac
done
[[ -n "$output" && -s "$input" ]]
[[ "$(stat -c '%a' "$input")" == "600" ]] || {
  echo "Plaintext archive permissions are not 0600." >&2
  exit 43
}
cp -- "$input" "$output"
AGE
chmod +x "$FAKEBIN/age"

cat > "$FAKEBIN/df" <<'DF'
#!/usr/bin/env bash
set -Eeuo pipefail
path="${@: -1}"
if [[ "${FAKE_DF_SAME:-0}" == "1" ]]; then
  device="/dev/fake-shared"
elif [[ "$path" == "$TEST_BACKUPS" ]]; then
  device="/dev/fake-backup"
else
  device="/dev/fake-server"
fi
printf 'Filesystem 1024-blocks Used Available Capacity Mounted on\n%s 99999999 1 99999998 1%% /fake\n' "$device"
DF
chmod +x "$FAKEBIN/df"

run_backup() {
  env PATH="$FAKEBIN:$PATH" \
    SERVER_ROOT="$SERVER" SERVER_STOPPED="${SERVER_STOPPED:-true}" \
    BACKUP_DIR="$BACKUPS" AGE_RECIPIENT="age1testrecipient" \
    TEST_BACKUPS="$BACKUPS" FAKE_DF_SAME="${FAKE_DF_SAME:-0}" \
    FAKE_AGE_FAIL="${FAKE_AGE_FAIL:-0}" \
    bash "$SCRIPT"
}

# A missing explicit stopped-state assertion must fail closed.
if env PATH="$FAKEBIN:$PATH" SERVER_ROOT="$SERVER" SERVER_STOPPED=false \
  BACKUP_DIR="$BACKUPS" AGE_RECIPIENT="age1testrecipient" TEST_BACKUPS="$BACKUPS" \
  bash "$SCRIPT" >/dev/null 2>&1; then
  echo "FAIL: backup ran without SERVER_STOPPED=true." >&2
  exit 1
fi

# A destination on the same filesystem must be rejected.
if FAKE_DF_SAME=1 run_backup >/dev/null 2>&1; then
  echo "FAIL: backup accepted a destination on the same filesystem." >&2
  exit 1
fi

# A destination inside the server root must be rejected.
if env PATH="$FAKEBIN:$PATH" SERVER_ROOT="$SERVER" SERVER_STOPPED=true \
  BACKUP_DIR="$SERVER/backups" AGE_RECIPIENT="age1testrecipient" \
  TEST_BACKUPS="$SERVER/backups" bash "$SCRIPT" >/dev/null 2>&1; then
  echo "FAIL: backup accepted a destination inside SERVER_ROOT." >&2
  exit 1
fi

# A failed encryption must leave the last known-good archive untouched.
OLD="$BACKUPS/minocraft-old.tar.gz.age"
printf 'last-known-good\n' > "$OLD"
touch -d '10 days ago' "$OLD"
if FAKE_AGE_FAIL=1 run_backup >/dev/null 2>&1; then
  echo "FAIL: backup succeeded despite simulated encryption failure." >&2
  exit 1
fi
[[ -s "$OLD" ]] || { echo "FAIL: failed backup pruned the previous archive." >&2; exit 1; }
if find "$BACKUPS" -maxdepth 1 -type f -name '*.tmp' | grep -q .; then
  echo "FAIL: temporary archive remained after encryption failure." >&2
  exit 1
fi

# Successful backup publishes an encrypted archive with restrictive permissions,
# preserves required config, excludes transient logs/cache, and only then prunes old snapshots.
run_backup >/dev/null
NEW="$(find "$BACKUPS" -maxdepth 1 -type f -name 'minocraft-*.tar.gz.age' ! -name 'minocraft-old.tar.gz.age' -print -quit)"
[[ -n "$NEW" && -s "$NEW" ]] || { echo "FAIL: encrypted archive was not published." >&2; exit 1; }
[[ "$(stat -c '%a' "$NEW")" == "600" ]] || { echo "FAIL: published archive mode is not 0600." >&2; exit 1; }
tar -tzf "$NEW" | grep -q 'server.properties' || { echo "FAIL: server config missing from archive." >&2; exit 1; }
if tar -tzf "$NEW" | grep -Eq '^\./(logs|cache|backups)(/|$)'; then
  echo "FAIL: transient logs/cache/backups were included." >&2
  exit 1
fi
[[ ! -e "$OLD" ]] || { echo "FAIL: successful backup did not apply retention." >&2; exit 1; }
if find "$BACKUPS" -maxdepth 1 -type f -name '*.tmp' | grep -q .; then
  echo "FAIL: temporary archive remained after successful backup." >&2
  exit 1
fi

echo "PASS: backup guardrails, failure preservation, permissions, archive contents and retention."
