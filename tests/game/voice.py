"""Test "voice": the voice chat in the finished game, with the real relay and account server next to it and another player in a second page.
Only where those are (our own machine), everywhere else it says so and ends."""
import json, math, os, sys, time
from pathlib import Path

P = sys.modules["__main__"]
TESTS = {}
T = Path("/home/claude/work/team/voice/test")


def t_voice(g):
    if not T.exists():
        return print("not here: the relay and the account server are private")
    sys.path.insert(0, str(T)); import rig
    check, w = P.check, lambda ms: g.pg.wait_for_timeout(ms)
    srv = rig.server(); tok = rig.ctl("/user", name="Ann", more={}); bobs = rig.ctl("/user", name="Bob", more={}); api = f"http://127.0.0.1:{rig.PORT}"
    here, errs = [], []

    def ours(r):
        u = r.request.url.replace("https://eaglercraft.online", api)
        if "/api/emotes" in u: return r.fulfill(json={"ok": True, "emotes": []}, headers={"Access-Control-Allow-Origin": "*"})
        try: r.fulfill(response=r.fetch(url=u))
        except Exception as e: errs.append(str(e)[:100]); r.abort()
    g.ctx.route("https://eaglercraft.online/**", ours)
    g.ctx.on("request", lambda r: "/api/room/ticket" in r.url and here.append(r.url)); g.pg.on("pageerror", lambda e: errs.append(str(e)))
    g.ctx.add_init_script("window.__eoTesting = 1; window.__chromiumRoomTest = { api: '%s' }; if (!window.name) localStorage.setItem('chromium.account.v1', %s); localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');" % (api, json.dumps(json.dumps({"token": tok, "user": {"username": "Ann"}}))))
    g.reload(); g.menu(); g.pg.evaluate((rig.GAME % {"srv": '""', "name": '""'}).replace("setInterval(GAME.tick, 50);", "") + "; 0"); g.pg.evaluate("fakeMic()")
    g.click("Multiplayer"); g.screen("JoinMultiplayerScreen", 60) if False else w(3000)
    P.add_server(g, "Voice server", "play.example.com"); w(3000); g.click("Voice server"); g.click("Join Server"); P.enter(g, 180)
    me = g.state()["name"]; bot = P.bot.Bot("127.0.0.1", 25565, "KingGirl"); w(1500)
    for c in (f"op {me}", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "difficulty peaceful", "time set noon", "weather clear", f"gamemode creative {me}"): P.server_do(c); w(200)
    for c in ("fill ~-9 180 ~-9 ~9 180 ~9 grass_block", "fill ~-3 180 ~ ~3 180 ~24 grass_block", f"tp {me} ~ 181 ~ 0 0"): P.server_do(f"execute at {me} run " + c); w(800)
    w(1500); home = g.state()["world"]
    put = lambda ahead, right=0: (P.server_do(f"tp KingGirl {home['x'] - right} 181 {home['z'] + ahead} 180 0"), w(1500))
    put(3)
    end = time.time() + 45
    while time.time() < end and not g.pg.evaluate("__chromiumRoom.S.status === 'on'"): w(500)
    check("voice: the game goes in, through the account server and the relay", g.pg.evaluate("__chromiumRoom.S.status") == "on", [g.pg.evaluate("__chromiumRoom.S.status"), here[-1:], errs[:3]])
    from urllib.parse import parse_qs, urlparse
    q = parse_qs(urlparse(here[-1]).query); where = q["here"][0]
    # the other one: his page is the one of the game's too, he stands where the bot stands
    b = g.ctx.browser.new_context().new_page(); first = "localStorage.setItem('chromium.account.v1', %s); window.__eoTesting = 1; window.__chromiumRoomTest = { api: '%s' };" % (json.dumps(json.dumps({"token": bobs, "user": {"username": "Bob"}})), api)
    html = '<!doctype html><meta charset="utf-8"><body>' + "".join("<script>%s</script>" % x for x in (first, rig.ROOM.replace("</script", "<\\/script"), rig.GAME % {"srv": json.dumps(where), "name": '"kinggirl"'}))
    Path(P.DIST, "bob.html").write_text(html); b.goto("http://127.0.0.1:8123/bob.html"); b.evaluate("fakeMic()")
    rig.ctl("/play", name="Bob", mc="kinggirl", server=where); b.evaluate("s => { GAME.server = s; GAME.told = true; GAME.n = 0; GAME.me = [0, 64, 3, 0, 0]; }", where)

    def until(pg, js, s=15):
        end = time.time() + s
        while time.time() < end:
            if pg.evaluate(f"!!({js})"): return True
            pg.wait_for_timeout(100)
        return False
    check("voice: both see each other", until(g.pg, "[...__chromiumRoom.S.people.values()].some(p => p.mc === 'kinggirl')") and until(b, "__chromiumRoom.S.people.size > 0"), [b.evaluate("__chromiumRoom.S.status"), g.pg.evaluate("[...__chromiumRoom.S.people.values()].map(p => p.mc)")])
    w(1500); g.shot("signs-off"); g.pg.keyboard.down("Tab"); w(700); g.shot("tab-list"); g.pg.keyboard.up("Tab")
    check("voice: nobody was asked for the microphone", g.pg.evaluate("asked") == 0)
    g.key("v"); w(900); s = g.state(); check("voice: V opens the menu", s["screen"] == "VoiceScreen", s["screen"]); g.shot("menu")
    g.click("Mic"); check("voice: the microphone is on", until(g.pg, "__chromiumRoom.S.mic === 1 || asked === 1")); w(600); g.shot("menu-on")
    g.key("v"); w(500); check("voice: V closes it", g.state()["screen"] == "", g.state()["screen"])
    both = lambda x: math.hypot(x["L"], x["R"])
    b.evaluate("([m]) => { GAME.world = { [m]: [0, 64, 0] }; }", [me.lower()]); until(b, "__chromiumRoom.audio()"); b.evaluate("ears()")
    g.pg.evaluate("speak({ amp: .3, f: 300, kind: 'voice' })"); w(2000); x = b.evaluate("loud(2000)"); check("voice: I speak and he hears me", both(x) > .02, x); g.shot("i-speak")
    g.pg.evaluate("speak({ amp: 0 })")
    b.evaluate("__chromiumVoiceDo('mic\\t1')"); until(g.pg, "__chromiumRoom.audio()"); g.pg.evaluate("ears()"); b.evaluate("speak({ amp: .3, f: 300, kind: 'voice' })"); w(1500); g.shot("he-speaks")
    far = {}
    for d in (3, 10, 15, 19.5, 22): put(d); w(600); far[d] = both(g.pg.evaluate("loud(3000)"))
    check("voice: clearly quieter at 15 blocks, nothing after 20", far[3] > .02 and .55 < far[10] / far[3] < .95 and .2 < far[15] / far[3] < .5 and far[19.5] / far[3] < .1 and far[22] == 0, {k: round(v / max(far[3], 1e-9), 3) for k, v in far.items()})
    put(0.5, 4); x = g.pg.evaluate("loud(2500)"); check("voice: he stands on the right: the right ear", x["R"] > x["L"] * 1.2, x)
    put(3); g.key("v"); w(700); g.click("Settings"); w(700); g.shot("settings"); g.key("Escape"); w(400)
    g.click("Group"); w(700); g.shot("group"); g.key("Escape"); w(300); g.key("Escape"); w(300)
    # the keys: in Minecraft's Controls and in the mods menu, and both change the same one
    g.key("ShiftRight"); w(900); g.click("Utility"); w(400); g.click("Voice Chat"); w(400); g.shot("mods-menu"); g.click("Emotes"); w(400); g.shot("mods-menu-emotes")
    for _ in range(4):
        if g.state()["screen"]: g.key("Escape"); w(400)
    fps = g.state().get("fps"); print("fps", fps)
    check("voice: no errors on the page", not [e for e in errs if "Target" not in e], errs[:4]); bot.close() if hasattr(bot, "close") else None; rig.stop(srv)


TESTS["voice"] = t_voice
