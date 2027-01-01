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
other("net/minecraft/client/renderer/entity/ItemRenderer", "		if (v3) {\n			return Minecraft.useShaderTransparency()", lambda o, n: (
    "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glint() :", "		return v3 && !eaglercraftonline.mods.Mods.GLINT.none(false) ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glint() :"))
base("1.16.2")

# back from "Import Pack": the new one is in the list. 1.16.2 looks by itself
# reading the packs again closes the old ones, and then they have no picture any more: the chosen ones have to be the new ones too (B-1216)
edit("net/minecraft/client/gui/screens/packs/PackSelectionModel", ("		this.repository.reload();\n", """		this.repository.reload();
		this.selected.replaceAll(v0 -> {
			T v1 = this.repository.getPack(v0.getId());
			return v1 == null ? v0 : v1;
		});
"""))
edit(PACKS, ("		this.children.add(this.selectedPackList);\n		this.populateLists();\n", "		this.children.add(this.selectedPackList);\n		this.model.findNewPacks();\n		this.populateLists();\n"))

# news about a chunk that isn't there any more: Minecraft forgot to look (B-1207)
edit("net/minecraft/client/multiplayer/ClientPacketListener", ("		if (!v0.forgetOldData()) {\n", "		if (v3 != null && !v0.forgetOldData()) {\n"))


edit(GENERATOR, ("v0.getGenerationSettings().isValidStart(StructureFeature.STRONGHOLD)", "v0.isValidStart(StructureFeature.STRONGHOLD)"), ("112, this.biomes::contains, this.random", "112, this.biomes, this.random"))
# --- what a list is made of isn't kept in the browser
edit("net/minecraft/server/players/GameProfileCache",
     ("	private static final TypeToken<List<GameProfileCache.GameProfileInfo>> GAMEPROFILE_ENTRY_TYPE = new TypeToken<List<GameProfileCache.GameProfileInfo>>() {};\n", ""),
     ("GsonHelper.fromJson(this.gson, v0, GAMEPROFILE_ENTRY_TYPE)", "net.lax1dude.eaglercraft.v1_8.minecraft.Types.list(this.gson, v0, GameProfileCache.GameProfileInfo.class)"))

edit("net/minecraft/network/chat/Style",
     ("	public Style withStrikethrough(Boolean v0) {\n", "	public Style withUnderlined(Boolean v0) {\n		return new Style(this.color, this.bold, this.italic, v0, this.strikethrough, this.obfuscated, this.clickEvent, this.hoverEvent, this.insertion, this.font);\n	}\n\n	public Style withStrikethrough(Boolean v0) {\n"))
# the camera is a number here (CameraType in this version's overlay)
edit("net/minecraft/client/Options", ("	public int thirdPersonView;\n", """	public int thirdPersonView;

	public CameraType getCameraType() {
		return CameraType.ALL[this.thirdPersonView];
	}

	public void setCameraType(CameraType v0) {
		this.thirdPersonView = v0.ordinal();
	}
"""))
ours("eaglercraftonline/mods/hud/Coordinates", ("mc.level.registryAccess().registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY).getResourceKey(mc.level.getBiome(at)).map(k -> I18n.get(Util.makeDescriptionId(\"biome\", k.location()))).orElse(\"\")", "I18n.get(mc.level.getBiome(at).getDescriptionId())"))
ours("eaglercraftonline/ChromiumTag", ("mc.options.getCameraType().isFirstPerson()", "(mc.options.thirdPersonView == 0)"))
ours("net/minecraft/client/gui/components/TestView", ("List<GuiMessage<net.minecraft.network.chat.Component>>", "List<GuiMessage>"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ("PackRepository packs = new PackRepository(new ServerPacksSource(),", "PackRepository<net.minecraft.server.packs.repository.Pack> packs = new PackRepository<>(net.minecraft.server.packs.repository.Pack::new, new ServerPacksSource(),"))
DRAW = "net/minecraft/client/gui/GuiGraphics"
f = OURS / (DRAW + ".java")
s = f.read_text()
a = s.index("	public int drawString(Font font, FormattedCharSequence text")
s = s[:a] + s[s.index("\n	}\n\n", a) + 4:]
a = s.index("	public int drawString(Font font, Component text, int x, int y, int color, boolean shadow)")  # the one for lines is good for both
s = s[:a] + s[s.index("\n	}\n\n", a) + 4:]
s = s.replace("import net.minecraft.util.FormattedCharSequence;\n", "").replace("FormattedCharSequence", "FormattedText").replace("GuiComponent.drawString(this.pose, font, text, x, y, color)", "font.drawShadow(this.pose, text, x, y, color)").replace("GuiComponent.drawCenteredString(this.pose, font, text, x, y, color)", "font.drawShadow(this.pose, text, x - font.width(text) / 2, y, color)")
f.write_text(s)

rename("eaglercraftonline/mods/ModsScreen", ("net.minecraft.util.FormattedCharSequence", "net.minecraft.network.chat.FormattedText"), ("FormattedCharSequence", "FormattedText"))

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.16.2", "1.16.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.16.2"', '"made_in_1.16.1"'))
finish()
