"""Test "garbage": which function makes how much memory, in bytes and exactly. Needs a game whose places that make objects tell
window.__alloc (ALLOCWASM and SITES, made from the finished one) and the function names (NAMES). Not for GitHub."""
import json, os, pathlib, re, sys

P = sys.modules["__main__"]
TESTS = {}

PAGE = """(() => {
  const sites = %s, n = sites.length, size = new Uint32Array(n), count = new Float64Array(n), bytes = new Float64Array(n), A = window.__alloc = { on: false, stacks: [], all: 0 };
  for (let i = 0; i < n; i++) size[i] = sites[i][2];
  Error.stackTraceLimit = 90; let next = 0;
  const add = b => { A.all += b; if (A.all >= next) { next = A.all + 4096 + Math.random() * 8192; if (A.stacks.length < 60000) A.stacks.push(new Error().stack); } };
  const imports = { object: i => { if (A.on) { count[i]++; add(size[i]); } }, array: (len, i) => { if (A.on) { const b = (12 + len * size[i] + 7) & ~7; count[i]++; bytes[i] += b; add(b); } return len; } };
  A.start = () => { count.fill(0); bytes.fill(0); A.all = 0; next = 0; A.stacks = []; A.frames = 0; A.t = performance.now(); A.on = true; };
  A.stop = () => { A.on = false; const o = []; for (let i = 0; i < n; i++) if (count[i]) o.push([i, count[i], sites[i][3] ? bytes[i] : count[i] * size[i]]); return { all: A.all, ms: performance.now() - A.t, frames: A.frames, sites: o, stacks: A.stacks }; };
  window.__eaglercraftOnlineFrame = a => { if (a) A.frames++; return ''; };
  let real = null, mine = null;
  const cs = WebAssembly.compileStreaming, inst = WebAssembly.instantiate, post = Worker.prototype.postMessage;
  WebAssembly.compileStreaming = async function (r, o) {
    const m = await cs.call(WebAssembly, r, o); if (WebAssembly.Module.exports(m).length < 1 || WebAssembly.Module.imports(m).length < 150) return m;
    real = m; mine = await cs.call(WebAssembly, fetch('https://alloc.test/a.wasm'), o); console.log('ALLOC the counting game is in'); return mine;
  };
  WebAssembly.instantiate = function (m, i, ...r) { if (m === mine && mine) i = Object.assign({}, i, { eoalloc: imports }); return inst.call(WebAssembly, m, i, ...r); };
  Worker.prototype.postMessage = function (d, ...r) { if (d && d.classesWASM && d.classesWASM === mine) d = Object.assign({}, d, { classesWASM: real }); return post.call(this, d, ...r); };
})()"""


def report(name, r, sites, names, imported):
    f = max(1, r["frames"])
    print(f"\n== {name}: {r['all'] / 1048576:.1f} MB in {r['ms'] / 1000:.1f} s, {f} frames, {r['all'] / f / 1024:.0f} KB each frame, {r['all'] / r['ms'] * 1000 / 1048576:.1f} MB each second", flush=True)
    who = lambda i: names.get(str(i), f"f{i}")
    short = lambda n: ".".join(n.split(".")[-2:])
    own = {}
    for i, c, b in r["sites"]:
        k = short(who(sites[i][0])); o = own.setdefault(k, [0, 0]); o[0] += b; o[1] += c
    print("itself: " + "; ".join(f"{k} {b / 1024:.0f} KB ({c:.0f})" for k, (b, c) in sorted(own.items(), key=lambda x: -x[1][0])[:45]), flush=True)
    every, n = {}, len(r["stacks"]) or 1
    for s in r["stacks"]:
        seen = set()
        for i in re.findall(r"wasm-function\[(\d+)\]", s):
            i = int(i); seen.add(short(who(i - 2 if i >= imported else i)))
        for k in seen: every[k] = every.get(k, 0) + 1
    print("with what it calls: " + "; ".join(f"{k} {100 * c / n:.1f}%" for k, c in sorted(every.items(), key=lambda x: -x[1])[:110]), flush=True)


def t_garbage(g):
    from long import ask
    from perf import far
    info = json.loads(pathlib.Path(os.environ["SITES"]).read_text()); names = json.loads(pathlib.Path(os.environ["NAMES"]).read_text())
    body = pathlib.Path(os.environ["ALLOCWASM"]).read_bytes()
    g.ctx.route("https://alloc.test/a.wasm", lambda r: r.fulfill(status=200, body=body, headers={"content-type": "application/wasm", "access-control-allow-origin": "*"}))
    g.ctx.add_init_script(PAGE % json.dumps(info["sites"], separators=(",", ":"))); g.reload()
    stacks = {}
    def measure(name, seconds):
        g.pg.evaluate("__alloc.start()"); g.pg.wait_for_timeout(seconds * 1000); r = g.pg.evaluate("__alloc.stop()"); stacks[name] = r["stacks"]
        report(name, r, info["sites"], names, info["imported"]); pathlib.Path("/tmp/garbage.json").write_text(json.dumps(stacks))
    g.menu(); measure("main menu", 5)
    P.new_world(g, "Garbage", seed="eaglercraft")
    ask(g, "/gamerule doDaylightCycle false", "/time set noon", "/weather clear", "/gamemode spectator", "/tp @s 0 140 0 0 25")
    far(g, int(os.environ.get("FAR", "16"))); g.pg.wait_for_timeout(int(os.environ.get("SETTLE", "60")) * 1000); g.shot("stand"); measure("standing, 16 chunks", 10)
    go = lambda s: (g.pg.keyboard.down("Control"), g.pg.keyboard.down("w"), g.pg.wait_for_timeout(s * 1000))
    stop = lambda: (g.pg.keyboard.up("w"), g.pg.keyboard.up("Control"))
    for _ in range(2): go(10); stop(); g.pg.wait_for_timeout(25000)
    ask(g, "/tp @s ~ ~ ~ 180 25"); g.pg.wait_for_timeout(1000); go(3); measure("flying back", 12); stop(); g.shot("flown")
    ask(g, "/gamemode creative", "/tp @s 0 80 0 0 10"); g.pg.wait_for_timeout(15000); measure("on the ground", 10); g.shot("ground")


TESTS["garbage"] = t_garbage
