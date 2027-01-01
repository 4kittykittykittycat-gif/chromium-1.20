"""Test "perf": where the time goes. Frame times, work per frame on the page's thread, draw calls, and a profile with names, standing
and flying in an own world and on a server. Runners have no graphics card: compare the work per frame, not the frames per second."""
import itertools, json, sys, time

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


def spikes(g, title, seconds, over=25):
    """What blocks the frames that take long: for each of them the time in every function, and the memory cleaning."""
    g.pg.evaluate("""() => { const f = window.__spike = []; let begun = 0; const o = window.__eaglercraftOnlineFrame;
        window.__eaglercraftOnlineFrame = a => { const t = performance.now(); if (a) { if (begun) f.push([begun, window.__spikeWork || t, t]); begun = t; } else window.__spikeWork = t; return o ? o(a) : ''; };
        window.__eoSync = function __eoSync() { const e = performance.now() + 30; const a = performance.now(); while (performance.now() < e); return [a, performance.now()]; }; }""")
    cdp = g.ctx.new_cdp_session(g.pg); cdp.send("Profiler.enable"); cdp.send("Profiler.setSamplingInterval", {"interval": 300}); cdp.send("Profiler.start")
    sync = g.pg.evaluate("window.__eoSync()"); g.pg.wait_for_timeout(seconds * 1000)
    frames = g.pg.evaluate("window.__spike"); p = cdp.send("Profiler.stop")["profile"]
    nodes = {n["id"]: n for n in p["nodes"]}; parent = {c: n["id"] for n in p["nodes"] for c in n.get("children", ())}
    name = {i: P.named(n["callFrame"]["functionName"]) or "(js)" for i, n in nodes.items()}
    t, at, when = p["startTime"], [], None
    for node, us in zip(p["samples"], p["timeDeltas"]):
        t += us; at.append((t / 1000, node))
        if when is None and name[node] == "__eoSync": when = t / 1000
    shift = sync[0] - when  # from the profile's clock to the page's
    at = [(x + shift, n) for x, n in at]; frames = [f for f in frames if f[0] > sync[1]]
    slow = [f for f in frames if f[2] - f[0] > over]; l = sorted(f[2] - f[0] for f in frames)
    print(f"SPIKES {title}: {len(frames)} frames in {seconds} s, half under {l[len(l) // 2]:.1f} ms, 99% under {l[int(len(l) * .99)]:.1f}, worst {l[-1]:.0f}; {len(slow)} over {over} ms", flush=True)
    # what the page's own thread really did in each frame: without waiting for the (here missing) graphics card
    busy, k = [], 0
    for f in frames:
        b = m = 0
        while k < len(at) and at[k][0] <= f[2]:
            if k and at[k][0] > f[0]:
                d = at[k][0] - at[k - 1][0]; w = name[at[k][1]]
                if w == "(garbage collector)": m += d
                elif w not in ("(idle)", "(program)"): b += d
            k += 1
        busy.append((b, m))
    l = sorted((b for b, _ in busy), reverse=True); ms = sorted((m for _, m in busy), reverse=True)
    print(f"BUSY {title}: the game's own work in the 12 worst frames " + " ".join(f"{x:.0f}" for x in l[:12]) + f" ms, half under {l[len(l) // 2]:.1f}; frames over 16 ms: {sum(x > 16 for x in l)}, over 30: {sum(x > 30 for x in l)}; memory cleaning at most " + " ".join(f"{x:.0f}" for x in ms[:6]) + f", together {sum(ms):.0f}", flush=True)
    selfs, alls, gc = {}, {}, []
    import bisect
    ts = [x for x, _ in at]
    for f in slow:
        a, b = bisect.bisect(ts, f[0]), bisect.bisect(ts, f[2]); mine = {}
        for i in range(a, b):
            d = at[i][0] - at[i - 1][0]; n = at[i][1]; mine[name[n]] = mine.get(name[n], 0) + d; selfs[name[n]] = selfs.get(name[n], 0) + d; seen = set()
            while n is not None:
                if name[n] not in seen: seen.add(name[n]); alls[name[n]] = alls.get(name[n], 0) + d
                n = parent.get(n)
        gc.append(mine.get("(garbage collector)", 0))
    at_work = dict(zip((tuple(f) for f in frames), busy))
    for f, c in sorted(zip(slow, gc), key=lambda x: -at_work[tuple(x[0])][0])[:12]:
        a, b = bisect.bisect(ts, f[0]), bisect.bisect(ts, f[2]); inc = {}
        for i in range(a, b):
            d = at[i][0] - at[i - 1][0]; n = at[i][1]; seen = set()
            while n is not None:
                if name[n] not in seen: seen.add(name[n]); inc[name[n]] = inc.get(name[n], 0) + d
                n = parent.get(n)
        print(f"  own work {at_work[tuple(f)][0]:.0f}, {f[2] - f[0]:.0f} ms at {(f[0] - frames[0][0]) / 1000:.1f} s, work {f[1] - f[0]:.0f}, memory {c:.0f}: " + ", ".join(f"{n.split('.')[-2] + '.' + n.split('.')[-1] if '.' in n else n} {d:.0f}" for n, d in sorted(inc.items(), key=lambda x: -x[1]) if d > 6)[:900], flush=True)
    for w, t in (("itself", selfs), ("with what it calls", alls)):
        print(f"  all slow frames, {w}: " + ", ".join(f"{n.split('.')[-2] + '.' + n.split('.')[-1] if '.' in n else n} {d:.0f}" for n, d in sorted(t.items(), key=lambda x: -x[1])[:45]), flush=True)
    return slow


def far(g, chunks):
    """Render distance, the way a player sets it."""
    g.key("Escape"); g.screen("PauseScreen", 20); g.pg.wait_for_timeout(300); g.click("Options..."); g.pg.wait_for_timeout(500); g.click("Video Settings..."); g.pg.wait_for_timeout(800)
    for f in [x / 100 for x in range(100, -1, -4)]:
        s = g.state(); w = next(w for w in s["widgets"] if w["text"].startswith("Render Distance")); n = int("".join(c for c in w["text"] if c.isdigit()) or 0)
        if n == chunks: break
        g.aim(*g.point(s, w["x"] + 4 + f * (w["w"] - 9), w["y"] + 10)); g.pg.mouse.down(); g.pg.wait_for_timeout(50); g.pg.mouse.up(); g.pg.wait_for_timeout(150)
    print("RENDER DISTANCE", w["text"], flush=True)
    for _ in range(4):
        b = [w["text"] for w in g.state()["widgets"]]
        if not g.state()["screen"]: break
        g.click("Done" if "Done" in b else "Back to Game" if "Back to Game" in b else "Continue Anyway"); g.pg.wait_for_timeout(500)


def t_spikes(g):
    from long import ask
    g.menu(); P.new_world(g, "Spikes", seed="eaglercraft")
    ask(g, "/gamerule doDaylightCycle false", "/time set noon", "/weather clear", "/gamemode spectator", "/tp @s 0 140 0 0 25")
    far(g, int(__import__("os").environ.get("FAR", "16")))
    g.pg.wait_for_timeout(int(__import__("os").environ.get("SETTLE", "60")) * 1000); g.shot("stand"); print("state", {k: g.state()["world"][k] for k in ("x", "y", "z", "chunks", "sections")}, flush=True)
    go = lambda s: (g.pg.keyboard.down("Control"), g.pg.keyboard.down("w"), g.pg.wait_for_timeout(s * 1000))
    stop = lambda: (g.pg.keyboard.up("w"), g.pg.keyboard.up("Control"))
    where = lambda: {k: round(g.state()["world"][k]) for k in ("x", "y", "z", "chunks", "sections")}
    # the land gets made on the way out. On the way back it only has to be loaded, as fast as on a good computer
    for _ in range(2): go(10); stop(); g.pg.wait_for_timeout(25000); print("out", where(), flush=True)
    g.shot("out"); ask(g, "/tp @s ~ ~ ~ 180 25"); g.pg.wait_for_timeout(1000)
    go(3); spikes(g, "flying back", 25, 20); stop(); g.shot("flown"); print("state", where(), flush=True)
    if __import__("os").environ.get("ALLOC"):  # who makes the garbage
        cdp = g.ctx.new_cdp_session(g.pg); cdp.send("HeapProfiler.enable"); cdp.send("HeapProfiler.startSampling", {"samplingInterval": 32768, "includeObjectsCollectedByMajorGC": True, "includeObjectsCollectedByMinorGC": True})
        ask(g, "/tp @s ~ ~ ~ 0 25"); go(10); p = cdp.send("HeapProfiler.stopSampling")["profile"]; stop(); own, every = {}, {}
        def walk(n, up):
            size = n["selfSize"]; w = P.named(n["callFrame"]["functionName"]) or "(js)"; up = up | {w}
            own[w] = own.get(w, 0) + size
            for u in up: every[u] = every.get(u, 0) + size
            for c in n.get("children", ()): walk(c, up)
        walk(p["head"], frozenset())
        for t, d in (("itself", own), ("with what it calls", every)):
            print(f"GARBAGE in 10 s, {t}: " + ", ".join(f"{n.split('.')[-2] + '.' + n.split('.')[-1] if '.' in n else n} {v / 1048576:.1f} MB" for n, v in sorted(d.items(), key=lambda x: -x[1])[:40]), flush=True)
    if __import__("os").environ.get("NOLIGHT"): return
    def light():
        for _ in range(60):
            g.pg.evaluate("window.__eoState = null; window.__eoTest = 'light'"); r = None
            while not r: g.pg.wait_for_timeout(50); r = g.pg.evaluate("window.__eoState")
            r = json.loads(r)
            if r.get("still"): return r["light"]
            g.pg.wait_for_timeout(1000)
        return r["light"]
    g.pg.wait_for_timeout(45000); g.shot("settled"); one = light(); print("settled", where(), flush=True)
    P.leave(g); g.click("Singleplayer"); g.screen("SelectWorldScreen", 120); g.pg.wait_for_timeout(2500); g.click("Spikes"); g.click("Play Selected World"); P.enter(g); g.pg.wait_for_timeout(4000); ask(g, "/gamemode spectator"); g.pg.wait_for_timeout(45000); g.shot("again"); two = light(); print("again", where(), flush=True)
    both = [k for k in one if k in two]; other = {k for k in both if one[k][0] != two[k][0]}  # blocks that changed meanwhile (water, lava, leaves)
    near = lambda k: any(tuple(int(a) + b for a, b in zip(k.split(), d)) in near.them for d in itertools.product((-1, 0, 1), repeat=3))
    near.them = {tuple(map(int, k.split())) for k in other}
    bad = [k for k in both if one[k][1] != two[k][1]]
    for k in bad[:12]:
        a, b = (c[1] if len(c[1]) > 1 else c[1] * 4096 for c in (one[k], two[k])); d = [(i & 15, i >> 8, i >> 4 & 15, divmod(ord(u) - 256, 16), divmod(ord(v) - 256, 16)) for i, (u, v) in enumerate(zip(a, b)) if u != v]
        print(f"  section {k}: {len(d)} values differ, other blocks near {near(k)}; x y z, sky and block light after flying, then fresh:", d[:10], flush=True)
    P.check("spikes: the light after flying is the light of a fresh start", len(both) > 800 and not [k for k in bad if not near(k)], [len(one), len(two), len(both), len(bad), len(other)])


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


def t_far(g):
    """After a jump far away the land has to show up by itself: as much as after building everything again."""
    from long import ask
    g.menu(); P.new_world(g, "Far", seed="eaglercraft")
    ask(g, "/gamerule doDaylightCycle false", "/time set noon", "/weather clear", "/gamemode spectator")
    for n, where in enumerate(("~600 130 ~600 0 30", "~-1500 130 ~ 90 30", "~ 130 ~-1500 180 30")):
        ask(g, "/tp @s " + where)
        for s in (10, 15, 20, 25): g.pg.wait_for_timeout(s * 1000); print("FAR", n, s, g.pg.evaluate("__eoTerrain.stats()"), {k: v for k, v in g.state()["world"].items() if k in ("chunks", "sections", "drawn", "x", "z")}, flush=True)
        g.shot(f"{n}-before"); a = g.pg.screenshot()
        g.pg.keyboard.down("F3"); g.pg.wait_for_timeout(120); g.pg.keyboard.press("a"); g.pg.wait_for_timeout(120); g.pg.keyboard.up("F3"); g.pg.wait_for_timeout(20000)
        g.shot(f"{n}-again"); b = g.pg.screenshot(); print("FAR", n, "again", g.pg.evaluate("__eoTerrain.stats()"), flush=True)
        import io
        from PIL import Image, ImageChops
        d = ImageChops.difference(*[Image.open(io.BytesIO(x)).convert("L").crop((0, 200, 1280, 720)) for x in (a, b)]); hist = d.histogram(); n_ = sum(hist[24:]) / sum(hist)
        P.check(f"far {n}: nothing was missing", n_ < .05, round(n_, 3))


TESTS["perf"] = t_perf
TESTS["same"] = t_same
TESTS["spikes"] = t_spikes
TESTS["far"] = t_far
