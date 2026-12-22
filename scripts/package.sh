#!/bin/bash
# Put the page, the browser code and the game's files together in web/dist, to be served over HTTP.
# web/dist holds Mojang's game: it stays on the machine that built it.
set -euo pipefail
cd "$(dirname "$0")/.."
python3 -I scripts/make_assets.py 1.20.4 cache cache/game cache/assets
rm -rf web/dist && mkdir -p web/dist
jar=$(ls shared/platform/build/libs/*.jar | head -1)
for n in assets sounds; do
  java -Xmx3g -cp "$jar" net.lax1dude.eaglercraft.v1_8.sp.server.export.EPKPackagerMain "cache/assets/$n" "web/dist/$n.epk" "$n.epk" --include-web-unreachable
done
cp web/client/build/wasm/classes.wasm web/client/build/wasm/classes.wasm-runtime.js web/client/src/web/worker-bootstrap.js web/dist/
sed "s/__BUILD__/U$(tr -dc 0-9 < versions/1.20.4/VERSION) ${GITHUB_SHA:0:8}/" web/client/src/web/index.html > web/dist/index.html
ls -la web/dist
