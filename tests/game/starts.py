"""Does the game start every time? Opens it again and again in a new browser, half of them without asking the page anything
meanwhile. starts.py <file> <out> <times>"""
import json, os, subprocess, sys, time
from playwright.sync_api import sync_playwright

FILE, OUT, N = os.path.abspath(sys.argv[1]), sys.argv[2], int(sys.argv[3])
os.makedirs(OUT, exist_ok=True)
bad = {}
for i in range(N):
    how = ("quiet", "asking")[i % 2]
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path=os.environ.get("CHROME", "/usr/bin/google-chrome"), args=["--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        c = b.new_context(viewport={"width": 854, "height": 480})
        c.route(lambda u: not u.startswith(("data:", "blob:", "file:")), lambda r: r.abort())
        c.add_init_script("window.__eoTesting = 1")
        g = c.new_page(); gone = []; last = [""]
        g.on("crash", lambda *_: gone.append(time.time())); g.on("console", lambda m: last.__setitem__(0, m.text[:160]))
        t = time.time(); g.goto("file://" + FILE); end = t + 45; up = None
        try:
            while time.time() < end and not gone:
                if how == "asking":
                    g.evaluate("window.__eoTest = 1; window.__eoState || null"); g.wait_for_timeout(30)
                    if g.evaluate("!!window.__eoState"): up = time.time() - t; break
                else:
                    g.wait_for_timeout(1000)
            if not gone and up is None:
                g.evaluate("window.__eoTest = 1"); g.wait_for_timeout(4000)
                up = time.time() - t if g.evaluate("!!window.__eoState") else None
        except Exception as e:
            gone.append(str(e)[:80])
        print("START", i, how, f"{up:.0f} s" if up and not gone else f"CRASHED after {time.time() - t:.0f} s, last: {last[0]}", flush=True)
        bad.setdefault(how, []).append(bool(gone or not up))
        try: b.close()
        except Exception: pass
print("STARTS", {k: f"{sum(v)} of {len(v)} failed" for k, v in bad.items()})
print(subprocess.run("sudo dmesg 2>/dev/null | grep -i 'chrome\\|trap\\|segf\\|oom' | tail -12", shell=True, capture_output=True, text=True).stdout)
sys.exit(any(any(v) for v in bad.values()))
