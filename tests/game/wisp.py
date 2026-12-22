"""A small Wisp server for the tests, so they never use the real regions. Speaks Wisp 1 over a websocket.

Every name leads to this machine. Usage: python3 tests/game/wisp.py [port]
"""
import asyncio, struct, sys
import websockets

BUFFER = 128


async def session(ws):
    streams = {}

    async def reader(sid, r):
        try:
            while data := await r.read(32768):
                await ws.send(struct.pack("<BI", 2, sid) + data)
        except (ConnectionError, websockets.ConnectionClosed):
            pass
        if streams.pop(sid, None):
            try:
                await ws.send(struct.pack("<BIB", 4, sid, 2))
            except websockets.ConnectionClosed:
                pass

    await ws.send(struct.pack("<BII", 3, 0, BUFFER))
    async for m in ws:
        kind, sid = struct.unpack_from("<BI", m)
        body = m[5:]
        if kind == 1:
            port = struct.unpack_from("<H", body, 1)[0]
            name = body[3:].decode()
            print("connect", name, port, flush=True)
            try:
                r, w = await asyncio.open_connection("127.0.0.1", port)
            except OSError:
                await ws.send(struct.pack("<BIB", 4, sid, 0x44))
                continue
            streams[sid] = [w, 0]
            asyncio.create_task(reader(sid, r))
        elif kind == 2 and sid in streams:
            s = streams[sid]
            s[0].write(body)
            await s[0].drain()
            s[1] += 1
            if s[1] % (BUFFER // 2) == 0:
                await ws.send(struct.pack("<BII", 3, sid, BUFFER))
        elif kind == 4 and sid in streams:
            streams.pop(sid)[0].close()
    for w, _ in streams.values():
        w.close()


async def main():
    async with websockets.serve(session, "127.0.0.1", int(sys.argv[1]) if len(sys.argv) > 1 else 8124, max_size=None):
        await asyncio.Future()


asyncio.run(main())
