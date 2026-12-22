"""Puts the whole game in one HTML file that also starts from a double click, without a server.

Usage: single_html.py <web/dist> <output.html>
Files go in as base64 text. The game's code is packed with gzip first, the .epk files are packed already.
"""
import base64, gzip, re, sys
from pathlib import Path

dist, out = Path(sys.argv[1]), Path(sys.argv[2])
page = (dist / "index.html").read_text(encoding="utf-8")


def without_names(wasm):
    """The code without its list of function names, and that list. Players don't need it and it is a third of the file."""
    out, names, at = bytearray(wasm[:8]), b"", 8

    def number(p):
        n = shift = 0
        while True:
            b = wasm[p]
            n, shift, p = n | (b & 127) << shift, shift + 7, p + 1
            if b < 128:
                return n, p

    while at < len(wasm):
        size, body = number(at + 1)
        end = body + size
        if wasm[at] == 0:
            n, p = number(body)
            if wasm[p:p + n] == b"name":
                names, at = names + wasm[at:end], end
                continue
        out += wasm[at:end]
        at = end
    return bytes(out), names


def script(name):
    text = (dist / name).read_text(encoding="utf-8")
    # "</script" inside a script would end it early, "<!--" would swallow the rest
    return re.sub(r"</(script)", r"<\\/\1", text, flags=re.I).replace("<!--", "<\\!--")


a, b = page.index("<!--RUNTIME-->"), page.index("<!--/RUNTIME-->") + len("<!--/RUNTIME-->")
names = re.findall(r'<script src="([^"]+)"></script>', page[a:b])
if "worker-bootstrap.js" not in names or "classes.wasm-runtime.js" not in names:
    sys.exit("index.html: scripts not found")
ids = {n: "js_" + re.sub(r"\W", "_", n) for n in names}
scripts = "\n".join(f'<script id="{ids[n]}">{script(n)}</script>' for n in names)

LOADER = """<script>
"use strict";
(function () {
	// The files are further down in this page, so wait until the browser has read that far.
	var parsed = new Promise(function (r) { document.readyState === "loading" ? addEventListener("DOMContentLoaded", r) : r(); });
	async function bytes(name) {
		await parsed;
		var parts = [], list = document.querySelectorAll('script[data-file="' + name + '"]');
		if (!list.length) { throw new Error("This HTML file is cut off. Download it again."); }
		for (var i = 0; i < list.length; i++) {
			var text = list[i].textContent;
			list[i].remove(); // its memory is needed for the game
			if (Uint8Array.fromBase64) { parts.push(Uint8Array.fromBase64(text)); }
			else {
				var s = atob(text), u = new Uint8Array(s.length);
				for (var k = 0; k < s.length; k++) { u[k] = s.charCodeAt(k); }
				parts.push(u);
			}
			if (i % 4 === 3) { __eaglerBoot(2 + 8 * i / list.length, "Unpacking the game"); await new Promise(function (r) { setTimeout(r, 0); }); }
		}
		return new Blob(parts);
	}
	window.__wasm = async function () {
		var x = window.eaglercraftXOpts, urls = await Promise.all([bytes("assets.epk"), bytes("sounds.epk")]);
		x.assetsURI = [{ url: URL.createObjectURL(urls[0]) + "#assets.epk", path: "" }, { url: URL.createObjectURL(urls[1]) + "#sounds.epk", path: "" }];
		window.__eoWorkerFiles = [{ url: x.assetsURI[0].url, blob: urls[0] }];
		var js = function (id) { return document.getElementById(id).textContent; };
		window.__eoWorkerURL = URL.createObjectURL(new Blob([js("RUNTIME_ID"), "\\n", js("WORKER_ID")], { type: "text/javascript" }));
		return new Response((await bytes("classes.wasm")).stream().pipeThrough(new DecompressionStream("gzip")), { headers: { "content-type": "application/wasm" } });
	};
})();
</script>
""".replace("RUNTIME_ID", ids["classes.wasm-runtime.js"]).replace("WORKER_ID", ids["worker-bootstrap.js"])

old = 'window.__eaglerWasmWorkerBootstrapURL = new URL("worker-bootstrap.js", location.href).href;'
if old not in page:
    sys.exit("index.html: worker address not found")
tail = "</body>"
if page.count(tail) != 1:
    sys.exit("index.html: no single </body>")
PART = 3 << 20  # a multiple of 3, so every part is base64 of its own
with open(out, "w", encoding="utf-8", newline="\n") as f:
    head = page[:a] + scripts + "\n" + LOADER + page[b:]
    head = head.replace(old, "window.__eaglerWasmWorkerBootstrapURL = window.__eoWorkerURL;")
    head, end = head.split(tail)
    f.write(head)
    for name in ("classes.wasm", "assets.epk", "sounds.epk"):
        data = (dist / name).read_bytes()
        if name.endswith(".wasm"):
            data, names = without_names(data)
            if names:  # to read a crash report of this build later. Has Minecraft's names in it, so never publish it
                (dist / "names.bin").write_bytes(names)
            data = gzip.compress(data, 9, mtime=0)
        for i in range(0, len(data), PART):
            f.write(f'<script type="text/plain" data-file="{name}">' + base64.b64encode(data[i:i + PART]).decode() + "</script>\n")
    f.write(tail + end)
print(f"{out.name}: {out.stat().st_size / 1048576:.1f} MB")
