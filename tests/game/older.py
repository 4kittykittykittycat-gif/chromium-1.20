"""Versions before 1.20.5: a world made by Mojang's own 1.19.4 comes in as a .zip and is converted (B-608). For later ones see fresh.py."""
import gzip, os, signal, subprocess, sys, tempfile, time, zipfile
from pathlib import Path

import more

P = sys.modules["__main__"]
OLD = "1.19.4" if P.bot.PROTOCOL >= 763 else "1.18.2" if P.bot.PROTOCOL >= 759 else "1.17.1" if P.bot.PROTOCOL >= 757 else "1.16.5" if P.bot.PROTOCOL >= 755 else "1.15.2" if P.bot.PROTOCOL >= 735 else "1.14.4"  # an older one than the one that is tested


def old_world(home):
    """Makes the world with the server and packs it. Returns the file, or None and what the server said."""
    log = open(home / "log", "w")
    env = {**os.environ, "GAME_VERSION": OLD, "SERVER_PORT": "25599"}
    p = subprocess.Popen(["bash", str(Path(__file__).with_name("server.sh")), str(home / "s")], stdout=log, stderr=log, env=env, start_new_session=True)
    said = lambda: (home / "log").read_text(errors="replace")

    def until(text, seconds):
        end = time.time() + seconds
        while time.time() < end and text not in said():
            time.sleep(1)
        return text in said()

    try:
        if not until("Done (", 400):
            return None, said()[-300:]
        with open(home / "s" / "in", "w") as f:
            def say(*commands, wait=2):
                for c in commands:
                    f.write(c + "\n")
                    f.flush()
                    time.sleep(wait)
            say("gamerule doMobSpawning false", "setworldspawn 0 150 0", "gamerule spawnRadius 0", "forceload add -16 -16 31 31", wait=0.2)
            time.sleep(20)
            say("fill -5 149 -5 5 149 5 stone",
                "setblock 0 150 2 chest{Items:[{Slot:0b,id:\"minecraft:diamond_sword\",Count:1b,tag:{Damage:7,Enchantments:[{id:\"minecraft:sharpness\",lvl:5s}],display:{Name:'\"Old\"'}}},{Slot:2b,id:\"minecraft:bread\",Count:9b}]}",
                "setblock 2 150 2 oak_sign{Text1:'\"from\"',Text2:'\"%s\"'}" % OLD, "summon wolf 3 150 3 {NoAI:1b,Tags:[old],PersistenceRequired:1b}", "save-all flush")
            until("Saved the game", 120)
            say("stop")
            until("All dimensions are saved", 120)
        time.sleep(8)
    finally:
        try:
            os.killpg(p.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
    file = home / "Older.zip"
    with zipfile.ZipFile(file, "w", zipfile.ZIP_DEFLATED) as z:
        for q in sorted((home / "s" / "world").rglob("*")):
            if q.is_file() and q.name != "session.lock":
                b = q.read_bytes()
                if q.name == "level.dat":  # commands on, the test asks with them
                    raw = gzip.decompress(b)
                    assert raw.count(b"\x01\x00\x0dallowCommands\x00") == 1
                    b = gzip.compress(raw.replace(b"\x01\x00\x0dallowCommands\x00", b"\x01\x00\x0dallowCommands\x01"))
                z.writestr("Older/" + str(q.relative_to(home / "s" / "world")), b)
    return file, ""


def t_older(g):
    """Imports the world, opens it, and looks for everything in it. Then once more after saving."""
    check = P.check
    file, why = old_world(Path(tempfile.mkdtemp()))
    check(f"older: Mojang's {OLD} server made a world", file, why)
    if not file:
        return
    since = more.log_now()
    g.menu()
    g.click("Singleplayer")
    g.pg.wait_for_timeout(3000)
    if g.state()["screen"] == "CreateWorldScreen":
        g.click("Cancel")
    g.screen("SelectWorldScreen", 60)
    with g.pg.expect_file_chooser() as c:
        g.click("Import World")
    c.value.set_files(file)
    g.screen("SelectWorldScreen", 300)
    g.pg.wait_for_timeout(2500)
    g.shot("imported")
    texts = [w["text"] for w in g.state()["widgets"]]
    row = next((t for t in texts if OLD in t), None)
    check("older: it is in the list with its version", row, texts[:12])
    P.open_world_row(g, row or "world")
    for turn in range(12):  # while a lot is being loaded: this was black before (B-208)
        g.shot("opened")
        g.pg.wait_for_timeout(250)
    yes = lambda c: more.passed(g, "/execute if " + c, 40)

    def everything(when):
        sword = "{id:'minecraft:diamond_sword',tag:{Damage:7,Enchantments:[{id:'minecraft:sharpness',lvl:5s}]}}"
        check(f"older: a sword keeps its enchantment and damage{when}", yes("data block 0 150 2 {Items:[" + sword + "]}"), more.says(g, "/data get block 0 150 2 Items"))
        check(f"older: bread{when}", yes("data block 0 150 2 {Items:[{id:'minecraft:bread',Count:9b}]}"))
        check(f"older: the sign{when}", OLD in more.says(g, "/data get block 2 150 2" + (" front_text.messages" if P.bot.PROTOCOL >= 763 else "")))
        check(f"older: the wolf{when}", yes("entity @e[type=wolf,tag=old]"))

    everything("")
    check("older: nothing complains", not more.bad_lines(since), more.bad_lines(since)[:5])
    P.leave(g)
    g.reload()
    g.menu()
    g.click("Singleplayer")
    g.screen("SelectWorldScreen", 60)
    g.pg.wait_for_timeout(2500)
    row = next((w["text"] for w in g.state()["widgets"] if P.bot.VERSION in w["text"]), None)
    check("older: now it is a world of this version", row, [w["text"] for w in g.state()["widgets"]][:12])
    P.open_world_row(g, row or "world")
    everything(" after saving")
    P.leave(g)


TESTS = {"older": t_older} if P.bot.PROTOCOL < 766 else {}
