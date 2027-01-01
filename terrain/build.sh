#!/bin/bash
# The Rust part as a file for the page: chromium-terrain.js
set -euo pipefail; cd "$(dirname "$0")"
cargo build --release --target wasm32-unknown-unknown -q
python3 - <<'P'
import base64,pathlib
w=pathlib.Path('target/wasm32-unknown-unknown/release/terrain.wasm').read_bytes(); s=pathlib.Path('terrain.src.js').read_text(); assert s.count('/*WASM*/')==1
pathlib.Path('chromium-terrain.js').write_text(s.replace('/*WASM*/',base64.b64encode(w).decode())); print(len(w),'wasm',pathlib.Path('chromium-terrain.js').stat().st_size,'js')
P
