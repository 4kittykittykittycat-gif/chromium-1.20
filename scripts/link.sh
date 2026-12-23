#!/bin/bash
# Turn the compiled classes into browser code.
# Usage: scripts/link.sh <client|server> <main class> <output name> [FULL|ADVANCED|SIMPLE] [names]
set -euo pipefail
cd "$(dirname "$0")/.."
target=$1 main=$2 name=$3 opt=${4:-FULL} names=${5:-}
heap=${LINK_HEAP_MB:-11264}
./gradlew ":web-$target:writeClasspaths" --console=plain --no-daemon --max-workers=2
cp="web/$target/build/classpaths" out="web/$target/build/wasm" cls="web/$target/build/linker"
mkdir -p "$out" "$cls"
tool=$(paste -sd: "$cp/tool.txt")
javac -nowarn -cp "$tool" -d "$cls" wasm-toolchain/StandaloneTeaVMLinker.java
# wasm-toolchain/FLOW_CHECK (one word to look for): checks that TeaVM lost no kind of object on the way. Takes a minute, off without the file
flow=()
if [ -f wasm-toolchain/FLOW_CHECK ]; then
  javac -nowarn -cp "$tool" -d "$cls" wasm-toolchain/FlowCheck.java
  mkdir -p "$cls/META-INF/services" && echo org.teavm.dependency.FlowCheck > "$cls/META-INF/services/org.teavm.vm.spi.TeaVMPlugin"
  flow=("-Dflow.look=$(cat wasm-toolchain/FLOW_CHECK)")
fi
obf=true; [ "$names" = names ] && obf=false
fast=(); [ "$opt" = SIMPLE ] && fast=(true)
java -XX:+UnlockExperimentalVMOptions -XX:+UseCompactObjectHeaders "-Xmx${heap}m" -Xss16m -XX:MaxMetaspaceSize=256m \
  -XX:+UseParallelGC -XX:-UseGCOverheadLimit -XX:ParallelGCThreads=4 -XX:NewRatio=9 -XX:+UseStringDeduplication \
  "${flow[@]}" -cp "$cls:$tool" StandaloneTeaVMLinker "$cp/program.txt" "$main" "$out" "$name" "$opt" "$obf" "${fast[@]}"
# The small JavaScript loader TeaVM ships for this kind of output
core=$(grep -m1 'teavm-core-0.13.1-eagler' "$cp/tool.txt")
unzip -p "$core" org/teavm/backend/wasm/wasm-gc-runtime.min.js > "$out/$name-runtime.js"
ls -la "$out"
