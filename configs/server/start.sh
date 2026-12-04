#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")/../../server"
JAR="${SERVER_JAR:-server.jar}"
[[ -f "$JAR" ]] || { echo "Missing $JAR. Upload the selected server jar." >&2; exit 1; }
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
  -Dfile.encoding=UTF-8 \
  -jar "$JAR" nogui
