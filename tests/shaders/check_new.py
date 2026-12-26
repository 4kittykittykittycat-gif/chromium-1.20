"""Compiles and links every pipeline of DumpPipelines in Chrome, and compares what the shaders take with what the game sends.

Usage: check_new.py <file from DumpPipelines>
"""
import sys
from playwright.sync_api import sync_playwright

with sync_playwright() as p:
    b = p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
    page = b.new_page()
    page.goto("about:blank")
    page.add_script_tag(content=open(sys.argv[1]).read())
    ok, bad = page.evaluate("""() => {
        const gl = document.createElement('canvas').getContext('webgl2'), bad = []; let ok = 0;
        const part = (type, text, name) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s);
            if (gl.getShaderParameter(s, 35713)) return s;
            const log = gl.getShaderInfoLog(s), m = log.match(/0:(\\d+)/); bad.push(name + ' ' + log.trim().slice(0, 200) + ' | ' + (m ? text.split('\\n')[m[1] - 1] : '')); return null; };
        for (const q of P) {
            const v = part(35633, q.v, q.name + '.vsh'), f = part(35632, q.f, q.name + '.fsh'); if (!v || !f) continue;
            const g = gl.createProgram(); q.in.forEach((e, i) => gl.bindAttribLocation(g, i, e.name)); gl.attachShader(g, v); gl.attachShader(g, f); gl.linkProgram(g);
            if (!gl.getProgramParameter(g, 35714)) { bad.push('LINK ' + q.name + ' ' + gl.getProgramInfoLog(g)); continue; }
            let fine = true;
            for (let i = 0; i < gl.getProgramParameter(g, 35721); i++) { const a = gl.getActiveAttrib(g, i); if (a.name.startsWith('gl_')) continue;
                const e = q.in.find(e => e.name === a.name), whole = ![5126, 35664, 35665, 35666].includes(a.type);
                if (!e) { bad.push('INPUT ' + q.name + ' wants ' + a.name + ', nobody sends it'); fine = false; }
                else if (e.whole !== whole) { bad.push('INPUT ' + q.name + ' ' + a.name + (whole ? ' takes whole numbers' : ' takes decimals') + ', the game sends the other kind'); fine = false; } }
            for (const n of q.want) if (gl.getUniformBlockIndex(g, n) === 4294967295 && !gl.getUniformLocation(g, n)) console.log(q.name + ' does not use ' + n);
            if (fine) ok++;
        }
        return [ok, bad]; }""")
    b.close()
print(ok, "programs are fine,", len(bad), "problems")
print("\n".join(sorted(set(bad))))
sys.exit(1 if bad else 0)
