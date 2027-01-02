"""Plays the real game in Chrome with a real mouse and keyboard, and checks what happened.

Usage: play.py <dist folder> <output folder> [test names]
Every check prints PASS or FAIL. Nothing is marked passed without the game's own state showing it.
"""
import functools, http.server, json, os, re, subprocess, sys, threading, time, traceback
from pathlib import Path
from PIL import Image
from playwright.sync_api import sync_playwright

sys.path.insert(0, str(Path(__file__).parent))
import bot, words
from bot import Bot

DIST, OUT = sys.argv[1], Path(sys.argv[2])
WANT = [a for a in sys.argv[3:] if a != "file"]
# "file": play the finished one-file game, opened like a double click does
PAGE = "http://127.0.0.1:8123/index.html"
if "file" in sys.argv[3:]:
    PAGE = next(Path(DIST).resolve().glob("Eaglercraft-Online-*.html")).as_uri()
OUT.mkdir(parents=True, exist_ok=True)
LIMIT = int(os.environ.get("TEST_SECONDS", "2400"))
LOG = open(OUT / "console.txt", "w")
RESULTS = []
# Small, because the machine draws without a graphics card. Pictures of whole screens use other sizes.
W, H = 854, 480
BEGAN = time.time()


# Websockets to anywhere but this machine are refused. (Playwright's own way puts itself between the page and every socket.)
SOCKETS = """(() => { const Real = WebSocket; window.WebSocket = new Proxy(Real, { construct(t, a) { const u = new URL(a[0], location.href);
    if (u.hostname !== '127.0.0.1') { window.__outside(u.host); a = ['ws://127.0.0.1:9/', ...a.slice(1)]; } return new t(...a); } }); })()"""


class Handler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, ".wasm": "application/wasm"}

    def log_message(self, *a):
        pass


def check(name, ok, detail=""):
    RESULTS.append((name, bool(ok), str(detail)))
    print("PASS" if ok else "FAIL", name, str(detail)[:300], f"[{time.time() - BEGAN:.0f} s]", flush=True)
    if not ok:
        trace(name)
    return ok


# What the mouse and the keyboard did last, for a check that fails. Movement while the mouse is locked is added up.
INPUTS = """window.__eoTesting = 1; (() => { const l = window.__inputs = []; const t = () => Math.round(performance.now());
    try { window.__inputsBefore = JSON.parse(sessionStorage.getItem('__inputs') || '[]'); addEventListener('pagehide', () => sessionStorage.setItem('__inputs', JSON.stringify(l))); } catch (e) {}
    const put = (...a) => { l.push([t(), ...a]); if (l.length > 250) l.splice(0, 50); };
    addEventListener('mousemove', e => { const k = document.pointerLockElement ? 'locked' : 'free', m = l[l.length - 1];
        if (m && m[1] === k) { m[0] = t(); m[2] += e.movementX; m[3] += e.movementY; m[4] = e.clientX; m[5] = e.clientY; m[6]++; } else put(k, e.movementX, e.movementY, e.clientX, e.clientY, 1); }, true);
    for (const n of ['keydown', 'keyup']) addEventListener(n, e => put(n, e.key.length > 1 ? e.key : '.', e.repeat ? 1 : 0), true);
    for (const n of ['mousedown', 'mouseup', 'wheel']) addEventListener(n, e => put(n, e.button), true);
    for (const n of ['pointerlockchange', 'pointerlockerror']) document.addEventListener(n, () => put(n, document.pointerLockElement ? 1 : 0), true);
    addEventListener('blur', () => put('blur'), true); addEventListener('focus', () => put('focus'), true); })()"""


def trace(why):
    g = globals().get("NOW")
    if g is None or threading.current_thread() is not threading.main_thread():
        return
    try:
        s = g.pg.evaluate("({ now: Math.round(performance.now()), inputs: [...(window.__inputsBefore || []), ['---- the page was loaded again'], ...(window.__inputs || [])], state: window.__eoState || null })")
        with open(OUT / "trace.txt", "a") as f:
            f.write(f"==== {why} [{time.time() - BEGAN:.0f} s] now {s['now']}\n{str(s['state'])[:3000]}\n")
            for i in s["inputs"]:
                f.write(" ".join(map(str, i)) + "\n")
        g.shot("check-failed")
    except Exception as e:
        print("no trace:", str(e)[:100])


class Crashed(Exception):
    pass


BEAT = [time.time(), "start"]


def beats(cls):
    """Notes what the test is doing, for the freeze guard."""
    def noted(name, f):
        @functools.wraps(f)
        def run(self, *a, **k):
            BEAT[:] = time.time(), f"{name} {a[:2]}"[:120]
            return f(self, *a, **k)
        return run
    for name, f in list(vars(cls).items()):
        if callable(f) and not name.startswith("__"):
            setattr(cls, name, noted(name, f))
    return cls


@beats
class Game:
    """The page plus the game's own view of itself (TestView)."""

    def __init__(self, ctx, name):
        self.ctx, self.name, self.shots = ctx, name, 0
        self.open()

    def open(self):
        self.pg = self.ctx.new_page()
        self.pg.set_default_timeout(120000)
        self.pg.on("console", lambda m: (LOG.write(m.text[:3000] + "\n"), LOG.flush()))
        self.pg.on("worker", lambda w: w.on("console", lambda m: (LOG.write("[world] " + m.text[:3000] + "\n"), LOG.flush())))
        self.pg.on("response", lambda r: r.status >= 400 and (LOG.write(f"{r.status} for {r.url[:200]}\n"), LOG.flush()))
        self.pg.on("pageerror", lambda e: (LOG.write("PAGEERR " + str(e)[:3000] + "\n"), LOG.flush()))
        self.mx, self.my = 0, 0
        self.pg.goto(PAGE)

    def move(self, x, y, steps=1):
        self.pg.mouse.move(x, y, steps=steps)
        self.mx, self.my = x, y

    def cursor(self):
        """The game's own cursor. In menus opened from a world the browser keeps the mouse locked and the game draws one."""
        return self.pg.evaluate("""(() => { const c = document.getElementById('chromium_virtual_cursor');
            if (!c || c.style.display === 'none') return null; const r = c.getBoundingClientRect(); return [r.left + 2, r.top + 1]; })()""")

    def aim(self, x, y):
        """Points at a place like a person would: by moving until the cursor is there."""
        for _ in range(15):
            c = self.cursor()
            if c is None:
                self.move(x, y)
                return
            if abs(c[0] - x) < 2 and abs(c[1] - y) < 2:
                return
            size = self.pg.viewport_size
            nx, ny = min(size["width"] - 2, max(1, self.mx + x - c[0])), min(size["height"] - 2, max(1, self.my + y - c[1]))
            if (nx, ny) == (self.mx, self.my):  # at the edge of the page, where a test's mouse stops. A real one doesn't: go to the other side, where the game's cursor stops at the edge
                size = self.pg.viewport_size
                self.move(1 if self.mx > size["width"] / 2 else size["width"] - 2, 1 if self.my > size["height"] / 2 else size["height"] - 2)
                self.pg.wait_for_timeout(100)
                continue
            self.move(nx, ny)
            for _ in range(20):  # the game's cursor follows with the next frame
                self.pg.wait_for_timeout(50)
                if self.cursor() != c:
                    break
        raise LookupError(f"can't reach {x:.0f},{y:.0f} with the game's cursor at {self.cursor()}")

    def reload(self):
        LOG.write("==== page closed and opened again\n")
        self.pg.close()
        self.open()

    def shot(self, name):
        self.shots += 1
        file = OUT / f"{self.name}-{self.shots:02}-{name}.png"
        self.pg.screenshot(path=str(file))
        if Image.open(file).convert("L").getextrema()[1] < 8:  # not even a crosshair (B-208)
            RESULTS.append((f"the picture {file.name} is not black", False, ""))
            print(f"FAIL the picture {file.name} is black", flush=True)

    def state(self, wait=60):
        end = time.time() + wait
        self.pg.evaluate("window.__eoState = null; window.__eoTest = 1;")
        while time.time() < end:
            s = self.pg.evaluate("({s: window.__eoState || null, dead: !!window.__stopped || !!document.querySelector('._eaglercraftX_crash_element')})")
            if s["dead"]:
                raise Crashed("the game crashed")
            if s["s"]:
                return json.loads(s["s"])
            self.pg.wait_for_timeout(30)
        raise Crashed(f"no answer from the game for {wait} s")

    def until(self, what, test, wait=120, picture=True):
        end = time.time() + wait
        s = None
        while time.time() < end:
            s = self.state()
            if test(s):
                return s
            self.pg.wait_for_timeout(150)
        if picture:
            self.shot("stuck")
        raise TimeoutError(f"waited {wait} s for {what}; screen is {s['screen']!r} {s['title']!r}")

    def screen(self, name, wait=120):
        return self.until("screen " + (name or "none"), lambda s: s["screen"] == name and not s["overlay"], wait)

    def point(self, s, gx, gy):
        r = self.pg.evaluate("(() => { const c = document.querySelector('canvas').getBoundingClientRect(); return [c.left, c.top, c.width / document.querySelector('canvas').width]; })()")
        return r[0] + gx * s["scale"] * r[2], r[1] + gy * s["scale"] * r[2]

    def find(self, s, text, kind=None):
        for w in s["widgets"]:
            if (text.lower() in w["text"].lower() if text else True) and (kind is None or kind in w["type"] or kind == "EditBox" and w["type"].startswith("ChatScreen$")):
                return w
        raise LookupError(f"no {text!r} on {s['screen']}: " + ", ".join(w["text"] for w in s["widgets"] if w["text"]))

    def click(self, text, kind=None, double=False):
        s = self.until("loading to end", lambda s: not s["overlay"], 60)
        w = self.find(s, text, kind)
        x, y = self.point(s, w["x"] + w["w"] / 2, w["y"] + w["h"] / 2)
        self.aim(x, y)
        self.pg.wait_for_timeout(120)
        for _ in range(2 if double else 1):
            self.pg.mouse.down()
            self.pg.wait_for_timeout(60)
            self.pg.mouse.up()
            self.pg.wait_for_timeout(60)
        self.pg.wait_for_timeout(250)

    def key(self, k, ms=60):
        if k == "Escape" and bot.PROTOCOL == 498 and self.state()["screen"]:
            k = "Backquote"  # the page's own key to close a menu there: a browser keeps Escape for itself
        self.pg.keyboard.down(k)
        self.pg.wait_for_timeout(ms)
        self.pg.keyboard.up(k)
        self.pg.wait_for_timeout(150)

    def command(self, text, again_after=False, opens=False):
        text = words.now(text, bot.PROTOCOL)
        for last in (0, 0, 1):  # a screen of the game itself can come in between, like while changing dimension
            try:
                for again in range(10):  # "Loading terrain" can come in between and close the chat
                    self.key("t")
                    try:
                        self.until("ChatScreen", lambda s: s["screen"] == "ChatScreen", 6, picture=False)
                        break
                    except TimeoutError:
                        if again == 9:
                            raise
                        if self.state()["screen"] == "ChatScreen":
                            break
                break
            except TimeoutError:
                if last:
                    raise
        self.pg.keyboard.press("Control+a")  # a second T may have been typed into it
        self.pg.keyboard.type(text, delay=15)
        self.key("Enter")
        if opens:  # the command opens a screen itself
            return
        # "Loading terrain" comes right behind some commands, the death screen behind /kill
        dies = text.startswith("/kill") and "@e" not in text
        own = ("InventoryScreen", "CreativeModeInventoryScreen", "AdvancementsScreen", "SocialInteractionsScreen")
        gone = lambda s: s["screen"] == "" and not s["overlay"] or dies and s["screen"] == "DeathScreen" or s["screen"] in own
        try:
            s = self.until("none after the command", gone, 240 if again_after else 40, picture=False)
        except TimeoutError:
            s = self.state()
            if s["screen"] != "ChatScreen" or again_after:
                s = self.until("none after the command", gone, 200)
        if s["screen"] in (*own, "ChatScreen") and not again_after:  # "Loading terrain" closed the chat while it was typed, and the letters were keys
            print("typed again, the chat was closed:", text[:80], flush=True)
            self.key("Escape")
            self.screen("", 20)
            self.command(text, True)

    def menu(self):
        if bot.PROTOCOL == 498:  # the first time it asks about swear words and says who made it
            for _ in range(4):
                s = self.until("the menu", lambda s: s["screen"] in ("TitleScreen", "GuiScreenContentWarning", "NoticeScreen") and not s["overlay"], 400)
                if s["screen"] == "TitleScreen":
                    break
                self.click("Done" if s["screen"] == "GuiScreenContentWarning" else "Understood")
        s = self.screen("TitleScreen", 400)
        return s

    def name_in_log(self):
        """The player's name, as the server saw it."""
        import re
        return re.findall(r"(\w+) joined the game", Path(os.environ["SERVER_DIR"], "logs/latest.log").read_text())[-1]

    def memory(self):
        return self.pg.evaluate("performance.memory ? Math.round(performance.memory.usedJSHeapSize / 1048576) : -1")


NAMES = json.loads(Path(os.environ["NAMES"]).read_text()) if os.environ.get("NAMES") else {}


def named(f):
    """1.14.4's functions have only numbers; a list made from the build's names file tells which is which."""
    return NAMES.get(f[14:-1], f) if NAMES and f.startswith("wasm-function[") else f


class Profile:
    """Where the page's main thread spends its time. Needs a build with names."""

    def __init__(self, g, name):
        self.g, self.name = g, name
        self.cdp = g.ctx.new_cdp_session(g.pg)
        self.cdp.send("Profiler.enable")
        self.cdp.send("Profiler.setSamplingInterval", {"interval": 2000})
        self.cdp.send("Profiler.start")
        self.at = time.time()

    def stop(self):
        self.write(self.cdp.send("Profiler.stop")["profile"], self.name, self.at)

    @staticmethod
    def write(p, title, at):
        nodes = {n["id"]: n for n in p["nodes"]}
        parent = {c: n["id"] for n in p["nodes"] for c in n.get("children", ())}
        self_time, total = {}, {}
        for node, us in zip(p["samples"], p["timeDeltas"]):
            name = named(nodes[node]["callFrame"]["functionName"]) or "(js)"
            self_time[name] = self_time.get(name, 0) + us
            seen = set()
            while node is not None:
                n = named(nodes[node]["callFrame"]["functionName"])
                if n and n not in seen:
                    seen.add(n)
                    total[n] = total.get(n, 0) + us
                node = parent.get(node)
        whole = sum(p["timeDeltas"]) or 1
        with open(OUT / "profile.txt", "a") as f:
            f.write(f"==== {title}, {time.time() - at:.0f} s\n-- itself\n")
            for n, us in sorted(self_time.items(), key=lambda x: -x[1])[:60]:
                f.write(f"{us * 100 / whole:6.2f}%  {n[:170]}\n")
            f.write("-- with everything it calls\n")
            for n, us in sorted(total.items(), key=lambda x: -x[1])[:140]:
                f.write(f"{us * 100 / whole:6.2f}%  {n[:170]}\n")


class WorldProfile:
    """The same for the thread the world runs in. Start it before a world is opened."""

    def __init__(self, g, name):
        self.name, self.at, self.n, self.to, self.answers = name, time.time(), 0, None, {}
        self.g, self.cdp = g, g.ctx.new_cdp_session(g.pg)
        self.cdp.on("Target.attachedToTarget", self.attached)
        self.cdp.on("Target.receivedMessageFromTarget", self.received)
        self.cdp.send("Target.setAutoAttach", {"autoAttach": True, "waitForDebuggerOnStart": False, "flatten": False})

    def attached(self, e):
        if e["targetInfo"]["type"] == "worker":
            self.to = e["sessionId"]
            self.all = getattr(self, "all", []) + [self.to]  # the chunks of the picture have a thread of their own too
            for m, p in (("Profiler.enable", {}), ("Profiler.setSamplingInterval", {"interval": 2000}), ("Profiler.start", {})):
                self.ask(m, p)

    def ask(self, method, params):
        self.n += 1
        self.cdp.send("Target.sendMessageToTarget", {"sessionId": self.to, "message": json.dumps({"id": self.n, "method": method, "params": params})})
        return self.n

    def received(self, e):
        m = json.loads(e["message"])
        if "id" in m:
            self.answers[m["id"]] = m

    def stop(self, again=False):
        if not self.to:
            print("the world's thread was not measured")
            return
        m = {}
        for self.to in getattr(self, "all", [self.to]):
            n = self.ask("Profiler.stop", {})
            end = time.time() + 60
            while n not in self.answers and time.time() < end:
                self.g.pg.wait_for_timeout(200)
            m = self.answers.get(n, {})
            if "result" in m and any("MinecraftServer::" in x["callFrame"]["functionName"] for x in m["result"]["profile"]["nodes"]):
                break
        if "result" in m:
            Profile.write(m["result"]["profile"], self.name, self.at)
        else:
            print("no profile of the world's thread:", str(m)[:200])
        if again:
            self.ask("Profiler.start", {})


class Heap(WorldProfile):
    """Memory that is really in use, of the page and of the world's thread: garbage is thrown away before measuring.

    record() notes what is made from then on, what_stayed() writes to memory.txt what of that is still there, by the code that made it."""

    def __init__(self, g):
        self.workers, self.file = [], None
        super().__init__(g, "heap")
        g.pg.wait_for_timeout(500)
        sizes = {}
        for self.to in list(self.workers):  # one of them only keeps the time
            sizes[self.to] = self.world("Runtime.getHeapUsage", wait=20).get("usedSize", 0)
        self.to = max(sizes, key=sizes.get) if sizes else None

    def attached(self, e):
        if e["targetInfo"]["type"] == "worker":
            self.workers.append(e["sessionId"])

    def received(self, e):
        m = json.loads(e["message"])
        if m.get("method") == "HeapProfiler.addHeapSnapshotChunk":
            if self.file:
                self.file.write(m["params"]["chunk"])
        elif "id" in m:
            self.answers[m["id"]] = m

    def snapshot(self, path):
        """Everything in the memory, to path-page and path-world, for heap.py."""
        import heap
        began = time.time()
        BEAT[0] = began + 1500  # long, but not frozen
        self.used()
        heap.take(self.cdp, path + "-page")
        with open(path + "-world", "w") as self.file:
            self.world("HeapProfiler.takeHeapSnapshot", {"reportProgress": False, "captureNumericValue": False}, 600)
        self.file = None
        BEAT[0] = time.time()
        print(f"snapshot {path[-1]}: {time.time() - began:.0f} s, MB:", *(os.path.getsize(path + x) >> 20 for x in ("-page", "-world")), flush=True)

    def compare(self, a, b, title):
        import heap
        for x in ("-page", "-world"):
            BEAT[0] = time.time() + 1500
            with open(OUT / f"heap{x}.txt", "a") as f:
                f.write(f"######## {title}\n")
            try:
                heap.compare(a + x, b + x, OUT / f"heap{x}.txt")
            except Exception as e:
                print("not compared:", repr(e)[:300], flush=True)
        BEAT[0] = time.time()

    def world(self, method, params={}, wait=60):
        if not self.to:
            return {}
        try:
            n = self.ask(method, params)
        except Exception as e:  # the world was closed
            print("the world's thread is gone:", str(e)[:80])
            self.to = None
            return {}
        end = time.time() + wait
        while n not in self.answers and time.time() < end:
            self.g.pg.wait_for_timeout(100)
        return self.answers.pop(n, {}).get("result", {})

    def used(self):
        """MB of the page, MB of the world."""
        self.cdp.send("HeapProfiler.collectGarbage")
        self.world("HeapProfiler.collectGarbage")
        return tuple(round(h.get("usedSize", -1048576) / 1048576) for h in (self.cdp.send("Runtime.getHeapUsage"), self.world("Runtime.getHeapUsage")))

    def record(self):
        how = {"samplingInterval": 65536}
        self.cdp.send("HeapProfiler.stopSampling") if self.name == "recording" else None
        self.world("HeapProfiler.stopSampling") if self.name == "recording" else None
        self.name = "recording"
        self.cdp.send("HeapProfiler.startSampling", how)
        self.world("HeapProfiler.startSampling", how)

    def what_stayed(self, title):
        for name, p in (("page", self.cdp.send("HeapProfiler.getSamplingProfile")), ("world", self.world("HeapProfiler.getSamplingProfile"))):
            if "profile" not in p:
                continue
            itself, whole = {}, {}

            def walk(n, above):
                f = n["callFrame"]["functionName"] or "(js)"
                size = n["selfSize"]
                itself[f] = itself.get(f, 0) + size
                above = above | {f}
                for a in above:
                    whole[a] = whole.get(a, 0) + size
                for c in n.get("children", ()):
                    walk(c, above)

            sys.setrecursionlimit(20000)
            walk(p["profile"]["head"], frozenset())
            with open(OUT / "memory.txt", "a") as f:
                for what, table, many in (("made by", itself, 25), ("made by, with everything it calls", whole, 90)):
                    f.write(f"==== {title}, {name}: {what}\n")
                    for n, b in sorted(table.items(), key=lambda x: -x[1])[:many]:
                        f.write(f"{b / 1048576:8.1f} MB  {n[:170]}\n")


def new_world(g, name, creative=True, seed=""):
    if bot.PROTOCOL == 498:
        import v1144
        return v1144.new_world(g, name, creative, seed)
    g.click("Singleplayer")
    s = g.until("world list", lambda s: s["screen"] in ("SelectWorldScreen", "CreateWorldScreen"), 180)
    if s["screen"] == "SelectWorldScreen":
        g.click("Create New World")
        g.screen("CreateWorldScreen", 180)
    g.shot("create")
    g.click("New World", "EditBox")
    g.pg.keyboard.press("Control+a")
    g.pg.keyboard.type(name, delay=20)
    if creative:
        g.click("Game Mode")
        g.click("Game Mode")
    s = g.state()
    check("world name typed", any(w["text"] == name for w in s["widgets"] if "EditBox" in w["type"]), name)
    start = time.time()
    w = None
    try:
        w = WorldProfile(g, "WORLD THREAD, making a world")
    except Exception as e:
        print("not measured:", e)
    g.click("Create New World", "Button")
    try:
        enter(g)
    finally:
        if w:
            w.stop()
    check("new world opens", True, f"{time.time() - start:.0f} s")


def enter(g, wait=600):
    end = time.time() + wait
    shot = time.time() + 20
    while time.time() < end:
        s = g.state(180)
        if "world" in s and s["screen"] in ("", "PauseScreen"):
            break
        if s["screen"] == "WorldCrashedScreen":
            g.shot("world-crashed")
            raise Crashed("the world stopped while it opened")
        if s["screen"] in ("BackupConfirmScreen", "ConfirmScreen"):
            g.shot("asks")
            g.click("Proceed" if s["screen"] == "ConfirmScreen" else "I Know")
        if time.time() > shot:
            shot = time.time() + 60
            g.shot("loading")
        g.pg.wait_for_timeout(500)
    else:
        g.shot("stuck")
        raise TimeoutError(f"the world didn't open in {wait} s; screen {s['screen']!r} {s['title']!r}")
    if s["screen"] == "PauseScreen":
        g.click("Back to Game")
        g.screen("", 30)


def leave(g):
    # back to the middle, so the game's cursor can reach everything
    g.move(W // 2, H // 2, steps=4)
    g.key("Escape")
    s = g.until("pause menu", lambda s: s["screen"] == "PauseScreen", 20)
    g.shot("pause")
    if any("Save and Quit" in w["text"] for w in s["widgets"]):
        g.click("Save and Quit")
        g.menu()
    else:
        g.click("Disconnect")  # a server: back to the list
        g.until("the menus", lambda s: "world" not in s and s["screen"] in ("JoinMultiplayerScreen", "TitleScreen"), 60)


# ---------------------------------------------------------------- tests

def t_menu(g):
    g.pg.set_viewport_size({"width": 1280, "height": 720})
    s = g.menu()
    g.pg.wait_for_timeout(3000)
    s = g.state()
    check("menu is fluent", s["fps"] >= 10, f"{s['fps']} fps")
    g.shot("menu")
    for b in ("Singleplayer", "Multiplayer", "Realms", "Options", "Edit Profile"):
        check("menu has " + b, any(b.lower() in w["text"].lower() for w in s["widgets"]), [w["text"] for w in s["widgets"]])


def t_world(g):
    g.menu()
    new_world(g, "Test one")
    g.pg.wait_for_timeout(5000)
    s = g.state()
    g.shot("world")
    a = s["world"]
    g.pg.screenshot(path=str(OUT / "world-first.png"))
    check("fps", s["fps"] > 0, f"{s['fps']} fps, {a['chunks']} chunks, {a['entities']} entities, {g.memory()} MB")
    check("mouse locked in the world", s["grabbed"], s["grabbed"])
    p = Profile(g, "standing in the world")
    g.pg.wait_for_timeout(15000)
    p.stop()
    w = WorldProfile(g, "WORLD THREAD, playing")
    g.pg.wait_for_timeout(20000)
    w.stop()
    s = g.state()
    check("fps after 20 s", s["fps"] > 0, f"{s['fps']} fps, {s['world']['chunks']} chunks, {g.memory()} MB")
    far = walk(g)
    check("walking moves the player", far > 2, f"{far:.1f} blocks in 1.5 s")
    b = g.state()["world"]
    g.move(g.mx + 100, g.my + 60, steps=12)
    c = g.state()["world"]
    check("mouse turns the camera", abs(c["yaw"] - b["yaw"]) + abs(c["pitch"] - b["pitch"]) > 1, f"{b['yaw']:.0f}/{b['pitch']:.0f} -> {c['yaw']:.0f}/{c['pitch']:.0f}")
    g.command("/fill ~-1 ~ ~-1 ~1 ~2 ~4 air")  # it may have walked against a hill, or stand in tall grass
    g.command("/fill ~-1 ~-1 ~1 ~1 ~-1 ~4 dirt")
    g.command("/tp @s ~ ~ ~ 0 50")
    g.command("/give @s stone 64")
    try:
        s = g.until("the stone", lambda s: any(i.startswith("stone ") for i in s["world"]["items"]), 30)
    except TimeoutError:
        s = g.state()
    check("commands work", any("stone" in i for i in s["world"]["items"]), s["chat"][:3])
    slot = next((i for i, v in enumerate(s["world"]["items"][:9]) if v.startswith("stone ")), 0)
    g.key(str(slot + 1))
    # a world that is seconds behind hasn't confirmed the teleport yet, and Minecraft refuses blocks until then (B-803)
    for n in range(20):
        asked, word = time.time(), f"ready{n}{int(time.time()) % 10000}"
        g.command(f"/say {word}")
        g.until("the world's answer", lambda s: any(word in c for c in s["chat"]), 60)
        if time.time() - asked < 3:
            break
    before = g.state()["world"]["hit"]
    g.pg.mouse.down(button="right"); g.pg.wait_for_timeout(80); g.pg.mouse.up(button="right")
    clicked, after = time.time(), before
    while time.time() - clicked < 8 and not after.startswith("stone "):
        g.pg.wait_for_timeout(200)
        after = g.state()["world"]["hit"]
    took = time.time() - clicked
    g.pg.wait_for_timeout(1000)  # and the world mustn't take it back
    after = g.state()["world"]["hit"]
    check("placing a block", after.startswith("stone "), f"{before} -> {after}, {took:.1f} s")
    g.pg.mouse.down(); g.pg.wait_for_timeout(80); g.pg.mouse.up()
    g.pg.wait_for_timeout(1200)
    broken = g.state()["world"]["hit"]
    check("breaking a block", broken != after, f"{after} -> {broken}")
    g.pg.mouse.down(button="right"); g.pg.wait_for_timeout(80); g.pg.mouse.up(button="right")
    g.pg.wait_for_timeout(1200)
    placed = g.state()["world"]["hit"]
    g.key("e")
    s = g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
    g.pg.wait_for_timeout(800)
    g.shot("inventory")
    g.key("Escape")
    s = g.screen("", 20)
    end = g.state()["world"]
    check("the camera stood still in the inventory", abs(end["yaw"]) + abs(end["pitch"] - 50) < 1, f"{end['yaw']:.1f} {end['pitch']:.1f}")
    # the mouse goes back to the middle, and the camera turns with it: 0.15 degrees per pixel. The first movement after a screen is left out, as in Java.
    dx, dy = (W // 2 - g.mx) * 0.15, (H // 2 - g.my) * 0.15
    g.move(W // 2, H // 2, steps=4)
    g.pg.wait_for_timeout(500)
    a = g.state()["world"]
    ok = min(0, dx) - 0.3 <= a["yaw"] <= max(0, dx) + 0.3 and min(0, dy) - 0.3 <= a["pitch"] - 50 <= max(0, dy) + 0.3
    g.key("Escape")
    g.until("pause menu", lambda s: s["screen"] == "PauseScreen", 20)
    g.shot("pause")
    b = g.state()["world"]
    ok = ok and abs(a["yaw"] - b["yaw"]) + abs(a["pitch"] - b["pitch"]) < 0.3
    check("the camera only turns as far as the mouse moves", ok, f"mouse {dx:.1f} {dy:.1f}, camera {a['yaw']:.1f} {a['pitch'] - 50:.1f}, in the pause menu {b['yaw']:.1f} {b['pitch'] - 50:.1f}")
    g.click("Save and Quit")
    g.menu()
    check("save and quit", True)
    g.pg.wait_for_timeout(500)
    check("the browser's own mouse is back in the main menu", not g.pg.evaluate("!!document.pointerLockElement"))
    g.shot("after-quit")
    g.reload()
    g.menu()
    check("the game starts a second time", True)
    g.click("Singleplayer")
    g.screen("SelectWorldScreen", 120)
    g.pg.wait_for_timeout(1500)
    g.shot("list")
    g.click("Test one")
    g.click("Play Selected World")
    enter(g)
    g.pg.wait_for_timeout(4000)
    s = g.state()["world"]
    check("the camera looks the same way after a reload", abs(s["yaw"] - b["yaw"]) + abs(s["pitch"] - b["pitch"]) < 0.3, f"{b['yaw']:.1f} {b['pitch']:.1f} -> {s['yaw']:.1f} {s['pitch']:.1f}")
    g.shot("reopened")
    g.command("/tp @s ~ ~ ~ 0 50")
    g.pg.wait_for_timeout(1500)
    s = g.state()["world"]
    check("the world opens again after a reload", True)
    check("same place after a reload", abs(s["x"] - end["x"]) + abs(s["z"] - end["z"]) < 1.5, f"{end['x']:.1f},{end['z']:.1f} -> {s['x']:.1f},{s['z']:.1f}")
    check("same items after a reload", s["items"] == end["items"], "")
    check("the placed block is still there", s["hit"] == placed, f"{placed} -> {s['hit']}")
    leave(g)


def walk(g, ms=1500):
    """Walks, in another direction if something is in the way. Returns how far."""
    best = 0
    for turn in range(4):
        a = g.state()["world"]
        g.pg.keyboard.down("w")
        g.key(" ", ms)
        g.pg.keyboard.up("w")
        b = g.state()["world"]
        best = max(best, ((a["x"] - b["x"]) ** 2 + (a["z"] - b["z"]) ** 2) ** 0.5)
        if best > 2:
            break
        g.move(g.mx + (150 if g.mx < W // 2 else -150), g.my, steps=5)
        if turn == 1:
            g.command("/tp @s ~ ~ ~ ~90 0")  # the mouse only goes back and forth, and a tree is wider than that
            g.pg.wait_for_timeout(500)
    return best


def use(g, button="right", ms=80):
    g.pg.mouse.down(button=button); g.pg.wait_for_timeout(ms); g.pg.mouse.up(button=button)
    g.pg.wait_for_timeout(1200)


def use_at(g, button="left"):
    g.pg.mouse.down(button=button); g.pg.wait_for_timeout(70); g.pg.mouse.up(button=button)


def put_block(g, block, again=2):
    """Places a block in front of the player and says what is there when the world has answered."""
    g.command(f"/item replace entity @s weapon.mainhand with {block} 64")
    g.command("/tp @s ~ ~ ~ 0 50")
    g.until("the block in the hand", lambda s: any(i.startswith(block + " ") for i in s["world"]["items"]), 30)
    g.pg.wait_for_timeout(700)
    was = g.state()
    use(g)
    hit = g.state()["world"]["hit"]
    end = time.time() + 8
    while time.time() < end and not hit.startswith(block):  # a slow page
        g.pg.wait_for_timeout(200)
        hit = g.state()["world"]["hit"]
    # a slow world answers later. When it answers this, it has placed the block too.
    before = g.state()["chat"][:1]
    if not hit.startswith(block):
        g.shot("nothing-placed")
        print(f"     the click placed nothing: mouse held {was['grabbed']}, screen {was['screen']!r}, looked at {was['world']['hit']}, now {hit}", flush=True)
    g.command("/time query day")
    g.until("the world's answer", lambda s: s["chat"][:1] != before, 60)
    g.pg.wait_for_timeout(500)
    now = g.state()["world"]["hit"]
    if now != hit:  # like in Java: a click before a slow world has moved the player is refused, and the block goes away again
        print(f"     the world took the block back: {hit} -> {now}", flush=True)
        if again:
            return put_block(g, block, again - 1)
    if not now.startswith(block) and again:
        return put_block(g, block, again - 1)
    return now


def open_world(g, name):
    g.menu()
    g.click("Singleplayer")
    g.screen("SelectWorldScreen", 120)
    g.pg.wait_for_timeout(2500)
    g.click(name)
    g.click("Play Selected World")
    enter(g)
    g.pg.wait_for_timeout(4000)
    g.command("/tp @s ~ ~ ~ 0 50")  # look where put_block looks
    g.pg.wait_for_timeout(2500)
    s = g.state()["world"]
    check("the player stands on the ground", s["y"] > -60 and s["alive"], f"height {s['y']:.1f}")
    return s


def t_save(g):
    """Losing a world is the worst bug there is."""
    g.menu()
    new_world(g, "Keep")
    g.pg.wait_for_timeout(5000)
    g.command("/fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 stone")  # the spawn can be on a tree
    g.command("/fill ~-3 ~ ~-3 ~3 ~3 ~3 air")  # or inside of a bush, where no block fits in front of the player
    hit = put_block(g, "gold_block")
    check("a block to look for", hit.startswith("gold_block"), hit)
    stood = "{x:.2f} {y:.2f} {z:.2f}".format(**g.state()["world"])
    began, n = time.time(), g.state()["saves"]
    g.until("two saves", lambda s: s["saves"] >= n + 2, 400)  # the first one may have begun before the block
    check("saves by itself", True, f"2 saves in {time.time() - began:.0f} s")
    g.reload()  # closes the tab without a word to the game
    s = open_world(g, "Keep")
    if s["hit"] != hit:  # an animal can push the player aside while the test waits for the saves
        print(f"     moved from {stood} to {s['x']:.1f} {s['y']:.1f} {s['z']:.1f}")
        g.command(f"/tp @s {stood} 0 50")
        g.pg.wait_for_timeout(2500)
        s = g.state()["world"]
    check("tab closed without saving: the world is still there", s["hit"] == hit, f"{hit} -> {s['hit']}")

    # the same world in a second tab
    two = Game(g.ctx, "save-tab2")
    two.menu()
    two.click("Singleplayer")
    two.screen("SelectWorldScreen", 120)
    two.pg.wait_for_timeout(5000)
    v = two.state()
    two.shot("list")
    try:
        two.click("Keep")
        v = two.state()
        play = two.find(v, "Play Selected World")
        check("a second tab can't open the same world", not play["active"], play)
    finally:
        two.pg.close()
    g.pg.bring_to_front()

    # paused: saved at once. Then the tab dies in the middle of it.
    g.state()
    if g.state()["screen"] == "PauseScreen":
        g.click("Back to Game")
        g.screen("", 30)
    hit = put_block(g, "diamond_block")
    g.move(W // 2, H // 2, steps=4)
    n = g.state()["saves"]
    g.key("Escape")
    g.until("the save when pausing", lambda s: s["saves"] > n, 120)
    g.pg.wait_for_timeout(20000)  # the first one can be an automatic save that began before the block. What is around the player is written first
    subprocess.run(["pkill", "-9", "-f", "type=renderer"])  # like a browser that crashes. The page is gone from here on.
    time.sleep(1)
    try:
        g.pg.close()
    except Exception:
        pass
    g.open()
    s = open_world(g, "Keep")
    check("browser killed right after a pause: nothing is lost", s["hit"] == hit, f"{hit} -> {s['hit']}")
    leave(g)

    # out and in again
    g.click("Singleplayer")
    g.screen("SelectWorldScreen", 120)
    g.pg.wait_for_timeout(2500)
    g.click("Keep")
    g.click("Edit")
    g.screen("EditWorldScreen", 60)
    g.shot("edit")
    with g.pg.expect_download() as d:
        g.click("Export World")
    file = OUT / d.value.suggested_filename
    d.value.save_as(file)
    import zipfile
    names = zipfile.ZipFile(file).namelist()
    check("export gives a zip of the world", zipfile.ZipFile(file).testzip() is None and "Keep/level.dat" in names and any("/region/r." in n for n in names),
          f"{len(names)} files, {file.stat().st_size // 1024} KB")
    g.screen("EditWorldScreen", 120)
    g.click("Cancel")
    g.screen("SelectWorldScreen", 60)
    with g.pg.expect_file_chooser() as c:
        g.click("Import World")
    c.value.set_files(file)
    g.screen("SelectWorldScreen", 300)
    g.pg.wait_for_timeout(2500)
    g.shot("imported")
    file.unlink()  # worlds aren't test results
    rows = [w["text"] for w in g.state()["widgets"] if "Keep" in w["text"]]
    check("the imported world is in the list", len(rows) == 2, rows)
    s = open_world_row(g, "Keep (1)")
    check("the imported world opens and is the same", s["hit"] == hit, f"{hit} -> {s['hit']}")

    # F3 and C for ten seconds is Minecraft's own way to try a crash
    g.command("/tp @s ~ ~ ~-1.5 0 50")  # room for a third block
    hit = put_block(g, "emerald_block")
    g.pg.keyboard.down("F3")
    g.pg.keyboard.down("c")
    try:
        g.pg.wait_for_function("window.__stopped", timeout=40000)
        g.pg.keyboard.up("c")
        g.pg.keyboard.up("F3")
        g.pg.wait_for_timeout(1000)
        g.shot("crash")
        text = g.pg.input_value("#stop_text")
        check("a crash shows a report", "Manually triggered debug crash" in text and bot.VERSION + " U" in text and g.pg.is_visible("#stop_copy"), text[:150])
    finally:
        g.pg.wait_for_timeout(8000)
    g.reload()
    s = open_world(g, "Keep (1)" if any("Keep (1)" in r for r in rows) else "Keep")
    check("after a crash the world still opens", True, s["hit"])
    leave(g)


def open_world_row(g, name):
    s = g.state()
    # an imported world shows the same name, below the one it came from
    row = [w for w in s["widgets"] if name in w["text"]] or [w for w in s["widgets"] if name.split(" (")[0] in w["text"]][-1:]
    x, y = g.point(s, row[0]["x"] + row[0]["w"] / 2, row[0]["y"] + row[0]["h"] / 2)
    g.aim(x, y)
    g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
    g.pg.wait_for_timeout(300)
    g.click("Play Selected World")
    enter(g)
    g.pg.wait_for_timeout(4000)
    g.command("/tp @s ~ ~ ~ 0 50")  # look where put_block looks
    g.pg.wait_for_timeout(2500)
    s = g.state()["world"]
    check("the player stands on the ground", s["y"] > -60 and s["alive"], f"height {s['y']:.1f}")
    return s


def add_server(g, name, address):
    g.click("Add Server")
    g.until("add server", lambda s: s["screen"].startswith(("EditServerScreen", "ManageServerScreen", "AddServer")), 30)
    s = g.state()
    boxes = [w for w in s["widgets"] if "EditBox" in w["type"]]
    for box, text in zip(boxes, (name, address)):
        g.aim(*g.point(s, box["x"] + 20, box["y"] + 10))
        g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
        g.pg.wait_for_timeout(200)
        g.pg.keyboard.press("Control+a")
        g.pg.keyboard.type(text, delay=20)
    g.shot("add")
    g.click("Done")
    g.screen("JoinMultiplayerScreen", 30)


def server_log(text, wait=20):
    end = time.time() + wait
    while time.time() < end:
        if text in Path(os.environ["SERVER_DIR"], "logs/latest.log").read_text():
            return True
        NOW.pg.wait_for_timeout(500)  # never time.sleep: that would stop everything Playwright does for the page
    return False


def server_do(command):
    with open(Path(os.environ["SERVER_DIR"], "in"), "w") as f:
        f.write(command + "\n")


def t_server(g):
    """Joins Mojang's own 1.20.4 server through a Wisp server, both on this machine."""
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    g.shot("multiplayer")
    add_server(g, "Test server", "play.example.com")
    p = Profile(g, "server list")
    g.pg.wait_for_timeout(15000)
    p.stop()
    g.shot("list")
    s = g.state()
    check("server list is fluent", s["fps"] >= 10, f"{s['fps']} fps")
    row = next((w for w in s["widgets"] if "Test server" in w["text"]), None)
    if not check("server is in the list", row, [w["text"] for w in s["widgets"]]):
        return
    for turn in range(2):
        g.click("Test server")
        p = Profile(g, f"joining a server ({turn + 1})")
        try:
            g.click("Join Server")
            enter(g, 180)
        finally:
            p.stop()
        p = Profile(g, f"on the server ({turn + 1})")
        g.pg.wait_for_timeout(6000)
        s = g.state()
        p.stop()
        g.shot(f"joined{turn}")
        me = g.pg.evaluate("1") and s["world"]
        check(f"joined a Java server ({turn + 1})", server_log("joined the game"), f"{me['chunks']} chunks, {s['fps']} fps")
        if turn == 0:
            name = g.name_in_log()
            server_do(f"op {name}")
            server_do("gamerule fallDamage false")  # spawn is next to a cliff
            server_do("difficulty peaceful")
            far = walk(g)
            for turn_away in range(3):  # the spawn can be right in front of a wall
                if far > 2:
                    break
                server_do(f"execute as {name} at @s run tp @s ~ ~ ~ ~90 0")
                g.pg.wait_for_timeout(1500)
                far = walk(g)
            check("walking on the server", far > 2, f"{far:.1f} blocks in 1.5 s")
            g.command("hello from the browser")
            check("chat reaches the server", server_log("hello from the browser"))
            server_do("say hello from the server")
            check("chat comes back", g.until("chat", lambda s: any("hello from the server" in c for c in s["chat"]), 20))
            g.command("/give @s diamond_block 5")
            check("commands on the server", g.until("items", lambda s: any(i.startswith("diamond_block") for i in s["world"]["items"]), 20))
            server_do(f"execute at {name} run summon pig ~2 ~ ~")
            g.pg.wait_for_timeout(1500)
            g.shot("pig")
        g.move(W // 2, H // 2, steps=4)
        g.key("Escape")
        g.until("pause menu", lambda s: s["screen"] == "PauseScreen", 20)
        g.click("Disconnect")
        g.screen("JoinMultiplayerScreen", 60)
        check(f"left the server ({turn + 1})", server_log("left the game"))
    name = g.name_in_log()
    g.click("Test server")
    g.click("Join Server")
    enter(g, 180)
    server_do(f"kick {name} Test kick")
    s = g.until("kicked", lambda s: "Disconnected" in s["screen"], 30)
    g.shot("kicked")
    check("a kick shows its reason", any("Test kick" in w["text"] for w in s["widgets"]) or "Test kick" in str(s), s["title"])
    check("M9 the mouse is free after a kick", not s["grabbed"] and not g.pg.evaluate("!!document.pointerLockElement"))


HIDE = """v => { Object.defineProperty(document, 'visibilityState', { get: () => v, configurable: true });
    Object.defineProperty(document, 'hidden', { get: () => v === 'hidden', configurable: true });
    document.dispatchEvent(new Event('visibilitychange')); window.dispatchEvent(new Event(v === 'hidden' ? 'blur' : 'focus')); }"""


def t_keys(g):
    """Keyboard, clipboard, window sizes, a hidden tab and a lost graphics card."""
    g.ctx.grant_permissions(["clipboard-read", "clipboard-write"])
    g.menu()
    g.click("Singleplayer")  # the first key after loading works without another click
    g.until("new world", lambda s: s["screen"] in ("SelectWorldScreen", "CreateWorldScreen"), 180)
    for _ in range(3):
        if g.state()["screen"] != "TitleScreen":
            g.key("Escape")
            g.pg.wait_for_timeout(700)
    new_world(g, "Keys")
    g.pg.wait_for_timeout(5000)
    s = g.state()
    x, y, z = (int(s["world"][k] // 1) for k in "xyz")
    g.command("/fill ~-15 ~-1 ~-2 ~15 ~-1 ~40 stone")
    g.command("/fill ~-15 ~ ~-2 ~15 ~5 ~40 air")
    home = f"/tp @s {x + 0.5} {y} {z + 0.5} 0 0"

    def run(before, ms=1500):
        g.command(home)
        a = g.until("back at the start", lambda s: abs(s["world"]["z"] - z - 0.5) < 0.1 and s["screen"] == "", 30)["world"]["z"]
        g.pg.wait_for_timeout(300)
        before()
        path = []
        for _ in range(ms // 250):
            g.pg.wait_for_timeout(250)
            path.append(round(g.state()["world"]["z"] - a, 1))
        print("path:", path)
        g.pg.keyboard.up("w")
        g.pg.wait_for_timeout(300)
        return g.state()["world"]["z"] - a

    slow = run(lambda: g.pg.keyboard.down("w"))

    def twice():
        g.pg.keyboard.down("w"); g.pg.wait_for_timeout(70); g.pg.keyboard.up("w"); g.pg.wait_for_timeout(70); g.pg.keyboard.down("w")

    fast = max(run(twice), run(twice))
    sprints = fast > slow * 1.25
    for _ in range(3):  # a slow machine can miss one of the taps
        twice()
        g.pg.wait_for_timeout(600)
        sprints |= g.state()["world"]["sprinting"]
        if sprints:
            break
        g.pg.keyboard.up("w")
        g.pg.wait_for_timeout(600)
    for _ in range(3):  # a slow machine can take the end of the last run and this tap for two taps
        g.pg.keyboard.up("w")
        g.pg.wait_for_timeout(1500)
        g.pg.keyboard.down("w")
        g.pg.wait_for_timeout(600)
        walks = not g.state()["world"]["sprinting"]
        if walks:
            break
    g.pg.keyboard.up("w")
    check("double-tap W sprints", sprints and walks, f"sprinting after two taps {sprints}, walking after one {walks}; {slow:.1f} blocks and {fast:.1f} blocks")
    g.key("/")
    s = g.screen("ChatScreen", 20)
    check("/ opens the chat with a slash", g.find(s, "", "EditBox")["text"] == "/", g.find(s, "", "EditBox")["text"])
    g.pg.keyboard.type("gamem", delay=30)
    g.pg.wait_for_timeout(1000)
    g.key("Tab")
    g.pg.wait_for_timeout(500)
    text = g.find(g.state(), "", "EditBox")["text"]
    check("Tab completes commands and stays in the game", text.startswith("/gamemode"), text)
    g.pg.keyboard.press("Control+a")
    g.key("Backspace")
    check("Ctrl+A and Backspace", g.find(g.state(), "", "EditBox")["text"] == "")
    g.pg.evaluate("navigator.clipboard.writeText('pasted text')")
    g.pg.keyboard.press("Control+v")
    g.pg.wait_for_timeout(700)
    text = g.find(g.state(), "", "EditBox")["text"]
    check("paste", text == "pasted text", text)
    g.pg.keyboard.press("Control+a"); g.pg.keyboard.press("Control+c")
    g.pg.wait_for_timeout(500)
    g.pg.keyboard.type("x")
    g.pg.wait_for_timeout(200)
    check("copy", g.pg.evaluate("navigator.clipboard.readText()") == "pasted text", g.pg.evaluate("navigator.clipboard.readText()"))
    g.key("Backspace")
    # what a real keyboard sends: French \u00e9 on the 2 key, a dead key before \u00ea, a Russian letter, Spanish \u00f1, German \u00fc
    cdp = g.ctx.new_cdp_session(g.pg)
    for key, code, number in (("h", "KeyH", 72), ("\u00e9", "Digit2", 50), ("Dead", "BracketLeft", 219), ("\u00ea", "KeyE", 69), ("\u0436", "Semicolon", 186), ("\u00f1", "Semicolon", 192), ("\u00fc", "BracketLeft", 186)):
        one = {"key": key, "code": code, "windowsVirtualKeyCode": number, "nativeVirtualKeyCode": number}
        cdp.send("Input.dispatchKeyEvent", {"type": "keyDown", **one, **({"text": key} if len(key) == 1 else {})})
        cdp.send("Input.dispatchKeyEvent", {"type": "keyUp", **one})
        g.pg.wait_for_timeout(60)
    g.pg.wait_for_timeout(500)
    text = g.find(g.state(), "", "EditBox")["text"]
    check("letters of other keyboards", text == "h\u00e9\u00ea\u0436\u00f1\u00fc", text)
    g.key("Escape")
    g.screen("", 20)
    top = g.pg.evaluate("[scrollX, scrollY, location.href]")
    for k in (" ", "ArrowDown", "ArrowUp", "PageDown", "F1", "F1", "F5", "F5", "F5", "Backspace", "Tab"):
        g.key(k)
    check("game keys don't move or reload the page", g.pg.evaluate("[scrollX, scrollY, location.href]") == top and g.state()["world"] is not None)
    g.key("F3")
    g.pg.wait_for_timeout(1500)
    g.shot("f3")
    g.key("F3")

    # the window changes while playing
    for w, h in ((640, 360), (1600, 900), (320, 240), (W, H)):
        g.pg.set_viewport_size({"width": w, "height": h})
        g.pg.wait_for_timeout(1200)
        s = g.state()
        g.shot(f"window-{w}x{h}")
        size = g.pg.evaluate("(() => { const c = document.querySelector('canvas'); return [c.width, c.height]; })()")
        check(f"window {w}x{h} in a world", size == [w, h] and "world" in s, size)

    # a tab in the background: the world stands still, nothing piles up, nobody is thrown out
    if g.state()["screen"] == "PauseScreen":
        g.click("Back to Game")
        g.screen("", 20)
    a = g.state()["world"]["time"]
    g.pg.evaluate(HIDE, "hidden")
    g.pg.wait_for_timeout(100000)
    g.pg.evaluate(HIDE, "visible")
    g.pg.wait_for_timeout(1500)
    s = g.state()
    check("100 seconds in the background: still in the world", "world" in s and "Disconnect" not in s["screen"], s["screen"])
    check("and the time stood still", s["world"]["time"] - a < 200, s["world"]["time"] - a)
    if s["screen"] == "PauseScreen":
        g.click("Back to Game")
        s = g.screen("", 20)
    ticks = []
    for _ in range(3):  # a slow computer may still be saving the world
        a = g.state()["world"]["time"]
        g.pg.wait_for_timeout(5000)
        n = g.state()["world"]["time"] - a
        ticks.append(n)
        if 80 < n < 130:
            break
    check("20 ticks a second afterwards, no catching up", 70 < n < 130, f"{n} ticks in 5 s")

    # the graphics card goes away
    hit = put_block(g, "lapis_block")
    g.pg.evaluate("document.querySelector('canvas').getContext('webgl2').getExtension('WEBGL_lose_context').loseContext()")
    g.pg.wait_for_function("window.__stopped", timeout=30000)
    saved = True
    try:
        g.pg.wait_for_function("document.getElementById('stop_world').textContent.includes('is saved')", timeout=90000)
    except Exception:
        saved = False
    check("lost graphics: says when the world is saved", saved, g.pg.inner_text("#stop_world"))
    g.shot("graphics-lost")
    check("lost graphics: says so", "graphics" in g.pg.inner_text("#stop_title"), g.pg.inner_text("#stop_title"))
    g.reload()
    s = open_world(g, "Keys")
    check("lost graphics: the world was saved", s["hit"] == hit, f"{hit} -> {s['hit']}")
    leave(g)


def t_trouble(g):
    """Servers that aren't there or misbehave: a clear message each time, and back to the menu."""
    import fake
    fake.start()
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    for name, address, wait, words in (
            ("server that is off", "off.example.com:25589", 60, ("nothing answered",)),
            ("older server", "old.example.com:25581", 60, ("1.19.4",)),
            ("server that hangs up", "bye.example.com:25582", 60, ("nothing answered",)),
            ("server that sends garbage", "bad.example.com:25584", 60, ("",)),
            ("server that never answers", "quiet.example.com:25583", 60, ("timed out",))):
        g.click("Direct Connection")
        s = g.screen("DirectJoinServerScreen", 30)
        box = g.find(s, "", "EditBox")
        g.aim(*g.point(s, box["x"] + 20, box["y"] + 10))
        use_at(g)
        g.pg.keyboard.press("Control+a")
        g.pg.keyboard.type(address, delay=15)
        began = time.time()
        g.click("Join Server")
        try:
            s = g.until("a message", lambda s: s["screen"] == "DisconnectedScreen", wait)
            g.pg.wait_for_timeout(500)
            g.shot(name.replace(" ", "-"))
            text = " | ".join(w["text"] for w in s["widgets"])
            check(name + ": says what happened", any(w in text.lower() for w in words), f"{text[-160:]} after {time.time() - began:.0f} s")
            g.click("Back")
            g.screen("JoinMultiplayerScreen", 30)
        except (TimeoutError, LookupError) as e:
            check(name, False, e)
            for _ in range(4):
                if g.state()["screen"] == "JoinMultiplayerScreen":
                    break
                g.key("Escape")
    check("servers see our version", fake.LOGINS and set(fake.LOGINS) == {bot.PROTOCOL}, fake.LOGINS)
    g.key("Escape")
    g.menu()
    check("back in the menu after all of them", True)


def t_account(g):
    """Sign in with Microsoft and join a server that checks accounts. All services are stand-ins on this machine."""
    import account
    account.start()
    process, log = account.server()
    g.pg.add_init_script(account.PAGE)
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.pg.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    add_server(g, "Accounts", "accounts.example.com:25566")
    g.pg.wait_for_timeout(4000)

    def join():
        g.click("Accounts")
        g.click("Join Server")

    # not signed in
    join()
    s = g.until("refused", lambda s: s["screen"] == "DisconnectedScreen", 90)
    g.shot("not-signed-in")
    reason = " | ".join(w["text"] for w in s["widgets"])
    check("without an account the server says no", "session" in reason.lower() or "microsoft" in reason.lower(), reason)
    g.click("Back")
    g.screen("JoinMultiplayerScreen", 30)
    g.key("Escape")
    g.menu()

    g.click("Edit Profile")
    g.until("profile", lambda s: "Profile" in s["screen"], 30)
    g.shot("profile")
    g.click("Sign in with Microsoft")
    g.screen("AccountsScreen", 30)
    g.click("Login with Java")
    s = g.until("code", lambda s: "code" in str(s).lower() and "Profile" not in s["screen"], 30)
    g.pg.wait_for_timeout(1500)
    g.shot("code")
    end = time.time() + 60
    while time.time() < end and g.pg.evaluate("window.__eaglercraftOnlineAcctUser('')") == "":
        g.pg.wait_for_timeout(500)
    check("signed in with the code", account.NAME in g.pg.evaluate("window.__eaglercraftOnlineAcctUser('')"))
    g.pg.wait_for_timeout(3000)
    g.shot("signed-in")
    for _ in range(4):
        if g.state()["screen"] == "TitleScreen":
            break
        g.key("Escape")
        g.pg.wait_for_timeout(500)
    s = g.menu()
    g.shot("menu")
    check("the game uses the account's name", s["name"] == account.NAME, s["name"])

    # signed in, and stays signed in after a reload
    g.pg.reload()
    s = g.menu()
    g.until("name", lambda s: s["name"] == account.NAME, 30)
    check("still signed in after a reload", True)
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    g.pg.wait_for_timeout(4000)
    for turn, button in enumerate(("Yes", "No")):
        if turn:  # ask again
            g.pg.evaluate("1")
        join()
        s = g.until("pack question or world", lambda s: s["screen"] in ("ConfirmScreen", "DisconnectedScreen") or "ConfirmScreen" in s["screen"] or ("world" in s and s["screen"] == ""), 120)
        if s["screen"] == "DisconnectedScreen":
            g.shot("refused")
            check(f"joined the server that checks accounts ({turn + 1})", False, " | ".join(w["text"] for w in s["widgets"]) + " ... the server: " + " / ".join(log.read_text().split("\n")[-6:])[:900])
            break
        if "ConfirmScreen" in s["screen"]:
            g.shot("pack-question")
            g.click(button)
        enter(g, 180)
        g.pg.wait_for_timeout(4000)
        text = log.read_text()
        check(f"joined the server that checks accounts ({turn + 1})", f"UUID of player {account.NAME} is 01234567-89ab" in text and f"{account.NAME} joined the game" in text)
        process.stdin.write(f"op {account.NAME}\n"); process.stdin.flush()
        g.pg.wait_for_timeout(1000)
        if not turn:
            g.command("/give @s stone")
            g.pg.wait_for_timeout(1000)
            g.command("/setblock ~ ~ ~2 stone")
            g.command("/tp @s ~ ~ ~ 0 40")
            g.key("F5"); g.key("F5")
            g.pg.wait_for_timeout(1500)
            g.shot("pack-and-skin")
            g.key("F5")
            chat = g.state()["chat"]
            check("the server's pack is in use", any("Pink Stone" in c for c in chat), chat[:3])
        g.move(W // 2, H // 2, steps=4)
        g.key("Escape")
        g.screen("PauseScreen", 20)
        g.click("Disconnect")
        g.screen("JoinMultiplayerScreen", 60)
        if not turn:  # remembered as "always accept": make it ask again
            g.click("Accounts"); g.click("Edit")
            s = g.until("edit", lambda s: "EditServer" in s["screen"] or "ManageServer" in s["screen"], 30)
            g.click("Server Resource Packs")
            g.shot("edit-server")
            g.click("Done")
            g.screen("JoinMultiplayerScreen", 30)
    process.stdin.write("stop\n"); process.stdin.flush()
    process.wait(120)

    # the pack isn't what the server says it is: a failed download
    process, log = account.server(broken=True)
    g.pg.wait_for_timeout(3000)
    join()
    s = g.until("pack question or world", lambda s: "ConfirmScreen" in s["screen"] or ("world" in s and s["screen"] == ""), 120)
    if "ConfirmScreen" in s["screen"]:
        g.click("Yes")
    enter(g, 180)
    g.pg.wait_for_timeout(6000)
    g.shot("pack-failed")
    s = g.state()
    check("a pack that can't be downloaded: still on the server", "world" in s and s["screen"] == "" and s["world"]["alive"], s["screen"])

    # the server dies while the mouse is locked
    process.kill()
    s = g.until("lost connection", lambda s: s["screen"] == "DisconnectedScreen", 90)
    g.pg.wait_for_timeout(1000)
    g.shot("lost-connection")
    check("M9 the mouse is free after losing the connection", not g.pg.evaluate("!!document.pointerLockElement") and not g.state()["grabbed"], " | ".join(w["text"] for w in s["widgets"]))
    g.click("Back")
    g.screen("JoinMultiplayerScreen", 30)


HUB = """(() => { const Real = WebSocket; window.WebSocket = new Proxy(Real, { construct: (t, a) =>
    new t(String(a[0]).startsWith('wss://hub.eaglerhost.xyz/') ? 'ws://127.0.0.1:8127/realm' : a[0], ...a.slice(1)) }); })()"""


def t_realm(g):
    """Hosts the world for guests: a bot joins, Secure Mode, kick, ban, close. The hub is a stand-in on this machine."""
    g.pg.add_init_script(HUB)
    # the account server is a stand-in too: it says who plays on Chromium Client
    told, wear = [], {}

    def inbox(route):
        told.append(route.request.post_data or "")
        route.fulfill(json={"ok": True, "here": [{"mc": n, "icon": i} for n, i in wear.items()]}, headers={"Access-Control-Allow-Origin": "*"})

    g.ctx.route("https://eaglercraft.online/api/inbox", lambda r: inbox(r) if r.request.method == "POST" else r.fulfill(status=204, headers={"Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*"}))
    g.ctx.route("https://eaglercraft.online/api/realms", lambda r: r.fulfill(json={"realms": []}, headers={"Access-Control-Allow-Origin": "*"}))
    g.pg.evaluate("localStorage.setItem('chromium.account.v1', JSON.stringify({token: 'test', user: 'test'}))")
    g.pg.reload()
    g.menu()
    new_world(g, "Realm world")
    g.pg.wait_for_timeout(3000)

    def menu():
        g.move(W // 2, H // 2, steps=4)
        g.key("Escape")
        g.screen("PauseScreen", 20)
        g.click("Realms")
        g.screen("RealmHostScreen", 20)

    def play():
        for _ in range(3):
            if g.state()["screen"] == "":
                return
            g.key("Escape")

    def frames(test, wait=60):
        """Waits for a bot while the page keeps running."""
        end = time.time() + wait
        while time.time() < end:
            if test():
                return True
            g.pg.wait_for_timeout(200)
        return False

    me = g.pg.evaluate("1") and g.state()["name"]
    wear.update({me.lower(): "owner", "guestone": "player", "guesttwo": "media"})
    menu()
    g.shot("realm")
    g.click("Private")
    ok = frames(lambda: g.pg.evaluate("window.__eaglercraftOnlineRealmPoll ? 1 : 0") and "Close Realm" in [w["text"] for w in g.state()["widgets"]], 30)
    g.pg.wait_for_timeout(2000)
    g.shot("hosting")
    check("the realm opens", ok)
    play()
    join = lambda name: Bot("127.0.0.1", 25570, name)
    began = time.time()
    a = join("GuestOne")
    check("a guest joins", frames(lambda: a.pos is not None or a.gone, 60 if bot.PROTOCOL < 773 else 300) and a.pos is not None,  # since 1.21.9 the world gets the land ready first
          f"{a.pos} {a.gone} after {time.time() - began:.0f} s, state {a.state}")
    if a.pos is None:
        return
    check("secure mode asks for an account", frames(lambda: any("/register" in h for h in a.heard), 20), a.heard[-2:])
    a.chat("not logged in")
    before, home = a.moved_back, list(a.pos)
    for _ in range(100):
        a.step(0.2, 0)
        g.pg.wait_for_timeout(20)
    # A slow world can take all these moves before its 10th tick, refuse them and send no correction yet. A real game goes on moving, so this one does too.
    for _ in range(60):
        if frames(lambda: a.moved_back > before, 1):
            break
        a.step(0.2, 0)
    g.pg.wait_for_timeout(1500)
    check("held in place without a flood", 0 < a.moved_back - before < 30, a.moved_back - before)
    # The pushes alone prove nothing: running into a hill pushes back too (B-904). So ask the world where the guest is, and let them break a block.
    here = lambda: more.passed(g, "/execute positioned {:.2f} {:.2f} {:.2f} if entity @a[name=GuestOne,distance=..0.7]".format(*home), 40)
    check("secure mode: the guest is still where they joined", here(), home)
    dig = bot.PROTOCOL >= 766
    if dig:
        block = [int(home[0] // 1), int(home[1] // 1) - 1, int(home[2] // 1) + 1]
        spot = "{} {} {}".format(*block)
        whole = lambda: more.passed(g, f"/execute if block {spot} gold_block", 40)
        for c in ("/gamemode creative GuestOne", f"/setblock {spot} gold_block"):
            g.command(c)
            g.pg.wait_for_timeout(1500)
        a.dig(*block)
        g.pg.wait_for_timeout(3000)
        check("secure mode: a guest can't break blocks before login", whole())
    a.command("register secret123 secret123")
    check("register works", frames(lambda: any("Account made" in h for h in a.heard), 20), a.heard[-2:])
    if dig:  # the same packet, so the check above is a real one
        a.dig(*block)
        g.pg.wait_for_timeout(3000)
        check("secure mode: after login the same guest can", not whole())
    a.chat("logged in now")
    s = g.until("chat", lambda s: any("logged in now" in c for c in s["chat"]), 20)
    check("chat before login never arrived", not any("not logged in" in c for c in s["chat"]), s["chat"][:4])
    check("the host sees the guest", s["world"]["entities"] > 0)
    check("tag: the chat line has a logo in front", frames(lambda: a.chat("with a logo") or g.pg.wait_for_timeout(1500) or any("\ue102" in c and "with a logo" in c for c in g.state()["chat"]), 45), g.state()["chat"][:2])
    check("tag: a private realm's code is never sent", told and not any("tested" in t.lower() for t in told) and any("Realm #" in t for t in told), told[-1:] )
    g.command("/tp GuestOne ~ ~ ~4")
    g.command("/tp @s ~ ~ ~ 0 0")
    g.pg.wait_for_timeout(1500)
    g.pg.keyboard.down("Tab")
    g.pg.wait_for_timeout(1000)
    g.shot("guest")
    g.pg.keyboard.up("Tab")
    a.close()
    frames(lambda: False, 2)
    b = join("GuestOne")
    check("the account is known when joining again", frames(lambda: any("Log in with /login" in h for h in b.heard)), b.heard[-2:])
    for _ in range(3):
        b.command("login wrong")
        g.pg.wait_for_timeout(500)
    check("3 wrong tries kick", frames(lambda: b.gone, 20) and "too many times" in b.gone, b.gone)
    c = join("GuestOne")
    frames(lambda: any("/login" in h for h in c.heard))
    c.command("login secret123")
    check("login works", frames(lambda: any("Welcome back" in h for h in c.heard), 20), c.heard[-1:])
    d = join(me)
    check("nobody can take the host's name", frames(lambda: d.gone, 20) and "host" in d.gone, d.gone)
    menu()
    g.click("Players & Bans")
    s = g.until("players", lambda s: any("Ban" in w["text"] for w in s["widgets"]), 20)
    g.shot("players")
    g.click("Kick")
    check("kick", frames(lambda: c.gone, 20) and "kicked" in c.gone, c.gone)
    g.key("Escape"); g.key("Escape"); play()
    e = join("GuestTwo")
    frames(lambda: any("/register" in h for h in e.heard))
    menu()
    g.click("Players & Bans")
    g.until("players", lambda s: any("Ban" in w["text"] for w in s["widgets"]), 20)
    g.click("Ban")
    check("ban", frames(lambda: e.gone, 20) and "banned" in e.gone, e.gone)
    f = join("GuestTwo")
    check("a banned player can't come back", frames(lambda: f.gone, 20) and "banned" in f.gone, f.gone)
    g.pg.wait_for_timeout(1500)
    g.shot("bans")
    g.key("Escape")
    g.screen("RealmHostScreen", 20)
    h = join("GuestSix")
    frames(lambda: h.pos is not None)
    g.click("Close Realm")
    check("closing sends the guests away", frames(lambda: h.gone, 20), h.gone)
    play()
    g.pg.wait_for_timeout(3000)
    s = g.state()
    check("closing the realm keeps the host in the world", "world" in s and s["screen"] == "", s["screen"])
    x = s["world"]["x"], s["world"]["z"]
    for k in "wdsa":  # one way may be blocked
        g.key(k, 1200)
        s = g.state()["world"]
        if abs(s["x"] - x[0]) + abs(s["z"] - x[1]) > 0.5:
            break
    check("and the world still runs", abs(s["x"] - x[0]) + abs(s["z"] - x[1]) > 0.5)
    leave(g)


LOCK = """(() => { // Chrome's own rules, which a test browser doesn't follow by itself
    const ask = Element.prototype.requestPointerLock; window.__refuseUntil = 0; window.__lockAsks = 0;
    Element.prototype.requestPointerLock = function (...a) { window.__lockAsks++;
        if (performance.now() < window.__refuseUntil) { document.dispatchEvent(new Event('pointerlockerror'));
            return Promise.reject(new DOMException('The user has exited the lock before this request was completed.', 'SecurityError')); }
        return ask.apply(this, a); };
    window.__browserEscape = () => { window.__refuseUntil = performance.now() + 1300; document.exitPointerLock(); };
})()"""


def t_mouse(g):
    """M1 to M13 of Common-Bugs.md, each with a normal Escape and with Escape taken by the browser."""
    g.pg.add_init_script(LOCK)
    g.pg.reload()
    g.menu()
    new_world(g, "Mouse world")
    g.pg.wait_for_timeout(3000)
    g.command("/time set day")
    ways = {"key": lambda: g.key("Escape"), "browser": lambda: (g.pg.evaluate("window.__browserEscape()"), g.pg.wait_for_timeout(200))}

    def center():
        g.move(W // 2, H // 2, steps=3)
        g.pg.wait_for_timeout(100)

    def back(name):
        """Playing with a locked mouse again, with at most one click."""
        end = time.time() + 6
        clicked = False
        while time.time() < end:
            s = g.state()
            if s["screen"] == "" and s["grabbed"] and g.pg.evaluate("!!document.pointerLockElement"):
                return True
            if s["screen"] == "" and time.time() > end - 3 and not clicked:
                clicked = True
                g.pg.mouse.down(); g.pg.wait_for_timeout(50); g.pg.mouse.up()
            g.pg.wait_for_timeout(100)
        print("not back:", name, g.state()["screen"], g.state()["grabbed"], g.pg.evaluate("!!document.pointerLockElement"))
        return False

    for way, escape in ways.items():
        center()
        escape()
        try:
            s = g.until("pause", lambda s: s["screen"] == "PauseScreen", 5)
        except TimeoutError:
            s = g.state()
        yaw = s["world"]["yaw"]
        g.move(g.mx + 60, g.my, steps=4)
        g.pg.wait_for_timeout(300)
        t = g.state()
        check(f"M1 ({way}) Escape pauses, camera stands still", t["screen"] == "PauseScreen" and t["world"]["yaw"] == yaw and not t["grabbed"], f"{t['screen']} {yaw} -> {t['world']['yaw']}")
        g.move(g.mx - 60, g.my, steps=4)
        g.click("Back to Game")
        ok = back("M2")
        g.pg.wait_for_timeout(1500)
        check(f"M2 ({way}) Back to Game locks again, no second pause", ok and g.state()["screen"] == "", g.state()["screen"])
        good = 0
        for _ in range(20):
            center()
            escape()
            g.pg.wait_for_timeout(120)
            if g.state()["screen"] == "PauseScreen":
                g.key("Escape", 30) if way == "key" else g.click("Back to Game")
            good += g.state()["screen"] == ""
        check(f"M3 ({way}) 20 times fast", back("M3") and good >= 18, f"{good} of 20")
    good = 0
    for n in range(20):
        g.key("e" if n % 2 else "t", 40)
        s = g.until("a screen", lambda s: s["screen"] not in ("",), 10)
        free = not s["grabbed"]
        g.key("Escape", 40)
        s = g.until("closed", lambda s: "Inventory" not in s["screen"] and "Chat" not in s["screen"], 10)
        good += free and s["screen"] == "" and s["grabbed"]
    check("M4 inventory and chat 20 times", good == 20, f"{good} of 20")
    g.key("e", 40)
    g.until("inventory", lambda s: "Inventory" in s["screen"], 10)
    ways["browser"]()
    s = g.until("closed", lambda s: "Inventory" not in s["screen"], 6)
    check("M4 (browser) Escape closes the inventory, no pause menu", s["screen"] == "", s["screen"])
    check("M4 (browser) locks again", back("M4"))
    g.command("/gamemode survival")
    g.command("/kill")
    g.screen("DeathScreen", 20)
    ways["browser"]()
    g.pg.wait_for_timeout(1500)
    check("M5 the death screen stays", g.state()["screen"] == "DeathScreen", g.state()["screen"])
    g.click("Respawn")
    g.screen("", 20)
    check("M5 the mouse locks after respawning", back("M5"))
    g.command("/gamemode creative")
    g.pg.keyboard.down("w")
    g.pg.wait_for_timeout(500)
    g.pg.evaluate("(() => { document.exitPointerLock(); window.dispatchEvent(new Event('blur')); })()")
    g.pg.wait_for_timeout(1500)
    s = g.state()
    a = s["world"]
    g.pg.evaluate("window.dispatchEvent(new Event('focus'))")
    check("M6 leaving the window pauses", s["screen"] == "PauseScreen", s["screen"])
    g.pg.keyboard.up("w")
    g.click("Back to Game")
    check("M6 one click locks again", back("M6"))
    g.pg.wait_for_timeout(500)
    a = g.state()["world"]
    g.pg.wait_for_timeout(1000)
    b = g.state()["world"]
    check("M6 no key stays pressed", abs(a["x"] - b["x"]) + abs(a["z"] - b["z"]) < 0.3)
    center()
    g.pg.keyboard.down("w")
    g.pg.wait_for_timeout(400)
    g.key("e", 40)
    g.until("inventory", lambda s: "Inventory" in s["screen"], 10)
    g.pg.keyboard.up("w")
    g.key("e", 40)
    g.screen("", 10)
    g.pg.wait_for_timeout(700)
    a = g.state()["world"]
    g.pg.wait_for_timeout(1000)
    b = g.state()["world"]
    check("M7 not walking after letting go in the inventory", abs(a["x"] - b["x"]) + abs(a["z"] - b["z"]) < 0.3)
    g.pg.set_viewport_size({"width": 900, "height": 600})
    g.pg.wait_for_timeout(1000)
    r = g.pg.evaluate("(() => { const c = document.querySelector('canvas'); return [c.width, c.height]; })()")
    check("M8 the picture follows the window's size", r == [900, 600], r)
    g.pg.set_viewport_size({"width": W, "height": H})
    g.pg.wait_for_timeout(1000)
    center()
    g.move(g.mx + 20, g.my)  # the first one after a new window size doesn't count
    g.pg.wait_for_timeout(300)
    a = g.state()["world"]["yaw"]
    turns = []
    for _ in range(8):
        g.move(g.mx + 20, g.my)
        g.pg.wait_for_timeout(120)
        b = g.state()["world"]["yaw"]
        turns.append(round(b - a, 2))
        a = b
    check("M12 even turning, no jumps", max(turns) - min(turns) < 0.6 * max(turns) + 0.01 and min(turns) > 0, turns)
    slot = g.state()["world"]["slot"]
    seen = []
    for _ in range(3):
        g.pg.mouse.wheel(0, 100)
        g.pg.wait_for_timeout(250)
        seen.append(g.state()["world"]["slot"])
    check("M13 one slot per notch", seen == [(slot + i) % 9 for i in (1, 2, 3)], f"{slot} -> {seen}")
    g.pg.evaluate("window.__refuseUntil = performance.now() + 9e9; window.__lockAsks = 0; document.exitPointerLock();")
    g.pg.wait_for_timeout(500)
    if g.state()["screen"] == "PauseScreen":
        g.click("Back to Game")
    g.pg.wait_for_timeout(2500)
    asks = g.pg.evaluate("window.__lockAsks")
    hint = g.pg.evaluate("(() => { const e = document.getElementById('chromium_relock_hint'); return !!e && e.style.display !== 'none'; })()")
    check("M10 a refused lock shows a hint and doesn't ask all the time", hint and asks < 8, f"hint {hint}, asked {asks} times")
    g.shot("refused")
    g.pg.evaluate("window.__refuseUntil = 0")
    g.pg.mouse.down(); g.pg.wait_for_timeout(50); g.pg.mouse.up()
    check("M10 a click locks once it is allowed", back("M10"))
    leave(g)


def t_screens(g):
    """Every screen opens, shows something and closes with Escape."""
    g.pg.set_viewport_size({"width": 1280, "height": 720})
    s = g.menu()

    def visit(name, button, expect="", settle=700, close="Escape", where="TitleScreen"):
        try:
            g.click(button)
            s = g.until(name, lambda s: s["screen"] not in ("", where) and not s["overlay"], 60)
            g.pg.wait_for_timeout(settle)
            s = g.state()
            g.shot(name.replace(" ", "-"))
            ok = expect.lower() in (s["screen"] + " " + s["title"]).lower()
            g.key(close) if close else None
            back = g.until("back from " + name, lambda s: s["screen"] == where or "DefaultUsername" in s["screen"], 30)
            if back["screen"] != where:
                g.shot("name-note")
                g.click("Do not show again")
                g.screen(where, 20)
            check("screen " + name, ok, s["screen"] + " / " + s["title"])
        except (LookupError, TimeoutError) as e:
            check("screen " + name, False, e)
            for _ in range(6):
                if g.state()["screen"] == where:
                    break
                g.key("Escape")
                g.pg.wait_for_timeout(500)

    visit("Realms", "Realms", "Realm")
    visit("Edit Profile", "Edit Profile", "Profile")
    visit("Language from the menu", "Language", "Language", 2500)
    visit("Accessibility from the menu", "Accessibility", "Accessibility")
    g.click("Options")
    s = g.screen("OptionsScreen", 60)
    g.shot("Options")
    names = [w["text"] for w in s["widgets"] if w["text"]]
    check("no telemetry in Options", not any("telemetry" in n.lower() for n in names), names)
    for name, expect in (("Skin Customization", "Skin"), ("Music & Sounds", "Sound"), ("Video Settings", "Video"), ("Controls", "Control"), ("Language", "Language"),
                         ("Chat Settings", "Chat"), ("Resource Packs", "Pack"), ("Accessibility Settings", "Accessibility"), ("Online", "Online"), ("Credits", "Credits")):
        visit("Options " + name, name, expect, 2500 if name == "Language" else 700, where="OptionsScreen")
    g.click("Controls")
    g.until("controls", lambda s: s["screen"] == "ControlsScreen", 30)
    visit("Key Binds", "Key Binds", "Key", where="ControlsScreen")
    visit("Mouse Settings", "Mouse Settings", "Mouse", where="ControlsScreen")
    g.key("Escape")
    g.screen("OptionsScreen", 30)

    # a language that needs other letters, and back
    g.click("Language")
    g.screen("LanguageSelectScreen", 30)
    g.pg.wait_for_timeout(1500)
    g.shot("languages")
    g.key("Escape")
    g.screen("OptionsScreen", 30)

    # settings survive a reload
    g.click("Video Settings")
    g.screen("VideoSettingsScreen", 30)
    g.pg.wait_for_timeout(500)
    s = g.state()
    g.click("GUI Scale")
    g.pg.wait_for_timeout(800)
    after = g.state()
    check("GUI scale changes", after["scale"] != s["scale"], f"{s['scale']} -> {after['scale']}")
    g.shot("gui-scale")
    g.key("Escape")
    g.screen("OptionsScreen", 30)
    g.key("Escape")
    g.menu()
    g.reload()
    s = g.menu()
    check("the setting is kept after a reload", s["scale"] == after["scale"], s["scale"])
    # settings that can't be read must not stop the second start
    g.pg.evaluate("""(async () => { const list = await indexedDB.databases(); let n = 0;
        for (const d of list.filter(d => d.name.includes('PlatformFilesystem_'))) await new Promise(done => { const o = indexedDB.open(d.name); o.onsuccess = () => { const db = o.result;
          if (!db.objectStoreNames.contains('filesystem')) { db.close(); done(); return; }
          const t = db.transaction('filesystem', 'readwrite'), st = t.objectStore('filesystem'), q = st.getAllKeys();
          q.onsuccess = () => q.result.forEach(k => { const p = '' + k; if (/options\\.txt|servers\\.dat|usercache|hotbar/.test(p)) { n++; st.put({ path: Array.isArray(k) ? k[0] : k, data: new Uint8Array([255, 0, 1, 2, 123, 200, 10, 58, 58]).buffer }); } });
          t.oncomplete = () => { db.close(); done(); }; }; o.onerror = done; });
        window.__spoiled = n; })()""")
    check("settings files spoiled on purpose", g.pg.evaluate("window.__spoiled") > 0, g.pg.evaluate("window.__spoiled"))
    g.reload()
    g.menu()
    check("starts with unreadable settings", True)

    # small and strange windows
    for w, h in ((320, 240), (854, 480), (1920, 1080), (400, 900), (1280, 720), (W, H)):
        g.pg.set_viewport_size({"width": w, "height": h})
        g.pg.wait_for_timeout(1500)
        s = g.state()
        right = max(b["x"] + b["w"] for b in s["widgets"])
        g.shot(f"menu-{w}x{h}")
        check(f"menu fits {w}x{h}", right * s["scale"] <= w + 1 and s["screen"] == "TitleScreen", f"scale {s['scale']}, right edge {right * s['scale']:.0f}")


def t_servers(g):
    """Regions, Custom Wisp and Top Servers. The account server's list is ours for the test."""
    g.pg.set_viewport_size({"width": 1280, "height": 720})
    g.pg.evaluate("window.__realTop = window.__eaglercraftOnlineTopList; window.__eaglercraftOnlineTopList = () => 'Test top\\ntop.example.com';")
    g.menu()
    g.click("Multiplayer")
    s = g.until("server list", lambda s: s["screen"] == "JoinMultiplayerScreen" and any("Test top" in w["text"] for w in s["widgets"]), 60)
    names = [w["text"] for w in s["widgets"]]
    check("Top servers above your own", names.index("Top servers") < names.index("Your servers"), names)
    check("nothing about the local network", not any("local network" in n for n in names))
    add_server(g, "Mine", "127.0.0.1")
    s = g.state()
    names = [w["text"] for w in s["widgets"]]
    g.shot("list")
    top, mine = next(i for i, n in enumerate(names) if "Test top" in n), next(i for i, n in enumerate(names) if "Mine" in n)
    check("own server under them", top < mine, names)
    g.click("Test top")
    s = g.state()
    check("a Top Server can't be edited or deleted", not g.find(s, "Edit")["active"] and not g.find(s, "Delete")["active"] and g.find(s, "Join Server")["active"])
    g.click("Mine")
    s = g.state()
    check("your own server can", g.find(s, "Edit")["active"] and g.find(s, "Delete")["active"])
    # in the tests the region can't be reached: that may not stop the game, however often it is tried
    for _ in range(12):
        g.click("Refresh")
        g.pg.wait_for_timeout(700)
    g.pg.wait_for_timeout(3000)
    check("a region that can't be reached doesn't stop the game", g.state()["screen"] == "JoinMultiplayerScreen")
    g.pg.evaluate("""() => { const e = new Error("closure invoked recursively or after being dropped"); e.stack = "Error\\n at A.wbg.__wbg___wbindgen_throw_1 (x.js)";
        window.dispatchEvent(new ErrorEvent("error", { error: e, message: e.message })); }""")
    g.pg.wait_for_timeout(1000)
    check("a mistake in the network library doesn't stop the game", g.state()["screen"] == "JoinMultiplayerScreen")
    g.click("Regions")
    s = g.screen("RegionsScreen", 30)
    g.shot("regions")
    names = " | ".join(w["text"] for w in s["widgets"])
    check("Regions New York and Los Angeles", "New York (NAE)" in names and "Los Angeles (NAW)" in names and "Custom Wisp" in names, names)
    check("New York to start with", "140-82-13-220" in g.pg.evaluate("window.__eaglercraftOnlineGetWisp('')"), g.pg.evaluate("window.__eaglercraftOnlineGetWisp('')"))
    g.click("Los Angeles")
    g.pg.wait_for_timeout(500)
    check("Los Angeles can be picked", "149-28-90-55" in g.pg.evaluate("window.__eaglercraftOnlineGetWisp('')"))
    g.shot("los-angeles")
    g.click("Custom Wisp")
    s = g.until("custom wisp", lambda s: "CustomWisp" in s["screen"], 30)
    g.shot("custom")
    box = g.find(s, "", "EditBox")
    g.aim(*g.point(s, box["x"] + 20, box["y"] + 10))
    g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
    g.pg.keyboard.press("Control+a")
    g.pg.keyboard.type("ws://127.0.0.1:8124/", delay=20)
    g.shot("custom-typed")
    g.click("Use")
    g.pg.wait_for_timeout(700)
    check("Custom Wisp is used", "127.0.0.1:8124" in g.pg.evaluate("window.__eaglercraftOnlineGetWisp('')"), g.pg.evaluate("window.__eaglercraftOnlineGetWisp('')"))
    g.reload()
    g.menu()
    check("the region is kept after a reload", "127.0.0.1:8124" in g.pg.evaluate("window.__eaglercraftOnlineGetWisp('')"))


TESTS = {"screens": t_screens, "servers": t_servers, "trouble": t_trouble, "account": t_account, "keys": t_keys, "menu": t_menu, "server": t_server, "world": t_world, "save": t_save, "realm": t_realm, "mouse": t_mouse}


from long import t_leak, t_long, t_stays, t_staysfar, t_staysserver
TESTS["long"] = t_long
TESTS["leak"] = t_leak
TESTS["stays"] = t_stays
TESTS["staysfar"] = t_staysfar
TESTS["staysserver"] = t_staysserver
import more
TESTS.update(more.TESTS)
import fresh, trial, spring
TESTS.update(fresh.TESTS)
TESTS.update(trial.TESTS)
import held
TESTS.update(held.TESTS)
import eagler
TESTS.update(eagler.TESTS)
import look
TESTS.update(look.TESTS)
import perf
TESTS.update(perf.TESTS)
import garbage
TESTS.update(garbage.TESTS)
import v1144
TESTS.update(v1144.TESTS)
import mods, emotes
TESTS.update(mods.TESTS)
TESTS.update(emotes.TESTS)


def watchdog():
    """Asking a frozen page anything waits forever, so end the test from outside."""
    time.sleep(LIMIT)
    print("FAIL frozen: the test took too long", flush=True)
    LOG.flush()
    os._exit(2)


def freeze_guard():
    """A page that doesn't answer for 4 minutes is frozen. Say so, end that page, and let the next test run."""
    told = 0
    while True:
        time.sleep(5)
        quiet = time.time() - BEAT[0]
        if quiet < 240:
            told = 0
        elif not told:
            told = time.time()
            check("no freeze", False, f"nothing for {quiet:.0f} s, during: {BEAT[1]}")
            top = subprocess.run("top -H -b -n1 -w 150 | head -25; free -m", shell=True, capture_output=True, text=True).stdout
            print(top, flush=True)
            LOG.flush()
            subprocess.run(["pkill", "-9", "-f", "type=renderer"])
        elif time.time() - told > 30:
            subprocess.run(["pkill", "-9", "chrome"])
            told = time.time()


def main():
    for need in ("index.html", "classes.wasm", "assets.epk", "sounds.epk"):
        if not (Path(DIST) / need).exists():
            sys.exit("not packaged: " + need)
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 8123), functools.partial(Handler, directory=DIST))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    threading.Thread(target=watchdog, daemon=True).start()
    threading.Thread(target=freeze_guard, daemon=True).start()
    unknown = [n for n in WANT if n not in TESTS]
    if unknown:
        sys.exit(f"no such test: {unknown}")
    with sync_playwright() as p:
        seen = {}
        for name in WANT or [t for t in TESTS if t not in ("long", "leak", "stays", "staysfar", "staysserver", "turns", "structures")]:
            print("---- " + name, flush=True)
            LOG.write(f"==== test {name}\n")
            b = p.chromium.launch(executable_path=os.environ.get("CHROME", "/usr/bin/google-chrome"),
                                  args=["--disable-stack-profiler", "--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist", "--enable-precise-memory-info"])
            ctx = b.new_context(viewport={"width": W, "height": H})
            # tests never touch the live hub, the account server or anything else outside
            outside = set()

            def refuse(route):
                outside.add(route.request.url.split("/")[2])
                route.abort()

            ctx.route(lambda u: not u.startswith(("http://127.0.0.1:", "ws://127.0.0.1:", "data:", "blob:", "file:")), refuse)
            ctx.expose_function("__outside", lambda host: outside.add("ws " + host))
            ctx.add_init_script(SOCKETS)
            ctx.add_init_script(INPUTS)
            seen[name] = seen.get(name, 0) + 1
            g = Game(ctx, name + (str(seen[name]) if seen[name] > 1 else ""))
            globals()["NOW"] = g
            BEAT[:] = time.time(), "start of " + name
            try:
                TESTS[name](g)
            except Exception as e:
                check(name + " ran to the end", False, f"{type(e).__name__}: {e}")
                traceback.print_exc()
                try:
                    g.shot("failed")
                    r = g.pg.evaluate("(Object.entries(localStorage).filter(e => e[0].endsWith('.crashReports')).map(e => e[1])[0] || '').slice(0, 60000)")
                    if r:
                        with open(OUT / "report.txt", "a") as f:
                            f.write(r)
                except Exception as e2:
                    print("no picture:", e2)
            print("addresses the page asked for (all refused in tests):", sorted(outside), flush=True)
            strange = [h for h in outside if not h.replace("ws ", "").endswith(("eaglercraft.online", "eaglerhost.xyz", ".sslip.io", *(("play.example.com", "abacus.jasoncameron.dev") if bot.PROTOCOL == 498 else ())))]  # 1.14.4 first asks an address if it speaks Eaglercraft; abacus counts players per region
            check(name + ": only our own servers are contacted", not strange, strange)
            LOG.flush()
            refused = sorted({re.sub(r"^\[[^]]*\] ?", "", l)[:160] for l in (OUT / "console.txt").read_text(errors="replace").split("\n") if "GL_INVALID" in l})
            check(name + ": WebGL refuses nothing", not refused, refused[:4])
            if name in ("menu", "world", "looks", "every"):  # the others open broken files on purpose
                LOG.flush()
                unread = [l for l in (OUT / "console.txt").read_text(errors="replace").split("\n") if re.search(r"Couldn't (parse|load|compile)|Unable to (load|parse)|Unknown element", l)]
                check(name + ": the game can read all its own files", not unread, f"{len(unread)} {[l[:200] for l in unread[:3]]}")
            try:
                b.close()
            except Exception as e:
                print("browser:", str(e)[:100])
    bad = [r for r in RESULTS if not r[1]]
    print(f"RESULT {len(RESULTS) - len(bad)} passed, {len(bad)} failed", flush=True)
    (OUT / "results.json").write_text(json.dumps(RESULTS, indent=1))
    sys.exit(1 if bad else 0)


main()
