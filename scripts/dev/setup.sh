#!/bin/bash
# setup.sh <version>: the game's code for reading and for the quick check, next to the repo (never in it: it's Mojang's).
# PORT_DIR (default ../port) gets <version>/cache, <version>/game (decompiled) and <version>/edit (our working copy).
set -euo pipefail
cd "$(dirname "$0")/../.."; V=$1; W=${PORT_DIR:-$PWD/../port}/$V; mkdir -p "$W"
python3 -I scripts/prepare_game.py "$V" "$W/cache" "$W/game" 2>&1 | grep -vE '^WARN|processed twice'
M=https://repo1.maven.org/maven2
for x in com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2 org/teavm/teavm-jso/0.13.1/teavm-jso-0.13.1 org/teavm/teavm-jso-apis/0.13.1/teavm-jso-apis-0.13.1 \
  org/teavm/teavm-interop/0.13.1/teavm-interop-0.13.1 org/jcraft/jorbis/0.0.17/jorbis-0.0.17 ca/weblite/java-objc-bridge/1.1/java-objc-bridge-1.1; do
  f="$W/cache/dl/libs/${x##*/}.jar"; [ -s "$f" ] || curl -fsSL --retry 6 --retry-delay 10 -o "$f" "$M/$x.jar"
done
echo "ready: $W"
