"""A small Minecraft 1.20.4 player for the tests. Joins, answers what a server needs, remembers what it was told.

Usage as a program: bot.py <host> <port> <name>   (prints what it hears)
"""
import re, socket, struct, sys, threading, time, uuid, zlib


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


class Bot:
    def __init__(self, host, port, name, connect=None):
        self.name, self.state, self.heard, self.gone = name, "login", [], None
        self.pos, self.moved_back, self.threshold, self.chunks = None, 0, -1, 0
        self.sock = (connect or socket.create_connection)((host, port))
        self.sock.settimeout(60)
        self.lock = threading.Lock()
        self.send(0, varint(765) + string(host) + struct.pack(">H", port) + varint(2))
        self.send(0, string(name) + uuid.uuid3(uuid.NAMESPACE_DNS, name).bytes)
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
            self.send(3)
            self.state = "config"
            self.send(0, string("en_us") + bytes([4]) + varint(0) + b"\1" + bytes([127]) + varint(1) + b"\0\1")

    def config(self, pid, r):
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
        if pid == 0x24:
            self.send(0x15, r.take(8))
        elif pid == 0x33:
            self.send(0x24, r.take(4))
        elif pid == 0x1B:
            self.gone = words(r.b[r.p:])
        elif pid in (0x69, 0x1C, 0x37, 0x63, 0x61):
            self.heard.append(words(r.b[r.p:]))
        elif pid == 0x3E:
            x, y, z, yaw, pitch = struct.unpack(">dddff", r.take(32))
            r.take(1)
            self.pos = [x, y, z]
            self.moved_back += 1
            self.send(0, varint(r.varint()))
        elif pid == 0x0C:
            self.send(7, struct.pack(">f", 9.0))
        elif pid == 0x25:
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
        self.send(4, string(text) + struct.pack(">qq", int(time.time() * 1000), 0) + varint(0) + varint(0) + b"\0\0\0")

    def chat(self, text):
        self.send(5, string(text) + struct.pack(">qq", int(time.time() * 1000), 0) + b"\0" + varint(0) + b"\0\0\0")

    def step(self, dx, dz):
        x, y, z = self.pos
        self.pos = [x + dx, y, z + dz]
        self.send(0x17, struct.pack(">ddd", *self.pos) + b"\1")

    def close(self):
        self.sock.close()


if __name__ == "__main__":
    b = Bot(sys.argv[1], int(sys.argv[2]), sys.argv[3])
    print("in the world:", b.in_world(), b.pos, "gone:", b.gone)
    b.chat("hello from the bot")
    b.command("list")
    print("chat:", b.hears("hello from the bot"), "command:", b.hears("players online"), b.heard[:4], "chunks:", b.chunks)
    b.close()
