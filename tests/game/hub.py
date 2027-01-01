"""A stand-in for the Realms hub, only for tests: the page hosts a realm over a websocket, players join over TCP.
Knows one realm and translates nothing. Usage: hub.py <websocket port> <join port>"""
import asyncio, json, struct, sys
import websockets

host = {"ws": None, "streams": {}, "next": 1}


def frame(kind, stream, data=b""):
    return struct.pack(">BII", kind, stream, len(data)) + data


async def realm(ws):
    host.update(ws=ws, streams={})
    acc = b""
    try:
        async for m in ws:
            acc += m
            while len(acc) >= 9:
                kind, stream, size = struct.unpack_from(">BII", acc)
                if len(acc) < 9 + size:
                    break
                data, acc = acc[9:9 + size], acc[9 + size:]
                if kind == 1:
                    print("hello", data.decode(), flush=True)
                    await ws.send(frame(5, 0, json.dumps({"code": "TESTED"}).encode()))
                elif kind == 6:
                    info = json.loads(data)
                    print("info players", info.get("players"), "picture", len(info.get("icon", "")), flush=True)
                elif stream in host["streams"]:
                    w = host["streams"][stream]
                    if kind == 3:
                        w.write(data)
                    elif kind == 4:
                        host["streams"].pop(stream)
                        w.close()
    except websockets.ConnectionClosed:
        pass
    print("realm closed", flush=True)
    for w in host["streams"].values():
        w.close()
    host.update(ws=None, streams={})


async def join(r, w):
    ws, n = host["ws"], host["next"]
    if not ws:
        w.close()
        return
    host["next"] += 1
    host["streams"][n] = w
    await ws.send(frame(2, n))
    try:
        while data := await r.read(32768):
            await ws.send(frame(3, n, data))
        if host["streams"].pop(n, None):
            await ws.send(frame(4, n))
    except (ConnectionError, websockets.ConnectionClosed):
        host["streams"].pop(n, None)


async def main():
    await asyncio.start_server(join, "127.0.0.1", int(sys.argv[2]))
    async with websockets.serve(realm, "127.0.0.1", int(sys.argv[1]), max_size=None):
        await asyncio.Future()


asyncio.run(main())
