#!/usr/bin/env python3
"""Edits that silently do nothing in a new version: files whose patch adds fewer lines than in its base version.
Usage: compare_edits.py <base version> <new version>"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "versions"


def added(v):
    out = {}
    for p in (ROOT / v / "patches").rglob("*.patch"):
        out[p.relative_to(ROOT / v / "patches").as_posix()[:-11]] = [l[1:].strip() for l in p.read_text().split("\n") if l.startswith("+") and not l.startswith("+++") and l[1:].strip()]
    return out


a, b = added(sys.argv[1]), added(sys.argv[2])
for f in sorted(set(a) | set(b)):
    x, y = a.get(f, []), b.get(f, [])
    if len(x) != len(y):
        print(f"{f}: {len(x)} -> {len(y)}")
