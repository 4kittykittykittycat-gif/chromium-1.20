"""Start the game in Chrome and take pictures. Usage: menu.py <dist folder> <output folder> [seconds]"""
import functools, http.server, os, sys, threading, time
from pathlib import Path
from playwright.sync_api import sync_playwright

dist, out, limit = sys.argv[1], Path(sys.argv[2]), int(sys.argv[3]) if len(sys.argv) > 3 else 600
out.mkdir(parents=True, exist_ok=True)


class H(http.server.SimpleHTTPRequestHandler):
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, ".wasm": "application/wasm"}

    def log_message(self, *a):
        pass


srv = http.server.ThreadingHTTPServer(("127.0.0.1", 8123), functools.partial(H, directory=dist))
threading.Thread(target=srv.serve_forever, daemon=True).start()
log = open(out / "console.txt", "w")
for need in ("index.html", "classes.wasm", "assets.epk", "sounds.epk"):
    if not (Path(dist) / need).exists():
        sys.exit("not packaged: " + need)


def watchdog():
    """Asking a frozen page anything waits forever, so end the test from outside."""
    time.sleep(limit + 90)
    print("RESULT frozen: the page stopped answering", flush=True)
    log.flush()
    os._exit(2)


threading.Thread(target=watchdog, daemon=True).start()
with sync_playwright() as p:
    b = p.chromium.launch(executable_path="/usr/bin/google-chrome",
                          args=["--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
    pg = b.new_page(viewport={"width": 1280, "height": 720})
    pg.set_default_timeout(120000)
    pg.on("console", lambda m: (log.write(m.text[:3000] + "\n"), log.flush()))
    pg.on("pageerror", lambda e: (log.write("PAGEERR " + str(e)[:3000] + "\n"), log.flush()))
    r = pg.goto("http://127.0.0.1:8123/index.html")
    if r.status != 200:
        sys.exit(f"page answered {r.status}")
    start, n, ready = time.time(), 0, None
    state = "timeout"
    while time.time() - start < limit:
        pg.wait_for_timeout(5000)
        print(round(time.time() - start), "s", flush=True) if n % 12 == 0 else None
        s = pg.evaluate("({ready: !!window.__eaglerGameReady, menu: !!window.__eaglerMenuReady, stopped: !!window.__stopped,"
                        " crash: !!document.querySelector('._eaglercraftX_crash_element')})")
        if s["ready"] and ready is None:
            ready = time.time()
            print("first frame after", round(ready - start), "s", flush=True)
        if n < 40 and (s["ready"] or n % 6 == 0):
            pg.screenshot(path=str(out / f"{n:02}.png"))
        n += 1
        if s["stopped"] or s["crash"]:
            state = "crashed"
            break
        if s["menu"]:
            state = "menu"
            pg.wait_for_timeout(8000)
            break
    pg.screenshot(path=str(out / "last.png"))
    report = pg.evaluate("(localStorage.getItem('eaglercraftonline.1204.crashReports') || '').slice(0, 20000)")
    (out / "report.txt").write_text(report)
    print("RESULT", state, "after", round(time.time() - start), "s", flush=True)
    b.close()
sys.exit(0 if state == "menu" else 1)
