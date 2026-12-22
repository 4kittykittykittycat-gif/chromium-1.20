#!/usr/bin/env python3
"""Turn byte positions in a crash into Java method names.

Usage: python3 -I scripts/wasm_names.py <classes.wasm built with names> <file with the crash> ...
Knows "Throwable.java:123456" (Java stack) and "wasm-function[12]:0x1a2b" (browser stack).
"""
import bisect, re, sys

data = open(sys.argv[1], "rb").read()


def leb(p):
    r = s = 0
    while True:
        b = data[p]
        p += 1
        r |= (b & 127) << s
        s += 7
        if b < 128:
            return r, p


def name(p):
    n, p = leb(p)
    return data[p:p + n].decode("utf8", "replace"), p + n


assert data[:4] == b"\0asm"
p, imported, starts, ends, names = 8, 0, [], [], {}
while p < len(data):
    sid = data[p]
    size, p = leb(p + 1)
    end = p + size
    if sid == 2:
        count, q = leb(p)
        text = data[q:end]
        # only the number of imported functions matters: walk the entries
        for _ in range(count):
            _, q = name(q)
            _, q = name(q)
            kind = data[q]
            q += 1
            if kind == 0:
                imported += 1
                _, q = leb(q)
            elif kind == 3:  # global: type + mutability
                if data[q] in (0x63, 0x64):
                    _, q = leb(q + 1)
                else:
                    q += 1
                q += 1
            elif kind in (1, 2):
                if kind == 1:
                    q = leb(q + 1)[1] if data[q] in (0x63, 0x64) else q + 1
                flags = data[q]
                _, q = leb(q + 1)
                if flags & 1:
                    _, q = leb(q)
            else:  # tag
                _, q = leb(q + 1)
    elif sid == 10:
        count, q = leb(p)
        for _ in range(count):
            n, b = leb(q)
            starts.append(q)
            ends.append(b + n)
            q = b + n
    elif sid == 0:
        title, q = name(p)
        if title == "name":
            while q < end:
                sub = data[q]
                n, q = leb(q + 1)
                stop = q + n
                if sub == 1:
                    count, r = leb(q)
                    for _ in range(count):
                        i, r = leb(r)
                        names[i], r = name(r)
                q = stop
    p = end


def at(pos):
    i = bisect.bisect_right(starts, pos) - 1
    return names.get(imported + i, f"function {imported + i}") if i >= 0 and pos < ends[i] else "?"


print(f"{len(starts)} functions, {len(names)} names, {imported} imported")
skip = ("java.lang.Throwable", "org.teavm.", "teavm@")
for path in filter(__import__("os").path.exists, sys.argv[2:]):
    text = open(path, errors="replace").read().replace("\\n", "\n").replace("\\t", "\t")
    last = None
    for line in text.splitlines():
        m = re.search(r"Throwable\.java:(\d+)\)", line) or re.search(r"wasm-function\[\d+\]:0x([0-9a-f]+)", line)
        if m:
            n = at(int(m[1], 16 if "0x" in m[0] else 10))
            if n != last and not n.startswith(skip):
                print("    at " + n[:200])
            last = n
        elif line.strip():
            print(line[:300])
