"""The test tests/game/held.py of our other versions, played in 1.14.4: this game has no test page, so the patched page tells
which keys the game holds (window.__eoHeld, only when window.__eoTest is set) and menus are clicked by their place on the screen."""
import sys, time, types, os
from playwright.sync_api import sync_playwright

ME = sys.modules["__main__"]
FILE, OUT = os.path.abspath(sys.argv[1]), sys.argv[2]
os.makedirs(OUT, exist_ok=True)
BEGAN, RESULTS = time.time(), []
NAMES = "key.forward key.left key.back key.right key.jump key.sneak key.sprint key.attack key.use key.pickItem".split()
# places in a window of 854x480
PLACES = {"Back to Game": (427, 162), "Options": (325, 306), "Controls": (585, 230)}
ROWS = {"Space": (508, 153), "Left Shift": (508, 193)}


class Crashed(Exception):
    pass


def check(name, ok, detail=""):
    RESULTS.append((name, bool(ok)))
    print("PASS" if ok else "FAIL", name, str(detail)[:300], f"[{time.time() - BEGAN:.0f} s]", flush=True)
    if not ok:
        G.shot("fail")
    return ok


class Game:
    def __init__(self, page):
        self.pg, self.mx, self.my, self.shots = page, 427, 240, 0

    def shot(self, name):
        self.shots += 1
        self.pg.screenshot(path=f"{OUT}/{self.shots:02d}-{name}.png")

    def state(self):
        h = self.pg.evaluate("window.__eoHeld")
        if h is None:
            raise Crashed("the page doesn't tell")
        mask, x, y, z, st = h[:5]
        return {"down": [n for i, n in enumerate(NAMES) if mask >> i & 1], "overlay": bool(st & 8), "chat": [],
                "screen": "" if not st & 1 else "InventoryScreen" if st & 16 else "PauseScreen" if st & 32 else "OptionsScreen",
                "world": {"x": x, "y": y, "z": z, "onGround": bool(st & 4)} if st & 2 else None, "scale": 1,
                "widgets": [{"text": t, "x": p[0], "y": p[1], "w": 0, "h": 0} for t, p in ROWS.items()]}

    def until(self, what, test, wait=120, picture=True):
        if what == "pause" and test({"screen": "PauseScreen"}) and self.state()["screen"] == "" and self.pg.evaluate("!!document.pointerLockElement"):
            return self.state()  # without a loss of the mouse this version doesn't pause
        end = time.time() + wait
        while time.time() < end:
            if test(self.state()):
                return self.state()
            self.pg.wait_for_timeout(100)
        self.shot("stuck")
        raise TimeoutError(what)

    def screen(self, name, wait=120):
        return self.until("screen " + name, lambda s: s["screen"] == name and not s["overlay"], wait)

    def move(self, x, y, steps=1):
        self.pg.mouse.move(x, y); self.mx, self.my = x, y

    aim = move

    def point(self, s, x, y):
        return x, y

    def at(self, x, y, wait=1000):
        self.move(x, y); self.pg.wait_for_timeout(250)
        self.pg.mouse.down(); self.pg.wait_for_timeout(80); self.pg.mouse.up(); self.pg.wait_for_timeout(wait)

    def click(self, text):
        if text == "Back to Game" and self.state()["screen"] == "":
            return
        self.at(*PLACES[text], 600)

    def key(self, k, ms=60):
        if k == "Escape" and self.state()["screen"] not in ("", "InventoryScreen"):
            k = "Backquote"  # the page's own key to close a menu: a browser keeps Escape for itself
        self.pg.keyboard.down(k); self.pg.wait_for_timeout(ms); self.pg.keyboard.up(k); self.pg.wait_for_timeout(150)

    def command(self, text):
        self.key("t"); self.pg.wait_for_timeout(500)
        self.pg.keyboard.type(text, delay=25)
        self.key("Enter"); self.pg.wait_for_timeout(700)

    def menu(self):
        self.pg.wait_for_timeout(5000)
        self.pg.wait_for_function("window.__eoHeld && (window.__eoHeld[4] & 9) === 1", timeout=300000)
        self.pg.wait_for_timeout(4000)


def new_world(g, name):
    for x, y, wait in ((427, 375, 4000), (427, 360, 5000), (427, 230, 5000), (585, 395, 4000), (427, 218, 3000), (427, 250, 1000),
                       (427, 250, 1000), (427, 393, 2000), (265, 220, 1000), (585, 220, 1000)):
        g.at(x, y, wait)
    g.shot("create")
    g.at(265, 443)
    g.until("the world", lambda s: s["world"] and s["screen"] == "" and not s["overlay"], 240)
    g.pg.wait_for_timeout(5000)


def ask(g, *commands, wait=300):
    for c in commands:
        g.command(c)


def flat(g, size):
    w = g.state()["world"]
    return int(w["x"] // 1), int(w["y"]), int(w["z"] // 1)


sys.modules["long"] = types.SimpleNamespace(ask=ask)
sys.modules["more"] = types.SimpleNamespace(flat=flat)
bot = types.SimpleNamespace(PROTOCOL=498)
if __name__ == "__main__":
    import held
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path=os.environ.get("CHROME", "/usr/bin/google-chrome"), args=["--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        page = b.new_context(viewport={"width": 854, "height": 480}).new_page()
        page.context.route(lambda u: not u.startswith(("data:", "blob:", "file:")), lambda r: r.abort())
        page.add_init_script("window.__eoTest = true")
        log = open(f"{OUT}/console.txt", "w")
        page.on("console", lambda m: (log.write(m.text[:400] + "\n"), log.flush()))
        page.goto("file://" + FILE)
        G = Game(page)
        try:
            if os.environ.get("LOOK"):
                G.menu(); new_world(G, "")
                page.evaluate("window.dispatchEvent(new Event('blur'))"); page.wait_for_timeout(3000); G.shot("blur")
                page.evaluate("window.dispatchEvent(new Event('focus'))"); page.wait_for_timeout(1000)
                G.key("Escape"); G.click("Options"); G.click("Controls"); G.shot("controls")
                for _ in range(3): G.key("Escape"); G.shot("esc")
            else:
                held.t_held(G)
        except Exception as e:
            check("held", False, f"{type(e).__name__}: {e}")
        G.shot("end")
    bad = [n for n, ok in RESULTS if not ok]
    print(f"{len(RESULTS) - len(bad)} passed, {len(bad)} failed: {bad}")
    sys.exit(1 if bad else 0)
