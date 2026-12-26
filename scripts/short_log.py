#!/usr/bin/env python3
"""The console of the tests, short enough for the log of a run: start and end of every test, each line once.

Usage: python3 -I scripts/short_log.py <readable.txt>
"""
import sys
from collections import deque
from pathlib import Path

HEAD, TAIL = 6000, 16000
parts, now, last = [], [], deque(maxlen=4)
for line in Path(sys.argv[1]).read_text(errors="replace").split("\n"):
    if line.startswith("==== test "):
        parts.append(now)
        now = []
    line = line.removeprefix("[world] ")
    if line in last:  # the page repeats what the world's thread says
        continue
    last.append(line)
    now.append(line)
for p in (*parts, now):
    text = "\n".join(p)
    if len(text) > HEAD + TAIL:
        text = text[:HEAD] + f"\n     ... {len(text) - HEAD - TAIL} letters left out, all of it is in console.txt ...\n" + text[-TAIL:]
    print(text)
