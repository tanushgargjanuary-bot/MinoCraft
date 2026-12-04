#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK="$(mktemp -d)"
SERVER_URL="https://downloads.hpfxd.com/v2/projects/pandaspigot/versions/1.8.8/builds/226/downloads/paperclip"
SERVER_SHA256="ac73146b275230cbd0612ef0f3d6b40333abd3182beae457cad5321efff6359b"
PROTOCOLLIB_URL="https://github.com/dmulloy2/ProtocolLib/releases/download/5.4.0/ProtocolLib.jar"
PROTOCOLLIB_SHA256="ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5cacc"
PLUGINS="$WORK/plugins"
mkdir -p "$PLUGINS" "$WORK/logs" "$PLUGINS/ViaVersion" "$PLUGINS/AuthMe"

cat > "$PLUGINS/ViaVersion/config.yml" <<'YAML'
fix-1_21-placement-rotation: false
YAML

cleanup() {
  if [[ -n "${CONSOLE_FD:-}" ]]; then
    printf 'stop\n' >&3 2>/dev/null || true
    exec 3>&- || true
  fi
  if [[ -n "${SERVER_PID:-}" ]] && kill -0 "$SERVER_PID" 2>/dev/null; then
    kill "$SERVER_PID" 2>/dev/null || true
    wait "$SERVER_PID" 2>/dev/null || true
  fi
  rm -rf "$WORK"
}
trap cleanup EXIT

download() {
  local url="$1" output="$2"
  echo "Downloading $(basename "$output")"
  curl --fail --location --retry 3 --retry-delay 2 --silent --show-error "$url" --output "$output"
  test -s "$output"
}

echo "Downloading PandaSpigot 1.8.8 build 226"
download "$SERVER_URL" "$WORK/server.jar"
echo "$SERVER_SHA256  $WORK/server.jar" | sha256sum --check -

# Immutable, version-specific plugin artifacts. ProtocolLib 5.4.0 is the
# upstream release tested for Minecraft 1.8 and requires Java 17.
download "$PROTOCOLLIB_URL" "$PLUGINS/ProtocolLib.jar"
echo "Downloaded ProtocolLib artifact SHA256:"
sha256sum "$PLUGINS/ProtocolLib.jar"
download "https://cdn.modrinth.com/data/Vebnzrzj/versions/cfNN7sys/LuckPerms-Bukkit-5.4.145.jar" "$PLUGINS/LuckPerms.jar"
download "https://github.com/AuthMe/AuthMeReloaded/releases/download/5.6.0/AuthMe-5.6.0-legacy.jar" "$PLUGINS/AuthMe.jar"
download "https://github.com/SkinsRestorer/SkinsRestorer/releases/download/15.12.6/SkinsRestorer.jar" "$PLUGINS/SkinsRestorer.jar"
download "https://github.com/ViaVersion/ViaVersion/releases/download/5.12.3/ViaVersion-5.12.3.jar" "$PLUGINS/ViaVersion.jar"
download "https://cdn.modrinth.com/data/LJNGWSvH/versions/baDrVvfo/grimac-bukkit-2.3.74.jar" "$PLUGINS/GrimAC.jar"
download "https://github.com/DiscordSRV/DiscordSRV/releases/download/v1.30.5/DiscordSRV-Build-1.30.5.jar" "$PLUGINS/DiscordSRV.jar"
# Build spark 1.10.119 from its exact upstream source commit. Spigot's binary endpoint
# rejects unauthenticated CI downloads, and the historical bytesocks snapshot is no longer hosted.
git clone --filter=blob:none https://github.com/lucko/spark.git "$WORK/spark-src"
git -C "$WORK/spark-src" checkout --detach 368ba2fdcf38f256812d558ea81f62bd6f7a43cc
git clone --filter=blob:none https://github.com/lucko/bytesocks-java-client.git "$WORK/bytesocks-src"
git -C "$WORK/bytesocks-src" checkout --detach b6147dcc8a9f1265ccf1491147d427fcfa7d2e27
mvn --batch-mode --no-transfer-progress -f "$WORK/bytesocks-src/pom.xml" -DskipTests package
cp "$WORK/bytesocks-src/target/bytesocks-java-client-1.0-SNAPSHOT.jar" "$WORK/spark-src/bytesocks-java-client.jar"
python3 - "$WORK/spark-src/build.gradle" <<'PY'
from pathlib import Path
import sys
path = Path(sys.argv[1])
text = path.read_text()
old = "pluginVersion = baseVersion + '.' + patchVersion"
if old not in text:
    raise SystemExit("Could not find spark pluginVersion expression to pin.")
path.write_text(text.replace(old, "pluginVersion = '1.10.119'", 1))
PY
python3 - "$WORK/spark-src/spark-common/build.gradle" <<'PY'
from pathlib import Path
import sys
path = Path(sys.argv[1])
text = path.read_text()
start = text.index("    implementation('me.lucko:bytesocks-java-client:1.0-20230828.145440-5') {")
end = text.index("    }", start) + len("    }")
replacement = """    implementation files('../bytesocks-java-client.jar')
    implementation 'org.java-websocket:Java-WebSocket:1.5.4'"""
path.write_text(text[:start] + replacement + text[end:])
PY
(
  cd "$WORK/spark-src"
  ./gradlew --no-daemon :spark-bukkit:shadowJar
)
cp "$WORK/spark-src/spark-bukkit/build/libs/spark-1.10.119-bukkit.jar" "$PLUGINS/spark.jar"
if ! unzip -p "$PLUGINS/spark.jar" plugin.yml | grep -Fqx 'version: 1.10.119'; then
  echo "Built spark artifact is not version 1.10.119." >&2
  exit 1
fi

if [[ ! -f "$ROOT/artifacts/FairPlayRetention.jar" ]]; then
  echo "Missing downloaded FairPlayRetention CI artifact." >&2
  exit 1
fi
cp "$ROOT/artifacts/FairPlayRetention.jar" "$PLUGINS/FairPlayRetention.jar"

cp "$ROOT"/configs/server/server.properties "$WORK/server.properties"
cp "$ROOT"/configs/server/bukkit.yml "$WORK/bukkit.yml"
cp "$ROOT"/configs/server/spigot.yml "$WORK/spigot.yml"
sed -i 's/^online-mode=.*/online-mode=false/' "$WORK/server.properties"
printf 'eula=true\n' > "$WORK/eula.txt"
mkfifo "$WORK/console.in"

echo "Starting headless PandaSpigot (90-second readiness timeout)"
JAVA17_BIN="${JAVA_HOME_17_X64:-$JAVA_HOME}/bin/java"
(
  cd "$WORK"
  "$JAVA17_BIN" -Xms1300M -Xmx1300M -XX:+UseG1GC -XX:MaxGCPauseMillis=100 -jar "$WORK/server.jar" nogui < "$WORK/console.in" > "$WORK/console.log" 2>&1
) &
SERVER_PID=$!
exec 3> "$WORK/console.in"
CONSOLE_FD=1

ready=0
for second in $(seq 1 90); do
  if [[ -f "$WORK/logs/latest.log" ]] && grep -q 'Done (' "$WORK/logs/latest.log"; then
    ready=1
    break
  fi
  if ! kill -0 "$SERVER_PID" 2>/dev/null; then
    echo "Server process exited before readiness." >&2
    cat "$WORK/console.log" >&2 || true
    cat "$WORK/logs/latest.log" >&2 || true
    exit 1
  fi
  sleep 1
done

if [[ "$ready" -ne 1 ]]; then
  echo "Server did not reach the Done ( readiness marker within 90 seconds." >&2
  cat "$WORK/console.log" >&2 || true
  cat "$WORK/logs/latest.log" >&2 || true
  exit 1
fi

LOG="$WORK/logs/latest.log"
echo "Server ready. Checking plugin load errors."
if grep -Eiq "Could not load .*plugins|Error occurred while enabling|Exception loading plugin|InvalidPluginException|UnsupportedClassVersionError|NoClassDefFoundError|Failed to load plugin" "$LOG"; then
  echo "Plugin load exception detected:" >&2
  grep -Ein "Could not load .*plugins|Error occurred while enabling|Exception loading plugin|InvalidPluginException|UnsupportedClassVersionError|NoClassDefFoundError|Failed to load plugin" "$LOG" >&2
  exit 1
fi

for plugin in ProtocolLib LuckPerms AuthMe SkinsRestorer ViaVersion GrimAC DiscordSRV spark FairPlayRetention; do
  if ! grep -Eiq "Enabling ${plugin}([[:space:]v]|$)" "$LOG"; then
    echo "Expected plugin did not report enabled: ${plugin}" >&2
    cat "$LOG" >&2
    exit 1
  fi
done

printf 'stop\n' >&3
exec 3>&-
CONSOLE_FD=""
for second in $(seq 1 30); do
  if ! kill -0 "$SERVER_PID" 2>/dev/null; then
    wait "$SERVER_PID"
    SERVER_PID=""
    break
  fi
  sleep 1
done
if [[ -n "${SERVER_PID:-}" ]]; then
  echo "Server did not stop cleanly after stop command." >&2
  exit 1
fi

echo "PASS: build 226 SHA256 verified; all 9 plugins enabled; no plugin load exceptions; clean shutdown."
