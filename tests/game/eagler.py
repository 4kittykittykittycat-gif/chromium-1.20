"""An Eaglercraft server on this machine, in front of Mojang's own one, and the test "eagler" that joins it with a ws:// address.

/v3 /v4 /v5: that version of the login. /password: wants one. /full: says why nobody may join.
"""
import asyncio, hashlib, json, struct, sys, threading, time, uuid, zlib
import websockets

P = sys.modules["__main__"]
from bot import PROTOCOL, string, varint
SEEN = []


def s8(t):
    b = t.encode() if isinstance(t, str) else t
    return bytes([len(b)]) + b


class Java:
    """The connection behind it: speaks the login, then hands over whole packets."""
    def __init__(self):
        self.threshold = -1

    async def open(self, name):
        for left in range(150, -1, -1):  # Mojang's server can still be starting
            try:
                self.r, self.w = await asyncio.open_connection("127.0.0.1", 25565)
                break
            except OSError:
                if not left:
                    raise
                await asyncio.sleep(1)
        self.send(b"\0" + varint(PROTOCOL) + string("127.0.0.1") + struct.pack(">H", 25565) + varint(2))
        self.send(b"\0" + string(name) + (b"\0" if 759 <= PROTOCOL <= 760 else b"") + (b"\1" if 760 <= PROTOCOL < 764 else b"")
                  + (uuid.uuid3(uuid.NAMESPACE_DNS, name).bytes if PROTOCOL >= 760 else b""))
        while True:
            p = await self.read()
            if p[0] == 3:
                n = s = 0
                for c in p[1:]:
                    n |= (c & 127) << s; s += 7
                    if c < 128:
                        break
                self.threshold = n
            elif p[0] == 2:
                if PROTOCOL >= 764:
                    self.send(b"\3")
                return
            else:
                raise ConnectionError(p[:200])

    def send(self, p):
        if self.threshold >= 0:
            p = varint(len(p)) + zlib.compress(p) if len(p) >= self.threshold else b"\0" + p
        self.w.write(varint(len(p)) + p)

    async def number(self):
        v = s = 0
        while True:
            c = (await self.r.readexactly(1))[0]
            v |= (c & 127) << s; s += 7
            if c < 128:
                return v

    async def read(self):
        p = await self.r.readexactly(await self.number())
        if self.threshold < 0:
            return p
        v = s = i = 0
        while True:
            c = p[i]; i += 1
            v |= (c & 127) << s; s += 7
            if c < 128:
                break
        return zlib.decompress(p[i:]) if v else p[i:]


async def session(ws, path=None):
    path = path or getattr(ws, "path", None) or ws.request.path
    m = await ws.recv()
    if isinstance(m, str):
        SEEN.append(("status", path, m))
        await ws.send(json.dumps({"name": "x", "brand": "test", "vers": "Test/1", "type": "motd", "data": {"cache": False, "icon": True, "motd": ["An Eaglercraft server", "second line"], "online": 3, "max": 77, "players": ["Someone"]}}))
        await ws.send(bytes([200, 40, 40, 255]) * 4096)
        return
    assert m[:2] == b"\1\2", m
    n = struct.unpack(">H", m[2:4])[0]
    logins = struct.unpack(f">{n}H", m[4:4 + 2 * n]); at = 4 + 2 * n
    games = struct.unpack(f">{(k := struct.unpack('>H', m[at:at + 2])[0])}H", m[at + 2:at + 2 + 2 * k])
    if path == "/full":
        t = b"Only for members of the test"
        return await ws.send(b"\xff\x08" + s8(t))
    v = int(path[2]) if path[:2] == "/v" else 5
    if v not in logins or games != (PROTOCOL,):
        return await ws.send(b"\3\0\1" + struct.pack(">HHH", v, 1, PROTOCOL) + s8("wrong version"))
    await ws.send(b"\2" + struct.pack(">HH", v, PROTOCOL) + s8("Test") + s8("1") + (b"\1\0\x40" + bytes(64) if path == "/password" else b"\0\0\0") + (b"\1" if v >= 5 else b""))
    m = await ws.recv()
    assert m[0] == 4, m
    name = m[2:2 + m[1]].decode(); at = 2 + m[1]
    assert m[at:at + 9] == s8("default")[:8] + m[at + 8:at + 9] and len(m) == at + 8 + 1 + (2 if v >= 4 else 0) + (2 if v >= 5 else 0), m
    u = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode()).digest()); u[6] = u[6] & 15 | 48; u[8] = u[8] & 63 | 128
    await ws.send(b"\5" + s8(name) + bytes(u) + (b"\0\0" if v >= 5 else b""))
    kinds = []
    while (m := await ws.recv())[0] != 8:
        assert m[0] == 7, m
        kinds.append(m[1:3])
    java = Java()
    await java.open(name)
    await ws.send(b"\x09")
    SEEN.append(("join", path, name, len(kinds)))
    if v >= 5:
        await ws.send(b"\xee\xff\x01\x02\x07\x07")  # an extra that only other games know

    async def back():
        try:
            while True:
                await ws.send(await java.read())
        except (asyncio.IncompleteReadError, ConnectionError, websockets.ConnectionClosed):
            pass
        await ws.close()

    t = asyncio.create_task(back())
    try:
        async for m in ws:
            java.send(m)
    except websockets.ConnectionClosed:
        pass
    java.w.close()
    SEEN.append(("left", path, name))


def start():
    async def main():
        async with websockets.serve(session, "127.0.0.1", 8126, max_size=None):
            await asyncio.Future()
    threading.Thread(target=lambda: asyncio.run(main()), daemon=True).start()
    time.sleep(1)


def direct(g, address):
    g.click("Direct Connection" if PROTOCOL >= 735 else "Direct Connect")
    s = g.screen("DirectJoinServerScreen", 30)
    box = g.find(s, "", "EditBox")
    g.aim(*g.point(s, box["x"] + 20, box["y"] + 10))
    P.use_at(g)
    g.pg.keyboard.press("Control+a")
    g.pg.keyboard.type(address, delay=15)
    g.click("Join Server")


def t_list(g):
    """Several servers in the list at the very first look: every one has to answer. They all lead to the same test server."""
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    for n in range(4):
        P.add_server(g, f"Server {n}", f"play{n}.example.com")
    g.reload()  # as after a new start: nothing of the network has been used yet
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    for turn in range(3):
        g.pg.wait_for_timeout(6000)
        g.shot(f"list{turn}")
        g.click("Refresh")
        g.pg.wait_for_timeout(300)
    P.LOG.flush()
    log = (P.OUT / "console.txt").read_text()
    log = log[log.rindex("==== test list"):]
    bad = [l[:200] for l in log.splitlines() if "Failed to ping" in l or "Server Pinger" in l and "/ERROR]" in l]
    P.check("list: no server is lost", not bad, bad[:3])


def t_eagler(g):
    start()
    P.server_log("Done (", 200)  # Mojang's server is up
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Eagler server", "ws://127.0.0.1:8126/v5")
    g.pg.wait_for_timeout(8000)
    g.shot("list")
    P.check("eagler: the server list asks it", any(x[0] == "status" and x[2] == "Accept: MOTD" for x in SEEN), SEEN)
    for path, words in (("/password", "password"), ("/full", "only for members of the test")):
        direct(g, "ws://127.0.0.1:8126" + path)
        s = g.until("a message", lambda s: s["screen"] == "DisconnectedScreen", 60)
        t = " | ".join(w["text"] for w in s["widgets"])
        g.shot("message" + path[1:])
        P.check(f"eagler: {path} says why not", words in t.lower(), t[:200])
        g.click("Back"); g.screen("JoinMultiplayerScreen", 30)
    for path in ("/v5", "/v4", "/v3"):
        direct(g, ("WS" if path == "/v4" else "ws") + "://127.0.0.1:8126" + path)
        try:
            P.enter(g, 180)
        except Exception as e:
            s = g.state()
            P.check(f"eagler: joined over {path}", False, f"{e} {s['screen']} {[w['text'] for w in s['widgets']]}")
            return
        g.pg.wait_for_timeout(4000)
        s = g.state()
        P.check(f"eagler: joined over {path}", s["world"] and s["world"]["chunks"] > 0 and any(x[:2] == ("join", path) for x in SEEN), f"{s['world']['chunks']} chunks")
        if path == "/v5":
            name = g.name_in_log()
            P.server_do(f"op {name}")
            g.command("hello over a websocket")
            P.check("eagler: chat reaches the server", P.server_log("hello over a websocket"))
            P.server_do("say hello back")
            P.check("eagler: chat comes back", g.until("chat", lambda s: any("hello back" in c for c in s["chat"]), 20))
            g.command("/give @s diamond_block 5")
            P.check("eagler: commands work", g.until("items", lambda s: any(i.startswith("diamond_block") for i in s["world"]["items"]), 20))
            g.pg.wait_for_timeout(25000)  # longer than the time after which a silent player is thrown out
            P.check("eagler: stays connected", g.state()["world"] and "Disconnected" not in g.state()["screen"])
            g.shot("joined")
        g.move(P.W // 2, P.H // 2, steps=4)
        g.key("Escape"); g.screen("PauseScreen", 20)
        g.click("Disconnect"); g.screen("JoinMultiplayerScreen", 60)
        end = time.time() + 15
        while time.time() < end and ("left", path) not in [x[:2] for x in SEEN]:
            g.pg.wait_for_timeout(200)
        P.check(f"eagler: left {path}", ("left", path) in [x[:2] for x in SEEN], SEEN[-2:])


TESTS = {"eagler": t_eagler, "list": t_list}
