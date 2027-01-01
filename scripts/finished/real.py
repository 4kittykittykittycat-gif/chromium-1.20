"""Joins a real server. usage: real.py <html> <version> <out> <address>..."""
import sys, os, time, http.server, threading, functools
from pathlib import Path
F, V, OUT = os.path.abspath(sys.argv[1]), sys.argv[2], os.path.abspath(sys.argv[3]); ADDR = sys.argv[4:]
os.makedirs(OUT, exist_ok=True)
T = Path(os.environ["TREE"]) / "tests/game"
os.environ.setdefault("SERVER_DIR", "/tmp"); os.environ["GAME_VERSION"] = V
sys.path.insert(0, str(T)); os.chdir(T)
sys.argv = ["play.py", os.path.dirname(F), OUT, "file", "x"]
import importlib.util
sp = importlib.util.spec_from_file_location("play", T / "play.py"); P = importlib.util.module_from_spec(sp); sys.modules["play"] = sys.modules["__main__"] = P; 
src = (T / "play.py").read_text(); i = src.rindex("\nmain()") if "\nmain()" in src else src.rindex("\nif __name__"); P.__file__ = str(T / "play.py")
exec(compile(src[:i], str(T / "play.py"), "exec"), P.__dict__)
from playwright.sync_api import sync_playwright
P.LOG = open(OUT + "/console.txt", "w"); P.PAGE = "file://" + F
import pathlib; P.OUT = pathlib.Path(OUT)
import bot
rc = 0
with sync_playwright() as p:
    b = p.chromium.launch(executable_path="/usr/bin/google-chrome", proxy={"server": os.environ["HTTPS_PROXY"], "bypass": "127.0.0.1"}, args=["--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
    ctx = b.new_context(viewport={"width": P.W, "height": P.H})
    g = P.Game(ctx, "real"); g.menu()
    for a in ADDR:
        try:
            g.click("Multiplayer")
            s = g.until("list", lambda s: "Multiplayer" in s["screen"] or s["screen"] in ("SafetyScreen", "WarningScreen"), 60)
            if "JoinMultiplayer" not in s["screen"]: g.click("Proceed"); g.screen("JoinMultiplayerScreen", 30)
            if os.environ.get("ADD"):
                g.click("Add Server"); s = g.until("edit", lambda s: "Server" in s["screen"] and "Multiplayer" not in s["screen"], 30)
                bx = [w for w in s["widgets"] if w["type"] == "EditBox"] if "type" in s["widgets"][0] else [g.find(s, "", "EditBox")]
                x = bx[-1]; g.aim(*g.point(s, x["x"] + 20, x["y"] + 10)); g.pg.mouse.down(); g.pg.mouse.up()
                g.pg.keyboard.press("Control+a"); g.pg.keyboard.type(a, delay=15); g.click("Done"); g.screen("JoinMultiplayerScreen", 30)
                g.pg.wait_for_timeout(9000); g.shot("list"); 
            g.click("Direct Connection" if bot.PROTOCOL >= 735 else "Direct Connect")
            s = g.screen("DirectJoinServerScreen", 30); box = g.find(s, "", "EditBox")
            g.aim(*g.point(s, box["x"] + 20, box["y"] + 10)); g.pg.mouse.down(); g.pg.wait_for_timeout(80); g.pg.mouse.up()
            g.pg.keyboard.press("Control+a"); g.pg.keyboard.type(a, delay=15); g.click("Join Server")
            s = g.until("join", lambda s: s["screen"] == "DisconnectedScreen" or (s.get("world") and s["screen"] == ""), 90)
            if s["screen"] == "DisconnectedScreen":
                print("REFUSED", V, a, " | ".join(w["text"] for w in s["widgets"]) [:300], flush=True); g.shot("refused"); rc = 1
                g.pg.wait_for_timeout(300); g.click("Back"); g.key("Escape"); g.menu(); continue
            t = time.time()
            while time.time() - t < 25 and g.state()["screen"] == "" : g.pg.wait_for_timeout(500)
            s = g.state(); g.shot("joined")
            print("JOINED", V, a, "after 25 s:", s["screen"] or "in the world", {k: s["world"].get(k) for k in ("x", "y", "z")} if s.get("world") else None, "| chat:", " / ".join(map(str, s.get("chat", [])))[-300:], flush=True)
            if s["screen"] == "DisconnectedScreen": rc = 1; print("  ", [w["text"] for w in s["widgets"]]); g.click("Back"); g.key("Escape"); g.menu(); continue
            g.key("Escape"); g.screen("PauseScreen", 20); g.click("Disconnect"); g.until("out", lambda s: s["screen"] in ("JoinMultiplayerScreen", "TitleScreen"), 30)
            if g.state()["screen"] != "TitleScreen": g.key("Escape")
            g.menu()
        except Exception as e:
            print("ERROR", V, a, type(e).__name__, str(e)[:300], flush=True); g.shot("error"); rc = 1; break
    b.close()
sys.exit(rc)
