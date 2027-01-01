#!/bin/bash
# Put the page, the browser code and the game's files together in web/dist, to be served over HTTP.
# web/dist holds Mojang's game: it stays on the machine that built it.
set -euo pipefail
cd "$(dirname "$0")/.."
V=${GAME_VERSION:-1.20.4}
python3 -I scripts/make_assets.py $V cache cache/game cache/assets
rm -rf web/dist && mkdir -p web/dist
python3 -I scripts/make_epk.py cache/assets/assets web/dist/assets.epk
python3 -I scripts/make_epk.py cache/assets/sounds web/dist/sounds.epk
cp web/client/build/wasm/classes.wasm web/client/build/wasm/classes.wasm-runtime.js web/client/src/web/{worker-bootstrap,eaglercraft-online-net,chromium-look,chromium-room,chromium-emotes,chromium-terrain,wispcraft-login,server-net}.js web/dist/
sed -e "s/__BUILD__/U$(tr -dc 0-9 < versions/$V/VERSION) ${GITHUB_SHA:0:8}/" -e "s/1\.20\.4/$V/g; s/_1204/_${V//./}/g; s/online\.1204\./online.${V//./}./g" web/client/src/web/index.html > web/dist/index.html
# the one file that players get
python3 -I scripts/single_html.py web/dist "web/dist/Eaglercraft-Online-$V-U$(tr -dc 0-9 < versions/$V/VERSION).html"
ls -la web/dist
