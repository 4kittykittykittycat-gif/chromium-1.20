"""Test "look": skins, capes, the gold crown and the Santa hat from the launcher's Wardrobe, on yourself and on others,
and Edit Profile inside the launcher: name, skin and cape go back to it."""
import base64, io, json, sys, time
from PIL import Image

P = sys.modules["__main__"]
TESTS = {}

# the page thinks it sits in the launcher's game window
LAUNCHER = """(() => {
  const sent = window.__sent = [];
  const parent = { location: { origin: location.origin }, postMessage(m) { sent.push(m); if (m && m.type === 'eo:account:get') setTimeout(window.__tell, 50); } };
  try { Object.defineProperty(window, 'parent', { value: parent, configurable: true }); } catch (e) { window.parent = parent; }
  window.__wear = WEAR;
  window.__tell = () => { const e = new Event('message'); Object.defineProperties(e, { data: { value: window.__wear }, source: { value: parent }, origin: { value: location.origin } }); window.dispatchEvent(e); };
})()"""


def skin(shirt, face, slim=False):
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    def box(x, y, w, h, d, c):
        for a in range(x, x + 2 * (w + d)):
            for b in range(y, y + h + d):
                if b >= y + d or x + d <= a < x + d + 2 * w:
                    im.putpixel((a, b), c)
    box(0, 0, 8, 8, 8, face)
    for ex in (10, 13):
        im.putpixel((ex, 12), (20, 20, 40, 255))
    box(16, 16, 8, 12, 4, shirt)
    aw = 3 if slim else 4
    box(40, 16, aw, 12, 4, shirt); box(32, 48, aw, 12, 4, shirt)
    box(0, 16, 4, 12, 4, (40, 40, 70, 255)); box(16, 48, 4, 12, 4, (40, 40, 70, 255))
    b = io.BytesIO(); im.save(b, "PNG")
    return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()


def sleeves(url):
    """the same skin with an outer layer: blue sleeves, green trousers, a pink jacket hem"""
    im = Image.open(io.BytesIO(base64.b64decode(url.split(",")[1]))).convert("RGBA"); slim = im.getpixel((54, 24))[3] == 0; aw = 3 if slim else 4
    def band(x, y, w, d, top, h, c):
        for a in range(x, x + 2 * (w + d)):
            for b in range(y + d + top, y + d + top + h): im.putpixel((a, b), c)
    band(40, 32, aw, 4, 0, 7, (60, 90, 220, 255)); band(48, 48, aw, 4, 0, 7, (60, 90, 220, 255))
    band(0, 32, 4, 4, 3, 9, (40, 150, 70, 255)); band(0, 48, 4, 4, 3, 9, (40, 150, 70, 255)); band(16, 32, 8, 4, 9, 3, (230, 90, 170, 255))
    b = io.BytesIO(); im.save(b, "PNG"); return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()


def t_look(g):
    check = P.check
    cors = {"Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*"}
    GREEN, BLUE, ORANGE = (60, 160, 70, 255), (50, 90, 200, 255), (230, 130, 30, 255)
    FACE = (222, 170, 135, 255)
    players = {
        "santaguy": {"skin": skin(GREEN, FACE), "model": "classic", "cape": "s_santa", "crown": False},
        "kingy": {"username": "Kingy", "skin": skin(BLUE, FACE, True), "model": "slim", "cape": "ember", "crown": True},
        "wizboy": {"skin": skin(BLUE, FACE, True), "model": "slim", "cape": "ocean", "crown": False, "hat": "wizard"},
        "plainsanta": {"skin": None, "model": "classic", "cape": "s_santa", "crown": False}}
    asked, wear = [], {}

    def server(r):
        u = r.request.url
        if r.request.method == "OPTIONS":
            return r.fulfill(status=204, headers=cors)
        if "/api/wardrobe" in u:
            asked.append(u)
            return r.fulfill(json={"ok": True, "players": players}, headers=cors)
        if "/api/inbox" in u:
            return r.fulfill(json={"ok": True, "here": [{"mc": n, "icon": "player", "username": {"kinggirl": "Kingy"}.get(n, n)} for n in wear]}, headers=cors)
        r.fulfill(json={"ok": True, "realms": [], "servers": []}, headers=cors)

    mine = {"type": "eo:account", "account": {"kind": "default", "name": "LookTester", "uuid": ""}, "skin": skin(ORANGE, FACE), "model": "classic", "cape": "s_santa", "crown": False,
            "capes": [{"id": "ember", "name": "Ember"}, {"id": "s_santa", "name": "Santa"}, {"id": "vip_gold", "name": "Gold"}], "edit": "name skin cape"}
    g.ctx.add_init_script(LAUNCHER.replace("WEAR", json.dumps(mine)))
    g.ctx.route("https://eaglercraft.online/**", server)
    wear.update(dict.fromkeys(["santaguy", "kinggirl", "wizboy"]))
    # PlainSanta plays in another tab of this browser: the account server doesn't say anything about that one
    g.ctx.add_init_script("""setInterval(() => { if (!document.querySelector('canvas')) return; const k = 'eaglercraftOnline.here.v1', o = JSON.parse(localStorage.getItem(k) || '{}'); o.plainsanta = { at: Date.now(), key: 'play.example.com', kind: 'owner', user: 'plainsanta' }; localStorage.setItem(k, JSON.stringify(o)); }, 1000)""")
    g.pg.evaluate("""localStorage.setItem('chromium.account.v1', JSON.stringify({token: 'test', user: {username: 'tester'}}));
        localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');""")
    g.reload()
    g.menu()
    g.pg.wait_for_timeout(3000)
    check("look: the launcher's name", g.state()["name"] == "LookTester", g.state()["name"])

    sent = lambda t: [m for m in g.pg.evaluate("window.__sent") if m.get("type") == t]
    def edit():
        g.click("Edit Profile")
        g.until("Edit Profile", lambda s: s["screen"] == "EaglerProfileScreen", 30)
        g.pg.wait_for_timeout(2500)
    edit()
    g.shot("profile")  # own skin, hat and cape
    g.click("Capes")
    g.until("Capes", lambda s: s["screen"] == "EaglerCapeScreen", 30)
    g.pg.wait_for_timeout(1500)
    g.shot("capes")
    w = g.find(g.state(), "", "EaglerDropdownWidget")
    g.aim(*g.point(g.state(), w["x"] + 40, w["y"] + 8)); g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
    g.pg.wait_for_timeout(700)
    g.shot("capes-open")
    g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
    g.pg.wait_for_timeout(300)
    g.click("Done")
    g.until("Edit Profile", lambda s: s["screen"] == "EaglerProfileScreen", 30)
    check("look: nothing changed, nothing sent", not sent("eo:cape:set") and not sent("eo:skin:set"), sent("eo:cape:set"))
    s = g.state()
    w = next(w for w in s["widgets"] if w["type"] == "EditBox")
    g.aim(*g.point(s, w["x"] + 20, w["y"] + w["h"] / 2)); g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
    g.pg.keyboard.press("Control+a"); g.pg.keyboard.type("NewName", delay=60); g.pg.wait_for_timeout(300)
    g.click("Done")
    g.pg.wait_for_timeout(1000)
    check("look: the new name went to the launcher", [m["name"] for m in sent("eo:name:set")] == ["NewName"], sent("eo:name:set"))
    g.pg.evaluate("window.__wear.account.name = 'NewName'; window.__tell()")
    g.pg.wait_for_timeout(1500)
    check("look: and is the player's name", g.state()["name"] == "NewName", g.state()["name"])

    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Look server", "play.example.com")
    g.pg.wait_for_timeout(3000)
    g.click("Look server"); g.click("Join Server")
    P.enter(g, 180)
    bots = {n: P.bot.Bot("127.0.0.1", 25565, n) for n in ("SantaGuy", "KingGirl", "PlainSanta", "Nobody", "WizBoy")}
    check("look: the others joined", all(b.in_world() for b in bots.values()), [b.gone for b in bots.values()])
    ME = "NewName"
    for c in (f"op {ME}", "gamerule doMobSpawning false", "gamerule spawn_mobs false", "difficulty peaceful", "time set noon", "weather clear", f"gamemode creative {ME}"):
        P.server_do(c)
    for c in ("fill ~-6 180 ~-6 ~6 180 ~6 grass_block", "tp @a ~ 181 ~", f"tp {ME} ~ 181 ~ 0 0"):
        P.server_do(f"execute at {ME} run " + c); g.pg.wait_for_timeout(800)
    end = time.time() + 60
    while time.time() < end and not asked:
        g.pg.wait_for_timeout(1000)
    check("look: asked for the players here", asked and "nobody" not in asked[-1].lower(), asked[-1:])
    for turn, name in ((180, "front"), (20, "back")):
        for n, x in (("SantaGuy", 3.4), ("KingGirl", 1.7), ("WizBoy", 0), ("PlainSanta", -1.7), ("Nobody", -3.4)):
            P.server_do(f"execute at {ME} run tp {n} ~{x} ~ ~4 {turn} 0")
        g.pg.wait_for_timeout(5000)
        g.shot("others-" + name)
    # from right behind, with nothing in front: everybody's cape
    for turn in (90, 0, 340, 0):
        for n, x in (("SantaGuy", 3.4), ("KingGirl", 1.7), ("WizBoy", 0), ("PlainSanta", -1.7), ("Nobody", -3.4)):
            P.server_do(f"execute at {ME} run tp {n} ~{x} ~ ~4 {turn} 0")
        g.pg.wait_for_timeout(1500)
    print("LOOKS", g.pg.evaluate("['santaguy', 'kinggirl', 'wizboy', 'plainsanta'].map(n => n + ' ' + window.__eaglercraftOnlineLook(n + '\\tother\\tx') + ' ' + (window.__eaglercraftOnlineLookPicture(window.__eaglercraftOnlineLook(n + '\\tother\\tx').split('\\t')[3]) || '').length)"), flush=True)
    g.pg.wait_for_timeout(9000); g.shot("capes-behind")
    for n, h in (("SantaGuy", "diamond_helmet"), ("WizBoy", "iron_helmet"), ("PlainSanta", "carved_pumpkin")):
        P.server_do(f"replaceitem entity {n} armor.head {h}" if P.bot.PROTOCOL == 498 else f"item replace entity {n} armor.head with {h}"); P.server_do(f"execute at {ME} as {n} run tp {n} ~{dict(SantaGuy=3.4, WizBoy=0, PlainSanta=-1.7)[n]} ~ ~4 200 0")
    g.pg.wait_for_timeout(2500); g.shot("helmets")
    # a server that draws names itself: an armor stand over KingGirl's head, and a leaderboard further away that is no name
    if P.bot.PROTOCOL == 498:
        for at, t in (("~1.7 ~0.6 ~4", "MEMBER KingGirl"), ("~6 ~1 ~7", "1. KingGirl 500 kills")):
            P.server_do(f"execute at {ME} run summon armor_stand {at} " + '{Invisible:1b,NoGravity:1b,Marker:0b,CustomNameVisible:1b,CustomName:"{\\"text\\":\\"' + t + '\\"}"}')
        g.pg.wait_for_timeout(1500); g.shot("stands")
    g.pg.keyboard.down("Tab"); g.pg.wait_for_timeout(1000); g.shot("tab"); g.pg.keyboard.up("Tab")
    for side in ("behind", "front"):
        g.key("F5"); g.pg.wait_for_timeout(1500); g.shot("me-" + side)
    # picked something else in the launcher while the game runs
    g.pg.evaluate("window.__wear.cape = 'vip_gold'; window.__wear.crown = true; window.__tell()")
    g.pg.wait_for_timeout(3500)
    g.shot("me-crown")
    P.server_do(f"give {ME} elytra"); P.server_do(f"replaceitem entity {ME} armor.chest elytra" if P.bot.PROTOCOL == 498 else f"item replace entity {ME} armor.chest with elytra"); g.pg.wait_for_timeout(1500)
    g.key("F5"); g.key("F5"); g.pg.wait_for_timeout(1500)
    g.shot("me-elytra")
    g.key("F5"); g.pg.wait_for_timeout(300)
    for b in bots.values():
        b.close()
    P.leave(g)


TESTS["look"] = t_look



def t_scenes(g):
    """Pictures of real places without the HUD, to draw menus on."""
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload(); g.menu(); g.pg.wait_for_timeout(2000)
    g.click("Multiplayer"); g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Look server", "play.example.com"); g.pg.wait_for_timeout(3000)
    g.click("Look server"); g.click("Join Server")
    P.enter(g, 180); ME = g.state()["name"]
    sd = P.server_do; w = g.pg.wait_for_timeout
    for c in (f"op {ME}", "gamerule sendCommandFeedback false", "time set noon", "weather clear", f"gamemode spectator {ME}"): sd(c)
    g.pg.set_viewport_size({"width": 1920, "height": 1080}); w(3000)
    g.key("F1"); w(500)
    for i, (x, z, yaw) in enumerate(((0, 0, 40), (300, 300, 120), (-400, 250, 200))):
        sd(f"execute in overworld run tp {ME} {x} 95 {z} {yaw} 18"); w(15000); g.shot(f"over{i}")
    for i, (x, y, z, yaw) in enumerate(((0, 50, 0, 40), (80, 60, -60, 130), (-120, 45, 90, 220), (200, 70, 150, 300))):
        sd(f"execute in the_nether run tp {ME} {x} {y} {z} {yaw} 10"); w(13000); g.shot(f"nether{i}")
    sd(f"execute in the_end run tp {ME} 30 75 30 135 12"); w(12000); g.shot("end")
    sd(f"execute in overworld run tp {ME} 0 120 0 0 20"); w(8000)
    for a in range(4): sd(f"fill {-32 + a * 16} 110 0 {-17 + a * 16} 112 90 snow_block")
    w(6000); g.shot("snow"); P.leave(g)


TESTS["look"] = t_look
TESTS["scenes"] = t_scenes
