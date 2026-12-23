#!/usr/bin/env python3
"""Group TeaVM's problems: which class, method or field is missing, and who uses it."""
import collections, re, sys

text = open(sys.argv[1], errors="replace").read()
seen = collections.OrderedDict()
for m in re.finditer(r"((?:Class|Method|Field) \S+(?: \S+)? was not found|Resource not found: [^\n]*|[^\n]*(?:not supported|Unsupported|can't be)[^\n]*)\n((?:\s+at [^\n]*\n)*)", text):
    seen.setdefault(m[1].strip(), []).append([x.strip() for x in m[2].splitlines()][:4])
print(len(seen), "different problems")
for k, v in seen.items():
    print(f"{len(v)}x {k}" + (f"  <- {' <- '.join(x[3:] for x in v[0][:3])}" if v[0] else ""))
print("\n".join(l[:400] for l in text.splitlines() if l.startswith("[flow]")))  # wasm-toolchain/FlowCheck.java
print("--- end of log")
print("\n".join(l[:300] for l in [x for x in text.splitlines() if not x.startswith("    at ")][-25:]))
