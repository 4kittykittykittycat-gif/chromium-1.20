#!/usr/bin/env python3
"""Counts the synced values every entity class declares, for the table in EntityDataLayout.java.

Usage: entity_layout.py <version>     (after setup.sh <version>) prints the lines of the table
"""
import os, re, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
java = Path(os.environ.get("PORT_DIR", ROOT.parent / "port")) / sys.argv[1] / "game" / "java"
counts = {}
for f in (java / "net/minecraft").rglob("*.java"):
    text = f.read_text()
    name = f.relative_to(java).as_posix()[:-5].replace("/", ".")
    for inner in re.findall(r"SynchedEntityData\s*\.defineId\(\s*([\w.]+)\.class", text):
        c = name if inner == f.stem else name + "$" + inner.split(".")[-1]
        counts[c] = counts.get(c, 0) + 1
for c in sorted(counts):
    print(f'\t\tCOUNTS.put("{c}", {counts[c]});')
