"""A small Minecraft player for the tests. Joins, answers what a server needs, remembers what it was told.

Usage as a program: bot.py <host> <port> <name>   (prints what it hears)
"""
import json, os, re, socket, struct, sys, threading, time, uuid, zlib
from pathlib import Path

VERSION = os.environ.get("GAME_VERSION", "1.20.4")
PROTOCOL = json.loads((Path(__file__).resolve().parents[2] / "versions" / VERSION / "version.json").read_text())["protocol"]
# packet numbers in play. Before 764 there is no configuration step and no chunk batch.
IDS = {
    774: dict(alive=0x2B, ping=0x3B, gone=0x20, chat=(0x77, 0x21, 0x3F, 0x70, 0x6E), pos=0x46, batch=0x0B, chunk=0x2C, s_alive=0x1B, s_pong=0x2C, s_move=0x1D, s_command=6, s_chat=8, s_batch=0x0A),
    773: dict(alive=0x2B, ping=0x3B, gone=0x20, chat=(0x77, 0x21, 0x3F, 0x70, 0x6E), pos=0x46, batch=0x0B, chunk=0x2C, s_alive=0x1B, s_pong=0x2C, s_move=0x1D, s_command=6, s_chat=8, s_batch=0x0A),  # read with scripts/dev/packet_numbers.py
    769: dict(alive=0x27, ping=0x37, gone=0x1D, chat=(0x73, 0x1E, 0x3B, 0x6C, 0x6A), pos=0x42, batch=0x0C, chunk=0x28, s_alive=0x1A, s_pong=0x2B, s_move=0x1C, s_loaded=0x2A, s_command=5, s_chat=7, s_batch=9),
    768: dict(alive=0x27, ping=0x37, gone=0x1D, chat=(0x73, 0x1E, 0x3B, 0x6C, 0x6A), pos=0x42, batch=0x0C, chunk=0x28, s_alive=0x1A, s_pong=0x29, s_move=0x1C, s_command=5, s_chat=7, s_batch=9),
    767: dict(alive=0x26, ping=0x35, gone=0x1D, chat=(0x6C, 0x1E, 0x39, 0x65, 0x63), pos=0x40, batch=0x0C, chunk=0x27, s_alive=0x18, s_pong=0x27, s_move=0x1A),
    766: dict(alive=0x26, ping=0x35, gone=0x1D, chat=(0x6C, 0x1E, 0x39, 0x65, 0x63), pos=0x40, batch=0x0C, chunk=0x27, s_alive=0x18, s_pong=0x27, s_move=0x1A),
    765: dict(alive=0x24, ping=0x33, gone=0x1B, chat=(0x69, 0x1C, 0x37, 0x63, 0x61), pos=0x3E, batch=0x0C, chunk=0x25, s_alive=0x15, s_pong=0x24, s_move=0x17),
    764: dict(alive=0x24, ping=0x33, gone=0x1B, chat=(0x67, 0x1C, 0x37, 0x61, 0x5F), pos=0x3E, batch=0x0C, chunk=0x25, s_alive=0x14, s_pong=0x23, s_move=0x16),
    763: dict(alive=0x23, ping=0x32, gone=0x1A, chat=(0x64, 0x1B, 0x35, 0x5F, 0x5D), pos=0x3C, batch=None, chunk=0x24, s_alive=0x12, s_pong=0x20, s_move=0x14),
    762: dict(alive=0x23, ping=0x32, gone=0x1A, chat=(0x64, 0x1B, 0x35, 0x5F, 0x5D), pos=0x3C, batch=None, chunk=0x24, s_alive=0x12, s_pong=0x20, s_move=0x14),
    761: dict(alive=0x1F, ping=0x2E, gone=0x17, chat=(0x60, 0x18, 0x31, 0x5B, 0x59), pos=0x38, batch=None, chunk=0x20, s_alive=0x11, s_pong=0x1F, s_move=0x13, start=0x24, s_about=7),
    760: dict(alive=0x20, ping=0x2F, gone=0x19, chat=(0x62, 0x33, 0x5D, 0x5B), pos=0x39, batch=None, chunk=0x21, s_alive=0x12, s_pong=0x20, s_move=0x14, start=0x25),
    759: dict(alive=0x1E, ping=0x2D, gone=0x17, chat=(0x5F, 0x30, 0x5A, 0x58), pos=0x36, batch=None, chunk=0x1F, s_alive=0x11, s_pong=0x1F, s_move=0x13, start=0x23, s_about=7, s_command=3, s_chat=4),
    758: dict(alive=0x21, ping=0x30, gone=0x1A, chat=(0x0F, 0x5A, 0x58), pos=0x38, batch=None, chunk=0x22, s_alive=0x0F, s_pong=0x1D, s_move=0x11, start=0x26, s_about=5, s_chat=3),
    757: dict(alive=0x21, ping=0x30, gone=0x1A, chat=(0x0F, 0x5A, 0x58), pos=0x38, batch=None, chunk=0x22, s_alive=0x0F, s_pong=0x1D, s_move=0x11, start=0x26, s_about=5, s_chat=3),
    756: dict(alive=0x21, ping=0x30, gone=0x1A, pos=0x38, chunk=0x22, start=0x26, chat=(0x0F, 0x59, 0x57,), batch=None, s_alive=0x0F, s_pong=0x1D, s_move=0x11, s_about=0x05, s_chat=0x03),
    755: dict(alive=0x21, ping=0x30, gone=0x1A, pos=0x38, chunk=0x22, start=0x26, chat=(0x0F, 0x59, 0x57,), batch=None, s_alive=0x0F, s_pong=0x1D, s_move=0x11, s_about=0x05, s_chat=0x03),
    754: dict(alive=0x1F, ping=None, gone=0x19, pos=0x34, chunk=0x20, start=0x24, chat=(0x0E, 0x4F,), batch=None, s_alive=0x10, s_move=0x12, s_about=0x05, s_chat=0x03),
    753: dict(alive=0x1F, ping=None, gone=0x19, pos=0x34, chunk=0x20, start=0x24, chat=(0x0E, 0x4F,), batch=None, s_alive=0x10, s_move=0x12, s_about=0x05, s_chat=0x03),
    751: dict(alive=0x1F, ping=None, gone=0x19, pos=0x34, chunk=0x20, start=0x24, chat=(0x0E, 0x4F,), batch=None, s_alive=0x10, s_move=0x12, s_about=0x05, s_chat=0x03),
    736: dict(alive=0x20, ping=None, gone=0x1A, pos=0x35, chunk=0x21, start=0x25, chat=(0x0E, 0x4F,), batch=None, s_alive=0x10, s_move=0x12, s_about=0x05, s_chat=0x03),
    735: dict(alive=0x20, ping=None, gone=0x1A, pos=0x35, chunk=0x21, start=0x25, chat=(0x0E, 0x4F,), batch=None, s_alive=0x10, s_move=0x12, s_about=0x05, s_chat=0x03),
    578: dict(alive=0x21, ping=None, gone=0x1B, pos=0x36, chunk=0x22, start=0x26, chat=(0x0F, 0x50,), batch=None, s_alive=0x0F, s_move=0x11, s_about=0x05, s_chat=0x03),
    575: dict(alive=0x21, ping=None, gone=0x1B, pos=0x36, chunk=0x22, start=0x26, chat=(0x0F, 0x50,), batch=None, s_alive=0x0F, s_move=0x11, s_about=0x05, s_chat=0x03),
    573: dict(alive=0x21, ping=None, gone=0x1B, pos=0x36, chunk=0x22, start=0x26, chat=(0x0F, 0x50,), batch=None, s_alive=0x0F, s_move=0x11, s_about=0x05, s_chat=0x03),
}[PROTOCOL]


def varint(n):
    n &= 0xFFFFFFFF
    out = b""
    while True:
        b = n & 127
        n >>= 7
        out += bytes([b | (128 if n else 0)])
        if not n:
            return out


def string(s):
    b = s.encode()
    return varint(len(b)) + b


class Reader:
    def __init__(self, b):
        self.b, self.p = b, 0

    def take(self, n):
        v = self.b[self.p:self.p + n]
        self.p += n
        return v

    def varint(self):
        r = s = 0
        while True:
            x = self.take(1)[0]
            r |= (x & 127) << s
            s += 7
            if x < 128:
                return r

    def string(self):
        return self.take(self.varint()).decode("utf8", "replace")


def words(nbt):
    """The readable text in a chat message, without reading its format."""
    return " ".join(t.decode("utf8", "replace") for t in re.findall(rb"[\x20-\x7e\xc2-\xf4\x80-\xbf]{2,}", nbt))


ABOUT = string("en_us") + bytes([4]) + varint(0) + b"\1" + bytes([127]) + varint(1) + (b"\0\1" if PROTOCOL >= 757 else b"\0" if PROTOCOL >= 755 else b"") + (varint(0) if PROTOCOL >= 768 else b"")  # language, view distance and so on


class Bot:
    def __init__(self, host, port, name, connect=None):
        self.name, self.state, self.heard, self.gone = name, "login", [], None
        self.pos, self.moved_back, self.threshold, self.chunks = None, 0, -1, 0
        self.sock = (connect or socket.create_connection)((host, port))
        self.sock.settimeout(60)
        self.lock = threading.Lock()
        self.send(0, varint(PROTOCOL) + string(host) + struct.pack(">H", port) + varint(2))
        # before 1.20.2 the id is optional, 1.19 to 1.19.2 have a chat key before it, 1.19 and older have no id
        self.send(0, string(name) + (b"\0" if 759 <= PROTOCOL <= 760 else b"") + (b"\1" if 760 <= PROTOCOL < 764 else b"")
                  + (uuid.uuid3(uuid.NAMESPACE_DNS, name).bytes if PROTOCOL >= 760 else b""))
        threading.Thread(target=self.run, daemon=True).start()

    def send(self, pid, body=b""):
        p = varint(pid) + body
        if self.threshold >= 0:
            p = varint(len(p)) + zlib.compress(p) if len(p) >= self.threshold else b"\0" + p
        with self.lock:
            self.sock.sendall(varint(len(p)) + p)

    def read(self, n):
        out = b""
        while len(out) < n:
            d = self.sock.recv(n - len(out))
            if not d:
                raise ConnectionError("closed")
            out += d
        return out

    def packet(self):
        n = s = 0
        while True:
            b = self.read(1)[0]
            n |= (b & 127) << s
            s += 7
            if b < 128:
                break
        r = Reader(self.read(n))
        if self.threshold >= 0:
            size = r.varint()
            if size:
                r = Reader(zlib.decompress(r.b[r.p:]))
        return r.varint(), r

    def run(self):
        try:
            while True:
                pid, r = self.packet()
                getattr(self, self.state)(pid, r)
        except Exception as e:
            self.gone = self.gone or f"{type(e).__name__}: {e}"

    def login(self, pid, r):
        if pid == 0:
            self.gone = r.string()
        elif pid == 1:
            self.gone = "the server wants a Mojang account"
        elif pid == 3:
            self.threshold = r.varint()
        elif pid == 2:
            if PROTOCOL < 764:
                self.state = "play"
            else:
                self.send(3)
                self.state = "config"
                self.send(0, ABOUT)

    def config(self, pid, r):
        if PROTOCOL >= 766:  # cookies came before the others, and the server asks which packs we know: none, so it sends everything
            if pid == 0x0E:
                self.send(7, varint(0))
            elif pid == 0:
                self.send(1, string(r.string()) + b"\0")
            pid = pid - 1 if pid < 6 else -1
            if pid in (2, 3, 4):
                self.send({2: 3, 3: 4, 4: 5}[pid], r.take({2: 0, 3: 8, 4: 4}[pid]))
                self.state = "play" if pid == 2 else self.state
                return
        if pid == 1:
            self.gone = words(r.b[r.p:])
        elif pid == 2:
            self.send(2)
            self.state = "play"
        elif pid == 3:
            self.send(3, r.take(8))
        elif pid == 4:
            self.send(4, r.take(4))

    def play(self, pid, r):
        if pid == IDS.get("start", 0x28) and PROTOCOL < 764:  # the world's settings: from here the server knows this is play
            self.send(IDS.get("s_about", 8), ABOUT)
        elif pid == IDS["alive"]:
            self.send(IDS["s_alive"], r.take(8))
        elif pid == IDS["ping"]:
            self.send(IDS["s_pong"], r.take(4))
        elif pid == IDS["gone"]:
            self.gone = words(r.b[r.p:])
        elif pid in IDS["chat"]:
            self.heard.append(words(r.b[r.p:]))
        elif pid == IDS["pos"]:
            n = r.varint() if PROTOCOL >= 768 else 0  # the number moved to the front
            x, y, z = struct.unpack(">ddd", r.take(24))
            if PROTOCOL < 768:
                r.take(9)
                n = r.varint()
            self.pos = [x, y, z]
            self.moved_back += 1
            self.send(0, varint(n))
            if self.moved_back == 1 and "s_loaded" in IDS:
                self.send(IDS["s_loaded"])  # done loading
        elif pid == IDS["batch"]:
            self.send(IDS.get("s_batch", 8 if PROTOCOL >= 766 else 7), struct.pack(">f", 9.0))
        elif pid == IDS["chunk"]:
            self.chunks += 1

    # ---- what a test does with it

    def until(self, test, wait=30):
        end = time.time() + wait
        while time.time() < end:
            if test():
                return True
            time.sleep(0.1)
        return False

    def hears(self, text, wait=30):
        return self.until(lambda: any(text.lower() in h.lower() for h in self.heard), wait)

    def leaves(self, text="", wait=30):
        return self.until(lambda: self.gone is not None, wait) and text.lower() in self.gone.lower()

    def in_world(self, wait=60):
        return self.until(lambda: self.pos is not None, wait)

    def command(self, text):
        if PROTOCOL >= 766:
            return self.send(IDS.get("s_command", 4), string(text))
        now = struct.pack(">qq", int(time.time() * 1000), 0)
        if PROTOCOL < 759:
            return self.send(IDS["s_chat"], string("/" + text))
        if PROTOCOL <= 760:  # no signatures, not previewed, 760: no messages seen
            return self.send(IDS.get("s_command", 4), string(text) + now + varint(0) + b"\0" + (varint(0) + b"\0" if PROTOCOL == 760 else b""))
        self.send(4, string(text) + struct.pack(">qq", int(time.time() * 1000), 0) + varint(0) + varint(0) + b"\0\0\0")

    def chat(self, text):
        if PROTOCOL < 759:
            return self.send(IDS["s_chat"], string(text))
        if PROTOCOL <= 760:
            return self.send(IDS.get("s_chat", 5), string(text) + struct.pack(">qq", int(time.time() * 1000), 0) + varint(0) + b"\0" + (varint(0) + b"\0" if PROTOCOL == 760 else b""))
        self.send(IDS.get("s_chat", 6 if PROTOCOL >= 766 else 5), string(text) + struct.pack(">qq", int(time.time() * 1000), 0) + b"\0" + varint(0) + b"\0\0\0" + (b"\0" if PROTOCOL >= 770 else b""))

    def step(self, dx, dz):
        x, y, z = self.pos
        self.pos = [x + dx, y, z + dz]
        self.send(IDS["s_move"], struct.pack(">ddd", *self.pos) + b"\1")

    def close(self):
        self.sock.close()


if __name__ == "__main__":
    b = Bot(sys.argv[1], int(sys.argv[2]), sys.argv[3])
    print("in the world:", b.in_world(), b.pos, "gone:", b.gone)
    b.chat("hello from the bot")
    b.command("list")
    print("chat:", b.hears("hello from the bot"), "command:", b.hears("commands.list"), b.heard[:4], "chunks:", b.chunks)
    b.close()
