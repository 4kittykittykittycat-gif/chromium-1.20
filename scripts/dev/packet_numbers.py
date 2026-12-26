#!/usr/bin/env python3
"""The packet numbers that tests/game/bot.py needs for a version.

Usage: packet_numbers.py <version>     (after setup.sh <version>)
"""
import os, re, sys
from pathlib import Path

java = Path(os.environ.get("PORT_DIR", Path(__file__).resolve().parents[3] / "port")) / sys.argv[1] / "game" / "java"
text = (java / "net/minecraft/network/protocol/game/GameProtocols.java").read_text()
numbers, side, n = {}, "", 0
for m in re.finditer(r"ConnectionProtocol\.PLAY|(?:GamePacketTypes|CommonPacketTypes|CookiePacketTypes|PingPacketTypes)\.((SERVERBOUND|CLIENTBOUND)_\w+)", text):
    if not m[1]:
        continue
    if m[2] != side:
        side, n = m[2], 0
        if side == "CLIENTBOUND":
            n = 1 if "withBundlePacket" in text else 0  # the bundle's end comes first
    if m[1] in numbers or m[1] in ("CLIENTBOUND_BUNDLE", "CLIENTBOUND_BUNDLE_DELIMITER"):
        continue
    numbers[m[1]] = n
    n += 1
want = dict(alive="CLIENTBOUND_KEEP_ALIVE", ping="CLIENTBOUND_PING", gone="CLIENTBOUND_DISCONNECT", pos="CLIENTBOUND_PLAYER_POSITION", batch="CLIENTBOUND_CHUNK_BATCH_FINISHED", chunk="CLIENTBOUND_LEVEL_CHUNK_WITH_LIGHT",
            system="CLIENTBOUND_SYSTEM_CHAT", disguised="CLIENTBOUND_DISGUISED_CHAT", player="CLIENTBOUND_PLAYER_CHAT", title="CLIENTBOUND_SET_TITLE_TEXT", subtitle="CLIENTBOUND_SET_SUBTITLE_TEXT",
            s_alive="SERVERBOUND_KEEP_ALIVE", s_pong="SERVERBOUND_PONG", s_move="SERVERBOUND_MOVE_PLAYER_POS", s_command="SERVERBOUND_CHAT_COMMAND", s_chat="SERVERBOUND_CHAT", s_batch="SERVERBOUND_CHUNK_BATCH_RECEIVED", s_loaded="SERVERBOUND_PLAYER_LOADED")
print("packets", sys.argv[1], " ".join(f"{k}={numbers[v]:#04x}" if v in numbers else f"{k}=?" for k, v in want.items()))
