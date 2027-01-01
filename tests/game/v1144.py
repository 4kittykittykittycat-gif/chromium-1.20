"""What is different in 1.14.4: making a world goes through the screens of its own world storage."""
import json, sys, time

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
    ask(g, "/gamemode creative", "/time set noon", "/tp @s 8 100 8 0 60", "/fill 4 98 4 12 98 12 stone", "/tp @s 8 100 8 0 60", "/setblock 8 99 10 diamond_block", "/give @s emerald 7")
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


GROUPS = {"PvP": ["Hitboxes", "Elytra Hitbox", "Crosshair Indicator", "Centered Crosshair", "Shield Status", "Reach", "Totem Pop", "Old Animations", "Hurt Cam"],
    "HUD": ["AppleSkin", "Armor", "Effect Timers", "CPS", "Keystrokes", "Inventory", "Totem Counter", "Coordinates", "Direction", "Clock", "FPS", "Ping"],
    "Visuals": ["Block Outline", "Enchant Glint", "No Shading", "Low Fire", "Fullbright", "Time and Weather"],
    "Utility": ["Toggle Sprint", "Toggle Sneak", "Zoom", "Freelook", "Emotes", "Voice Chat"]}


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
    from long import ask
    check = P.check
    g.menu()
    new_world(g, "Mods")
    ask(g, "/gamemode survival", "/time set midnight", "/tp @s 8 100 8 0 20", "/fill 4 98 4 12 98 12 stone", "/setblock 8 99 11 stone", "/replaceitem entity @s armor.chest diamond_chestplate{Damage:400}",
        "/replaceitem entity @s armor.feet iron_boots{Enchantments:[{id:unbreaking,lvl:1}]}", "/replaceitem entity @s weapon.offhand shield", "/give @s diamond_sword{Enchantments:[{id:sharpness,lvl:5}]}", "/give @s cooked_beef 20", "/give @s totem_of_undying", "/give @s totem_of_undying",
        "/effect give @s hunger 5 130", "/effect give @s speed 300 1", "/effect give @s minecraft:strength 90", "/summon zombie 8 99 10 {NoAI:1b,Silent:1b,IsBaby:0b}")
    g.pg.wait_for_timeout(8500)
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
    k = saved(g)["keystrokes"]; s = g.state(); sw, sh = P.W / s["scale"], P.H / s["scale"]
    x, y = g.point(s, 2 + 30, 2 + 0.3 * (sh - 4 - 80) + 30)
    g.aim(x, y); g.pg.mouse.down(); g.pg.wait_for_timeout(80)
    for i in range(1, 11): g.move(x + (P.W - 60 - x) * i / 10, y); g.pg.wait_for_timeout(40)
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
    g.key("ShiftRight"); g.screen("ModsScreen", 10); pick(g, "Fullbright"); g.click("On/Off Key"); g.pg.wait_for_timeout(200); g.shot("key-asking"); g.pg.keyboard.press("k", delay=60); g.pg.wait_for_timeout(300)
    check("mods: the key shows in the menu", any(w["text"].upper() == "ON/OFF KEY: K" for w in g.state()["widgets"]), [w["text"] for w in g.state()["widgets"] if "Key" in w["text"]])
    g.click("Done"); g.screen("", 10); g.pg.wait_for_timeout(300); was = saved(g)["fullbright"][0]; g.pg.keyboard.press("k", delay=80); g.pg.wait_for_timeout(500); g.shot("key-pressed")
    check("mods: the key turns it on and off in the game", saved(g)["fullbright"][0] != was, [was, saved(g)["fullbright"]])
    g.key("Escape"); g.click("Options..."); g.click("Controls..."); g.pg.wait_for_timeout(500); g.pg.mouse.move(640, 400)
    for _ in range(40): g.pg.mouse.wheel(0, 120); g.pg.wait_for_timeout(40)
    g.pg.wait_for_timeout(600); g.shot("controls")
    for _ in range(4):
        if g.state()["screen"] == "": break
        g.key("Escape"); g.pg.wait_for_timeout(300)
    g.key("e"); g.pg.wait_for_timeout(700)
    s = g.state(); g.shot("inventory"); g.key("Escape")
    onoff = lambda: {k: v[0] for k, v in saved(g).items()}
    P.leave(g)
    g.reload(); g.menu()
    check("mods: everything is still set in a new page", saved(g)["keystrokes"][0] == "1" and "x=1.0" in saved(g)["keystrokes"] and saved(g)["sky"][0] == "1" and saved(g)["sneak"][0] == "1", onoff())
    check("mods: no mod had a problem", "has a problem" not in (P.OUT / "console.txt").read_text(errors="replace"))


def t_menumods(g):
    """Everything about the mods from the main menu, where there is no world and no player: every mod on, every mod's settings, moving each one, small windows."""
    check = P.check
    ids = "hitboxes elytrabox crosshair centered shield reach totempop oldanimations noshake appleskin armor effects cps keystrokes inventory totems coordinates direction clock fps ping outline glint lowfire fullbright sky sprint sneak zoom freelook".split()
    g.menu()
    for biome in (0, 1):
        g.pg.evaluate("s => localStorage.setItem('eaglercraftOnline.mods.v1', s)", "".join(f"{i}\t1" + ("\tbiome=1\twhole=1" if i == "coordinates" and biome else "") + ("\tback=1" if biome else "") + "\n" for i in ids))
        g.reload(); g.menu(); g.pg.wait_for_timeout(1000)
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


WATCH = """(() => { const p = WebGL2RenderingContext.prototype, blit = p.blitFramebuffer; p.blitFramebuffer = function (...a) { blit.apply(this, a); if (window.__watch && !this.getParameter(this.DRAW_FRAMEBUFFER_BINDING)) window.__see(); };
  for (const n of ['drawElements', 'drawArrays']) { const f = p[n]; p[n] = function (...a) { f.apply(this, a); if (window.__watch && !this.getParameter(this.DRAW_FRAMEBUFFER_BINDING)) window.__see(); }; } })()"""


def resize(g, name):
    """Every frame while the window changes its size, as it was shown (read back right after the game drew it): none is cut off, stretched or dark."""
    check = P.check
    def grab(): return g.pg.evaluate("""async () => { const c = document.querySelector('canvas'), b = c.parentElement, out = []; let last = '';
        const see = () => { const k = c.width + 'x' + c.height; const t = document.createElement('canvas'); t.width = 96; t.height = 54; const x = t.getContext('2d'); x.drawImage(c, 0, 0, 96, 54); const d = x.getImageData(0, 0, 96, 54).data;
            let dark = 0; for (let i = 0; i < d.length; i += 4) if (d[i] + d[i + 1] + d[i + 2] < 24) dark++; out.push([k, +(dark / 5184).toFixed(3), t.toDataURL('image/png')]); };
        const p = HTMLCanvasElement.prototype, W = Object.getOwnPropertyDescriptor(p, 'width'); window.__see = see;
        window.__watch = true; b.style.position = 'absolute';
        for (let i = 0; i < 24; i++) { b.style.width = (1280 - (i < 12 ? i : 24 - i) * 40) + 'px'; b.style.height = (720 - (i < 12 ? i : 24 - i) * 22) + 'px'; await new Promise(r => setTimeout(r, 120)); }
        window.__watch = false; b.style.width = b.style.height = '100%'; return out; }""")
    frames = grab()
    import base64, io
    from PIL import Image
    im = [Image.open(io.BytesIO(base64.b64decode(f[2].split(",")[1]))).convert("RGB") for f in frames]
    sheet = Image.new("RGB", (12 * 98, (len(im) + 11) // 12 * 56))
    for i, a in enumerate(im[:240]): sheet.paste(a, (i % 12 * 98, i // 12 * 56))
    sheet.save(P.OUT / f"{name}-resize-frames.png")
    sizes = []; bad = []
    for i, f in enumerate(frames):
        if f[0] not in sizes: sizes.append(f[0])
    dark = [f[1] for f in frames]; usual = sorted(dark)[len(dark) // 2]
    check(f"{name}: no dark frame while the window changes", len(sizes) > 8 and max(dark) < usual + .06, [len(frames), len(sizes), usual, sorted(dark)[-5:]])
    # a cut off frame doesn't look like the ones around it at the same size
    odd = []
    for i in range(1, len(im) - 1):
        if frames[i][0] == frames[i + 1][0] != frames[i - 1][0]:  # the first one at a new size against the next one
            a, b = im[i].tobytes(), im[i + 1].tobytes(); d = sum(abs(x - y) for x, y in zip(a, b)) / len(a); odd.append(round(d, 1))
    check(f"{name}: the first frame at a new size is like the next one", odd and max(odd) < 6, odd)


def t_resize(g):
    g.ctx.add_init_script(WATCH); g.menu(); g.reload(); g.menu(); g.pg.wait_for_timeout(2000); resize(g, "resize")


def t_menu(g):
    """You in the main menu with everything you wear, at every window size, drag to turn, no flash while resizing, and the same after every reload."""
    import look
    check = P.check
    O, F = (230, 130, 30, 255), (222, 170, 135, 255)
    HATS = ["crown", "santa", "beanie", "party", "cat", "headphones", "flowers", "halo", "tophat", "wizard", "bunny"]
    s64 = look.sleeves(look.skin(O, F, True))  # made for thin arms, with sleeves in another color
    mine = {"type": "eo:account", "account": {"kind": "default", "name": "LookTester", "uuid": ""}, "skin": s64, "model": "slim", "cape": "vip_gold", "hat": "crown", "crown": True,
            "capes": [{"id": "ember", "name": "Ember"}, {"id": "vip_gold", "name": "Gold"}], "edit": "name skin cape"}
    g.ctx.add_init_script(look.LAUNCHER.replace("WEAR", json.dumps(mine)))
    g.ctx.route("https://eaglercraft.online/**", lambda r: r.fulfill(json={"ok": True, "players": {}, "here": [], "realms": [], "servers": []}, headers={"Access-Control-Allow-Origin": "*"}))
    g.ctx.add_init_script(WATCH)
    g.reload(); g.menu(); g.pg.wait_for_timeout(2500)
    me = lambda: g.state()["me"]
    m = me(); check("menu: you stand there with skin, hat and cape", m["tall"] > 50 and "look/" in m["skin"] and "look/" in m["cape"], m)
    g.shot("720")
    for w, h in ((1920, 1080), (1366, 768), (854, 480), (640, 480), (500, 700), (360, 640), (2560, 1080), (1000, 300)):
        g.pg.set_viewport_size({"width": w, "height": h}); g.pg.wait_for_timeout(900)
        s = g.state(); m = s["me"]; sw, sh = w / s["scale"], h / s["scale"]
        b = [x for x in s["widgets"] if x["type"] != "MenuPlayer"]; right = max(x["x"] + x["w"] for x in b); line = max(x["y"] + x["h"] for x in b)
        fits = m["tall"] == 0 and sw - right < 60 or m["tall"] > 0 and m["x"] - m["tall"] * .3 >= right and m["x"] + m["tall"] * .3 <= sw and m["feet"] == line and m["feet"] <= sh - 12 and m["feet"] - m["tall"] * (1 + m["over"]) >= 4
        check(f"menu: {w}x{h} next to the buttons, on their line", fits, [m, sw, sh, right, line]); g.shot(f"{w}x{h}")
    g.pg.set_viewport_size({"width": 1280, "height": 720}); g.pg.wait_for_timeout(900)
    # only dragging turns
    s = g.state(); k = s["scale"]; m = s["me"]; x, y = m["x"] * k, (m["feet"] - m["tall"] / 2) * k; was = m["yaw"]
    for i in range(12): g.pg.mouse.move(x - 60 + i * 30, y); g.pg.wait_for_timeout(30)
    g.pg.wait_for_timeout(400); check("menu: moving the mouse doesn't turn you", abs(me()["yaw"] - was) < .01, [was, me()["yaw"]])
    g.pg.mouse.move(x, y); g.pg.mouse.down(); g.pg.mouse.up(); g.pg.wait_for_timeout(400)
    check("menu: a click doesn't either", abs(me()["yaw"] - was) < .01 and g.state()["screen"] == "TitleScreen", me())
    g.pg.mouse.down()
    for i in range(1, 21): g.pg.mouse.move(x + i * 10, y); g.pg.wait_for_timeout(30)
    g.pg.mouse.up(); g.pg.wait_for_timeout(700); t = me()["yaw"] - was
    check("menu: dragging 200 pixels turns you, and not too much", 40 < abs(t) < 200, t); g.shot("turned")
    def turn(to):
        d = (to - me()["yaw"]) * 200 / t; g.pg.mouse.move(x, y); g.pg.mouse.down()
        for i in range(1, 21): g.pg.mouse.move(x + d * i / 20, y); g.pg.wait_for_timeout(20)
        g.pg.mouse.up(); g.pg.wait_for_timeout(800)
    turn(180); g.shot("from-behind"); turn(-20)
    # every hat
    for n in HATS:
        g.pg.evaluate("n => { window.__wear.hat = n; window.__wear.crown = n === 'crown'; window.__tell(); }", n); g.pg.wait_for_timeout(1700)
        m = me(); check(f"menu: {n}", m["hat"] == ("" if n == "crown" else n) and "look/" in m["skin"], m); g.shot("hat-" + n)
    g.pg.evaluate("() => { window.__wear.hat = ''; window.__wear.crown = false; window.__tell(); }"); g.pg.wait_for_timeout(1700); g.shot("hat-none"); check("menu: no hat", me()["hat"] == "", me())
    g.pg.evaluate("() => { window.__wear.hat = 'santa'; window.__tell(); }"); g.pg.wait_for_timeout(1500)
    # Edit Profile: the same character, big arms, a click asks nothing, dragging turns
    g.click("Edit Profile"); g.until("Edit Profile", lambda s: s["screen"] == "EaglerProfileScreen", 30); g.pg.wait_for_timeout(1500); g.shot("profile")
    s = g.state(); x, y = g.point(s, 1280 / s["scale"] / 2 - 80, 720 / s["scale"] / 6 + 70)
    g.aim(x, y); g.pg.mouse.down(); g.pg.mouse.up(); g.pg.wait_for_timeout(500); g.shot("profile-clicked")
    g.pg.mouse.down()
    for i in range(1, 16): g.pg.mouse.move(x - i * 10, y); g.pg.wait_for_timeout(30)
    g.pg.mouse.up(); g.pg.wait_for_timeout(600); g.shot("profile-turned")
    for w, h in ((900, 500), (1500, 900)):
        g.pg.set_viewport_size({"width": w, "height": h}); g.pg.wait_for_timeout(700); g.shot(f"profile-{w}")
    g.pg.set_viewport_size({"width": 1280, "height": 720}); g.pg.wait_for_timeout(600)
    g.click("Capes"); g.until("Capes", lambda s: s["screen"] == "EaglerCapeScreen", 30); g.pg.wait_for_timeout(1200); g.shot("capes")
    g.click("Done"); g.pg.wait_for_timeout(500); g.click("Done"); g.pg.wait_for_timeout(800)
    if P.bot.PROTOCOL == 498: g.pg.keyboard.press("ShiftRight"); g.screen("ModsScreen", 10); g.pg.wait_for_timeout(500); g.shot("mods"); g.click("Done"); g.pg.wait_for_timeout(500)
    # every frame while the window changes its size, as it was shown: read back right after the game drew it
    resize(g, "menu")
    g.ctx.add_init_script("""(() => { let [lose, late] = JSON.parse(sessionStorage.late || '[0,0]'); const t = window.__tell; window.__tell = () => { if (lose-- > 0) return; setTimeout(t, late); }; window.__wear.hat = 'santa'; window.__wear.crown = false; })()""")
    # many starts: always the same look. The answer comes early, late, or the first ones get lost
    for i, late in enumerate((0, 0, 5, 30, 100, 400, 1500, 0, 50, 0, 3000, 0)):
        lose = 2 if i in (4, 7) else 0
        g.pg.evaluate("""([lose, late, forget]) => { sessionStorage.late = JSON.stringify([lose, late]); if (forget) localStorage.removeItem('chromium.look.mine.v1'); }""", [lose, late, i % 2])
        g.reload(); g.menu(); end = time.time() + 12
        while time.time() < end and not (me()["hat"] == "santa" and "look/" in me()["cape"]): g.pg.wait_for_timeout(250)
        m = me(); check(f"menu: start {i + 1}, answer after {late} ms{', two lost' if lose else ''}", m["hat"] == "santa" and "look/" in m["cape"] and "look/" in m["skin"], m)
    g.shot("after-12-starts")


TESTS = {"again": t_again, "mods": t_mods, "menumods": t_menumods, "menu": t_menu, "resize": t_resize} if P.bot.PROTOCOL == 498 else {"wardrobe": t_menu, "resize": t_resize}


def t_jump(g):
    """Every press of Space while sprinting is a jump, however the sprint started: key held, W twice, or the mod."""
    from long import ask
    g.menu(); new_world(g, "Jump")
    ask(g, "/gamemode creative", "/difficulty peaceful", "/time set noon", "/tp @s 8 150 36 0 0"); g.pg.wait_for_timeout(6000)
    ask(g, "/fill 4 148 4 12 148 40 stone", "/fill 4 148 40 12 148 76 stone", "/tp @s 8 149 8 0 60"); g.pg.wait_for_timeout(1500); g.shot("way"); P.check("jump: a place to run", g.state()["world"]["onGround"], g.state()["world"]["y"])
    ask(g, "/gamemode survival", "/effect give @s saturation 999 5")
    k = g.pg.keyboard
    g.pg.evaluate("""() => { const look = () => { if (!window.__rec) return; window.__eoTest = 1; }; window.__ys = []; }""")
    def run(name, start, stop, hold):
        ask(g, "/tp @s 8 149 8 0 0"); g.pg.wait_for_timeout(600); start(); g.pg.wait_for_timeout(700); good = 0; miss = []
        for i in range(9):
            k.down("Space"); t = time.time(); top = 0
            g.pg.wait_for_timeout(hold); k.up("Space")
            while time.time() - t < .42: top = max(top, g.state()["world"]["y"])
            good += top > 149.3; miss += [] if top > 149.3 else [i]
            g.pg.wait_for_timeout(330)
        w = g.state()["world"]; stop(); g.pg.wait_for_timeout(400)
        P.check(f"jump: {name}, Space for {hold} ms", good == 9, [good, miss, round(w["z"])])
    W = lambda: k.down("w"); off = lambda: k.up("w")
    def twice(): k.down("w"); g.pg.wait_for_timeout(70); k.up("w"); g.pg.wait_for_timeout(70); k.down("w")
    for hold in (90, 40, 15):
        run("walking", W, off, hold)
        run("Ctrl held", lambda: (k.down("ControlLeft"), k.down("w")), lambda: (k.up("w"), k.up("ControlLeft")), hold)
        run("W twice", twice, off, hold)
    # what computers do to the keys: one that only tells when Space is let go (Ctrl+Space belongs to something else), one without a name for it, one that says "again" at once
    cdp = g.ctx.new_cdp_session(g.pg); key = dict(code="Space", windowsVirtualKeyCode=32, nativeVirtualKeyCode=32, modifiers=2)
    def odd(name, *events):
        ask(g, "/tp @s 8 149 8 0 0"); g.pg.wait_for_timeout(600); k.down("w"); g.pg.wait_for_timeout(500); good = 0
        for i in range(6):
            t = time.time(); top = 0
            for e in events: cdp.send("Input.dispatchKeyEvent", {**key, **e}); g.pg.wait_for_timeout(60)
            while time.time() - t < .45: top = max(top, g.state()["world"]["y"])
            good += top > 149.3; g.pg.wait_for_timeout(330)
        k.up("w"); P.check(f"jump: {name}", good == 6, good)
    odd("only the end of Space comes", dict(type="keyUp", key=" "))
    odd("Space without a name", dict(type="keyDown", key="Unidentified"), dict(type="keyUp", key="Unidentified"))
    odd("Space that says again at once", dict(type="keyDown", key=" ", autoRepeat=True), dict(type="keyUp", key=" "))
    # Space stays down: it has to go on jumping
    ask(g, "/tp @s 8 149 8 0 0"); g.pg.wait_for_timeout(600)
    k.down("ControlLeft"); k.down("w"); k.down("Space"); ys = []; t = time.time()
    while time.time() - t < 6: ys.append(g.state()["world"]["y"])
    k.up("Space"); k.up("w"); k.up("ControlLeft")
    P.check("jump: Space held goes on", sum(a < 149.2 <= b for a, b in zip(ys, ys[1:])) >= 7, [round(y, 1) for y in ys][:60])


TESTS["jump"] = t_jump
