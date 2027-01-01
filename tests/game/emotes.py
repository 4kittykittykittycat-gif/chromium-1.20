"""Test "emotes": the wheel over the main menu and in the world, playing while you walk, jump and hit, the camera, the end, others who
dance, emotes that aren't yours, and the Emotes screen. Put this file and room-stub.js next to play.py and add to play.py:
    import emotes
    TESTS.update(emotes.TESTS)
The account server and the room are made up here: what this checks is the game."""
import json, math, sys, time
from pathlib import Path

P = sys.modules["__main__"]
TESTS = {}
STUB = Path(__file__).with_name("room-stub.js")
SECONDS = {"default": 22.8, "scuba": 10.4}


def t_emotes(g):
    import look
    check, w = P.check, lambda ms: g.pg.wait_for_timeout(ms)
    cors = {"Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*"}
    FACE = (222, 170, 135, 255)
    players = {"kingy": {"username": "Kingy", "skin": look.sleeves(look.skin((50, 90, 200, 255), FACE, True)), "model": "slim", "cape": "ember", "crown": True},
               "wizboy": {"skin": look.skin((60, 160, 70, 255), FACE), "model": "classic", "cape": "ocean", "crown": False, "hat": "wizard"}}
    mine, asked = {"scuba": True, "price": 400}, []

    def server(r):
        u = r.request.url
        if r.request.method == "OPTIONS":
            return r.fulfill(status=204, headers=cors)
        if "/api/emotes" in u:
            asked.append(r.request.headers.get("authorization", ""))
            return r.fulfill(json={"ok": True, "emotes": [{"id": "default", "name": "Default", "owned": True, "price": 0}, {"id": "scuba", "name": "Scuba", "owned": mine["scuba"], "price": mine["price"]}]}, headers=cors)
        if "/api/wardrobe" in u:
            return r.fulfill(json={"ok": True, "players": players}, headers=cors)
        if "/api/inbox" in u:
            return r.fulfill(json={"ok": True, "here": [{"mc": "kinggirl", "icon": "player", "username": "Kingy"}, {"mc": "wizboy", "icon": "player", "username": "wizboy"}]}, headers=cors)
        r.fulfill(json={"ok": True, "realms": [], "servers": []}, headers=cors)

    g.ctx.route("https://eaglercraft.online/**", server)
    g.ctx.add_init_script(path=str(STUB))
    g.pg.evaluate("""localStorage.setItem('chromium.account.v1', JSON.stringify({token: 'test', user: {username: 'tester'}}));
        localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');""")
    g.reload(); g.menu(); w(6000)
    em = lambda: g.state()["emotes"]
    said = lambda: g.pg.evaluate("window.__roomStub.said")

    def slot(s, i):
        """Where slice i is, in the page. -1: the middle."""
        v, a = s["emotes"]["wheel"], i * math.pi / 4
        r = 0 if i < 0 else 92 * v["size"]
        return g.point(s, v["x"] + r * math.sin(a), v["y"] - r * math.cos(a))

    def waits(test, what, wait=20):
        end = time.time() + wait
        e = em()
        while time.time() < end and not test(e):
            w(100); e = em()
        return check("emotes: " + what, test(e), {k: e[k] for k in ("playing", "shows", "view", "slots", "wheel")})

    # ---------------- over the main menu ----------------
    waits(lambda e: True, "the game says something about emotes")
    g.move(P.W // 2, P.H // 2); g.key("b", 60)
    s = g.state()
    check("emotes: B opens the wheel over the main menu", s["emotes"]["wheel"]["open"] and "EmoteWheel" in s["screen"], s["screen"])
    waits(lambda e: e["slots"][:2] == ["default", "scuba"], "both emotes took a slice by themselves")
    w(700); g.shot("menu-wheel")
    g.move(*slot(g.state(), 4)); w(300); g.shot("menu-empty")
    g.pg.mouse.down(); w(60); g.pg.mouse.up(); w(400)
    e = em()
    check("emotes: a click on an empty slice does nothing", e["wheel"]["open"] and not e["playing"], e)
    g.move(*slot(g.state(), 0)); w(400); g.shot("menu-default")
    g.pg.mouse.down(); w(60); g.pg.mouse.up(); w(600)
    s = g.state()
    check("emotes: a click on one plays it, back in the menu", s["screen"] == "TitleScreen" and s["emotes"]["playing"] == "default", s["emotes"])
    for i in range(3):
        w(900); g.shot("menu-dances")
    g.pg.keyboard.down("b"); w(400); g.move(*slot(g.state(), 1)); w(400); g.shot("menu-held"); g.pg.keyboard.up("b"); w(500)
    s = g.state()
    check("emotes: held, let go over another one: it changes", s["screen"] == "TitleScreen" and s["emotes"]["playing"] == "scuba", s["emotes"])
    w(900); g.shot("menu-scuba")
    g.pg.keyboard.down("b"); w(400); g.move(*slot(g.state(), 5)); w(300); g.pg.keyboard.up("b"); w(400)
    check("emotes: held, let go over an empty one: nothing", em()["playing"] == "scuba" and not em()["wheel"]["open"], em())
    g.pg.keyboard.down("b"); w(400); g.move(*slot(g.state(), -1)); w(400); g.shot("menu-stop"); g.pg.keyboard.up("b")
    waits(lambda e: not e["playing"] and e["shows"] == 0, "the middle stops it", 6)
    check("emotes: nobody is told about the menu", said() == [], said())
    for size in ((1280, 720), (1920, 1080), (P.W, P.H)):
        g.pg.set_viewport_size({"width": size[0], "height": size[1]}); w(1500); g.key("b"); w(600); g.move(*slot(g.state(), 1)); w(400); g.shot(f"menu-{size[0]}"); g.key("Backquote"); w(300)
    g.screen("TitleScreen", 20)

    # ---------------- in the world ----------------
    g.click("Multiplayer"); g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Emote server", "play.example.com"); w(3000)
    g.click("Emote server"); g.click("Join Server"); P.enter(g, 180)
    ME = g.state()["name"]
    bots = {n: P.bot.Bot("127.0.0.1", 25565, n) for n in ("KingGirl", "WizBoy")}
    check("emotes: the others joined", all(b.in_world() for b in bots.values()), [b.gone for b in bots.values()])
    for c in (f"op {ME}", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "difficulty peaceful", "time set noon", "weather clear", f"gamemode creative {ME}"):
        P.server_do(c); w(200)
    for c in ("fill ~-9 180 ~-9 ~9 180 ~9 grass_block", "tp @a ~ 181 ~", f"tp {ME} ~ 181 ~ 0 0"):
        P.server_do(f"execute at {ME} run " + c); w(800)
    P.server_do(f"give {ME} diamond_sword"); w(2500); home = g.state()["world"]

    def over(i):
        """The mouse goes to slice i of the open wheel: it is locked, so only how far it moves counts."""
        s = g.state(); v = s["emotes"]["wheel"]; k = s["scale"] * v["size"] * g.pg.evaluate("(() => { const c = document.querySelector('canvas'); return c.getBoundingClientRect().width / c.width; })()")
        a, r = i * math.pi / 4, 0 if i < 0 else 92
        g.move(g.mx + (r * math.sin(a) - v["px"]) * k, g.my + (-r * math.cos(a) - v["py"]) * k, steps=6); w(250)
        return em()["wheel"]["over"]

    def pick(i, name="", hold=400):
        g.move(P.W // 2, P.H // 2); w(150)
        g.pg.keyboard.down("b"); w(hold); end = time.time() + 6
        while time.time() < end and not (em()["wheel"]["open"] and em()["wheel"]["px"] == 0 and em()["wheel"]["py"] == 0): w(100)
        got = over(i)
        if got != i: got = over(i)
        if name: g.shot(name)
        g.pg.keyboard.up("b"); w(600)
        return got

    g.move(P.W // 2, P.H // 2); w(200); s = g.state(); yaw, pitch, view = s["world"]["yaw"], s["world"]["pitch"], s["emotes"]["view"]
    g.pg.keyboard.down("b"); w(400); s = g.state()
    check("emotes: B opens it in the world, the mouse stays yours", s["emotes"]["wheel"]["open"] and s["screen"] == "" and s["grabbed"], s["emotes"]["wheel"])
    at = over(1); g.shot("world-wheel"); s = g.state()
    check("emotes: the mouse is on the slice, you don't turn", at == 1 and abs(s["world"]["yaw"] - yaw) < 0.01 and abs(s["world"]["pitch"] - pitch) < 0.01, (at, s["world"]["yaw"] - yaw))
    g.pg.keyboard.up("b"); start = time.time(); w(500); s = g.state()
    check("emotes: let go: it plays, seen from the front, the others hear it", s["emotes"]["playing"] == "scuba" and s["emotes"]["view"] == 2 and said() == ["scuba"] and not s["emotes"]["wheel"]["open"], s["emotes"])
    w(700); g.shot("world-scuba")
    a = g.state()["world"]; g.pg.keyboard.down("w"); w(700); g.shot("walking"); w(700); g.pg.keyboard.up("w"); s = g.state()
    check("emotes: walking goes on, and so does the emote", math.hypot(s["world"]["x"] - a["x"], s["world"]["z"] - a["z"]) > 1 and s["emotes"]["playing"] == "scuba" and s["emotes"]["shows"] == 1, s["emotes"])
    g.pg.keyboard.down(" "); w(250); g.shot("jumping"); g.pg.keyboard.up(" ")
    g.pg.mouse.down(); w(90); g.shot("hitting"); g.pg.mouse.up()
    for _ in range(4): P.use_at(g); w(200)
    check("emotes: jumping and hitting don't stop it", em()["playing"] == "scuba" and em()["shows"] == 1, em())
    s = g.until("the end of the emote", lambda s: not s["emotes"]["playing"], 20); took = time.time() - start
    check("emotes: it ends by itself after its time", abs(took - SECONDS["scuba"]) < 2.5, took)
    waits(lambda e: e["view"] == view and e["shows"] == 0, "the camera is back, nothing is left", 8)
    check("emotes: the others aren't told that it ended", said() == ["scuba"], said()); g.shot("after")

    # from every side, in armor, with a cape
    for c in ("head diamond_helmet", "chest diamond_chestplate", "legs diamond_leggings", "feet diamond_boots"):
        P.server_do(f"replaceitem entity {ME} armor.{c}"); w(150)
    check("emotes: the other one", pick(0) == 0 and em()["playing"] == "default", em())
    for i in range(6): w(600); g.shot("armor")
    g.key("F5"); w(300); g.shot("first-person")
    check("emotes: F5 works like always", em()["view"] == 0 and em()["playing"] == "default", em())
    g.key("F5"); w(300); g.shot("from-behind")
    n = len(said()); got = pick(6)
    check("emotes: an empty slice: it just goes on", got == 6 and em()["playing"] == "default" and len(said()) == n, em())
    pick(-1)
    waits(lambda e: not e["playing"] and e["shows"] == 0 and e["view"] == 1, "stopped in the middle, the camera stays where F5 put it", 8)
    check("emotes: the others hear that", said()[-1] == "", said()); g.key("F5"); g.key("F5")

    # a short press and a click; nothing is hit by that click
    g.move(P.W // 2, P.H // 2); g.key("b", 50); w(200)
    check("emotes: a short press leaves it open", em()["wheel"]["open"] and em()["wheel"]["stays"], em()["wheel"])
    g.pg.mouse.wheel(0, 120); w(200); check("emotes: the mouse wheel turns the page", em()["wheel"]["page"] == 1 and g.state()["world"]["slot"] == s["world"]["slot"], em()["wheel"]); g.shot("page-2")
    g.pg.mouse.wheel(0, -120); w(200); over(1); P.use_at(g); w(500)
    check("emotes: and a click plays it", em()["playing"] == "scuba" and not em()["wheel"]["open"], em())
    g.pg.keyboard.down("Shift"); waits(lambda e: e["shows"] == 0 and e["playing"] == "scuba", "sneaking: it waits", 8); g.shot("sneaking")
    g.pg.keyboard.up("Shift"); waits(lambda e: e["shows"] == 1, "up again: it goes on", 8)
    g.until("the end", lambda s: not s["emotes"]["playing"], 20); w(500)

    # ---------------- the others ----------------
    g.pg.wait_for_timeout(300); P.server_do(f"execute at {ME} run tp {ME} {home['x']} 181 {home['z']} 0 5"); w(1500)
    for n, x in (("KingGirl", 1.2), ("WizBoy", -1.2)):
        P.server_do(f"execute at {ME} run tp {ME} ~ 181 ~ 0 5"); P.server_do(f"execute at {ME} run tp {n} ~{x} ~ ~3.5 180 0"); w(300)
    for n, c in (("WizBoy", "head iron_helmet"), ("WizBoy", "chest iron_chestplate"), ("WizBoy", "legs iron_leggings"), ("WizBoy", "feet iron_boots")):
        P.server_do(f"replaceitem entity {n} armor.{c}")
    w(4000); g.shot("others-stand")
    show = lambda n, e, ms=0: g.pg.evaluate("a => window.__roomStub.show(...a)", [n, e, ms])
    show("KingGirl", "scuba"); show("WizBoy", "default", 3000)
    waits(lambda e: e["others"].get("kinggirl", ["", 0])[1] == 1 and e["others"].get("wizboy", ["", 0])[1] == 1, "the others dance", 10)
    for i in range(8): w(500); g.shot("others-dance")
    show("KingGirl", "")
    waits(lambda e: "kinggirl" not in e["others"] and "wizboy" in e["others"], "one stops, the other goes on", 4); g.shot("one-stands")
    show("WizBoy", ""); show("SomebodyElse", "scuba"); show("KingGirl", "not_known_here")
    waits(lambda e: "wizboy" not in e["others"], "nobody dances", 4)
    frames = lambda: g.pg.evaluate("new Promise(r => { let n = 0; const t = performance.now(); (function f() { n++; performance.now() - t < 4000 ? requestAnimationFrame(f) : r(Math.round(n / 4)); })(); })")
    still = frames(); show("KingGirl", "scuba"); show("WizBoy", "default"); w(600); dance = frames()
    print("FRAMES A SECOND: two stand", still, "two dance", dance, flush=True)
    check("emotes: dancing costs little", dance > still * 0.7, (still, dance)); show("KingGirl", ""); show("WizBoy", "")

    # ---------------- one that isn't yours any more ----------------
    mine.update(scuba=False); n = len(asked)
    g.pg.evaluate("window.dispatchEvent(new Event('focus'))"); w(3500)
    g.move(P.W // 2, P.H // 2); g.key("b", 50)
    waits(lambda e: e["owned"] == ["default"] and e["slots"][1] == "", "the server says it isn't yours: it's off the wheel", 10)
    check("emotes: it asked with the account's token", len(asked) > n and asked[-1] == "Bearer test", asked[-1:]); g.shot("not-mine")
    over(1); P.use_at(g); w(300); check("emotes: and can't be played", not em()["playing"], em())
    g.key("b", 50); w(300)
    for c in ("head air", "chest air", "legs air", "feet air"): P.server_do(f"replaceitem entity {ME} armor.{c}")

    # ---------------- the Emotes screen ----------------
    g.key("ShiftRight", 60); w(700); s = g.state()
    way = [x for x in s["widgets"] if x["text"] == "Emotes"]
    if not way:
        print("the Mods menu has no way to the Emotes screen yet:", [x["text"] for x in s["widgets"]], flush=True)
        check("emotes: the Mods menu leads to the Emotes screen", False, s["screen"])
    else:
        g.click("Emotes")
        s = g.until("the Emotes screen", lambda s: s["screen"] == "EmotesScreen", 10); w(900); g.shot("screen-locked")
        to = lambda s, x, y: g.aim(*g.point(s, x, y))
        card = lambda i: g.state()["emotes"]["screen"]["cards"][i]
        check("emotes: the locked one says why", not card("scuba")[2] and card("scuba")[3] == "400 coins in the Shop", card("scuba"))

        def place(i):
            v = g.state()["emotes"]["screen"]; a = i * math.pi / 4
            return v["x"] + 92 * v["size"] * math.sin(a), v["y"] - 92 * v["size"] * math.cos(a)
        to(s, *card("scuba")[:2]); g.pg.mouse.down(); w(60); g.pg.mouse.up(); w(200)
        check("emotes: it can't be taken", g.state()["emotes"]["screen"]["held"] == "", card("scuba"))
        to(s, *card("default")[:2]); g.pg.mouse.down(); w(100); to(s, *place(3)); w(200); g.shot("screen-drag"); g.pg.mouse.up(); w(300)
        check("emotes: dragged onto a slice", em()["slots"][3] == "default" and em()["slots"][0] == "", em()["slots"])
        to(s, *place(3)); g.pg.mouse.down(button="right"); w(60); g.pg.mouse.up(button="right"); w(300)
        check("emotes: right click takes it off", "default" not in em()["slots"], em()["slots"])
        to(s, *card("default")[:2]); g.pg.mouse.down(); w(60); g.pg.mouse.up(); w(200); g.shot("screen-picked"); to(s, *place(6)); g.pg.mouse.down(); w(60); g.pg.mouse.up(); w(300)
        check("emotes: clicked, then the slice clicked", em()["slots"][6] == "default", em()["slots"])
        mine.update(scuba=True); g.pg.evaluate("window.dispatchEvent(new Event('focus'))")
        waits(lambda e: "scuba" in e["slots"], "bought while you look: it's yours and on the wheel", 15); g.shot("screen-mine")
        check("emotes: the room hears about it", g.pg.evaluate("window.__roomStub.refreshed") > 0)
        to(s, *g.state()["emotes"]["screen"]["stay"]); g.pg.mouse.down(); w(60); g.pg.mouse.up(); w(200); g.shot("screen-first-person")
        g.click("Done"); g.key("Escape"); g.screen("", 20); w(600)
        pick(6); w(600)
        check("emotes: with the switch on you stay in first person", em()["playing"] == "default" and em()["view"] == 0, em()); g.shot("first-person-stays"); pick(-1)
    for b in bots.values():
        b.close()
    P.leave(g)
    keep = em()["slots"]
    g.reload(); g.menu(); w(6000); g.key("b", 50); w(1500)
    check("emotes: everything is where it was after a restart", em()["slots"] == keep, (keep, em()["slots"]))
    g.key("Backquote"); g.screen("TitleScreen", 20)


TESTS["emotes"] = t_emotes
