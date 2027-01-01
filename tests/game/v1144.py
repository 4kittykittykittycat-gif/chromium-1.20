"""What is different in 1.14.4: making a world goes through the screens of its own world storage."""
import sys

P = sys.modules["__main__"]


def new_world(g, name, creative=True, seed=""):
    if g.state()["screen"] == "TitleScreen":
        g.click("Singleplayer")
    for step in range(12):
        g.pg.wait_for_timeout(2500)
        s = g.state()
        print("SCREEN", s["screen"], [w["text"] for w in s["widgets"]], flush=True)
        g.shot("way")
        if s["screen"] == "CreateWorldScreen":
            break
        t = [w["text"] for w in s["widgets"]]
        for want in ("Create New World", "Create New", "Singleplayer", "Continue", "Yes", "Proceed"):
            if any(want == x for x in t):
                g.click(want)
                break
    g.click("New World", "EditBox")
    g.pg.keyboard.press("Control+a")
    g.pg.keyboard.type(name, delay=20)
    if creative:
        g.click("Game Mode")
        g.click("Game Mode")
    if seed:
        g.click("More World Options")
        g.pg.wait_for_timeout(500)
        g.click("", "EditBox")
        g.pg.keyboard.type(seed, delay=20)
        g.shot("seed")
        g.click("Done")
        g.pg.wait_for_timeout(300)
    g.click("Create New World", "Button")
    P.enter(g)


def t_again(g):
    """A world is the same after Save and Quit: also in a new page, and the player stands where he stood."""
    from long import ask
    check = P.check
    g.menu()
    new_world(g, "Keep me")
    ask(g, "/gamemode creative", "/time set noon", "/tp @s 8 100 8 0 60", "/fill 4 98 4 12 98 12 stone", "/setblock 8 99 10 diamond_block", "/give @s emerald 7")
    g.pg.wait_for_timeout(3000)
    was = g.state()["world"]; g.shot("before")
    P.leave(g)
    for turn in ("same page", "new page"):
        if turn == "new page":
            g.reload(); g.menu()
        g.click("Singleplayer")
        s = g.until("the list", lambda s: s["screen"] == "SelectWorldScreen" and any("WorldSelectionList$Entry" in w["type"] for w in s["widgets"]), 60)
        rows = [w for w in s["widgets"] if "WorldSelectionList$Entry" in w["type"]]
        check(f"again ({turn}): the world is in the list", len(rows) == 1, [w["text"] for w in rows])
        x, y = g.point(s, rows[0]["x"] + 60, rows[0]["y"] + 15)
        g.aim(x, y); g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up(); g.pg.wait_for_timeout(600)
        g.click("Play Selected World")
        P.enter(g)
        g.pg.wait_for_timeout(4000)
        now = g.state()["world"]; g.shot("after")
        check(f"again ({turn}): same place, same things", abs(now["x"] - was["x"]) < 0.1 and abs(now["y"] - was["y"]) < 0.5 and any(i == "emerald 7" for i in now["items"]), [now["x"], now["y"], now["z"], now["items"][:3]])
        ask(g, "/tp @s 8 99 8 0 20")  # leaving moved the mouse, and with it the camera
        g.pg.wait_for_timeout(1500)
        check(f"again ({turn}): the placed block is there", g.state()["world"]["hit"].startswith("diamond_block"), g.state()["world"]["hit"])
        P.leave(g)


def t_mods(g):
    """Client mods: the screen opens, switches work, settings and places stay after a reload, everything draws."""
    from long import ask
    check = P.check
    saved = lambda: {l.split("\t")[0]: l.split("\t")[1:] for l in g.pg.evaluate("localStorage.getItem('eaglercraftOnline.mods.v1') || ''").split("\n") if l}
    g.menu()
    new_world(g, "Mods")
    ask(g, "/gamemode creative", "/time set midnight", "/tp @s 8 100 8 0 20", "/fill 4 98 4 12 98 12 stone", "/setblock 8 99 11 stone", "/replaceitem entity @s armor.chest diamond_chestplate{Damage:400}",
        "/replaceitem entity @s armor.feet iron_boots", "/give @s diamond_sword", "/effect give @s speed 300 1", "/effect give @s minecraft:strength 90")
    g.shot("before")
    g.key("ShiftRight")
    s = g.screen("ModsScreen", 20)
    g.pg.wait_for_timeout(500); g.shot("mods")
    check("mods: all are there", len([w for w in s["widgets"] if w["type"].endswith("Card")]) >= 8, [w["text"] for w in s["widgets"]])
    for m in ("Keystrokes", "CPS", "Ping", "Armor", "Potion Effects", "Direction", "Clock"):
        for _ in range(6):
            if any(w["text"] == m for w in g.state()["widgets"]): break
            g.pg.mouse.wheel(0, 120); g.pg.wait_for_timeout(200)
        g.click(m, "Card")
    g.shot("on")
    g.pg.mouse.wheel(0, -1200); g.pg.wait_for_timeout(400)
    g.click("Move Things Around")
    g.screen("HudScreen", 10); g.pg.wait_for_timeout(400); g.shot("move")
    # drags the keystrokes to the right edge
    k = saved()["keystrokes"]; s = g.state(); sw, sh = P.W / s["scale"], P.H / s["scale"]
    x, y = g.point(s, 2 + 30, 2 + 0.45 * (sh - 4 - 80) + 30)
    g.aim(x, y); g.pg.mouse.down(); g.pg.wait_for_timeout(80)
    for i in range(1, 11): g.move(x + (P.W - 60 - x) * i / 10, y); g.pg.wait_for_timeout(40)
    g.shot("drag"); g.pg.mouse.up(); g.pg.wait_for_timeout(300)
    g.click("Done"); g.screen("ModsScreen", 10)
    now = saved()["keystrokes"]
    check("mods: dragged to the right edge", "x=1.0" in now and "x=0.0" in k, [k, now])
    def edit(name):
        for _ in range(8):
            l = [w for w in g.state()["widgets"] if w["type"].endswith("Card") and w["text"] == name]
            if l: break
            g.pg.mouse.wheel(0, 120); g.pg.wait_for_timeout(200)
        s = g.state(); c = next(w for w in s["widgets"] if w["text"] == name); e = next(w for w in s["widgets"] if w["text"] == "Edit" and c["x"] < w["x"] < c["x"] + c["w"] and c["y"] <= w["y"] < c["y"] + c["h"])
        g.aim(*g.point(s, e["x"] + 15, e["y"] + 7)); g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up(); g.screen("ModScreen", 10); g.pg.wait_for_timeout(300)
    edit("Coordinates"); g.shot("edit")
    g.click("Whole Numbers"); g.click("Color"); g.click("Color"); g.shot("edited"); g.click("Done"); g.screen("ModsScreen", 10)
    check("mods: a setting is saved", "whole=1" in saved()["coordinates"], saved()["coordinates"])
    for m in ("Fullbright", "Block Outline", "Time and Weather"):
        for _ in range(8):
            if any(w["text"] == m for w in g.state()["widgets"]): break
            g.pg.mouse.wheel(0, 120); g.pg.wait_for_timeout(200)
        g.click(m, "Card")
    g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(1500)
    g.pg.keyboard.down("w"); g.pg.keyboard.down("a"); g.pg.wait_for_timeout(300); g.shot("playing"); g.pg.keyboard.up("w"); g.pg.keyboard.up("a")
    for _ in range(5): g.pg.mouse.down(); g.pg.mouse.up(); g.pg.wait_for_timeout(60)
    g.shot("clicked")
    P.leave(g)
    g.reload(); g.menu()
    check("mods: everything is still set in a new page", saved()["keystrokes"][0] == "1" and "x=1.0" in saved()["keystrokes"] and saved()["sky"][0] == "1", saved())


TESTS = {"again": t_again, "mods": t_mods}
