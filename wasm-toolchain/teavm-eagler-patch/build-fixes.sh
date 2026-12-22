#!/bin/bash
# Builds chromium-classlib-fixes.jar from fixes/: TeaVM library classes with a bug of theirs corrected. It goes in front
# of TeaVM's own classlib. Needs the TeaVM 0.13.1 jars and jzlib-1.1.3.jar in one folder. Usage: build-fixes.sh <folder with jars>
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd); out=$(mktemp -d)
javac --release 11 -nowarn -cp "$(ls "$1"/*.jar | paste -sd:)" -d "$out" $(find "$here/fixes" -name '*.java')
jar cf "$here/chromium-classlib-fixes.jar" -C "$out" org
