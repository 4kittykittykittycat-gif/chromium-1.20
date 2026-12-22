#!/bin/bash
# check.sh [version]: a type check of the files we change against Mojang's compiled classes. Takes seconds, no game build.
# Prints the number of errors. They are in $PORT_DIR/<version>/check/err, with the lines in check/log.
cd "$(dirname "$0")/../.."; V=${1:-1.20.4}; W=${PORT_DIR:-$PWD/../port}/$V; K=$W/check
rm -rf "$K"; mkdir -p "$K"/{out,src,shared,ours}
python3 -I scripts/layers.py files "$V" "$K/ours" || exit 1
(cd "versions/$V/patches"; find . -name '*.patch' | sed 's|^\./||; s|\.patch$||') > "$K/list"
while read -r f; do mkdir -p "$K/src/$(dirname "$f")"; cp "$W/edit/java/$f" "$K/src/$f"; done < "$K/list"
# only :platform, like the real build. :platform-teavm replaces some of its classes later.
cp -r shared/platform/src/main/java/. "$K/shared"; rm -rf "$K/shared/org/lwjgl"
CP=$(ls "$W"/cache/dl/libs/*.jar | paste -sd:):$W/cache/client-named.jar
javac -proc:none -nowarn -Xmaxerrs 600 -d "$K/out" -cp "$CP" -sourcepath "$K/shared" $(find "$K/ours" "$K/src" -name '*.java') 2>&1 | grep -v '^Picked\|^Note' | sed "s|^$K/||" > "$K/log"
grep 'error:' "$K/log" | grep -v '^shared' > "$K/err"; wc -l < "$K/err"
