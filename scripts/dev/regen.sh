#!/bin/bash
# regen.sh [version] [lines]: fresh working copy, all edits, new patches, quick check. Do this after every change in an edits script.
cd "$(dirname "$0")/../.."; V=${1:-1.20.4}; W=${PORT_DIR:-$PWD/../port}/$V
[ -d "$W/game/java" ] || { echo "run scripts/dev/setup.sh $V first"; exit 1; }
rm -rf "$W/edit/java"; mkdir -p "$W/edit"; cp -r "$W/game/java" "$W/edit/java"
python3 -I "scripts/edits_${V//./}.py" "$W/edit/java" && python3 -I scripts/make_patches.py "$V" "$W/game" "$W/edit" && scripts/dev/check.sh "$V" && cut -c1-250 "$W/check/err" | head -"${2:-20}"
