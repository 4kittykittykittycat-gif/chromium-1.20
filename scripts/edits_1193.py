#!/usr/bin/env python3
"""1.19.3: all edits of 1.19.4 (edits_1194.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1193.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
TITLE = "net/minecraft/client/gui/screens/TitleScreen"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."

begin()

other("net/minecraft/util/datafix/DataFixTypes", "	public <T> Dynamic<T> update(", None)  # the library itself does nothing for current data
other(MC, "		if (v9 < 260) {\n", swap(("v9", "v10")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n		if (this.pause != v10)", swap(("v10", "v11")))
other(TITLE, "		if (this.realmsNotificationsScreen == null) {\n", lambda o, n: (
    "		if (this.minecraft.options.realmsNotifications().get() && this.realmsNotificationsScreen == null) {\n			this.realmsNotificationsScreen = new RealmsNotificationsScreen();\n		}\n\n", n))
other(TITLE, "			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n				v8", swap(("v8", "v11"), ("| v6", "| v9")))
other("net/minecraft/client/Options", "	public boolean onboardAccessibility = true;", None)
other("net/minecraft/client/Options", "		if (!v3.equals(v1)) {\n", None)  # that check is in OptionsScreen here
other("net/minecraft/client/gui/screens/multiplayer/JoinMultiplayerScreen", "		v5.arrangeElements();\n", lambda o, n: (
    "		this.selectButton = this.addRenderableWidget(\n", "		this.addRenderableWidget(new eaglercraftonline.RegionsScreen.Chip(this));\n		this.selectButton = this.addRenderableWidget(\n"))
other("net/minecraft/client/gui/screens/worldselection/SelectWorldScreen", "		this.updateButtonStatus(false, false);", swap(("updateButtonStatus(false, false)", "updateButtonStatus(false)")))
other("net/minecraft/client/gui/screens/packs/PackSelectionScreen", "		this.watcher = PackSelectionScreen.Watcher.create(v2);", swap(("create(v2)", "create(v3)")))


def edit_world(o, n):
    name = """			this.renameButton = this.addRenderableWidget(Button.builder(Component.translatable("selectWorld.edit.save"), v0x -> this.onRename()).bounds(this.width / 2 - 100, this.height / 4 + 144 + 5, 98, 20).build());
			LevelSummary eoSummary = this.levelAccess.getSummary();
			this.nameEdit = new EditBox(this.font, this.width / 2 - 100, 38, 200, 20, Component.translatable("selectWorld.enterName"));
			this.nameEdit.setValue(eoSummary == null ? "" : eoSummary.getLevelName());
			this.nameEdit.setResponder(v0x -> this.renameButton.active = !v0x.trim().isEmpty());
			this.addWidget(this.nameEdit);
"""
    return swap(("			this.addRenderableWidget(this.renameButton);\n", name), ("			v2.active = ", "			v0.active = "))(o, n)


other("net/minecraft/client/gui/screens/worldselection/EditWorldScreen", "		this.addRenderableWidget(\n			Button.builder(\n", edit_world)
skip('cut("net/minecraft/server/MinecraftServer"', 'for name, kind, way in (("Connection"')

other("net/minecraft/client/renderer/LevelRenderer", "		while (v15 ? ", swap(("v15 ? v16.hasNext() : v16.hasPrevious()", "v11 ? v12.hasNext() : v12.hasPrevious()")))
# --- client mods, emotes, voice chat
other("net/minecraft/client/gui/screens/PauseScreen", "		v0.visitWidgets(this::addRenderableWidget);\n", swap(("v0.visitWidgets(this::addRenderableWidget);", "this.addRenderableWidget(v0);")))
other("net/minecraft/client/gui/Gui", "					blit(v0, (this.screenWidth - 15) / 2,", swap(("blit(v0, (this.screenWidth", "this.blit(v0, (this.screenWidth")))
other("net/minecraft/client/multiplayer/ClientPacketListener", "			switch (v0.getEventId()) {\n", swap(("			switch (v0.getEventId()) {\n				case 21:\n", "			if (v0.getEventId() == 21) {\n")))
other("net/minecraft/client/renderer/GameRenderer", "this.minecraft.getToasts().render(", None)
other("net/minecraft/client/player/LocalPlayer", "v5 && this.minecraft.options.keySprint", swap(("v5 && ", "			&& ")))
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v51 = v21.getBuffer(", swap(("v51 = v21.", "v55 = v21.")))
base("1.19.4")
edit(MC, ("this.toast.render(", "if (!(this.screen instanceof eaglercraftonline.mods.FlatScreen)) this.toast.render("))
edit("net/minecraft/world/level/block/state/BlockBehaviour", ("		public Vec3 getOffset(BlockGetter vw0, BlockPos vw1) {\n", "		public boolean eoMoves() {\n			return this.offsetType != BlockBehaviour.OffsetType.NONE;\n		}\n\n		public Vec3 getOffset(BlockGetter vw0, BlockPos vw1) {\n"))
ours("eaglercraftonline/TerrainTables", ("s.hasOffsetFunction()", "s.eoMoves()"))

edit("net/minecraft/client/gui/screens/OptionsScreen", ("		if (!v3.equals(v1)) {\n", "		if (!v3.equals(v1) && !(v1.isEmpty() && v3.equals(List.of(\"vanilla\")))) {\n"))

# --- the icon belongs to the browser's tab, and the files for it aren't in the page
edit("net/minecraft/client/Minecraft",
     ('				this.window.setIcon(this.getIconFile("icons", "icon_16x16.png"), this.getIconFile("icons", "icon_32x32.png"));\n', ""))

# --- server icon files need Java's image library. Realm pictures come from the world icon instead.
f = R / "net/minecraft/server/MinecraftServer.java"
s = f.read_text()
a = s.index("		Optional<File> v1 = Optional.of(this.getFile(\"server-icon.png\"))")
s = s[:a] + s[s.index("\n	}\n\n", a) + 1:]
f.write_text("\n".join(l for l in s.split("\n") if not l.startswith(("import java.awt.", "import javax.imageio."))))

# --- Netty finds out which messages a step handles through generics, which TeaVM doesn't keep
for name, kind, way in (("Connection", "Packet", "Inbound"), ("PacketEncoder", "Packet", "Outbound"), ("Varint21LengthFieldPrepender", "ByteBuf", "Outbound"),
                        ("CipherEncoder", "ByteBuf", "Outbound"), ("CompressionEncoder", "ByteBuf", "Outbound"), ("CipherDecoder", "ByteBuf", "Inbound")):
    f = R / "net/minecraft/network" / (name + ".java")
    s = f.read_text().rstrip()
    f.write_text(s[:-1] + f"""
	@Override
	public boolean accept{way}Message(Object v0) {{
		return v0 instanceof {kind};
	}}
}}
""")

# --- world settings from a file on the computer: a browser has no such window
f = R / "net/minecraft/client/gui/screens/worldselection/WorldGenSettingsComponent.java"
s = f.read_text()
s, n = re.subn(r"TinyFileDialogs\.tinyfd_openFileDialog\([^;]*\);", "null;", s)
s, m = re.subn(r"(this\.importSettingsButton\.visible = )[^;]+;", r"\1false;", s)
if n != 1 or m < 1:
    sys.exit(f"WorldGenSettingsComponent {n} {m}")
s = s.replace("return v0.unwrapKey().map(v0x -> Component.translatable(", "return v0.unwrapKey().<Component>map(v0x -> Component.translatable(")  # decompiler: generics
f.write_text(s.replace("import org.lwjgl.util.tinyfd.TinyFileDialogs;\n", ""))
edit("net/minecraft/network/Connection",
     ("	public static Connection connectToLocalServer(", """	public static void configureSerialization(io.netty.channel.ChannelPipeline v0, PacketFlow v1) {
		v0.addLast("splitter", new Varint21FrameDecoder())
			.addLast("decoder", new PacketDecoder(v1))
			.addLast("prepender", new Varint21LengthFieldPrepender())
			.addLast("encoder", new PacketEncoder(v1.getOpposite()));
	}

	public static Connection connectToLocalServer("""))
edit("net/minecraft/client/gui/components/AbstractWidget",
     ("	public boolean isHoveredOrFocused() {\n", "	public boolean isHovered() {\n		return this.isHovered;\n	}\n\n	public boolean isHoveredOrFocused() {\n"))

# --- widgets draw in renderButton here, a dirt background has a number, and there are no texts with a fallback yet
for f in OURS.rglob("*.java"):
    s = t = f.read_text()
    s = re.sub(r"(?:public|protected) void renderWidget\(com\.mojang\.blaze3d\.vertex\.PoseStack ", "public void renderButton(com.mojang.blaze3d.vertex.PoseStack ", s).replace("super.renderWidget(", "super.renderButton(")
    s = s.replace("this.renderDirtBackground(Flat.g.pose());", "this.renderDirtBackground(0);")
    s = s.replace("Component.translatableWithFallback(", "eaglercraftonline.Words.or(").replace("this.renderDirtBackground(graphics.pose());", "this.renderDirtBackground(0);")
    s = s.replace("CommonComponents.GUI_CONTINUE", 'Component.literal("Continue")').replace("CommonComponents.GUI_TO_TITLE", 'Component.translatable("gui.toTitle")')
    if s != t:
        f.write_text(s)
rename("net/minecraft/client/gui/GuiGraphics", ("Font.DisplayMode.NORMAL", "false"),
       ("		Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(this.pose, item, x, y);\n", "		this.begin();\n		Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(item, x, y);\n		this.end();\n"),
       ("		Minecraft.getInstance().getItemRenderer().renderGuiItemDecorations(this.pose, font, item, x, y);\n", "		this.begin();\n		Minecraft.getInstance().getItemRenderer().renderGuiItemDecorations(font, item, x, y);\n		this.end();\n"),
       ("	public void renderItem(", """	/** Items know nothing of pose() here. */
	private void begin() {
		RenderSystem.getModelViewStack().pushPose();
		RenderSystem.getModelViewStack().mulPoseMatrix(this.pose.last().pose());
		RenderSystem.applyModelViewMatrix();
	}

	private void end() {
		RenderSystem.getModelViewStack().popPose();
		RenderSystem.applyModelViewMatrix();
	}

	public void renderItem("""))
ours("eaglercraftonline/voice/VoiceUi",  # a screen doesn't tell a text box that it is the chosen one
     ("			if (this.typing != null) this.setFocused(this.typing); // the button that opened it would keep what is typed\n", "			if (this.typing != null) this.focus(this.typing); // the button that opened it would keep what is typed\n			else for (net.minecraft.client.gui.components.events.GuiEventListener e : this.children()) if (e instanceof EditBox b && e != this.getFocused()) b.setFocus(false);\n"),
     ("		this.setFocused(f);\n", "		this.setFocused(f);\n		f.setFocus(true);\n"))
ours("eaglercraftonline/voice/Flat", ("focused && Minecraft.getInstance().getLastInputType().isKeyboard()", "focused"))  # a click alone focuses nothing here
ours("eaglercraftonline/mods/Flat", ("this.isFocused() && Mod.mc.getLastInputType().isKeyboard()", "this.isFocused()"))
ours("eaglercraftonline/mods/Game", ("MobEffectUtil.formatDuration(e, 1.0F).getString()", "MobEffectUtil.formatDuration(e, 1.0F)"))
ours("eaglercraftonline/mods/game/Glint",  # one picture for everything, and how strong it is can't be said
     ("		int i = RenderSystem.getShaderTexture(0) == mc.getTextureManager().getTexture(ItemRenderer.ENCHANTED_GLINT_ENTITY).getId() ? 1 : 0;\n		if (this.gray[i] == null) this.gray[i] = gray(i == 1 ? ItemRenderer.ENCHANTED_GLINT_ENTITY : ItemRenderer.ENCHANTED_GLINT_ITEM);\n",
      "		int i = 0;\n		if (this.gray[i] == null) this.gray[i] = gray(ItemRenderer.ENCHANT_GLINT_LOCATION);\n"),
     ("		this.alpha = RenderSystem.getShaderGlintAlpha();\n		RenderSystem.setShaderGlintAlpha(1.0F);\n", ""), ("		RenderSystem.setShaderGlintAlpha(this.alpha);\n", ""), ("	private float alpha;\n", ""))
f = OURS / "eaglercraftonline/voice/VoiceButton.java"
s = f.read_text()
i = s.index("	@Override\n")
f.write_text(s[:i] + """	@Override
	public void renderButton(com.mojang.blaze3d.vertex.PoseStack pose, int mouseX, int mouseY, float partialTicks) {
		Component name = this.getMessage();
		this.setMessage(net.minecraft.network.chat.CommonComponents.EMPTY); // the button itself without its words
		super.renderButton(pose, mouseX, mouseY, partialTicks);
		this.setMessage(name);
		Flat.icon(GuiGraphics.of(pose), Flat.MIC, this.getX() + 2, this.getY() + 2, 1.0F);
	}
}
""")
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget",
     ("	public ComponentPath nextFocusPath(FocusNavigationEvent event) {\n		return null;", "	public boolean changeFocus(boolean forward) {\n		return false;"),
     ("import net.minecraft.client.gui.ComponentPath;\n", ""), ("import net.minecraft.client.gui.navigation.FocusNavigationEvent;\n", ""))
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerDefaultUsernameNoteScreen",
     ("MultiLineTextWidget line = new MultiLineTextWidget(text, this.font).setMaxWidth(this.width - 8).setCentered(true);", "FocusableTextWidget line = new FocusableTextWidget(this.width - 8, text, this.font);"),
     ("import net.minecraft.client.gui.components.MultiLineTextWidget;", "import net.minecraft.client.gui.components.FocusableTextWidget;"))

# --- our own files, where they say which version this is
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.19.4", "1.19.3"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.19.4"', '"made_in_1.19.3"'))

# --- a saved world couldn't be opened again: this way of reading a file needs something browsers don't have. The statistics are read like this too.
edit("net/minecraft/server/PlayerAdvancements",
     ("new StringReader(Files.toString(this.file, StandardCharsets.UTF_8))", "new StringReader(org.apache.commons.io.FileUtils.readFileToString(this.file, StandardCharsets.UTF_8))"))

# --- the picture of a world in the list: files have no channel here, so it was "Invalid icon"
edit("com/mojang/blaze3d/platform/TextureUtil",
     ('\t\tByteBuffer v3;\n\t\tif (v0 instanceof FileInputStream v1) {\n\t\t\tFileChannel v2 = v1.getChannel();\n\t\t\tv3 = MemoryUtil.memAlloc((int)v2.size() + 1);\n\n\t\t\twhile (v2.read(v3) != -1) {\n\t\t\t}\n\t\t} else {\n\t\t\tv3 = MemoryUtil.memAlloc(8192);\n\t\t\tReadableByteChannel v5 = Channels.newChannel(v0);\n\n\t\t\twhile (v5.read(v3) != -1) {\n\t\t\t\tif (v3.remaining() == 0) {\n\t\t\t\t\tv3 = MemoryUtil.memRealloc(v3, v3.capacity() * 2);\n\t\t\t\t}\n\t\t\t}\n\t\t}\n',
      '\t\tByteBuffer v3 = MemoryUtil.memAlloc(8192);\n\t\tReadableByteChannel v5 = Channels.newChannel(v0);\n\n\t\twhile (v5.read(v3) != -1) {\n\t\t\tif (v3.remaining() == 0) {\n\t\t\t\tv3 = MemoryUtil.memRealloc(v3, v3.capacity() * 2);\n\t\t\t}\n\t\t}\n'))

# --- somebody who flies faster than land can be made: the world stopped for some seconds at every chunk on the way and never caught up
# (B-910). Making land is slower in these versions than in later ones. Now the player is held at the edge until the land is there, like
# big servers do it, and the world goes on.
edit("net/minecraft/server/network/ServerGamePacketListenerImpl",
     ("""					float v6 = Mth.wrapDegrees(v0.getXRot(this.player.getXRot()));
					if (this.player.isPassenger()) {
""", """					float v6 = Mth.wrapDegrees(v0.getXRot(this.player.getXRot()));
					if (!this.player.isPassenger() && !this.eoLandReady(this.player, v2, v4)) {
						this.player.setYRot(v5);
						this.player.setXRot(v6);
						if (v0.hasPosition()) { // the camera stays free
							this.teleport(this.player.getX(), this.player.getY(), this.player.getZ(), v5, v6,
								java.util.EnumSet.of(ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT, ClientboundPlayerPositionPacket.RelativeArgument.X_ROT));
						}
						return;
					}

					if (this.player.isPassenger()) {
"""),
     ("""				double v11 = v6 - this.vehicleFirstGoodX;
""", """				if (!this.eoLandReady(v1, v6, v8)) {
					this.connection.send(new ClientboundMoveVehiclePacket(v1));
					return;
				}

				double v11 = v6 - this.vehicleFirstGoodX;
"""),
     ("	private static boolean containsInvalidValues(", """	/** Is all land there between where somebody is and where they want to go? Never waits for it. */
	private boolean eoLandReady(Entity who, double x, double z) {
		double r = who.getBbWidth() / 2.0 + 0.01;
		net.minecraft.server.level.ServerChunkCache chunks = this.player.getLevel().getChunkSource();
		for (int cx = Mth.floor(Math.min(who.getX(), x) - r) >> 4, ex = Mth.floor(Math.max(who.getX(), x) + r) >> 4; cx <= ex; cx++) {
			for (int cz = Mth.floor(Math.min(who.getZ(), z) - r) >> 4, ez = Mth.floor(Math.max(who.getZ(), z) + r) >> 4; cz <= ez; cz++) {
				if (chunks.getChunkNow(cx, cz) == null) {
					return false;
				}
			}
		}

		return true;
	}

	private static boolean containsInvalidValues("""))

finish()
