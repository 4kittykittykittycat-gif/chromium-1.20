#!/usr/bin/env python3
"""1.20: all edits of 1.20.1 (edits_1201.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_120.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
begin()


def connect(o, n):
    """1.20 makes the connection and waits for it in one method."""
    line = "		final Connection v2 = new Connection(PacketFlow.CLIENTBOUND);\n"
    head, end = o, "			});\n		}\n\n"
    if not n.startswith(head) or not n.endswith(end):
        sys.exit("connect: the edit of 1.20.4 looks different now")
    body = n[len(head):-len(end)].replace("			return ", "			", 1)
    return line, line + body + "			}).syncUninterruptibly();\n			return v2;\n		}\n\n"


other("net/minecraft/network/Connection", "	public static ChannelFuture connect(", connect)

base("1.20.1")

# --- no file yet is no error. 1.20.1 says it like this too, but TeaVM's File throws the newer exception.
edit("com/mojang/realmsclient/util/RealmsPersistence",
     ("		} catch (FileNotFoundException var3) {\n", "		} catch (FileNotFoundException | java.nio.file.NoSuchFileException var3) {\n"))

# --- widgets draw in a public method here
for f in OURS.rglob("*.java"):
    s = f.read_text()
    if "protected void renderWidget(GuiGraphics " in s:
        f.write_text(s.replace("protected void renderWidget(GuiGraphics ", "public void renderWidget(GuiGraphics "))

# --- our own files, where they say which version this is
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.1", "1.20"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20.1"', '"made_in_1.20"'))

finish()
