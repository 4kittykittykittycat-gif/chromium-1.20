"""Names of the game's classes that differ between two versions, and how much. Prints names and numbers only, never code.
Usage: compare_versions.py <java folder> <other java folder> <package prefix>..."""
import difflib, re, sys
from pathlib import Path

a, b = Path(sys.argv[1]), Path(sys.argv[2])


def lines(f):
    s = re.sub(r"@Nullable|org\.jspecify\.annotations|javax\.annotation|final ", "", f.read_text())
    s = re.sub(r"\bv[a-z]*\d+\b", "v", s)  # the decompiler's numbers
    return [l.strip() for l in s.split("\n") if l.strip() and not l.startswith("import ")]


for p in sys.argv[3:]:
    names = sorted({f.relative_to(r) for r in (a, b) for f in (r / p).rglob("*.java")})
    for n in names:
        x, y = a / n, b / n
        if not x.exists() or not y.exists():
            print("only in the", "second" if y.exists() else "first", n)
            continue
        d = [l for l in difflib.unified_diff(lines(x), lines(y), lineterm="", n=0) if l[:1] in "+-" and l[:3] not in ("+++", "---")]
        if d:
            methods = sorted({m for l in d for m in re.findall(r"\b(\w+)\(", l)} - {"if", "for", "while", "switch", "super"})
            print(f"{n}: -{sum(l[0] == '-' for l in d)} +{sum(l[0] == '+' for l in d)} calls {' '.join(methods)[:400]}")
