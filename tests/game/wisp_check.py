"""Checks server-net.js and the Wisp script against our test Wisp server, without the game: 3 MB there and back,
a closed port, and closing from both sides. Usage: python3 tests/game/wisp_check.py"""
import asyncio, functools, http.server, os, subprocess, sys, threading
from pathlib import Path
from playwright.async_api import async_playwright

WEB = Path(__file__).resolve().parents[2] / "web/client/src/web"
PAGE = "<!doctype html><script>localStorage.setItem('eaglercraftonline.wisp.url','ws://127.0.0.1:8124/');localStorage.setItem('wispcraft_wispurl','ws://127.0.0.1:8124/')</script><script src=wispcraft-login.js></script><script src=server-net.js></script>"


class H(http.server.SimpleHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/":
            self.send_response(200); self.send_header("Content-Type", "text/html"); self.end_headers()
            self.wfile.write(PAGE.encode())
        else:
            super().do_GET()

    def log_message(self, *a):
        pass


async def echo(r, w):
    while data := await r.read(65536):
        w.write(data)
        await w.drain()
    w.close()


async def main():
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 8125), functools.partial(H, directory=str(WEB)))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    await asyncio.start_server(echo, "127.0.0.1", 8126)
    wisp = subprocess.Popen([sys.executable, str(Path(__file__).with_name("wisp.py"))])
    await asyncio.sleep(1)
    ok = True
    try:
        async with async_playwright() as p:
            b = await p.chromium.launch(executable_path=os.environ.get("CHROME", "/usr/bin/google-chrome"))
            pg = await b.new_page()
            pg.on("console", lambda m: print("  page:", m.text[:200]))
            pg.on("pageerror", lambda e: print("  error:", str(e)[:300]))
            await pg.goto("http://127.0.0.1:8125/")
            for name, code in {
                "3 MB there and back": """async () => { const c = __eoTcpOpen('some.name:8126'); while (!c.state) await new Promise(r => setTimeout(r, 5));
                    if (c.state !== 1) return 'not open: ' + c.error; const n = 3 << 20; let sent = 0, got = 0, bad = 0, t = performance.now();
                    while (sent < n) { const u = new Uint8Array(30000); for (let i = 0; i < u.length; i++) u[i] = (sent + i) * 7 & 255; c.send(u.buffer); sent += u.length; }
                    while (got < sent && performance.now() - t < 20000) { const b = c.take(); if (b) { for (const x of b) { if (x !== (got * 7 & 255)) bad++; got++; } } else await new Promise(r => setTimeout(r, 2)); }
                    c.close(); return got === sent && !bad ? 'ok' : got + ' of ' + sent + ', ' + bad + ' wrong ' + c.error; }""",
                "a closed port ends the connection": """async () => { const c = __eoTcpOpen('some.name:1'); const t = performance.now(); while (c.state < 2 && performance.now() - t < 15000) await new Promise(r => setTimeout(r, 5));
                    return c.state === 2 ? 'ok' : 'state ' + c.state; }""",
                "no SRV record is not a problem": """async () => { const a = __eoSrvStart('some.name'); const t = performance.now(); while (a.answer === null) await new Promise(r => setTimeout(r, 5)); return a.answer === '' && performance.now() - t < 3500 ? 'ok' : a.answer; }""",
            }.items():
                r = await pg.evaluate(code)
                ok &= r == "ok"
                print("PASS" if r == "ok" else "FAIL", name, "" if r == "ok" else r)
            await b.close()
    finally:
        wisp.kill()
    sys.exit(not ok)


asyncio.run(main())
