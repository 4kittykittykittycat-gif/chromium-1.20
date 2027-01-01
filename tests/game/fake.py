"""Servers that do things wrong, for the tests. Each one listens on its own port of this machine.

 25581 an older server: tells the player its version and refuses
 25582 hangs up in the middle of the login
 25583 answers nothing at all
 25584 sends garbage
"""
import json, socket, struct, threading, time

from bot import Reader, string, varint

LOGINS = []


def packet(i, body=b""):
    d = varint(i) + body
    return varint(len(d)) + d


def read_packet(s):
    n = shift = 0
    while True:
        b = s.recv(1)
        if not b:
            raise ConnectionError
        n |= (b[0] & 127) << shift
        shift += 7
        if b[0] < 128:
            break
    d = b""
    while len(d) < n:
        c = s.recv(n - len(d))
        if not c:
            raise ConnectionError
        d += c
    r = Reader(d)
    return r.varint(), r


def older(s):
    _, r = read_packet(s)
    protocol = r.varint()
    r.string(), r.take(2)
    if r.varint() == 1:
        read_packet(s)
        s.sendall(packet(0, string(json.dumps({"version": {"name": "1.19.4", "protocol": 762}, "players": {"max": 5, "online": 0}, "description": "Old server"}))))
        i, r = read_packet(s)
        s.sendall(packet(1, r.take(8)))
        return
    read_packet(s)
    LOGINS.append(protocol)
    s.sendall(packet(0, string(json.dumps({"translate": "multiplayer.disconnect.outdated_client", "with": ["1.19.4"]}))))
    time.sleep(1)


def hangs_up(s):
    read_packet(s)
    read_packet(s)


def silent(s):
    time.sleep(120)


def garbage(s):
    read_packet(s)
    s.sendall(bytes((i * 73 + 11) & 255 for i in range(5000)))
    time.sleep(2)


def start():
    for port, what in ((25581, older), (25582, hangs_up), (25583, silent), (25584, garbage)):
        srv = socket.create_server(("127.0.0.1", port))

        def one(s, what):
            try:
                what(s)
            except (OSError, ConnectionError, IndexError):
                pass
            finally:
                s.close()

        def run(srv=srv, what=what):
            while True:
                s, _ = srv.accept()
                threading.Thread(target=one, args=(s, what), daemon=True).start()

        threading.Thread(target=run, daemon=True).start()
