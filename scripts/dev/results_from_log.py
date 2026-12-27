"""The checks out of the log of a machine, for tests/game/report.py, when results.json can't be downloaded.

    python3 scripts/dev/results_from_log.py <log> > results.json
"""
import json, re, sys

out = []
for line in open(sys.argv[1], errors="replace"):
    m = re.match(r"(PASS|FAIL) (.*?)(?: \[\d+ s\])?$", line.rstrip("\n"))
    if m:
        out.append([m[2], m[1] == "PASS"])
json.dump(out, sys.stdout)
