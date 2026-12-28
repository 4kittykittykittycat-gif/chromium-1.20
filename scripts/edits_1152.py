#!/usr/bin/env python3
"""1.15.2: all edits of 1.16 (edits_116.py), except where the game is different. Those are here.
Screens draw without a PoseStack, buttons have plain text, texts have no fonts, and worlds are opened in another way.

Usage: python3 -I scripts/edits_1152.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
SERVER = "net/minecraft/client/server/IntegratedServer"
MSERVER = "net/minecraft/server/MinecraftServer"
SPRITE = "net/minecraft/client/renderer/texture/TextureAtlasSprite"
IO = "net/minecraft/world/level/chunk/storage/IOWorker"
GENERATOR = "net/minecraft/world/level/chunk/ChunkGenerator"
STORAGE = "net/minecraft/world/level/storage/LevelStorageSource"
ACTIVE = "		if (" + HOSTED + "EaglerHosted.isActive()) {\n"


def before(name, *pairs):
    """Gives a file the words it has in 1.16, so that the edits below find their places."""
    f = R / (name + ".java")
    s = f.read_text()
    for a, b in pairs:
        if a not in s:
            sys.exit(f"{name}: not there: {a[:120]!r}")
        s = s.replace(a, b)
    f.write_text(s)


begin()

# --- startup and the main loop
other("net/minecraft/Util", "	private static ExecutorService makeExecutor(String v0) {\n", lambda o, n: (
    "	private static ExecutorService makeBackgroundExecutor() {\n", n.replace("makeExecutor(String v0)", "makeBackgroundExecutor()").replace("GreenExecutor(v0, 4)", 'GreenExecutor("Main", 4)')))
other("net/minecraft/Util", "	private static ExecutorService makeIoExecutor() {\n", None)  # there is one pool only
other(MC, "		if (v6 < Option.FRAMERATE_LIMIT.getMaxValue()) {\n", swap(("v6", "v5")))
MENU = "							this.selfTest();\n						}\n					}),\n"
other(MC, "						this.selfTest();\n", lambda o, n: (MENU, MENU.replace("					}),\n", "\n						net.lax1dude.eaglercraft.v1_8.internal.PlatformBootSignal.menuReady();\n					}),\n")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n", lambda o, n: (o.replace("v7", "v6"), n.replace("v7", "v6")))
other(MC, "			&& !this.singleplayerServer.isPublished()\n", lambda o, n: (o.replace("v7", "v6"), n.replace("v7", "v6")))
other(MC, "		} catch (Throwable var6) {\n", lambda o, n: (o.replace("var6", "var5").replace("CrashReport v6 =", "CrashReport v4 ="), n.replace("var6", "var5").replace("CrashReport v6 =", "CrashReport v4 =")))
other(MC, "		} catch (ReportedException var5) {\n", lambda o, n: (o.replace("var5", "var4"), n.replace("var5", "var4")))

# --- opening a world: the page makes its first file, everything else is done by the world's own thread
other(MC, "				v9.serverResources().updateGlobals();\n", None)
other(MC, "			this.clearLevel();\n			this.progressListener.set(null);\n", lambda o, n: (
    "		this.clearLevel();\n		LevelStorage v3 = this.levelSource.selectLevel(v0, null);\n		LevelData v4 = v3.prepareLevel();\n",
    "		this.clearLevel();\n		LevelStorage v3 = this.levelSource.selectLevel(v0, null);\n		LevelData v4 = v3.prepareLevel();\n		boolean eoNew = v4 == null;\n"))
other(MC, "	private void doLoadLevel(\n", lambda o, n: (
    "	public void selectLevel(String v0, String v1, @Nullable LevelSettings v2) {\n", n[:n.index("	private void doLoadLevel(\n")] + "	public void selectLevel(String v0, String v1, @Nullable LevelSettings v2) {\n"))
other(MC, "	public void loadLevel(String v0) {\n", swap(("	public void loadLevel(String v0) {", "	public void selectLevel(String v0, String v1, @Nullable LevelSettings v2) {")))
other(MC, "			crash(this.delayedCrash.get());\n", None)

# --- the world's server
other(SERVER, "(int)(this.minecraft.options.entityDistanceScaling", None)
other(SERVER, "return this.minecraft.options.syncWrites;", None)
other(SERVER, "v1.getProxy(), v1.getFixerUpper()", lambda o, n: (
    'super(new File(v0.gameDirectory, "saves"), v0.getProxy(), v0.getFixerUpper(),', "super(new File(" + HOSTED + 'WorldHost.directory(), "saves"), java.net.Proxy.NO_PROXY, net.minecraft.util.datafix.DataFixers.getDataFixer(),'))
other(SERVER, "this.setSingleplayerName(v1.getUser().getName());\n", lambda o, n: (
    "this.setSingleplayerName(v0.getUser().getName());", "this.setSingleplayerName(" + HOSTED + "WorldHost.owner().getName());\n		this.setUUID(" + HOSTED + "WorldHost.owner().getId());"))
other("net/minecraft/server/players/PlayerList", "		this.broadcastMessage(v17.withStyle(", lambda o, n: (o.replace("v17", "v14").replace(", ChatType.SYSTEM, Util.NIL_UUID", ""), n.replace("v17", "v14").replace(", ChatType.SYSTEM, Util.NIL_UUID", "")))
other(MSERVER, "CompletableFuture<Void> v1 = CompletableFuture.<ImmutableList", None)

# --- saving: IOWorker is a class of our own here (overlay), with the same words as in 1.16
gone(IO, "net/minecraft/world/level/storage/PrimaryLevelData", "net/minecraft/client/sounds/LoopingAudioStream", SCREENS + "packs/PackSelectionScreen", SCREENS + "packs/TransferableSelectionList",
     "net/minecraft/server/packs/VanillaPackResources")
(R / (IO + ".java")).unlink()
skip('for name in ("net/minecraft/util/DirectoryLock"')
other(STORAGE, "			Path vw1 = LevelStorageSource.this.getBackupPath();\n", None)
other(STORAGE, "takeOut(this.levelDirectory.path(), ", None)

# --- chat, names, tab list
other("net/minecraft/client/gui/Gui", "			if (!this.minecraft.options.keyPlayerList.isDown()", swap(("v24", "v22")))
other("net/minecraft/client/multiplayer/ClientPacketListener", "		this.minecraft.gui.handleChat(v0.getType(), v0.getMessage(), v0.getSender());\n", lambda o, n: (
    o.replace(", v0.getSender()", ""), n.replace(", v0.getSender()", "")))
other("net/minecraft/client/gui/chat/StandardChatListener", "		if (v0 != ChatType.CHAT) {\n", lambda o, n: (
    "		this.minecraft.gui.getChat().addMessage(v1);\n", "		this.minecraft.gui.getChat().addMessage(eaglercraftonline.ChromiumTag.chat(v1));\n"))
other("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()", lambda o, n: (
    o.replace("v0.getDisplayName()", "v0.getDisplayName().getColoredString()"), n.replace("v0.getDisplayName())", "v0.getDisplayName()).getColoredString()")))

# --- files, texts and settings
other("net/minecraft/locale/Language", "	public static void loadFromJson(", None)
other("net/minecraft/client/Options", "new TypeToken<List<String>>() {}", None)
other("net/minecraft/client/sounds/SoundManager", "new TypeToken<Map<String, SoundEventRegistration>>() {}", None)
other("net/minecraft/client/Options", "public GraphicsStatus graphicsMode = ", lambda o, n: ("public boolean fancyGraphics = true;", "public boolean fancyGraphics = false;"))
other("net/minecraft/network/chat/Component", "public interface Component extends Message, FormattedText {\n", lambda o, n: (
    "public interface Component extends Message, Iterable<Component> {\n", n.replace("public interface Component extends Message, FormattedText {\n", "public interface Component extends Message, Iterable<Component> {\n").replace("static MutableComponent", "static Component")))
other("net/minecraft/util/datafix/DataFixers", "		return v0.build(Util.bootstrapExecutor());\n", None)  # see below
skip('f = R / "net/minecraft/client/gui/screens/worldselection/WorldGenSettingsComponent.java"', 'f = R / "net/minecraft/server/packs/FilePackResources.java"')

# strongholds are found in a class of their own here, see below
skip('f = R / (GENERATOR + ".java")', 'f = R / (TALK + ".java")', 'f = R / (SCREENS + "PauseScreen.java")')
for start in (", this.generator.climateSampler()", "SectionPos.sectionToBlockCoord(v15, 8), 0", "v0.getGenerationSettings()", "112, this.biomes::contains"):
    other(GENERATOR, start, None)
other(SCREENS + "OptionsScreen", "		if (!v3.equals(v1)) {\n", None)
# --- screens
TITLE = SCREENS + "TitleScreen"
other(TITLE, 'new TranslatableComponent("menu.quit")', swap(('new TranslatableComponent("menu.quit")', 'I18n.get("menu.quit")')))
other(TITLE, 'new TranslatableComponent("menu.online")', lambda o, n: ('I18n.get("menu.online"), v0x -> this.realmsButtonClicked())', 'Component.literal("Realms"), v0x -> eaglercraftonline.Screens.realms(this))'))
other(TITLE, "this.minecraft.options.skipMultiplayerWarning ?", lambda o, n: ("			if (this.minecraft.options.skipMultiplayerWarning) {\n", "			if (true) {\n"))
other(TITLE, "			if (this.minecraft.isProbablyModded()) {\n", lambda o, n: (o.replace("v11", "v10"), n.replace("v11", "v10").replace("v0.drawCenteredString(this.font", "this.drawCenteredString(this.font").replace("| v9", "| v8")))
other(TITLE, "			v0.drawCenteredString(this.font, \"Current Account", None)
other(SCREENS + "PauseScreen", 'new TranslatableComponent("menu.shareToLan")', lambda o, n: ('I18n.get("menu.shareToLan"), v0x -> this.minecraft.setScreen(new ShareToLanScreen(this))', 'Component.literal("Realms"), v0x -> this.minecraft.setScreen(new eaglercraftonline.RealmHostScreen(this))'))
LIST = SCREENS + "multiplayer/ServerSelectionList"
other(LIST, "				if (vw1 > 0) {\n", swap(("				if (vw1 > 0) {", "				if (vw0 > 0) {")))
other(LIST, "				if (vw1 < this.screen.getServers().size() - 1) {\n", swap(("				if (vw1 < this", "				if (vw0 < this")))
other(SCREENS + "multiplayer/JoinMultiplayerScreen", "drawCenteredString(v0, this.font, this.title", None)
OPEN = '		this.addRenderableWidget(new Button(this.width / 2 - 100, this.height / 4 + 48 + 5, 200, 20, I18n.get("selectWorld.edit.openFolder"), v0x -> {\n'
other(SCREENS + "worldselection/EditWorldScreen", "		this.addRenderableWidget(\n", lambda o, n: (OPEN, ACTIVE + """			String eo = this.levelId;
			LevelStorageSource eoSource = this.minecraft.getLevelSource();
			this.addRenderableWidget(new Button(this.width / 2 - 100, this.height / 4 + 48 + 5, 200, 20, "Export World", v0x -> this.minecraft.setScreen(new eaglercraftonline.WorkScreen("Exporting World",
				v1x -> eaglercraftonline.WorldFiles.takeOut(eoSource.getBaseDir().resolve(eo), eo, eo, v1x), () -> this.minecraft.setScreen(this)))));
			this.renameButton = this.addRenderableWidget(new Button(this.width / 2 - 100, this.height / 4 + 144 + 5, 98, 20, I18n.get("selectWorld.edit.save"), v0x -> this.onRename()));
			this.addRenderableWidget(new Button(this.width / 2 + 2, this.height / 4 + 144 + 5, 98, 20, I18n.get("gui.cancel"), v0x -> this.callback.accept(false)));
			LevelData eoData = eoSource.getDataTagFor(eo);
			this.nameEdit = new EditBox(this.font, this.width / 2 - 100, 53, 200, 20, I18n.get("selectWorld.enterName"));
			this.nameEdit.setValue(eoData == null ? "" : eoData.getLevelName());
			this.nameEdit.setResponder(v0x -> this.renameButton.active = !v0x.trim().isEmpty());
			this.children.add(this.nameEdit);
			v0.active = eoSource.getFile(eo, "icon.png").isFile();
			this.setInitialFocus(this.nameEdit);
			return;
		}

""" + OPEN))
other(SCREENS + "worldselection/WorldSelectionList", "			this.minecraft.setScreen(new CreateWorldScreen(null));", None)  # an empty list stays open here
other(SCREENS + "worldselection/EditWorldScreen", "this.levelAccess.getIconFile()", None)
other(SCREENS + "worldselection/SelectWorldScreen", "import net.minecraft.network.chat.CommonComponents;\n", lambda o, n: ("import net.minecraft.client.resources.language.I18n;\n", "import net.minecraft.client.resources.language.I18n;\nimport net.minecraft.network.chat.Component;\n"))
other("net/minecraft/client/gui/components/AbstractWidget", "	public int getHeight() {\n", lambda o, n: ("	public int getWidth() {\n", n[:n.index("	public int getHeight() {\n")] + "	public int getHeight() {\n		return this.height;\n	}\n\n	public int getWidth() {\n"))
other(SCREENS + "Screen", "	public void render(PoseStack v0, int v1, int v2, float v3) {\n", None)
other(SCREENS + "Screen", "		for (int v4 = 0; v4 < this.buttons.size(); v4++) {\n", None)
other(SCREENS + "Screen", "	@Override\n	protected void rebuildWidgets() {\n", None)
STYLE = "net/minecraft/network/chat/Style"
other(STYLE, "	public Style withColor(@Nullable ChatFormatting", None)
other(STYLE, "	public Style withStrikethrough(Boolean v0) {\n", None)
other("net/minecraft/world/entity/Entity", "	public BlockPos blockPosition() {\n", lambda o, n: ("	public BlockPos getCommandSenderBlockPosition() {\n", n.replace("	public BlockPos blockPosition() {\n", "	public BlockPos blockPosition() {\n		return new BlockPos(this);\n	}\n\n	public BlockPos getCommandSenderBlockPosition() {\n")))
other("net/minecraft/client/multiplayer/ServerStatusPinger", "Connection.connectToServer(InetAddress", swap(("v2.getHost()", "v1.getHost()"), ("v2.getPort()", "v1.getPort()")))
base("1.16")
finish()
