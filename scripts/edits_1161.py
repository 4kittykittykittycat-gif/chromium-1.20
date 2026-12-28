#!/usr/bin/env python3
"""1.16.1: all edits of 1.16.2 (edits_1162.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1161.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

GENERATOR = "net/minecraft/world/level/chunk/ChunkGenerator"
PACKS = "net/minecraft/client/gui/screens/packs/PackSelectionScreen"
begin()

f = R / (GENERATOR + ".java")
s = f.read_text()
for a, b in (("if (v2.isValidStart(StructureFeature.STRONGHOLD)) {", "if (v2.getGenerationSettings().isValidStart(StructureFeature.STRONGHOLD)) {"),):
    if s.count(a) != 1:
        sys.exit("ChunkGenerator: " + a)
    s = s.replace(a, b)
f.write_text(s)
other("net/minecraft/client/gui/components/ChatComponent", "	private final List<GuiMessage<Component>> allMessages", swap(("GuiMessage<Component>", "GuiMessage")))
other("net/minecraft/client/gui/screens/worldselection/WorldSelectionList", "			this.minecraft.setScreen(CreateWorldScreen.create(", swap(("CreateWorldScreen.create(", "new CreateWorldScreen(")))
other(PACKS, "		drawCenteredString(v0, this.font, DRAG_AND_DROP", swap(("		drawCenteredString(v0, ", "		this.drawCenteredString(v0, ")))
other(PACKS, "		this.watcher = ", None)
base("1.16.2")

edit(GENERATOR, ("v0.getGenerationSettings().isValidStart(StructureFeature.STRONGHOLD)", "v0.isValidStart(StructureFeature.STRONGHOLD)"), ("112, this.biomes::contains, this.random", "112, this.biomes, this.random"))
# --- what a list is made of isn't kept in the browser
edit("net/minecraft/server/players/GameProfileCache",
     ("	private static final TypeToken<List<GameProfileCache.GameProfileInfo>> GAMEPROFILE_ENTRY_TYPE = new TypeToken<List<GameProfileCache.GameProfileInfo>>() {};\n", ""),
     ("GsonHelper.fromJson(this.gson, v0, GAMEPROFILE_ENTRY_TYPE)", "net.lax1dude.eaglercraft.v1_8.minecraft.Types.list(this.gson, v0, GameProfileCache.GameProfileInfo.class)"))

# --- a browser has only the common parent of these errors
f = R / "net/minecraft/util/Crypt.java"
s = f.read_text()
for c in ("IllegalBlockSizeException", "BadPaddingException", "NoSuchPaddingException"):
    if s.count(f"catch ({c} ") != 1:
        sys.exit("Crypt: " + c)
    s = s.replace(f"import javax.crypto.{c};\n", "")
f.write_text(s.replace("} catch (IllegalBlockSizeException var4) {\n			var4.printStackTrace();\n		} catch (BadPaddingException var5) {", "} catch (GeneralSecurityException var5) {").replace("catch (NoSuchPaddingException ", "catch (GeneralSecurityException "))

edit("net/minecraft/network/chat/Style",
     ("	public Style withStrikethrough(Boolean v0) {\n", "	public Style withUnderlined(Boolean v0) {\n		return new Style(this.color, this.bold, this.italic, v0, this.strikethrough, this.obfuscated, this.clickEvent, this.hoverEvent, this.insertion, this.font);\n	}\n\n	public Style withStrikethrough(Boolean v0) {\n"))
ours("eaglercraftonline/ChromiumTag", ("mc.options.getCameraType().isFirstPerson()", "(mc.options.thirdPersonView == 0)"))
ours("net/minecraft/client/gui/components/TestView", ("List<GuiMessage<net.minecraft.network.chat.Component>>", "List<GuiMessage>"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ("PackRepository packs = new PackRepository(new ServerPacksSource(),", "PackRepository<net.minecraft.server.packs.repository.Pack> packs = new PackRepository<>(net.minecraft.server.packs.repository.Pack::new, new ServerPacksSource(),"))
DRAW = "net/minecraft/client/gui/GuiGraphics"
f = OURS / (DRAW + ".java")
s = f.read_text()
a = s.index("	public int drawString(Font font, FormattedCharSequence text")
s = s[:a] + s[s.index("\n	}\n\n", a) + 4:]
s = s.replace("import net.minecraft.util.FormattedCharSequence;\n", "").replace("GuiComponent.drawString(this.pose, font, text, x, y, color)", "font.drawShadow(this.pose, text, x, y, color)").replace("GuiComponent.drawCenteredString(this.pose, font, text, x, y, color)", "font.drawShadow(this.pose, text, x - font.width(text) / 2, y, color)")
f.write_text(s)

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.16.2", "1.16.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.16.2"', '"made_in_1.16.1"'))
finish()
