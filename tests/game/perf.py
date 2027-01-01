"""Test "perf": where the time goes. Frame times, work per frame on the page's thread, draw calls, and a profile with names, standing
and flying in an own world and on a server. Runners have no graphics card: compare the work per frame, not the frames per second."""
import json, sys, time

P = sys.modules["__main__"]
TESTS = {}

COUNT = """(() => {
  const s = window.__perf = { on: false, frames: [], work: [], draws: 0, verts: 0, upload: 0, uploads: 0, uniforms: 0, binds: 0 };
  const p = WebGL2RenderingContext.prototype, wrap = (n, f) => { const o = p[n]; if (o) p[n] = function () { if (s.on) f(arguments); return o.apply(this, arguments); }; };
  wrap('drawElements', a => { s.draws++; s.verts += a[1]; }); wrap('drawArrays', a => { s.draws++; s.verts += a[2]; });
  const x = p.getExtension; p.getExtension = function (n) { const e = x.call(this, n); if (n === 'WEBGL_multi_draw' && e && !e.__c) { const o = e.multiDrawElementsWEBGL; e.__c = true; e.multiDrawElementsWEBGL = function (m, c, at, t, l, lo, n) { if (s.on) { s.draws++; for (let i = 0; i < n; i++) s.verts += c[at + i]; } return o.call(e, m, c, at, t, l, lo, n); }; } return e; };
  wrap('drawElementsInstanced', a => { s.draws++; s.verts += a[1] * a[4]; });
  const size = (d, n) => n !== undefined && d && d.BYTES_PER_ELEMENT ? n * d.BYTES_PER_ELEMENT : d && d.byteLength !== undefined ? d.byteLength : 0;
  wrap('bufferData', a => { s.uploads++; s.upload += size(a[1], a[4]); }); wrap('bufferSubData', a => { s.uploads++; s.upload += size(a[2], a[4]); });
  for (const n of ['uniform1i', 'uniform1f', 'uniform2fv', 'uniform3fv', 'uniform4fv', 'uniformMatrix4fv', 'uniform3f', 'uniform4f', 'uniform1fv', 'uniform1iv']) wrap(n, () => s.uniforms++);
  for (const n of ['bindVertexArray', 'bindBuffer', 'bindTexture', 'useProgram', 'bindBufferRange']) wrap(n, () => s.binds++);
  const raf = window.requestAnimationFrame; let last = 0;
  window.requestAnimationFrame = f => raf.call(window, t => { const a = performance.now(); f(t); const b = performance.now(); if (s.on) { if (last) s.frames.push(a - last); s.work.push(b - a); } last = a; });
  // 1.14.4 has its own loop and says itself when a frame's work starts and ends
  let begun = 0, before = 0;
  window.__eaglercraftOnlineFrame = a => { const t = performance.now(); if (a) { begun = t; if (s.on && before) s.frames.push(t - before); before = t; } else if (begun && s.on) s.work.push(t - begun); return ''; };
  window.__perfStart = () => { Object.assign(s, { on: true, frames: [], work: [], draws: 0, verts: 0, upload: 0, uploads: 0, uniforms: 0, binds: 0, t: performance.now() }); last = 0; };
  window.__perfStop = () => { s.on = false; const q = (l, k) => { l = l.slice().sort((a, b) => a - b); return +(l[Math.min(l.length - 1, Math.floor(l.length * k))] || 0).toFixed(1); }, n = s.frames.length || 1;
    return { frames: n, fps: +(1000 * n / (performance.now() - s.t)).toFixed(1), frame50: q(s.frames, .5), frame95: q(s.frames, .95), frame99: q(s.frames, .99), worst: q(s.frames, 1), work50: q(s.work, .5), work95: q(s.work, .95), work99: q(s.work, .99), workMost: q(s.work, 1), workAll: Math.round(s.work.reduce((a, b) => a + b, 0) / (performance.now() - s.t) * 1000), over16ms: s.work.filter(x => x > 16).length,
      over50ms: s.frames.filter(x => x > 50).length, draws: Math.round(s.draws / n), kverts: Math.round(s.verts / n / 1000), uniforms: Math.round(s.uniforms / n), binds: Math.round(s.binds / n), uploads: +(s.uploads / n).toFixed(1), uploadKB: Math.round(s.upload / n / 1024) }; };
})()"""


def measure(g, name, seconds):
    p = P.Profile(g, name)
    g.pg.evaluate("window.__perfStart()")
    g.pg.wait_for_timeout(seconds * 1000)
    r = g.pg.evaluate("window.__perfStop()")
    p.stop()
    s = g.state()
    r["terrain"] = g.pg.evaluate("window.__eoTerrain ? __eoTerrain.stats() : ''")
    print("PERF", name, json.dumps(r), {k: s["world"].get(k) for k in ("x", "y", "z", "chunks", "sections", "entities")}, flush=True)
    return r


def t_perf(g):
    from long import ask
    g.ctx.add_init_script(COUNT)
    if __import__("os").environ.get("OLD_CHUNKS"):  # the game's own builder, to compare
        g.ctx.add_init_script("window.__eoNoTerrain = 1")
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    P.new_world(g, "Perf", seed="eaglercraft")
    ask(g, "/gamerule doDaylightCycle false", "/gamerule doMobSpawning false", "/time set noon", "/weather clear", "/kill @e[type=!player]", "/gamemode spectator", "/tp @s 0 120 0 0 25")
    g.pg.wait_for_timeout(45000)
    g.shot("own-stand")
    measure(g, "own world, standing", 15)
    w = None
    try:
        w = P.WorldProfile(g, "WORLD THREAD, flying")
    except Exception as e:
        print("not measured:", e)
    g.pg.keyboard.down("Control"); g.pg.keyboard.down("w")
    measure(g, "own world, flying", 40)
    g.pg.keyboard.up("w"); g.pg.keyboard.up("Control")
    if w:
        w.stop()
    g.shot("own-fly")
    P.leave(g)
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Perf server", "play.example.com")
    g.pg.wait_for_timeout(3000)
    g.click("Perf server"); g.click("Join Server")
    P.enter(g, 180)
    me = g.state()["name"]
    bots = [P.bot.Bot("127.0.0.1", 25565, f"Bot{n}") for n in range(12)]
    for c in ("op " + me, "gamerule doMobSpawning false", "gamerule spawn_mobs false", "difficulty peaceful", "time set noon", "weather clear", f"gamemode spectator {me}", "kill @e[type=!player]", f"tp {me} 0 120 0 0 25", "gamerule doDaylightCycle false"):
        P.server_do(c)
    g.pg.wait_for_timeout(1500)
    g.pg.wait_for_timeout(30000)
    g.shot("server-stand")
    measure(g, "server, standing", 15)
    g.pg.keyboard.down("Control"); g.pg.keyboard.down("w")
    measure(g, "server, flying", 40)
    g.pg.keyboard.up("w"); g.pg.keyboard.up("Control")
    g.shot("server-fly")
    for b in bots:
        b.close()
    P.leave(g)


def t_same(g):
    """Is every quad that the chunk thread builds the same as the game's own? In different land, by day and night.
    The world settles first, then everything is built again (F3+A) by both."""
    from long import ask
    g.menu()
    P.new_world(g, "Same")
    ask(g, "/gamerule doDaylightCycle false", "/gamerule doMobSpawning false", "/gamerule randomTickSpeed 0", "/time set noon", "/weather clear", "/gamemode spectator")
    g.pg.wait_for_timeout(8000)
    g.shot("before")
    print("TERRAIN", g.pg.evaluate("__eoTerrain.stats()"), flush=True)
    total = {"quads": 0, "same": 0}
    places = ("~ 90 ~", "~1000 70 ~", "~ 20 ~1000", "~-2000 100 ~", "~ 10 ~-3000")
    for where in places[:int(__import__("os").environ.get("SAME", "5"))]:
        ask(g, "/tp @s " + where)
        g.pg.wait_for_timeout(25000)
        g.shot("there")
        g.pg.evaluate("__eoTerrain.check = { rust: {}, sections: 0, quads: 0, kinds: {} }")
        g.pg.keyboard.down("F3"); g.pg.wait_for_timeout(120); g.pg.keyboard.press("a"); g.pg.wait_for_timeout(120); g.pg.keyboard.up("F3")
        g.pg.wait_for_timeout(25000)
        r = g.pg.evaluate("(() => { const c = __eoTerrain.check; __eoTerrain.check = null; const k = Object.entries(c.kinds).sort((a, b) => b[1].n - a[1].n).slice(0, 14); delete c.kinds; delete c.rust; return { n: c, k: k } })()")
        print("SAME", where, r["n"], flush=True)
        for name, e in r["k"]:
            print("  ", name, e["n"], *["\n        " + x[:420] for x in e["ex"][:2]], flush=True)
        for k, v in r["n"].items():
            total[k] = max(total.get(k, 0), v) if k == "far" else total.get(k, 0) + v
    print("SAME all", total, flush=True)
    P.check("same: the chunk thread builds what the game builds", total["quads"] > 10000 and not any(total.get(k) for k in ("missing", "extra", "picture", "light")) and total.get("far", 0) <= 3, total)
    P.leave(g)


TESTS["perf"] = t_perf
TESTS["same"] = t_same
