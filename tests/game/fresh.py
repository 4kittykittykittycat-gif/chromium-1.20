"""What is new in 1.20.5 and 1.20.6: wolves, wolf armor, armadillos, items with components."""
import base64, gzip, io, os, signal, subprocess, sys, tempfile, time, zipfile
from pathlib import Path

import more
from long import ask, slot

P = sys.modules["__main__"]
WOLVES = ("ashen", "black", "chestnut", "pale", "rusty", "snowy", "spotted", "striped", "woods")


def t_fresh(g):
    check, passed, says = P.check, more.passed, more.says
    g.menu()
    P.new_world(g, "Fresh")
    g.pg.wait_for_timeout(4000)
    x, y, z = more.flat(g, 12)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"

    # wolves: all nine kinds next to each other
    since = more.log_now()
    ask(g, *(f'/summon wolf {x - 6 + i * 1.5} {y} {z + 6} {{NoAI:1b,variant:"minecraft:{n}",Tags:[{n}],Rotation:[180f,0f]}}' for i, n in enumerate(WOLVES)), at + " 0 10", wait=400)
    g.pg.wait_for_timeout(2500)
    g.shot("wolves")
    there = [n for n in WOLVES if passed(g, f'/execute if data entity @e[type=wolf,tag={n},limit=1] {{variant:"minecraft:{n}"}}', 20)]
    check("fresh: nine kinds of wolves", len(there) == 9 and not more.bad_lines(since), f"{there} {more.bad_lines(since)[:3]}")
    ask(g, "/kill @e[type=wolf]")

    worn = "equipment.body" if P.bot.PROTOCOL >= 770 else "body_armor_item"  # 1.21.5 put all equipment in one place
    # wolf armor: put on by hand, colored, takes the hit, comes off with shears
    since = more.log_now()
    ask(g, f"/summon wolf {x + 0.5} {y} {z + 2.5} {{NoAI:1b,Tags:[dog]}}", "/data modify entity @e[tag=dog,limit=1] Owner set from entity @s UUID", "/gamemode survival", "/clear",
        "/item replace entity @s weapon.mainhand with wolf_armor[dyed_color={rgb:16711680}]", at + " 0 30")
    g.pg.wait_for_timeout(1500)
    P.use(g)
    g.pg.wait_for_timeout(1500)
    on = passed(g, f"/execute if data entity @e[tag=dog,limit=1] {worn}", 30)
    g.shot("wolf-armor")
    check("fresh: wolf armor goes on by hand", on, says(g, f"/data get entity @e[tag=dog,limit=1] {worn}"))
    ask(g, "/damage @e[tag=dog,limit=1] 5 minecraft:mob_attack", wait=900)
    check("fresh: the armor takes the hit", passed(g, f"/execute if data entity @e[tag=dog,limit=1] {worn}.components.\"minecraft:damage\"", 30), says(g, f"/data get entity @e[tag=dog,limit=1] {worn}"))
    ask(g, "/item replace entity @s weapon.mainhand with shears")
    P.use(g)
    g.pg.wait_for_timeout(1500)
    check("fresh: shears take the armor off", not passed(g, f"/execute if data entity @e[tag=dog,limit=1] {worn}", 6))
    check("fresh: wolves without errors", not more.bad_lines(since), more.bad_lines(since)[:3])
    ask(g, "/kill @e[type=!player]", "/clear")

    # armadillos: a brush gives a scute, and they roll up
    since = more.log_now()
    ask(g, f"/summon armadillo {x + 0.5} {y} {z + 2.5} {{NoAI:1b,Tags:[arma]}}", "/item replace entity @s weapon.mainhand with brush", at + " 0 35")
    g.pg.wait_for_timeout(1500)
    g.shot("armadillo")
    P.use(g)
    g.pg.wait_for_timeout(2500)
    got = passed(g, "/execute if entity @e[type=item,nbt={Item:{id:'minecraft:armadillo_scute'}}]", 10) or passed(g, "/execute if data entity @s Inventory[{id:'minecraft:armadillo_scute'}]", 10)
    check("fresh: a brush gets a scute from an armadillo", got)
    # in a glass box, so it stays in the picture
    ask(g, "/kill @e[type=!player]", f"/fill {x - 1} {y} {z + 2} {x + 1} {y + 1} {z + 4} glass", f"/fill {x} {y} {z + 3} {x} {y + 1} {z + 3} air", f"/summon armadillo {x + 0.5} {y} {z + 3.5} {{Tags:[arma]}}", wait=1200)
    ask(g, "/damage @e[tag=arma,limit=1] 1 minecraft:mob_attack by @s", wait=1200)
    g.shot("armadillo-rolled")
    state = says(g, "/data get entity @e[tag=arma,limit=1] state")
    check("fresh: an armadillo rolls up when it's hit", any(w in state for w in ("rolling", "scared")), state)
    ask(g, f"/fill {x - 1} {y} {z + 2} {x + 1} {y + 1} {z + 4} air")
    check("fresh: armadillos without errors", not more.bad_lines(since), more.bad_lines(since)[:3])
    ask(g, "/kill @e[type=!player]", "/clear")

    # items: components survive a save and a new start of the page
    ask(g, "/give @s diamond_sword[custom_name='\"Fresh\"',enchantments={levels:{\"minecraft:sharpness\":3}},max_damage=77,rarity=epic]", "/give @s bread[food={nutrition:3,saturation:1,can_always_eat:true}]", wait=900)
    keep = ("/execute if data entity @s Inventory[{id:'minecraft:diamond_sword'}].components.\"minecraft:max_damage\"", "/execute if data entity @s Inventory[{id:'minecraft:bread'}].components.\"minecraft:food\"")
    check("fresh: items with components", all(passed(g, k, 20) for k in keep), says(g, "/data get entity @s Inventory"))
    P.leave(g)
    g.reload()
    P.open_world(g, "Fresh")
    g.pg.wait_for_timeout(3000)
    check("fresh: components are still there after a reload", all(passed(g, k, 30) for k in keep), says(g, "/data get entity @s Inventory"))
    P.leave(g)


def t_languages(g):
    """The list of languages is there, and another one can be chosen."""
    g.menu()
    g.click("Options...")
    g.screen("OptionsScreen", 30)
    g.click("Language...")
    s = g.screen("LanguageSelectScreen", 30) or g.state()
    g.pg.wait_for_timeout(1500)
    s = g.state()
    known = ("Done", "Font Settings", "translations", "Language")
    rows = [w for w in s["widgets"] if w["text"] and not any(k in w["text"] for k in known)]
    g.shot("list")
    P.check("languages: the list is filled", len(rows) > 4, [r["text"] for r in rows][:8])
    other = next((r for r in rows if "English" not in r["text"] and r["y"] < s["h"] - 70), None) if "h" in s else next((r for r in rows if "English" not in r["text"]), None)
    if other is None:
        return P.check("languages: another one can be chosen", False, "none on the screen")
    x, y = g.point(s, other["x"] + other["w"] / 2, other["y"] + other["h"] / 2)
    g.aim(x, y)
    g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
    g.pg.wait_for_timeout(500)
    g.click("Done")
    g.pg.wait_for_timeout(12000)
    texts = [w["text"] for w in g.state()["widgets"]]
    g.shot("chosen")
    P.check("languages: another one can be chosen", texts and "Done" not in texts, f"{other['text']}: {texts[:6]}")


def t_older(g):
    """A world made by Mojang's own 1.20.4 comes in as a .zip, is converted, and everything in it is still there."""
    home = Path(tempfile.mkdtemp())
    log = open(home / "log", "w")
    env = {**os.environ, "GAME_VERSION": "1.20.4", "SERVER_PORT": "25599"}
    p = subprocess.Popen(["bash", str(Path(__file__).with_name("server.sh")), str(home / "s")], stdout=log, stderr=log, env=env, start_new_session=True)
    said = lambda: (home / "log").read_text(errors="replace")

    def until(text, seconds):
        end = time.time() + seconds
        while time.time() < end and text not in said():
            time.sleep(1)
        return text in said()

    ready = until("Done (", 400)
    P.check("older: Mojang's 1.20.4 server made a world", ready, said()[-200:])
    if not ready:
        os.killpg(p.pid, signal.SIGKILL)
        return
    with open(home / "s" / "in", "w") as f:
        for c in ("gamerule doMobSpawning false", "setworldspawn 0 150 0", "gamerule spawnRadius 0", "forceload add -16 -16 31 31"):
            f.write(c + "\n")
        f.flush()
        time.sleep(20)
        for c in ("fill -5 149 -5 5 149 5 stone", "setblock 0 150 2 chest{Items:[{Slot:0b,id:\"minecraft:diamond_sword\",Count:1b,tag:{Damage:7,Enchantments:[{id:\"minecraft:sharpness\",lvl:5s}],display:{Name:'\"Old\"'}}},"
                  "{Slot:1b,id:\"minecraft:potion\",Count:1b,tag:{Potion:\"minecraft:swiftness\"}},{Slot:2b,id:\"minecraft:bread\",Count:9b}]}",
                  "setblock 2 150 2 oak_sign{front_text:{messages:['\"from\"','\"1.20.4\"','\"\"','\"\"']}}", "summon wolf 3 150 3 {NoAI:1b,Tags:[old],PersistenceRequired:1b}", "save-all flush"):
            f.write(c + "\n")
            f.flush()
            time.sleep(2)
        until("Saved the game", 120)
        f.write("stop\n")
        f.flush()
        until("All dimensions are saved", 120)
    time.sleep(8)
    try:
        os.killpg(p.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    file = home / "Older.zip"
    with zipfile.ZipFile(file, "w", zipfile.ZIP_DEFLATED) as z:
        for q in sorted((home / "s" / "world").rglob("*")):
            if q.is_file() and q.name != "session.lock":
                if q.name == "level.dat":  # commands on, the test asks with them
                    raw = gzip.decompress(q.read_bytes())
                    assert raw.count(b"\x01\x00\x0dallowCommands\x00") == 1
                    z.writestr("Older/level.dat", gzip.compress(raw.replace(b"\x01\x00\x0dallowCommands\x00", b"\x01\x00\x0dallowCommands\x01")))
                    continue
                z.write(q, "Older/" + str(q.relative_to(home / "s" / "world")))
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
    rows = [w["text"] for w in g.state()["widgets"] if "world" in w["text"].lower() and "1.20.4" in w["text"]]
    P.check("older: it is in the list with its version", bool(rows), [w["text"] for w in g.state()["widgets"]][:12])
    row = next((w for w in g.state()["widgets"] if "1.20.4" in w["text"]), None)
    s = P.open_world_row(g, row["text"] if row else "world")
    g.shot("opened")
    yes = lambda c: more.passed(g, "/execute if " + c, 40)
    P.check("older: a sword keeps its enchantment, damage and name", yes("data block 0 150 2 Items[{id:'minecraft:diamond_sword'}].components.\"minecraft:enchantments\".levels.\"minecraft:sharpness\"")
            and yes("data block 0 150 2 {Items:[{id:'minecraft:diamond_sword',components:{\"minecraft:damage\":7}}]}") and yes("data block 0 150 2 Items[0].components.\"minecraft:custom_name\""), more.says(g, "/data get block 0 150 2 Items"))
    P.check("older: a potion and bread", yes("data block 0 150 2 {Items:[{id:'minecraft:potion',components:{\"minecraft:potion_contents\":{potion:'minecraft:swiftness'}}}]}") and yes("data block 0 150 2 {Items:[{id:'minecraft:bread',count:9}]}"))
    P.check("older: the sign", "1.20.4" in more.says(g, "/data get block 2 150 2 front_text.messages"))
    P.check("older: the wolf", yes("entity @e[type=wolf,tag=old]"))
    P.check("older: nothing complains", not more.bad_lines(since), more.bad_lines(since)[:5])
    P.leave(g)


def t_flicker(g):
    """Records what Chrome really shows while the world is busy, and counts black frames."""
    from PIL import Image
    g.menu()
    P.new_world(g, "Flicker")
    g.pg.wait_for_timeout(4000)
    x, y, z = more.flat(g, 6)
    ask(g, "/gamemode spectator")
    frames, black = [0], []
    cdp = g.pg.context.new_cdp_session(g.pg)

    def frame(e):
        frames[0] += 1
        data = base64.b64decode(e["data"])
        small = Image.open(io.BytesIO(data)).convert("L").resize((40, 24))
        if small.getextrema()[1] < 8:
            black.append(frames[0])
            if len(black) < 4:
                (P.OUT / f"flicker-black-{len(black)}.jpg").write_bytes(data)
        cdp.send("Page.screencastFrameAck", {"sessionId": e["sessionId"]})

    cdp.on("Page.screencastFrame", frame)
    cdp.send("Page.startScreencast", {"format": "jpeg", "quality": 40, "maxWidth": 320, "maxHeight": 200, "everyNthFrame": 1})
    for n in range(12):  # new land every few seconds, high up in the daylight
        g.command(f"/tp @s {x + (n + 1) * 700} 160 {z} {n * 30} 30")
        more.passed(g, "/execute if entity @s", 90)  # faster than the world can make land, and leaving takes many minutes
        g.pg.wait_for_timeout(3000)
    cdp.send("Page.stopScreencast")
    g.pg.wait_for_timeout(500)
    g.shot("end")
    P.check("flicker: Chrome was recorded", frames[0] > 100, f"{frames[0]} frames")
    P.check("flicker: no black frame", not black, f"{len(black)} of {frames[0]}: {black[:20]}")
    # Minecraft finishes and saves all the land that was started, before it closes a world. That is a lot here (B-614)
    g.move(P.W // 2, P.H // 2, steps=4)
    g.key("Escape")
    g.until("pause menu", lambda s: s["screen"] == "PauseScreen", 60)
    g.click("Save and Quit")
    start = time.time()
    g.until("the menu after a lot of new land", lambda s: "world" not in s and s["screen"] == "TitleScreen", 1500)
    P.check("flicker: the world closes", True, f"{time.time() - start:.0f} s for 12 places of new land")
    P.open_world(g, "Flicker")
    P.check("flicker: the world is back", more.passed(g, "/execute if entity @s", 90))
    P.leave(g)


TESTS = {"languages": t_languages, "flicker": t_flicker, **({"fresh": t_fresh, "older": t_older} if P.bot.PROTOCOL >= 766 else {})}
