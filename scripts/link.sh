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
obf=true; [ "$names" = names ] && obf=false
fast=(); [ "$opt" = SIMPLE ] && fast=(true)
java -XX:+UnlockExperimentalVMOptions -XX:+UseCompactObjectHeaders "-Xmx${heap}m" -Xss16m -XX:MaxMetaspaceSize=256m \
  -XX:+UseParallelGC -XX:-UseGCOverheadLimit -XX:ParallelGCThreads=4 -XX:NewRatio=9 -XX:+UseStringDeduplication \
  -cp "$cls:$tool" StandaloneTeaVMLinker "$cp/program.txt" "$main" "$out" "$name" "$opt" "$obf" "${fast[@]}"
# The linker writes plain code. Binaryen makes it faster and smaller: it puts small functions into their callers, drops casts and
# checks that can't fail, and calls a method directly where only one can be meant. Names stay, single_html.py takes them out.
if [ "$opt" = FULL ] || [ "$opt" = ADVANCED ]; then
  b=$(mktemp -d); curl -fsSL --retry 5 -o "$b/b.tgz" https://github.com/WebAssembly/binaryen/releases/download/version_133/binaryen-version_133-x86_64-linux.tar.gz
  echo "2dc9c7813f5375db93d96ead4b78222fcc3e2677bbb832297af4797782a37489  $b/b.tgz" | sha256sum -c -
  tar -C "$b" -xzf "$b/b.tgz" --strip-components=1; f="$out/$name.wasm"; [ -f "$f" ] || f="$out/$name"; ls -la "$out"; date
  /usr/bin/time -v "$b/bin/wasm-opt" "$f" -g --enable-gc --enable-reference-types --enable-exception-handling --enable-bulk-memory --enable-bulk-memory-opt --enable-sign-ext \
    --enable-nontrapping-float-to-int --enable-mutable-globals --enable-multivalue --enable-extended-const --enable-tail-call --enable-simd --closed-world -O2 -o "$f.small"
  mv "$f.small" "$f"; date
fi
# The small JavaScript loader TeaVM ships for this kind of output
core=$(grep -m1 'teavm-core-0.13.1-eagler' "$cp/tool.txt")
unzip -p "$core" org/teavm/backend/wasm/wasm-gc-runtime.min.js > "$out/$name-runtime.js"
ls -la "$out"
