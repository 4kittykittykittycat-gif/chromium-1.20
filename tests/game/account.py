"""Stand-ins for Microsoft's and Mojang's login services on this machine, and a 1.20.4 server that checks accounts with them.

Nothing here is a real account. The page's requests to those services come to port 8130 instead.
"""
import base64, http.server, io, json, os, struct, subprocess, threading, time, urllib.parse, zipfile, zlib
from pathlib import Path

ID = "0123456789abcdef0123456789abcdef"
NAME = "TestJava"
JOINS, ASKED, POLLS, SLOW = {}, [], [0], [0]


def png(w, h, color):
    rows = b"".join(b"\0" + bytes(color(x, y)[i] for x in range(w) for i in range(4)) for y in range(h))
    part = lambda k, d: struct.pack(">I", len(d)) + k + d + struct.pack(">I", zlib.crc32(k + d))
    return b"\x89PNG\r\n\x1a\n" + part(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + part(b"IDAT", zlib.compress(rows)) + part(b"IEND", b"")


SKIN = png(64, 64, lambda x, y: (0, 200, 80, 255))


def pack():
    b = io.BytesIO()
    with zipfile.ZipFile(b, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 22, "description": "Test pack"}}))
        z.writestr("assets/minecraft/textures/block/stone.png", png(16, 16, lambda x, y: (255, 0, 255, 255)))
        z.writestr("assets/minecraft/lang/en_us.json", json.dumps({"item.minecraft.stick": "Test Stick", "block.minecraft.stone": "Pink Stone"}))
    return b.getvalue()


PACK = pack()


def answer(url, body):
    """What the page would hear from the real services. Returns status, data."""
    ASKED.append(url.split("?")[0])
    host = urllib.parse.urlparse(url).hostname
    if "oauth20_connect" in url:
        return 200, {"user_code": "TESTCODE", "device_code": "d", "verification_uri": "https://www.microsoft.com/link", "expires_in": 900, "interval": 2}
    if "oauth20_token" in url:
        if "device_code" in body:
            POLLS[0] += 1
            if POLLS[0] < 2:
                return 400, {"error": "authorization_pending"}
        return 200, {"access_token": "ms", "refresh_token": "again", "expires_in": 3600}
    if host.endswith("xboxlive.com"):
        return 200, {"Token": "x", "DisplayClaims": {"xui": [{"uhs": "u", "gtg": "g", "xid": "1"}]}}
    if "login_with_xbox" in url:
        return 200, {"access_token": "minecraft-test", "expires_in": 86400}
    if url.endswith("/minecraft/profile"):
        return 200, {"id": ID, "name": NAME, "skins": [{"state": "ACTIVE", "url": "http://textures.minecraft.net/texture/abc123", "variant": "CLASSIC"}], "capes": []}
    if url.endswith("/session/minecraft/join"):
        j = json.loads(body)
        if j.get("accessToken") != "minecraft-test" or j.get("selectedProfile") != ID:
            return 403, {"error": "ForbiddenOperationException"}
        JOINS[j["serverId"]] = ID
        return 204, None
    if "/session/minecraft/profile/" in url:
        return 200, profile()
    if host == "textures.minecraft.net":
        time.sleep(SLOW[0])  # the skin can come a few seconds after the sign-in
        return 200, SKIN
    return 404, {}


def profile():
    t = {"timestamp": 0, "profileId": ID, "profileName": NAME, "textures": {"SKIN": {"url": "http://textures.minecraft.net/texture/abc123"}}}
    return {"id": ID, "name": NAME, "properties": [{"name": "textures", "value": base64.b64encode(json.dumps(t).encode()).decode(), "signature": ""}]}


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def reply(self, status, data, kind="application/json"):
        b = b"" if data is None else data if isinstance(data, bytes) else json.dumps(data).encode()
        self.send_response(status)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "*")
        if status != 204:
            self.send_header("Content-Type", kind)
            self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def do_OPTIONS(self):
        self.reply(204, None)

    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("Content-Length") or 0)).decode("utf8", "replace")
        if self.path.startswith("/page/"):
            return self.reply(*answer(urllib.parse.unquote(self.path[6:]), body))
        self.reply(204, None)

    def do_GET(self):
        u = urllib.parse.urlparse(self.path)
        if self.path.startswith("/page/"):
            return self.reply(*answer(urllib.parse.unquote(self.path[6:]), ""))
        if u.path.endswith("/hasJoined"):  # asked by the server
            q = urllib.parse.parse_qs(u.query)
            return self.reply(200, profile()) if JOINS.pop(q["serverId"][0], None) and q["username"][0] == NAME else self.reply(204, None)
        if u.path == "/pack.zip":
            return self.reply(200, PACK, "application/zip")
        if u.path.endswith("publickeys"):
            return self.reply(200, {"profilePropertyKeys": [], "playerCertificateKeys": []})
        self.reply(404, {})


# Every request of the page's login code to those services ends here. Everything else keeps going through the Wisp server.
PAGE = """(() => { let real; const mine = /^https?:\\/\\/([a-z.]*live\\.com|[a-z.]*xboxlive\\.com|api\\.minecraftservices\\.com|sessionserver\\.mojang\\.com|textures\\.minecraft\\.net)\\//;
  const f = (url, o = {}) => mine.test(url) ? fetch('http://127.0.0.1:8130/page/' + encodeURIComponent(url), o.method === 'POST' ? {method: 'POST', body: o.body} : {}) : real(url, o);
  Object.defineProperty(window, '__wispcraftFetch', { get: () => real ? f : undefined, set: v => { real = v; }, configurable: true }); })()"""


STARTED = []


def start():
    if STARTED:  # another test on this machine did it
        return
    STARTED.append(1)
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 8130), Handler)
    threading.Thread(target=srv.serve_forever, daemon=True).start()


P_760 = json.loads((Path(__file__).resolve().parents[2] / "versions" / os.environ.get("GAME_VERSION", "1.20.4") / "version.json").read_text())["protocol"] == 760


def server_jar():
    """The login library of 1.15 only knows Mojang's address. The test must not go there, so a copy of the server gets this stand-in's address instead."""
    import re, struct
    jar = Path(os.environ["SERVER_DIR"], "server.jar")
    with zipfile.ZipFile(jar) as z:
        name = "com/mojang/authlib/yggdrasil/YggdrasilMinecraftSessionService.class"
        old = b"https://sessionserver.mojang.com/session/minecraft/"
        if name not in z.namelist() or old not in (b := z.read(name)):
            return jar
        at = re.compile(rb"\x01(..)(" + re.escape(old) + rb")", re.S)
        new = b"http://127.0.0.1:8130/session/minecraft/"
        b = at.sub(lambda m: b"\x01" + struct.pack(">H", struct.unpack(">H", m[1])[0] + len(new) - len(old)) + new, b)
        out = jar.with_name("server-accounts.jar")
        with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as o:
            for i in z.infolist():
                if not re.fullmatch(r"META-INF/[^/]+\.(SF|RSA|DSA|EC)", i.filename):
                    o.writestr(i.filename, b if i.filename == name else z.read(i))
    return out


def server(broken=False):
    """A second server of Mojang's, on port 25566, that checks accounts and offers a resource pack."""
    import hashlib
    d = Path(os.environ["SERVER_DIR"]).parent / "server-accounts"
    d.mkdir(parents=True, exist_ok=True)
    (d / "eula.txt").write_text("eula=true")
    (d / "server.properties").write_text("\n".join((
        "online-mode=true", "server-ip=127.0.0.1", "server-port=25566", "level-seed=eaglercraft", "level-type=minecraft\\:flat", "spawn-protection=0", "view-distance=4",
        "simulation-distance=4", "difficulty=peaceful", "motd=Account server", "max-tick-time=-1", "resource-pack=http://pack.example.com:8130/pack.zip",
        "resource-pack-sha1=" + hashlib.sha1(b"another pack" if broken else PACK).hexdigest(),
        *(("enforce-secure-profile=false",) if P_760 else ()))) + "\n")  # up to 1.19.2 it would refuse everybody without a chat key signed by Mojang (B-904)
    p = subprocess.Popen(["java", "-Xmx1500M", "-Dminecraft.api.session.host=http://127.0.0.1:8130", "-Dminecraft.api.services.host=http://127.0.0.1:8130",
                          "-Dminecraft.api.auth.host=http://127.0.0.1:8130", "-Dminecraft.api.account.host=http://127.0.0.1:8130",  # 1.20.1 only listens when all four are set
                          "-Dminecraft.api.profiles.host=http://127.0.0.1:8130",  # newer login libraries only listen with this one too
                          
                          "-jar", str(server_jar()), "nogui"], cwd=d, stdin=subprocess.PIPE, stdout=subprocess.DEVNULL, stderr=subprocess.STDOUT, text=True)
    log = d / "logs/latest.log"
    time.sleep(3)  # the last one's log is moved away first
    end = time.time() + 180
    while time.time() < end and not (log.exists() and "Done (" in log.read_text()):
        time.sleep(1)
    return p, log
