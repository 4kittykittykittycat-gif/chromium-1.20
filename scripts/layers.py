#!/usr/bin/env python3
"""A version can be built on another one ("base" in version.json). It takes all edits and all our own files of its base,
and only says what is different. Bug fixes in the base then reach every version on top of it.

In an edits script (see edits_1201.py):
    other(file, start of the base's old text, make)  this edit is different here. make(old, new) gives the new pair, None: leave it out
    swap((a, b), ..)                                  ready-made make: the same edit with other words in both texts
    skip(start)                                       leave out a whole statement of the base's script
    base("1.20.4")                                    run the base's script with these differences
    edit(file, (old, new), ..)                        an edit that only this version needs
    ours(file, (old, new), ..)                        a change to one of our own files (overlay/)
    finish()                                          stop if anything didn't fit

As a program: layers.py files <version> <folder>   puts all our own files of a version in a folder
"""
import ast, json, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
R = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(".")
OURS = R.parent / "overlay"
STACK, FAILED = [], []
LENIENT = False  # try_edits.py: go on after a statement that fails
fits = 0


class Layer:
    def __init__(self):
        self.other, self.skip, self.used = {}, [], set()


def info(version):
    return json.loads((ROOT / "versions" / version / "version.json").read_text())


def script(version):
    return ROOT / "scripts" / ("edits_" + version.replace(".", "") + ".py")


def begin():
    STACK.append(Layer())


def other(name, start, make):
    STACK[-1].other[name, start] = make


def skip(*starts):
    STACK[-1].skip += starts


def swap(*changes):
    def make(o, n):
        for a, b in changes:
            if a not in o and a not in n:
                FAILED.append(f"swap: nothing to change: {a[:120]!r}")
            o, n = o.replace(a, b), n.replace(a, b)
        return o, n
    return make


def change(f, label, pairs):
    global fits
    if not f.exists():
        FAILED.append(f"{label}: no such file")
        return
    s = f.read_text()
    for pair in pairs:
        for layer in reversed(STACK):
            for (n, start), make in sorted(layer.other.items(), key=lambda x: -len(x[0][1])):
                if n == label and pair[0].startswith(start):
                    layer.used.add((n, start))
                    pair = make(*pair) if make else None
                    break
            if pair is None:
                break
        if pair is None:
            continue
        if s.count(pair[0]) != 1:
            FAILED.append(f"{label}: found {s.count(pair[0])} times: {pair[0][:160]!r}")
            continue
        s = s.replace(*pair)
        fits += 1
    f.write_text(s)


def edit(name, *pairs):
    change(R / (name + ".java"), name, pairs)


def ours(name, *pairs):
    change(OURS / (name + ".java"), "ours " + name, pairs)


def rename(name, *changes):
    """Every place in one of our own files."""
    f = OURS / (name + ".java")
    s = f.read_text()
    for a, b in changes:
        if a not in s:
            FAILED.append(f"rename {name}: not there: {a[:120]!r}")
        s = s.replace(a, b)
    f.write_text(s)


def base(version):
    """Runs the edits of another version with the differences said so far, then takes its own files."""
    text = script(version).read_text()
    lines, ns, skipping = text.split("\n"), {"__name__": "edits", "__file__": str(script(version))}, False
    above = list(STACK)  # what the version itself skips is only for the ones below it
    for node in ast.parse(text).body:
        t = "\n".join(lines[node.lineno - 1:node.end_lineno])
        if isinstance(node, ast.FunctionDef) and node.name == "edit":
            ns["edit"] = edit
            continue
        if any(t.startswith(x) for layer in above for x in layer.skip):
            skipping = t.startswith("f = ")  # these end with f.write_text(s)
            continue
        if skipping:
            skipping = not t.startswith("f.write_text(")
            continue
        try:
            exec(compile(ast.Module([node], []), script(version).name, "exec"), ns)
        except (Exception, SystemExit) as e:
            if not LENIENT:
                raise
            FAILED.append(f"{script(version).name} line {node.lineno}: {type(e).__name__}: {str(e)[:160]}")
    if not info(version).get("base"):
        shutil.rmtree(OURS, ignore_errors=True)
    shutil.copytree(ROOT / "versions" / version / "overlay", OURS, dirs_exist_ok=True)
    layer = STACK.pop()
    missing = set(layer.other) - layer.used
    if missing:
        FAILED.append(f"not in {script(version).name} any more: {missing}")


def pairs(version, start, *names):
    """The changes of a statement in another version's script (edit(..)) with other names: for a file that is called something else here."""
    text, got = script(version).read_text(), []
    lines = text.split("\n")
    for node in ast.parse(text).body:
        t = "\n".join(lines[node.lineno - 1:node.end_lineno])
        if t.startswith(start):
            got += eval(compile(ast.Expression(ast.List(node.value.args[1:], ast.Load(), lineno=1, col_offset=0)), "pairs", "eval"), {})
    if not got:
        FAILED.append(f"{version}: nothing starts with {start}")
    out = []
    for pair in got:
        for a, b in names:
            pair = tuple(x.replace(a, b) for x in pair)
        out.append(pair)
    return out


def finish():
    if FAILED and not STACK and not LENIENT:
        sys.exit(f"{len(FAILED)} edits don't fit:\n" + "\n".join(FAILED))


def our_files(version, dest):
    """All our own files as this version uses them."""
    dest = Path(dest)
    below = info(version).get("base")
    folder = ROOT / "versions" / version
    if below:
        our_files(below, dest)
        for gone in info(version).get("without", []):
            shutil.rmtree(dest / gone) if (dest / gone).is_dir() else (dest / gone).unlink()
        for p in sorted((folder / "overlay-patches").rglob("*.patch")):
            r = subprocess.run(["patch", "-p1", "--no-backup-if-mismatch", "-s", "-d", str(dest), "-i", str(p)], capture_output=True, text=True)
            if r.returncode:
                sys.exit(f"{p}: {r.stdout[-600:]}{r.stderr[-300:]}")
    shutil.copytree(folder / "overlay", dest, dirs_exist_ok=True)


if __name__ == "__main__":
    our_files(sys.argv[2], sys.argv[3])
