#!/bin/bash
# Mojang's own server of the version in GAME_VERSION on this machine, for the join tests. Commands go in through a pipe.
# Usage: server.sh <folder>
set -euo pipefail
mkdir -p "$1"; cd "$1"
[ -f server.jar ] || python3 -I - <<'P'
import hashlib, json, os, urllib.request
get = lambda u: urllib.request.urlopen(u, timeout=60).read()
m = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
v = json.loads(get(next(x["url"] for x in m["versions"] if x["id"] == os.environ.get("GAME_VERSION", "1.20.4"))))["downloads"]["server"]
b = get(v["url"])
assert hashlib.sha1(b).hexdigest() == v["sha1"]
open("server.jar", "wb").write(b)
P
echo "eula=true" > eula.txt
cat > server.properties <<P
online-mode=false
server-ip=127.0.0.1
server-port=${SERVER_PORT:-25565}
level-seed=eaglercraft
spawn-protection=0
view-distance=6
simulation-distance=5
motd=Test server
enforce-secure-profile=false
max-tick-time=-1
P
# 1.16 and older are from the time of Java 8, and newer ones close doors that they use. The runner has it already.
java=java
case "${GAME_VERSION:-1.20.4}" in 1.16*|1.15*|1.14*) [ -x "${JAVA_HOME_8_X64:-}/bin/java" ] && java=$JAVA_HOME_8_X64/bin/java;; esac
rm -f in; mkfifo in
(sleep infinity > in &) ; exec "$java" -Xmx2G -jar server.jar nogui < in
