#!/usr/bin/env python3
"""Short list of javac errors, grouped by cause. Source lines of the game are left out."""
import collections, re, sys

text = open(sys.argv[1], errors="replace").read()
errs = re.findall(r"^(\S+\.java):(\d+): error: (.*)$", text, re.M)
print(len(errs), "errors")
for (m), c in collections.Counter(re.sub(r"[\w$.<>?,\[\] ]*#\d+|'[^']*'", "~", e[2]) for e in errs).most_common(25):
    print(f"  {c:5} {m}")
print()
for f, l, m in errs[:1500]:
    print(re.sub(r".*/(java|overlay)/", "", f) + f":{l}: {m}")
if not errs:
    print("\n".join(x for x in text.splitlines()[-40:]))
