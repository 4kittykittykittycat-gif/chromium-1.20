"""Common-Bugs.md, line by line, with what the tests of one version said.

    python3 tests/game/report.py 1.20.4 "run 123" results.json [more results.json, newest last] > tests/RESULTS-1.20.4.md

Every line names the checks that prove it. A line is only "passed" when all of them ran and passed.
"""
import json, re, sys

HAND = "maz_35 has to test"
SIGN = "^uses: sign" if len(sys.argv) > 1 and int(sys.argv[1].split(".")[1]) < 20 else "hanging sign"  # hanging signs came with 1.20
LINES = [
    ("Mouse (M1 to M13)", [
        ("M1 Escape opens the pause menu, camera stands still", ["^M1 "]), ("M2 Back to Game right away", ["^M2 "]), ("M3 20 times fast", ["^M3 "]),
        ("M4 inventory, chat, chest, sign, book", ["^M4 ", "long: chest keeps things", "a book can be written", SIGN]), ("M5 death screen", ["^M5 "]), ("M6 leaving the window", ["^M6 "]),
        ("M7 no walking on after the inventory", ["^M7 "]), ("M8 fullscreen", ["^M8 "]), ("M9 kick, lost connection, dimension, crash", ["^M9 "]),
        ("M10 refused lock", ["^M10 "]), ("M11 no raw movement, no lock at all", ["^M11 "]), ("M12 no jumps", ["^M12 "]), ("M13 buttons and wheel", ["^M13 "])]),
    ("Keyboard", [
        ("No key stays stuck", ["^M6 no key", "^M7 "]), ("Sprint without Ctrl, leaving asks first", ["double-tap W", "leaving a world asks"]), ("Function keys, Tab, Space, arrows stay in the game", ["game keys don't", "Tab completes"]),
        ("Copy and paste", ["^paste", "^copy"]), ("Other keyboard layouts and accents", ["letters of other"]), ("Works right after loading, also in a frame", ["keyboard works in a frame"])]),
    ("Worlds", [
        ("Saves by itself", ["saves by itself"]), ("Tab closed without saving", ["tab closed without"]), ("Browser killed", ["browser killed"]),
        ("Inventory, ender chest, position, time, Nether, End", ["ender chest, inventory", "still in the End", "same items after", "same place after"]), ("Storage full", ["storage full"]),
        ("Blocked storage", ["blocked storage"]), ("Two tabs", ["second tab"]), ("Export and import", ["export gives", "imported world"]), ("Chunks don't reset", ["placed block is still", "chunks are back"]),
        ("A broken world", ["broken region", "broken world"]), ("Own storage", ["own storage"])]),
    ("Crashes and freezes", [
        ("Starts again and again", ["starts ten times", "starts a second time"]), ("Damaged settings", ["unreadable settings"]), ("Lost graphics", ["^lost graphics"]), ("Tab in the background", ["in the background: still", "20 ticks a second"]),
        ("No memory leak: dimensions, rejoining, packs", ["every change of dimension", "every visit", "every reload of the packs", "long: memory"]), ("Out of memory", ["almost no memory", "browser stopped the game"]),
        ("The world crashes", ["dead world", "opens again after that", "after a crash"]), ("Packs, also broken ones", ["^packs:"]), ("No freeze", ["^window ", "!^no freeze"]), ("Browser too old", ["^old browser"])]),
    ("Looks", [("Chunks, light, water, signs, skins, sky, particles (looked at every picture)", ["^looks: "]), ("Every GUI scale and 320x240", ["^menu fits", "pause menu fits", "GUI scale"])]),
    ("Sound", [("Starts after the first click", ["first click"]), ("Nothing doubled, nothing left over", ["played once", "nothing goes on"]), ("Volume stays", ["volume stays"]), ("Quiet in the background", ["quiet in the background"])]),
    ("Rules and commands", [("Commands and Tab", ["commands work", "rules: /", "tab completion"]), ("Recipe book, advancements, trading, books, command blocks, potions, fireballs, boats, TNT, shields",
        ["recipe book", "advancements", "trading", "a book can", "command block", "lingering", "fireball", "the boat moves", "TNT", "shield"]), ("Water, crops, mobs", ["water flows", "crops grow", "mobs walk"]), ("20 ticks a second", ["game speed is right"])]),
    ("Online", [("Clear messages", ["server that", "older server", "a kick shows", "losing the connection"]), ("Right version number", ["servers see our version"]), ("Join and leave 10 times", ["^again: "]), ("Resource packs of servers", ["pack is in use", "accounts \\(2\\)", "can't be downloaded"]),
        ("Closing a realm", ["closing the realm keeps"]), ("Secure Mode without a flood", ["without a flood"])]),
    ("Speed", [("Next to 1.14.4, on a normal computer", HAND), ("No regular stutter", ["no regular stutter"])]),
]


def main():
    version, build, files = sys.argv[1], sys.argv[2], sys.argv[3:]
    last = {}
    for f in files:
        for name, ok, *_ in json.load(open(f)):
            last[name] = ok if f != last.get(("from", name)) else ok and last[name]  # the same check twice in one run: both have to pass
            last[("from", name)] = f
    names = {n: ok for n, ok in last.items() if isinstance(n, str)}
    print(f"# Common-Bugs.md on {version}\n\nFrom {build}. Made by `tests/game/report.py`.\n")
    for part, lines in LINES:
        print(f"## {part}\n\n| Test | Result |\n|---|---|")
        for text, want in lines:
            if want == HAND:
                print(f"| {text} | {HAND} |")
                continue
            bad, missing, count = [], [], 0
            for w in want:
                never = w.startswith("!")  # only written down when it happens
                hits = {n: ok for n, ok in names.items() if re.search(w.lstrip("!"), n)}
                bad += [n for n, ok in hits.items() if not ok]
                count += len(hits)
                if not hits and not never:
                    missing.append(w.strip("^ "))
            print(f"| {text} | " + ("**failed**: " + "; ".join(bad) if bad else "not tested yet: " + "; ".join(missing) if missing else f"passed ({count})") + " |")
        print()
    print(f"{sum(names.values())} of {len(names)} checks passed.")


main()
