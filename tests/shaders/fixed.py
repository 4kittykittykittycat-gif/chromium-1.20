"""Compiles and links every shader from FixedCheck.java in Chrome. Usage: fixed.py <the printed file>"""
import json, sys
from playwright.sync_api import sync_playwright

shaders = json.load(open(sys.argv[1]))
JS = """(all) => { const gl = document.createElement('canvas').getContext('webgl2'); const bad = [];
for (const [name, v, f] of all) { const p = gl.createProgram(); const s = [[35633, v], [35632, f]].map(([t, x]) => { const o = gl.createShader(t); gl.shaderSource(o, x); gl.compileShader(o); gl.attachShader(p, o); return o; });
gl.linkProgram(p); if (!gl.getProgramParameter(p, 35714)) bad.push([name, gl.getShaderInfoLog(s[0]), gl.getShaderInfoLog(s[1]), gl.getProgramInfoLog(p)]); gl.deleteProgram(p); } return bad; }"""
with sync_playwright() as pw:
    b = pw.chromium.launch(args=["--use-angle=swiftshader", "--enable-unsafe-swiftshader"])
    bad = b.new_page().evaluate(JS, shaders)
    b.close()
print(len(shaders), "programs,", len(bad), "bad")
for x in bad[:15]:
    print("\n".join(str(y)[:400] for y in x))
sys.exit(bool(bad))
