"""Tests "mods" and "menumods": the mods menu, every mod, moving what is on the screen, and that all of it stays. The pictures are there to be looked at."""
import sys
from pathlib import Path

P = sys.modules["__main__"]
W, H = 1280, 720


def size(g):
    g.pg.set_viewport_size({"width": W, "height": H})
    g.pg.wait_for_timeout(1500)


GROUPS = {"PvP": ["Hitboxes", "Elytra Hitbox", "Crosshair Indicator", "Centered Crosshair", "Shield Status", "Reach", "Totem Pop", "Old Animations", "Hurt Cam"],
    "HUD": ["AppleSkin", "Armor", "Effect Timers", "CPS", "Keystrokes", "Inventory", "Totem Counter", "Coordinates", "Direction", "Clock", "FPS", "Ping"],
    "Visuals": ["Block Outline", "Enchant Glint", "No Shading", "Low Fire", "Fullbright", "Time and Weather"],
    "Utility": ["Toggle Sprint", "Toggle Sneak", "Zoom", "Freelook", "Emotes"] + (["Voice Chat"] if (Path(__file__).parents[2] / "versions/1.20.4/overlay/eaglercraftonline/mods/game/VoiceKeys.java").exists() else [])}


def saved(g):
    return {l.split("\t")[0]: l.split("\t")[1:] for l in g.pg.evaluate("localStorage.getItem('eaglercraftOnline.mods.v1') || ''").split("\n") if l}


def pick(g, name, switch=False):
    """Opens a mod in the menu, or flips its switch."""
    group = next(k for k, v in GROUPS.items() if name in v)
    g.click(group); g.pg.wait_for_timeout(200)
    s = g.state(); r = next(w for w in s["widgets"] if w["type"].endswith("Row") and w["text"] == name)
    g.aim(*g.point(s, r["x"] + (r["w"] - 15 if switch else 20), r["y"] + r["h"] / 2)); g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up(); g.pg.wait_for_timeout(200)


def t_mods(g):
    """Client mods: the menu opens, every mod is at its place, switches work, settings and places stay after a reload, everything draws."""
    import long as L

    def ask(g, *commands):
        """A command that is refused makes everything after it worthless, so it counts."""
        L.ask(g, *commands)
        bad = [c for c in g.state()["chat"] if "<--[HERE]" in c or "Unknown" in c or "Incorrect argument" in c]
        check("mods: the game took the commands", not bad, bad[:3])

    check = P.check
    g.menu()
    size(g)
    P.new_world(g, "Mods")  # a creative one: only there the commands below are allowed
    ask(g, "/gamerule doMobSpawning false", "/gamerule fallDamage false", "/forceload add -8 -8 24 24", "/tp @s 8 100 8"); g.pg.wait_for_timeout(15000)  # land that isn't there yet can't be filled: then he fell into the sea
    ask(g, "/gamerule doMobSpawning false", "/gamerule fallDamage false", "/time set midnight", "/tp @s 8 100 8 0 20", "/fill -7 98 -7 23 104 23 barrier outline", "/fill -6 98 -6 22 98 22 stone", "/fill -6 99 -6 22 103 22 air", "/tp @s 8 99 8 0 20", "/setblock 8 99 11 stone", "/item replace entity @s armor.chest with diamond_chestplate{Damage:400}",
        "/item replace entity @s armor.feet with iron_boots{Enchantments:[{id:unbreaking,lvl:1}]}", "/item replace entity @s weapon.offhand with shield", "/give @s diamond_sword{Enchantments:[{id:sharpness,lvl:5}]}", "/give @s cooked_beef 20", "/give @s totem_of_undying", "/give @s totem_of_undying",
        "/effect give @s hunger 5 130", "/effect give @s speed 300 1", "/effect give @s minecraft:strength 90", "/summon zombie 8 99 10 {NoAI:1b,Silent:1b,IsBaby:0b}", "/gamemode survival")  # survival last: there you fall and starve
    g.pg.wait_for_timeout(8500)
    items = " ".join(g.state()["world"]["items"])
    check("mods: everything for the pictures is there", all(i in items for i in ("diamond_sword", "cooked_beef", "totem_of_undying", "shield", "diamond_chestplate")), items)
    g.shot("before")
    g.key("ShiftRight")
    g.screen("ModsScreen", 20); g.pg.wait_for_timeout(500)
    for k, v in GROUPS.items():
        g.click(k); g.pg.wait_for_timeout(300); g.shot("menu-" + k.lower())
        have = [w["text"] for w in g.state()["widgets"] if w["type"].endswith("Row")]
        check("mods: " + k + " has its mods, in this order", have == v, have)
    was = saved(g)
    for m in ("Hitboxes", "Crosshair Indicator", "Centered Crosshair", "Shield Status", "Reach", "CPS", "Keystrokes", "Inventory", "Totem Counter", "Direction", "Clock", "Ping"): pick(g, m, True)
    pick(g, "Keystrokes"); g.shot("keystrokes"); pick(g, "AppleSkin"); g.shot("appleskin")
    g.click("Move HUD")
    g.screen("HudScreen", 10); g.pg.wait_for_timeout(400); g.shot("move")
    k = saved(g)["keystrokes"]; s = g.state(); sw, sh = W / s["scale"], H / s["scale"]
    x, y = g.point(s, 2 + 30, 2 + 0.3 * (sh - 4 - 80) + 30)
    g.aim(x, y); g.pg.mouse.down(); g.pg.wait_for_timeout(80)
    for i in range(1, 11): g.move(x + (W - 60 - x) * i / 10, y); g.pg.wait_for_timeout(40)
    g.shot("drag"); g.pg.mouse.up(); g.pg.wait_for_timeout(300); g.shot("dragged")
    g.click("Done"); g.screen("ModsScreen", 10)
    now = saved(g)["keystrokes"]
    check("mods: dragged to the right edge", "x=1.0" in now and "x=0.0" in k, [k, now])
    pick(g, "Coordinates"); g.click("Whole Numbers"); g.click("Color"); g.click("Color"); g.shot("edited")
    for m in ("Fullbright", "Block Outline", "Time and Weather"): pick(g, m, True)
    g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(1500)
    check("mods: a setting is saved", "whole=1" in saved(g)["coordinates"], saved(g)["coordinates"])
    g.pg.keyboard.down("w"); g.pg.keyboard.down("a"); g.pg.wait_for_timeout(300); g.shot("playing"); g.pg.keyboard.up("w"); g.pg.keyboard.up("a")
    ask(g, "/tp @s 8 99 8 0 5"); g.pg.wait_for_timeout(600); g.shot("zombie")
    for _ in range(3): g.pg.mouse.down(); g.pg.mouse.up(); g.pg.wait_for_timeout(700)
    g.shot("hit")
    g.pg.keyboard.press("2"); g.pg.wait_for_timeout(500)
    for i in range(3): g.pg.wait_for_timeout(350); g.shot(f"food{i}")
    g.pg.keyboard.down("AltLeft"); g.pg.wait_for_timeout(300); g.pg.mouse.move(900, 400, steps=5); g.pg.wait_for_timeout(300); g.shot("freelook-off"); g.pg.keyboard.up("AltLeft")
    g.key("ShiftRight"); g.screen("ModsScreen", 10); pick(g, "Freelook", True); pick(g, "Toggle Sneak", True); g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(500)
    a = g.state(); g.pg.keyboard.down("AltLeft"); g.pg.wait_for_timeout(300)
    for i in range(20): g.pg.mouse.move(640 + i * 12, 360 + i); g.pg.wait_for_timeout(20)
    g.pg.wait_for_timeout(300); g.shot("freelook"); b = g.state(); g.pg.keyboard.up("AltLeft"); g.pg.wait_for_timeout(300); c = g.state()
    check("mods: freelook doesn't turn the player", abs(a["world"]["yaw"] - b["world"]["yaw"]) < 0.01 and abs(a["world"]["yaw"] - c["world"]["yaw"]) < 0.01, [a["world"]["yaw"], b["world"]["yaw"], c["world"]["yaw"]])
    g.shot("freelook-after")
    g.pg.keyboard.press("ShiftLeft", delay=120); g.pg.wait_for_timeout(600); g.shot("sneaking"); g.pg.keyboard.press("ShiftLeft", delay=120); g.pg.wait_for_timeout(400)
    # a key: changed in the mods menu, and it is the same one in Minecraft's own Controls
    g.key("Escape"); g.click("Options..."); g.click("Controls..." if P.bot.PROTOCOL >= 757 else "Accessibility Settings..."); g.pg.wait_for_timeout(300)  # where they are before 1.18
    t = [w["text"] for w in g.state()["widgets"]]
    check("mods: Minecraft's own two options show the same", any(x.startswith("Sneak") and "Toggle" in x for x in t) and any(x.startswith("Sprint") and "Toggle" in x for x in t), t)
    g.click("Sneak"); g.pg.wait_for_timeout(300); check("mods: and change it", saved(g)["sneak"][0] == "0", saved(g)["sneak"]); g.click("Sneak"); g.pg.wait_for_timeout(300)
    for _ in range(4):
        if g.state()["screen"] == "": break
        g.key("Escape"); g.pg.wait_for_timeout(300)
    # zoom, the wheel, and nothing else happens with it
    was = g.state()["world"]["slot"]; g.pg.keyboard.down("c"); g.pg.wait_for_timeout(700); g.shot("zoom"); g.pg.mouse.wheel(0, -120); g.pg.wait_for_timeout(700); g.shot("zoom-more"); g.pg.keyboard.up("c"); g.pg.wait_for_timeout(700); g.shot("zoom-after")
    check("mods: the wheel doesn't change the slot while it zooms", g.state()["world"]["slot"] == was, [was, g.state()["world"]["slot"]])
    # everything that changes the world's look, one after the other. The sword in the hand, and a block of stone to look at
    ask(g, "/tp @s 8 99 8 0 25"); g.pg.keyboard.press("1"); g.pg.wait_for_timeout(1200); g.shot("look-before")
    import numpy
    from PIL import Image
    part = lambda x0, y0, x1, y1: numpy.asarray(Image.open(sorted(P.OUT.glob("mods*-*.png"), key=lambda f: f.stat().st_mtime)[-1]).convert("RGB")).astype(float)[y0:y1, x0:x1]
    stone = lambda: part(580, 310, 700, 400)  # the side of the block
    was = {"stone": stone()}
    for m in ("Enchant Glint", "No Shading", "Old Animations", "Totem Pop", "Hurt Cam", "Low Fire", "Elytra Hitbox"):
        g.key("ShiftRight"); g.screen("ModsScreen", 10); pick(g, m, True); g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(900); g.shot("with-" + m.split()[-1].lower())
        if m == "No Shading": check("mods: No Shading changes the land", abs(stone() - was["stone"]).mean() > 1.5, abs(stone() - was["stone"]).mean())
        if m == "Enchant Glint":  # white and all of it, so that it can be seen
            g.key("ShiftRight"); g.screen("ModsScreen", 10); pick(g, "Enchant Glint"); g.click("Color"); s = g.state()
            w = next(w for w in s["widgets"] if w["text"].startswith("Strength")); x, y = g.point(s, w["x"] + w["w"] - 3, w["y"] + w["h"] - 4)
            g.aim(x, y); g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up(); g.pg.wait_for_timeout(200); g.shot("glint-settings"); g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(600); g.shot("glint-white")
            check("mods: the glint's color and strength", saved(g)["glint"][1:3] == ["color=0", "much=100.0"], saved(g)["glint"])
    ask(g, "/time set noon", "/item replace entity @s weapon.offhand with shield"); g.pg.keyboard.press("1"); g.pg.wait_for_timeout(900)
    g.pg.mouse.down(button="right"); g.pg.wait_for_timeout(500); g.shot("sword-blocks"); g.key("F5"); g.key("F5"); g.pg.wait_for_timeout(400); g.shot("sword-blocks-front"); g.key("F5"); g.pg.mouse.up(button="right")
    ask(g, "/item replace entity @s weapon.offhand with totem_of_undying", "/gamemode survival"); g.command("/damage @s 200 minecraft:fall")
    for i in range(5): g.shot("totem")
    ask(g, "/effect give @s minecraft:fire_resistance 20", "/setblock 8 99 8 fire"); g.pg.wait_for_timeout(500); g.shot("fire"); ask(g, "/setblock 8 99 8 air", "/gamemode creative")
    g.key("ShiftRight"); g.screen("ModsScreen", 10); pick(g, "Fullbright"); g.click("On/Off Key"); g.pg.wait_for_timeout(200); g.shot("key-asking"); g.pg.keyboard.press("k", delay=60); g.pg.wait_for_timeout(300)
    key = lambda: any(w["text"].upper() == "ON/OFF KEY: K" for w in g.state()["widgets"])
    for i in range(20):  # a slow picture shows it a moment later
        if key(): break
        g.pg.wait_for_timeout(250)
    check("mods: the key shows in the menu", key(), [w["text"] for w in g.state()["widgets"] if "Key" in w["text"]])
    g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(300); was = saved(g)["fullbright"][0]; g.pg.keyboard.press("k", delay=80); g.pg.wait_for_timeout(500); g.shot("key-pressed")
    check("mods: the key turns it on and off in the game", saved(g)["fullbright"][0] != was, [was, saved(g)["fullbright"]])
    g.key("Escape"); g.click("Options..."); g.click("Controls..."); P.bot.PROTOCOL >= 757 and g.click("Key Binds..."); g.pg.wait_for_timeout(500); g.pg.mouse.move(640, 400)
    for _ in range(40): g.pg.mouse.wheel(0, 120); g.pg.wait_for_timeout(40)
    g.pg.wait_for_timeout(600); g.shot("controls")
    for _ in range(4):
        if g.state()["screen"] == "": break
        g.key("Escape"); g.pg.wait_for_timeout(300)
    g.key("e"); g.pg.wait_for_timeout(700)
    s = g.state(); g.shot("inventory"); g.key("Escape")
    onoff = lambda: {k: v[0] for k, v in saved(g).items()}
    P.leave(g)
    g.reload(); g.menu(); size(g)
    check("mods: everything is still set in a new page", saved(g)["keystrokes"][0] == "1" and "x=1.0" in saved(g)["keystrokes"] and saved(g)["sky"][0] == "1" and saved(g)["sneak"][0] == "1", onoff())
    check("mods: no mod had a problem", "has a problem" not in (P.OUT / "console.txt").read_text(errors="replace"))


def t_menumods(g):
    """Everything about the mods from the main menu, where there is no world and no player: every mod on, every mod's settings, moving each one, small windows."""
    check = P.check
    ids = "hitboxes elytrabox crosshair centered shield reach totempop oldanimations noshake appleskin armor effects cps keystrokes inventory totems coordinates direction clock fps ping outline glint lowfire fullbright sky sprint sneak zoom freelook".split()
    g.menu()
    size(g)
    for biome in (0, 1):
        g.pg.evaluate("s => localStorage.setItem('eaglercraftOnline.mods.v1', s)", "".join(f"{i}\t1" + ("\tbiome=1\twhole=1" if i == "coordinates" and biome else "") + ("\tback=1" if biome else "") + "\n" for i in ids))
        g.reload(); g.menu(); size(g); g.pg.wait_for_timeout(1000)
        g.pg.keyboard.press("ShiftRight"); g.screen("ModsScreen", 15); g.pg.wait_for_timeout(400); g.shot("list")
        for k, v in GROUPS.items():
            for m in v:
                pick(g, m)
                if m in ("Armor", "AppleSkin", "Inventory", "Shield Status", "Enchant Glint", "Zoom") and not biome: g.shot("edit-" + m.split()[-1].lower())
        check(f"menumods: every mod's settings open ({biome})", g.state()["screen"] == "ModsScreen", g.state()["screen"])
        g.click("Move HUD"); g.screen("HudScreen", 10); g.pg.wait_for_timeout(600); g.shot("move")
        for i in range(0, 41):  # over everything
            for y in (60, 200, 330, 470, 600, 700): g.pg.mouse.move(8 + i * 31, y)
            g.pg.wait_for_timeout(20)
        for x, y in ((40, 12), (60, 40), (1240, 560), (60, 270), (1230, 710), (1200, 40)):
            g.pg.mouse.move(x, y); g.pg.mouse.down(); g.pg.mouse.move(x + (150 if x < 600 else -150), min(650, y + 90), steps=6); g.pg.mouse.up(); g.pg.wait_for_timeout(80)
        g.shot("moved"); check(f"menumods: moving things without a world ({biome})", g.state()["screen"] == "HudScreen", g.state()["screen"])
        g.click("Reset"); g.pg.wait_for_timeout(200); g.click("Done"); g.screen("ModsScreen", 10); g.pg.wait_for_timeout(300)
        if biome:
            for w, h in ((1920, 950), (854, 480), (640, 400)):
                g.pg.set_viewport_size({"width": w, "height": h}); g.pg.wait_for_timeout(1500); g.shot(f"list-{w}")
            g.pg.set_viewport_size({"width": 1280, "height": 720}); g.pg.wait_for_timeout(1500)
        g.click("Done"); g.screen("TitleScreen", 10)
        check("menumods: no mod had a problem", "has a problem" not in (P.OUT / "console.txt").read_text(errors="replace"))


TESTS = {"mods": t_mods, "menumods": t_menumods}
