#!/usr/bin/env python3
"""The packet numbers that tests/game/bot.py needs, read from ConnectionProtocol.java. For versions before 1.20.2.
Usage: packet_numbers.py <version> ..   (after setup.sh <version>)"""
import json, os, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PORT = Path(os.environ.get("PORT_DIR", ROOT.parent / "port"))
TO_PAGE = dict(alive=["ClientboundKeepAlivePacket"], ping=["ClientboundPingPacket"], gone=["ClientboundDisconnectPacket"], pos=["ClientboundPlayerPositionPacket"],
               chunk=["ClientboundLevelChunkWithLightPacket", "ClientboundLevelChunkPacket"], start=["ClientboundLoginPacket"])
CHAT = ["ClientboundChatPacket", "ClientboundSetTitleTextPacket", "ClientboundSetSubtitleTextPacket", "ClientboundSetTitlesPacket"]
TO_SERVER = dict(s_alive=["ServerboundKeepAlivePacket"], s_pong=["ServerboundPongPacket"], s_move=["ServerboundMovePlayerPacket.Pos"], s_about=["ServerboundClientInformationPacket"], s_chat=["ServerboundChatPacket"])
for v in sys.argv[1:]:
    s = (PORT / v / "game/java/net/minecraft/network/ConnectionProtocol.java").read_text()
    s = s[s.index("PLAY("):]
    s = s[:s.index("STATUS(")] if "STATUS(" in s else s
    way = {}
    for part in re.split(r"PacketFlow\.", s)[1:]:
        way.setdefault(part.split(",")[0], re.findall(r"addPacket\(\s*([\w.]+)\.class", part))
    page, server = way["CLIENTBOUND"], way["SERVERBOUND"]
    n = lambda have, names: next((have.index(x) for x in names if x in have), -1)
    out = [f"{k}=0x{n(page, x):02X}" if n(page, x) >= 0 else f"{k}=None" for k, x in TO_PAGE.items()]
    out.append("chat=(" + ", ".join(f"0x{page.index(x):02X}" for x in CHAT if x in page) + ",)")
    out.append("batch=None")
    out += [f"{k}=0x{n(server, x):02X}" for k, x in TO_SERVER.items() if n(server, x) >= 0]
    print(f"    {json.loads((ROOT / 'versions' / v / 'version.json').read_text())['protocol']}: dict({', '.join(out)}),")
