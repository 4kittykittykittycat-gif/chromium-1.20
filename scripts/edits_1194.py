#!/usr/bin/env python3
"""1.19.4: all edits of 1.20 (edits_120.py), except where the game is different. Those are here.
The big difference: there is no GuiGraphics yet, a screen draws with a PoseStack. Our own screens keep GuiGraphics,
versions/1.19.4/overlay has a small one that hands everything to the older methods.

Usage: python3 -I scripts/edits_1194.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
MENU = "net.lax1dude.eaglercraft.v1_8.internal.PlatformBootSignal.menuReady();\n"


def pose(s):
    """Methods the game calls get a PoseStack, and make the GuiGraphics that the rest of the method uses."""
    s = re.sub(r"(\n(\t+)(?:public|protected)(?: final)? void (?:render|renderWidget|renderBackground|renderString)\()GuiGraphics (\w+)([^)]*\) \{\n)",
               r"\1com.mojang.blaze3d.vertex.PoseStack poses\4\2" + "\t" + r"GuiGraphics \3 = new GuiGraphics(poses);\n", s)
    s = re.sub(r"\b((?:super|this|this\.text|r)\.(?:render|renderWidget|renderBackground|renderDirtBackground|renderCentered)\()(g|graphics|Flat\.g)\b", r"\1\2.pose()", s)
    return s


begin()

other(MC, "		if (v10 < 260) {\n", swap(("v10", "v9")))
other(MC, "	private void onGameLoadFinished(", lambda o, n: (
    "			this.reloadStateTracker.finishReload();\n		}), false));\n", "			this.reloadStateTracker.finishReload();\n			" + MENU + "		}), false));\n"))
other(MC, "			&& !this.singleplayerServer.isPublished();\n		if (this.pause != v11)", swap(("v11", "v10")))
other("net/minecraft/client/gui/screens/TitleScreen", "			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n				v7", swap(("v7", "v8")))
other("net/minecraft/client/player/LocalPlayer", "		if (this.level().hasChunkAt(", swap(("this.level()", "this.level")))
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v18", swap(("v18", "v17")))
other("net/minecraft/client/gui/screens/multiplayer/JoinMultiplayerScreen", "v0.drawCenteredString(this.font, this.title", swap(("v0.drawCenteredString(this.font", "drawCenteredString(v0, this.font")))
other("net/minecraft/client/gui/screens/packs/PackSelectionScreen", "		v0.drawCenteredString(this.font, DRAG_AND_DROP", swap(("v0.drawCenteredString(this.font", "drawCenteredString(v0, this.font")))
other("net/minecraft/server/level/ChunkMap", "v1.<Either>thenApplyAsync(", swap(("v1.<", "v2.<")))
other("com/mojang/blaze3d/platform/Window", "		RenderSystem.assertInInitPhase();\n		if (Minecraft.ON_OSX) {\n			MacosUtil", None)
other("net/minecraft/client/gui/screens/Screen", "	public void render(GuiGraphics v0", swap(("GuiGraphics", "PoseStack")))

other("net/minecraft/client/renderer/entity/EntityRenderer", "v0.getNameTagOffsetY();", swap(("v0.getNameTagOffsetY()", "v0.getBbHeight() + 0.5F")))
# --- client mods and emotes
other("net/minecraft/client/gui/Gui", "					v0.blit(GUI_ICONS_LOCATION,", lambda o, n: ("					blit(v0, (this.screenWidth - 15) / 2, (this.screenHeight - 15) / 2, 0, 0, 15, 15);\n",
    n.replace("v0.pose()", "v0").replace("v0.blit(GUI_ICONS_LOCATION, ", "blit(v0, ").replace("						RenderSystem.enableBlend();\n", "						RenderSystem.setShaderTexture(0, GUI_ICONS_LOCATION);\n						RenderSystem.enableBlend();\n")))
other("net/minecraft/client/gui/screens/Screen", "		return v1.getTooltipLines(v0.player,", swap(("v1.getTooltipLines(v0.player, v0.options", "v0.getTooltipLines(this.minecraft.player, this.minecraft.options"), ("tooltip(v1,", "tooltip(v0,")) )
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v50 = v20.getBuffer(", swap(("v50 = v20.", "v51 = v21.")))
other("net/minecraft/client/renderer/entity/layers/HumanoidArmorLayer", "				if (v6.hasFoil()) {\n", None)  # getArmorFoilBuffer does it here
other("net/minecraft/client/renderer/entity/ItemRenderer", "				if (hasAnimatedTexture(v0)", swap(("hasAnimatedTexture(v0)", "v0.is(ItemTags.COMPASSES)")))
skip('edit("net/minecraft/world/level/lighting/LightEngine"')
base("1.20")
for name in ("net/minecraft/client/gui/Gui", "net/minecraft/client/renderer/GameRenderer"):
    f = R / (name + ".java")
    f.write_text(re.sub(r"(eaglercraftonline\.(?:mods\.Mods\.(?:\w+\.)?|emotes\.EmoteWheel\.|Room\.)(?:health|food|draw)\()(v\d+)", r"\1net.minecraft.client.gui.GuiGraphics.of(\2)", f.read_text()))
edit("net/minecraft/world/level/lighting/LayerLightEngine",
     ("		return this.storage.getDataLayerData(v0.asLong());\n	}\n", "		return this.storage.getDataLayerData(v0.asLong());\n	}\n\n	/** What the game shows now, not what waits to be worked in. */\n	public DataLayer eoShown(long v0) {\n		return this.storage.getDataLayer(v0, false);\n	}\n"))
ours("eaglercraftonline/TerrainTables", ("if (s.isSolid())", "if (s.getMaterial().isSolid())"), ("if (s.blocksMotion())", "if (s.getMaterial().blocksMotion())"))
ours("eaglercraftonline/Terrain", (" || !level.getLightEngine().lightOnInSection(SectionPos.of(s.getOrigin()))", " || !level.getChunk(s.getOrigin().getX() >> 4, s.getOrigin().getZ() >> 4).isClientLightReady()"),
     ("net.minecraft.world.level.lighting.LightEngine<?, ?> e", "net.minecraft.world.level.lighting.LayerLightEngine<?, ?> e"))

# --- packets are handled inside the connection here, so an error in the game's own handling only closed the connection. Say it.
edit("net/minecraft/network/Connection",
     ('						LOGGER.debug("Failed to sent packet", v1);\n', '						LOGGER.error("The connection stops because of an error", v1);\n'))

# --- the icon belongs to the browser's tab. Reading one needs a method our stb doesn't have.
f = R / "com/mojang/blaze3d/platform/Window.java"
s, n = re.subn(r"(\n\tpublic void setIcon\([^)]*\) \{\n).*?(\n\t\}\n)", r"\1		// nothing to do\2", f.read_text(), flags=re.S)
s, m = re.subn(r"\n\t@Nullable\n\tprivate ByteBuffer readIconPixels\(.*?\n\t\}\n", "", s, flags=re.S)
if n != 1 or m != 1:
    sys.exit(f"Window: icon {n} {m}")
f.write_text(s)

# --- our own screens and the lines "Top servers" and "Your servers"
f = R / "net/minecraft/client/gui/screens/multiplayer/ServerSelectionList.java"
f.write_text(pose(f.read_text()).replace("import net.minecraft.client.Minecraft;\n", "import net.minecraft.client.Minecraft;\nimport net.minecraft.client.gui.GuiGraphics;\n", 1))
for f in OURS.rglob("*.java"):
    s = f.read_text()
    if "GuiGraphics" in s and f.name != "GuiGraphics.java":
        f.write_text(pose(s))

# --- chat keys: this page has none of Mojang's keys to check them with. Since 1.20 the game leaves them out then, here it would leave the server.
edit("net/minecraft/util/SignatureValidator",
     ("	static SignatureValidator from(ServicesKeyInfo v0) {\n		return ", "	@javax.annotation.Nullable\n	static SignatureValidator from(@javax.annotation.Nullable ServicesKeyInfo v0) {\n		return v0 == null ? null : "))
edit("net/minecraft/client/multiplayer/ClientPacketListener",
     ("		RemoteChatSession.Data v3 = v0.chatSession();\n		if (v3 != null) {\n", "		RemoteChatSession.Data v3 = v0.chatSession();\n		if (v3 != null && this.minecraft.getServiceSignatureValidator() != null) {\n"))
edit("net/minecraft/server/network/ServerGamePacketListenerImpl",
     ("					SignatureValidator v4 = this.server.getServiceSignatureValidator();\n", "					SignatureValidator v4 = this.server.getServiceSignatureValidator();\n					if (v4 == null) {\n						return;\n					}\n\n"))
ours("com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService",
     ("	public ServicesKeySet getServicesKeySet() {\n		return ServicesKeySet.EMPTY;", "	@Nullable\n	public ServicesKeyInfo getServicesKey() {\n		return null;"))

# --- small differences for our own files
edit("net/minecraft/world/entity/Entity", ("if (this.level().isClientSide && this.isControlledByLocalInstance() && !eaglercraftonline", "if (this.level.isClientSide && this.isControlledByLocalInstance() && !eaglercraftonline"))
for name in ("eaglercraftonline/RealmGuard", "eaglercraftonline/LandAhead"):
    f = OURS / (name + ".java")
    f.write_text(re.sub(r"\b(p|host|who)\.level\(\)", r"\1.level", f.read_text()))
f = OURS / "net/minecraft/client/gui/components/TestView.java"
f.write_text(f.read_text().replace("mc.player.onGround()", "mc.player.isOnGround()").replace("v.onGround()", "v.isOnGround()"))
f = R / "net/minecraft/client/gui/screens/TitleScreen.java"
f.write_text(f.read_text().replace("public void eoBehind(GuiGraphics v0", "public void eoBehind(net.minecraft.client.gui.GuiGraphics v0"))
ours("eaglercraftonline/voice/Flat",
     ("		if (i == null) PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultSkin(), x, y, 16);\n		else PlayerFaceRenderer.draw(g, i.getSkinLocation(), x, y, 16);\n",
      "		ResourceLocation skin = i == null ? DefaultPlayerSkin.getDefaultSkin() : i.getSkinLocation();\n		g.blit(skin, x, y, 16, 16, 8.0F, 8.0F, 8, 8, 64, 64);\n		RenderSystem.enableBlend();\n		g.blit(skin, x, y, 16, 16, 40.0F, 8.0F, 8, 8, 64, 64);\n"),
     ("import net.minecraft.client.gui.components.PlayerFaceRenderer;\n", ""))
rename("eaglercraftonline/emotes/Shape", ("RenderType.gui()", "net.minecraft.client.renderer.GuiBoxes.TYPE"))
ours("eaglercraftonline/RealmsScreen", ("ServerAddress.parseString(addr), data, false);", "ServerAddress.parseString(addr), data);"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("saves.resolveSibling(\"backups\"),\n			LevelStorageSource.parseValidator(Path.of(\"allowed_symlinks.txt\")), DataFixers", "saves.resolveSibling(\"backups\"), DataFixers"))
ours("net/minecraft/client/main/WebMain", ("new GameConfig.QuickPlayData(null, null, null, null)", "new GameConfig.ServerData(null, 0)"))
edit("net/minecraft/client/gui/screens/TitleScreen", ("			v0.drawCenteredString(this.font, \"Current Account", "			drawCenteredString(v0, this.font, \"Current Account"))

# --- our own files, where they say which version this is
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20", "1.19.4"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20"', '"made_in_1.19.4"'))

# --- the reason on this screen isn't a widget here. The tests read it from the page's own view of the screen.
edit("net/minecraft/client/gui/screens/DisconnectedScreen",
     ("	private final Component reason;\n", "	public final Component reason;\n"))
ours("net/minecraft/client/gui/components/TestView",
     ('		b.append(",\\"widgets\\":[");\n', """		if (s instanceof net.minecraft.client.gui.screens.DisconnectedScreen d) {
			b.append(",\\"says\\":");
			text(b, d.reason.getString());
		}
		b.append(",\\"widgets\\":[");
"""))

# --- numbers of one byte for the corners: no graphics card takes them from a browser, every draw had to convert them. 1.20 dropped them too.
edit("com/mojang/blaze3d/vertex/VertexFormat",
     ("				return (vw0 & 0xFF00) != 0 ? SHORT : BYTE;\n", "				return SHORT;\n"))
edit("com/mojang/blaze3d/systems/RenderSystem",
     ("		private VertexFormat.IndexType type = VertexFormat.IndexType.BYTE;\n", "		private VertexFormat.IndexType type = VertexFormat.IndexType.SHORT;\n"))

# making the window another size turns the depth test on. The main menu paints itself white first, so the panorama was "behind" it for one picture
edit("net/minecraft/client/renderer/CubeMap", ("		RenderSystem.depthMask(false);\n", "		RenderSystem.depthMask(false);\n		RenderSystem.disableDepthTest();\n"))

# every section that gets light looked through the whole queue, also when nothing is in it
edit("net/minecraft/world/level/lighting/DynamicGraphMinFixedPoint",
     ("		this.computedLevels.keySet().forEach(v2 -> {\n			if (v0.test(v2)) {\n				v1.add(v2);\n			}\n		});\n		v1.forEach(this::removeFromQueue);\n",
      "		// the queues hold the same places, and going through them takes as long as there are places. The table is always 16384 long\n"
      "		for (LongLinkedOpenHashSet queue : this.queues) {\n			if (queue.isEmpty()) continue;\n			for (it.unimi.dsi.fastutil.longs.LongIterator i = queue.iterator(); i.hasNext();) {\n				long place = i.nextLong();\n				if (v0.test(place)) v1.add(place);\n			}\n		}\n"
      "		for (int i = 0; i < v1.size(); ++i) this.removeFromQueue(v1.getLong(i));\n"))

# --- making new land: half of the world's thread was working out light. The same light, with much less asking.
# A place that is already as bright as its neighbour could make it has nothing to gain: skipped before its block is looked at
edit("net/minecraft/world/level/lighting/DynamicGraphMinFixedPoint",
     ("	protected final void checkNeighbor(long v0, long v1, int v2, boolean v3) {\n		int v4 = this.computedLevels.get(v1) & 255;\n",
      "	/** The lowest level the second place can get from the first one, or -1: not known. */\n	protected int eoLeast(long v0, long v1, int v2) {\n		return -1;\n	}\n\n"
      "	protected final void checkNeighbor(long v0, long v1, int v2, boolean v3) {\n		int v4 = this.computedLevels.get(v1) & 255;\n"
      "		if (v3) {\n			int least = this.eoLeast(v0, v1, v2), now = Mth.clamp(this.getLevel(v1), 0, this.levelCount - 1);\n"
      "			if ((v4 == 255 ? now : v4) <= least && now != v4) return;\n		}\n"))
LIT = "BlockPos.getY(v0) > BlockPos.getY(v1) && BlockPos.getX(v0) == BlockPos.getX(v1) && BlockPos.getZ(v0) == BlockPos.getZ(v1)"
NEXT = "	@Override\n	protected void checkNeighborsAfterUpdate(long v0, int v1, boolean v2) {\n"
AIR = "net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()"
edit("net/minecraft/world/level/lighting/SkyLightEngine",
     ("			} while (++v15 > v7 * 16);\n", "			} while (++v15 <= v7 * 16);  // like in Mojang's class: this line is turned around in the source we get\n"),
     (NEXT, "	@Override\n	protected int eoLeast(long v0, long v1, int v2) {\n		return v2 == 0 && " + LIT + " ? 0 : v2 + 1;\n	}\n\n" + NEXT),
     ("			if (v3.getValue() >= 15) {\n				return 15;\n			} else {\n",
      "			int thick = v3.intValue();\n			if (thick >= 15) {\n				return 15;\n			} else if (v4 == " + AIR + " && this.getStateAndOpacity(v0, null) == v4) {\n"
      "				return v2 == 0 && thick == 0 && (v0 == Long.MAX_VALUE || " + LIT + ") ? 0 : v2 + Math.max(1, thick);\n			} else {\n"))
edit("net/minecraft/world/level/lighting/BlockLightEngine",
     (NEXT, "	@Override\n	protected int eoLeast(long v0, long v1, int v2) {\n		return v2 + 1;\n	}\n\n" + NEXT))
# which sections changed: written down once per section (and side of it), not for every block
edit("net/minecraft/world/level/lighting/LayerLightSectionStorage",
     ("	protected volatile boolean hasToRemove;\n", "	protected volatile boolean hasToRemove;\n	private long eoSection = Long.MAX_VALUE;\n	private int eoSides;\n"),
     ("		if (this.changedSections.add(v2)) {\n			this.updatingSectionData.copyDataLayer(v2);\n		}\n\n		DataLayer v3 = this.getDataLayer(v2, true);\n",
      "		if (v2 != this.eoSection) {\n			this.eoSection = v2;\n			this.eoSides = 0;\n			if (this.changedSections.add(v2)) this.updatingSectionData.copyDataLayer(v2);\n		}\n\n		DataLayer v3 = this.getDataLayer(v2, true);\n"),
     ("SectionPos.sectionRelative(BlockPos.getZ(v0)), v1);\n",
      "SectionPos.sectionRelative(BlockPos.getZ(v0)), v1);\n		int side = 1 << eoSide(BlockPos.getX(v0)) * 9 + eoSide(BlockPos.getY(v0)) * 3 + eoSide(BlockPos.getZ(v0));\n		if ((this.eoSides & side) != 0) return;\n		this.eoSides |= side;\n"),
     ("	protected void setStoredLevel(long v0, int v1) {\n", "	private static int eoSide(int v0) {\n		return (v0 & 15) == 0 ? 0 : (v0 & 15) == 15 ? 2 : 1;\n	}\n\n	protected void setStoredLevel(long v0, int v1) {\n"),
     ("	protected void swapSectionMap() {\n", "	protected void swapSectionMap() {\n		this.eoSection = Long.MAX_VALUE;\n"))

finish()
