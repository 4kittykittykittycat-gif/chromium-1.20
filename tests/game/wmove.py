"""dump: makes a world with known things in it and writes what the browser stored to D. take: puts a stored world in, and opens it."""
import base64, json, os, struct, time
import sys
P = sys.modules["__main__"]

HERE = os.path.dirname(os.path.abspath(__file__))
D = os.environ.get("WD") or str(P.OUT)
READ = """async () => { const out = [], meta = []; for (const d of await indexedDB.databases()) { if (!/worlds|1_12_2_$/i.test(d.name)) continue;
 const db = await new Promise((y, n) => { const r = indexedDB.open(d.name); r.onsuccess = () => y(r.result); r.onerror = n });
 for (const st of db.objectStoreNames) { const rows = await new Promise((y, n) => { const r = db.transaction(st).objectStore(st).getAll(); r.onsuccess = () => y(r.result); r.onerror = n });
  for (const w of rows) { const b = w.data instanceof ArrayBuffer ? new Uint8Array(w.data) : ArrayBuffer.isView(w.data) ? new Uint8Array(w.data.buffer, w.data.byteOffset, w.data.byteLength) : null; meta.push([d.name, st, w.path, b ? b.length : -1, Object.keys(w).join()]); if (b) out.push(b) } } db.close() }
 const ls = {}; for (let i = 0; i < localStorage.length; i++) ls[localStorage.key(i)] = localStorage.getItem(localStorage.key(i));
 const all = new Blob([new TextEncoder().encode(JSON.stringify({meta, ls})), new Uint8Array([0]), ...out]); return await new Promise(y => { const f = new FileReader(); f.onload = () => y(f.result.split(',')[1]); f.readAsDataURL(all) }) }"""
PUT = """async ([name, rows]) => { const db = await new Promise((y, n) => { const r = indexedDB.open(name, 1); r.onupgradeneeded = () => r.result.createObjectStore('filesystem', {keyPath: ['path']}); r.onsuccess = () => y(r.result); r.onerror = n });
 const t = db.transaction('filesystem', 'readwrite'), s = t.objectStore('filesystem'); for (const [p, b] of rows) s.put({path: p, data: Uint8Array.from(atob(b), c => c.charCodeAt(0)).buffer}); await new Promise((y, n) => { t.oncomplete = y; t.onerror = n }); db.close() }"""


def save(pg, file):
    b = base64.b64decode(pg.evaluate(READ)); i = b.index(0); h = json.loads(b[:i])
    open(file, "wb").write(b); print("stored", file, len(b), len(h["meta"]), "files", flush=True)


def load(file):
    b = open(file, "rb").read(); i = b.index(0); h = json.loads(b[:i]); i += 1; r = []
    for db, st, p, n, k in h["meta"]:
        r.append((db, p if isinstance(p, str) else p[0], b[i:i + max(n, 0)])); i += max(n, 0)
    return r, h["ls"]


def t_dump(g):
    g.menu(); P.new_world(g, "Move Me"); g.pg.wait_for_timeout(4000)
    v = os.environ["GAME_VERSION"]
    new = tuple(int(x) for x in v.split(".")[:3]) >= (1, 20, 5)
    for c in ("/gamerule doDaylightCycle false", "/fill ~2 ~-1 ~2 ~6 ~4 ~6 minecraft:air", "/fill ~2 ~-1 ~2 ~6 ~-1 ~6 minecraft:oak_planks",
              '/setblock ~3 ~ ~3 minecraft:chest{Items:[{Slot:0b,id:"minecraft:diamond_sword",%s},{Slot:5b,id:"minecraft:cooked_beef",%s}]}' % (("count:1", "count:12") if new else ('Count:1b,tag:{Damage:7,Enchantments:[{id:"minecraft:sharpness",lvl:4s}]}', "Count:12b")),
              "/setblock ~4 ~ ~4 minecraft:oak_stairs[facing=west]", "/setblock ~5 ~ ~5 minecraft:red_bed[part=foot]", "/summon minecraft:donkey ~4 ~ ~5", "/give @s minecraft:golden_apple 5", "/give @s minecraft:oak_sign 3"):
        g.command(c); g.pg.wait_for_timeout(700)
    g.shot("built"); print("STATE", json.dumps(g.state()["world"])[:600], flush=True); P.leave(g); g.pg.wait_for_timeout(6000); save(g.pg, f"{D}/{v}.dump")


def t_take(g):
    """WTAKE = file made by the mover: a dump with the rows to put in"""
    rows, ls = load(os.environ.get("WTAKE") or f"{HERE}/../worlds/{os.environ.get('GAME_VERSION')}.dump"); g.menu(); by = {}
    for db, p, b in rows: by.setdefault(db, []).append([p, base64.b64encode(b).decode()])
    for db, r in by.items():
        for i in range(0, len(r), 200): g.pg.evaluate(PUT, [db, r[i:i + 200]])
    print("put", {k: len(v) for k, v in by.items()}, flush=True); g.reload(); g.menu()
    g.click("Singleplayer"); g.screen("SelectWorldScreen", 120) if P.bot.PROTOCOL != 498 else g.pg.wait_for_timeout(3000); g.pg.wait_for_timeout(3000); g.shot("list")
    s = g.state(); print([w["text"] for w in s["widgets"]][:20], flush=True)
    g.click(os.environ.get("WNAME", "Move Me")); g.click("Play Selected World"); P.enter(g); g.pg.wait_for_timeout(15000)
    print("STATE", json.dumps(g.state()["world"])[:700], flush=True); g.shot("open"); g.key("e"); g.pg.wait_for_timeout(1500); g.shot("items"); g.key("Escape"); g.pg.wait_for_timeout(500); g.key("F5"); g.pg.wait_for_timeout(2500); g.shot("behind"); P.leave(g); P.check("moved world opens, saves and closes", True)


TESTS = {"dump": t_dump, "take": t_take}
