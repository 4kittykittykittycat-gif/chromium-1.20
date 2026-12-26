#!/usr/bin/env python3
"""Our own files replace some of the game's classes completely. Does the game call anything in them that ours don't have?
The browser link says the same, 10 minutes later and one at a time.

Usage: check_ours.py <version>     (after check.sh <version>, which compiles ours)
"""
import os, struct, sys, zipfile
from collections import defaultdict
from pathlib import Path

W = Path(os.environ.get("PORT_DIR", Path(__file__).resolve().parents[2].parent / "port")) / sys.argv[1]
SIZE = {3: 5, 4: 5, 5: 9, 6: 9, 7: 3, 8: 3, 9: 5, 10: 5, 11: 5, 12: 5, 15: 4, 16: 3, 17: 5, 18: 5, 19: 3, 20: 3}


def read(d):
    """constant pool, position after it"""
    n, = struct.unpack_from(">H", d, 8)
    p, i, e = 10, 1, {}
    while i < n:
        t = d[p]
        if t == 1:
            l, = struct.unpack_from(">H", d, p + 1)
            e[i] = d[p + 3:p + 3 + l].decode("utf8", "replace")
            p += 3 + l
        else:
            e[i] = (t,) + (struct.unpack_from(">HH", d, p + 1) if t in (9, 10, 11, 12, 17, 18) else struct.unpack_from(">H", d, p + 1) if t in (7, 8, 16, 19, 20) else ())
            p += SIZE[t]
            i += t in (5, 6)
        i += 1
    return e, p


def members(d):
    e, p = read(d)
    parent = e[e[struct.unpack_from(">H", d, p + 4)[0]][1]]
    n, = struct.unpack_from(">H", d, p + 6)
    p += 8 + 2 * n
    out = set()
    for _ in range(2):
        n, = struct.unpack_from(">H", d, p)
        p += 2
        for _ in range(n):
            a, b, c, k = struct.unpack_from(">HHHH", d, p)
            out.add(e[b] + e[c])
            p += 8
            for _ in range(k):
                p += 6 + struct.unpack_from(">I", d, p + 2)[0]
    return parent, out


out = W / "check" / "out"
game = zipfile.ZipFile(W / "cache" / "client-named.jar")
names = set(game.namelist())
mine = {f.relative_to(out).as_posix() for f in out.rglob("*.class")}
src = {f.relative_to(W / "check" / "ours").as_posix()[:-5] for f in (W / "check" / "ours").rglob("*.java")}
replaced = {n[:-6] for n in names if n.endswith(".class") and n[:-6].split("$")[0] in src}
have = {}


def has(c, m):
    while c:
        if c == "java/lang/Object":
            return m.split("(")[0] in ("equals", "hashCode", "toString", "getClass", "notify", "notifyAll", "wait", "clone", "finalize")
        if c not in have:
            f = out / (c + ".class")
            have[c] = members(f.read_bytes()) if f.exists() else members(game.read(c + ".class")) if c + ".class" in names and c not in replaced else None
        if have[c] is None:
            return c not in replaced  # a library: trust it
        if m in have[c][1]:
            return True
        c = have[c][0]
    return False


missing = defaultdict(set)
for n in sorted(names | mine):
    if not n.endswith(".class") or n[:-6] in replaced and n not in mine:
        continue
    e, _ = read((out / n).read_bytes() if n in mine else game.read(n))
    for x in e.values():
        if isinstance(x, tuple) and x[0] in (9, 10, 11):
            c = e[e[x[1]][1]]
            if c in replaced:
                a = e[x[2]]
                if not has(c, e[a[1]] + e[a[2]]):
                    missing[c + "." + e[a[1]] + e[a[2]]].add(n[:-6])
        elif isinstance(x, tuple) and x[0] == 7 and e[x[1]] in replaced and e[x[1]] + ".class" not in mine:
            missing[e[x[1]] + " (class)"].add(n[:-6])
print(len(missing), "missing in our own classes")
for m in sorted(missing):
    print("-", m, "<-", ", ".join(sorted(missing[m])[:3]))
