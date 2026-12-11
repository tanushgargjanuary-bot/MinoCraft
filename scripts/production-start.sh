#!/usr/bin/env bash
set -Eeuo pipefail

# Pterodactyl startup command: bash /home/container/scripts/production-start.sh
ROOT="${SERVER_ROOT:-/home/container}"
JAR="${SERVER_JAR:-server.jar}"
SERVER_URL="https://downloads.hpfxd.com/v2/projects/pandaspigot/versions/1.8.8/builds/226/downloads/paperclip"
SERVER_SHA256="ac73146b275230cbd0612ef0f3d6b40333abd3182beae457cad5321efff6359b"

cd "$ROOT"
if [[ ! -s "$JAR" ]]; then
  command -v curl >/dev/null || { echo "curl is required to fetch PandaSpigot." >&2; exit 1; }
  echo "Downloading pinned PandaSpigot 1.8.8 build 226..."
  curl --fail --location --retry 3 --retry-delay 2 --silent --show-error "$SERVER_URL" --output "$JAR"
fi
echo "$SERVER_SHA256  $JAR" | sha256sum --check -

# 1300 MiB heap leaves headroom inside the 2 GiB node for metaspace, direct buffers,
# native threads, the OS and panel overhead. Do not raise heap to the container limit.
exec java \
  -Xms1300M -Xmx1300M \
  -XX:+UseG1GC \
  -XX:+ParallelRefProcEnabled \
  -XX:MaxGCPauseMillis=100 \
  -XX:+UnlockExperimentalVMOptions \
  -XX:+DisableExplicitGC \
  -XX:G1NewSizePercent=30 \
  -XX:G1MaxNewSizePercent=40 \
  -XX:G1HeapRegionSize=8M \
  -XX:G1ReservePercent=20 \
  -XX:G1HeapWastePercent=5 \
  -XX:G1MixedGCCountTarget=4 \
  -XX:InitiatingHeapOccupancyPercent=15 \
  -XX:G1MixedGCLiveThresholdPercent=90 \
  -XX:G1RSetUpdatingPauseTimePercent=5 \
  -XX:SurvivorRatio=32 \
  -XX:+PerfDisableSharedMem \
  -Dusing.aikars.flags=https://mcflags.emc.gs \
  -Dfile.encoding=UTF-8 \
  -jar "$JAR" nogui
