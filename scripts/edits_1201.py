#!/usr/bin/env python3
"""1.20.1: all edits of 1.20.4 (edits_1204.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1201.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
begin()

# --- Minecraft
other(MC, "	private void onGameLoadFinished(", swap(("@Nullable Minecraft.GameLoadCookie v0", "")))
other(MC, "	public static void crash(@Nullable Minecraft v0,", lambda o, n: ("	public static void crash(CrashReport v0) {", n.replace("	public static void crash(@Nullable Minecraft v0,", "	public static void crash(CrashReport v0) {")))
other(MC, "	public static void crash(@Nullable Minecraft v0, File v1, CrashReport v2) {\n", lambda o, n: (
    "	public static void crash(CrashReport v0) {\n",
    n.replace("@Nullable Minecraft v0, File v1, CrashReport v2", "CrashReport v0").replace("if (v0 != null) {\n				v0.running", "if (instance != null) {\n				instance.running").replace("v2.getFriendlyReport", "v0.getFriendlyReport")))
other(MC, "	public void tick() {\n", swap(("		this.clientTickCount++;\n", "")))
other(MC, "			crash(this, this.gameDirectory, this.delayedCrash", None)
other(MC, "	public void emergencySaveAndCrash(", None)
other(MC, "			v0.saveDataTag(", lambda o, n: ("			v1.saveDataTag(v3.registries().compositeAccess(), v3.worldData());\n			Services v6", n.replace("v2.", "v3.").replace("v0.", "v1.").replace("getLevelId(), v3, v4)", "getLevelId(), v4, v5)").replace("Services v5", "Services v6")))
other(MC, "	private void emergencySave() {\n", swap(("	private void emergencySave", "	public void emergencySave")))
other(MC, "new GameProfile(this.user.getProfileId()", lambda o, n: ("this.user.getGameProfile()", "this.getUser().getGameProfile()"))
other(MC, "			this.updateScreenAndTick(v0);\n", lambda o, n: (o[1:].replace("\n	", "\n"), n[1:].replace("\n	", "\n")))


def load_world(o, n):
    for a, b in (
            ('		c.initiateServerboundPlayConnection("local", 0, new ClientHandshakePacketListenerImpl(c, this, null, null, isNew, took, text -> {}));\n',
             '		c.setListener(new ClientHandshakePacketListenerImpl(c, this, null, null, isNew, took, text -> {}));\n		c.send(new ClientIntentionPacket("local", 0, ConnectionProtocol.LOGIN));\n'),
            ("this.getUser().getProfileId()));", "Optional.ofNullable(this.getUser().getProfileId())));"),
            ("	private void eoLoadWorld(", f"""	private void handleDelayedCrash() {{
		if (this.delayedCrash != null) {{
			crash(this.delayedCrash.get());
			throw new {HOSTED}EaglerHosted.Stopped(); // crash() ends the program on a computer, here the page shows it
		}}
	}}

	private void eoLoadWorld(""")):
        if n.count(a) != 1:
            sys.exit("load_world: " + a)
        n = n.replace(a, b)
    return o, n


other(MC, "	public void doWorldLoad(", load_world)
# 1.20.1 only knows its own id as a name in User
other(MC, "		return v0.equals(this.getUser().getProfileId());", None)

# --- the rest
other("net/minecraft/Util", "	private static ExecutorService makeIoExecutor(", lambda o, n: (
    "	private static ExecutorService makeIoExecutor() {\n", n.replace("String v0, boolean v1", "").replace("GreenExecutor(v0, 4)", 'GreenExecutor("IO-Worker-", 4)')))
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v20", swap(("v20", "v18")))
other("net/minecraft/server/network/ServerLoginPacketListenerImpl", "		if (v1 != null && this.requestedUsername", lambda o, n: (
    o.replace("this.requestedUsername", "v0.name()"),
    n.replace("this.requestedUsername", "v0.name()").replace("			this.startClientVerification(UUIDUtil.createOfflineProfile(v0.name()));",
        "			this.gameProfile = new GameProfile(null, v0.name());\n			this.state = ServerLoginPacketListenerImpl.State.READY_TO_ACCEPT;")))
other("net/minecraft/client/server/IntegratedServer", "this.setSingleplayerProfile(", swap(("v1.getGameProfile()", "v1.getUser().getGameProfile()")))
other("net/minecraft/client/server/IntegratedServer", "		this.minecraft.getDebugOverlay()", None)
other("net/minecraft/client/multiplayer/ServerStatusPinger", "	void pingLegacyServer(", swap(("InetSocketAddress v0, final ServerAddress v1, final ServerData v2", "final InetSocketAddress v0, final ServerData v1")))
other("net/minecraft/server/MinecraftServer", "	private int ticksUntilAutosave", lambda o, n: ("this.tickCount % 6000 == 0", "this.tickCount % 900 == 0 /* every 45 seconds: a tab can be gone at any moment */"))
other("net/minecraft/server/MinecraftServer", "		int v3 = 300;", None)
other("net/minecraft/client/gui/screens/worldselection/SelectWorldScreen", "		this.updateButtonStatus(null);", swap(("updateButtonStatus(null)", "updateButtonStatus(false, false)")))
other("net/minecraft/client/gui/screens/worldselection/EditWorldScreen", "		this.layout.addChild(", lambda o, n: (
    '		this.addRenderableWidget(\n			Button.builder(\n					Component.translatable("selectWorld.edit.openFolder")', f"""		if ({HOSTED}EaglerHosted.isActive()) {{ // no folders to open here, and a backup is a download
			LevelStorageSource.LevelStorageAccess eo = this.levelAccess;
			this.addRenderableWidget(Button.builder(Component.literal("Export World"), v0x -> this.minecraft.setScreen(new eaglercraftonline.WorkScreen("Exporting World",
				v1x -> eaglercraftonline.WorldFiles.takeOut(eo.getLevelPath(LevelResource.ROOT), eo.getLevelId(), eo.getLevelId(), v1x), () -> this.minecraft.setScreen(this))))
				.bounds(this.width / 2 - 100, this.height / 4 + 24 + 5, 200, 20).build());
			this.addRenderableWidget(this.renameButton);
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, v0x -> this.callback.accept(false)).bounds(this.width / 2 + 2, this.height / 4 + 144 + 5, 98, 20).build());
			v2.active = this.levelAccess.getIconFile().filter(v0x -> Files.isRegularFile(v0x)).isPresent();
			this.setInitialFocus(this.nameEdit);
			return;
		}}

""" + '		this.addRenderableWidget(\n			Button.builder(\n					Component.translatable("selectWorld.edit.openFolder")'))
other("net/minecraft/network/Connection", "	public static ChannelFuture connect(", swap((", v2.bandwidthDebugMonitor)", ")"), ("v2.configurePacketHandler(pipeline);", "pipeline.addLast(\"packet_handler\", v2);")))
other("net/minecraft/server/packs/repository/BuiltInPackSource", "		this.vanillaPack.listRawPaths(", swap(("fixedResources(pack)", "x -> pack")))
other("net/minecraft/client/gui/screens/multiplayer/ServerSelectionList", "	private void refreshEntries() {\n", swap(("ServerData.Type.OTHER", "false")))
other("com/mojang/realmsclient/client/RealmsClient", "	private String execute(", swap(('new RealmsServiceException(new RealmsError.CustomError(503, net.minecraft.network.chat.Component.literal("Not part of this game")))', 'new RealmsServiceException(503, "Not part of this game")')))
other("net/minecraft/util/HttpUtil", "			v8 = (HttpURLConnection)", lambda o, n: (
    "				v6 = (HttpURLConnection)v1.openConnection(v5);\n				v6.setInstanceFollowRedirects(true);\n", f"				byte[] all = {HOSTED}WispTcp.download(v1.toString(), v3);\n"))
other("net/minecraft/world/level/storage/PrimaryLevelData", "CompoundTag.CODEC.parse", None)
other("net/minecraft/client/resources/SkinManager", "	public Supplier<PlayerSkin> lookupInsecure", None)
other("net/minecraft/client/resources/SkinManager", "	public PlayerSkin getInsecureSkin(", None)
other("net/minecraft/client/multiplayer/PlayerInfo", "		Minecraft v1 = Minecraft.getInstance();", None)
other("net/minecraft/client/multiplayer/PlayerInfo", "		return this.skinLookup.get();", None)

# --- statements of edits_1204.py that change a file as text
skip('f = R / "net/minecraft/commands/ParserUtils.java"', 'edit("net/minecraft/server/network/ServerCommonPacketListenerImpl"')

skip("edit(DISPATCH,")  # chunks: older names
other("net/minecraft/client/renderer/LevelRenderer", '		this.minecraft.getProfiler().push("populate_sections_to_compile");\n', swap(("populate_sections_to_compile", "populate_chunks_to_compile"), ("this.visibleSections", "this.renderChunksInFrustum")))
# --- client mods: no sprites yet, and the wheel only goes up and down
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v53 = v22.getBuffer(", swap(("v53 = v22.", "v50 = v20.")))  # the block outline
SPRITE = ("v0.blitSprite(CROSSHAIR_SPRITE, (this.screenWidth - 15) / 2, (this.screenHeight - 15) / 2, 15, 15);", "v0.blit(GUI_ICONS_LOCATION, (this.screenWidth - 15) / 2, (this.screenHeight - 15) / 2, 0, 0, 15, 15);")
other("net/minecraft/client/gui/Gui", "					v0.blitSprite(CROSSHAIR_SPRITE,", swap(SPRITE))
WHEEL = ("			boolean v3 = this.minecraft.options.discreteMouseScroll().get();\n", "			double v3 = (this.minecraft.options.discreteMouseScroll().get()")
other("net/minecraft/client/MouseHandler", "			boolean v3 = this.minecraft.options.discreteMouseScroll()", swap(WHEEL))
other("net/minecraft/client/renderer/GameRenderer", "				if (!this.minecraft.options.hideGui || this.minecraft.screen != null) {\n					this.renderItem", swap(("EmoteWheel.draw(v10)", "EmoteWheel.draw(v8)")))
base("1.20.4")

# --- only for graphics drivers that mix up commas and points
edit("com/mojang/blaze3d/platform/Window",
     ("		Locale v10 = Locale.getDefault(Category.FORMAT);\n		Locale.setDefault(Category.FORMAT, Locale.ROOT);\n", ""), ("		Locale.setDefault(Category.FORMAT, v10);\n", ""),
     ("import java.util.Locale.Category;\n", ""))

# --- decompiler: generics
edit("net/minecraft/Util", ("		return Util.IdentityStrategy.INSTANCE;", "		return (Strategy<K>)Util.IdentityStrategy.INSTANCE;"))
edit("net/minecraft/client/multiplayer/ClientPacketListener", ("TagNetworkSerialization.deserializeTagsFromNetwork(v0, v2, v1, v4::put);", "TagNetworkSerialization.deserializeTagsFromNetwork((ResourceKey<? extends Registry<T>>)v0, v2, v1, v4::put);"))

# --- a player's advancements are saved with Gson and generics, which TeaVM doesn't keep. Since 1.20.2 it's done another way.
edit("net/minecraft/server/PlayerAdvancements",
     ("new TypeToken<Map<ResourceLocation, AdvancementProgress>>() {}", HOSTED + "Types.of(Map.class, ResourceLocation.class, AdvancementProgress.class)"),
     ("GSON.toJsonTree(v0);", "GSON.toJsonTree(v0, TYPE_TOKEN.getType());"))

# --- the icon belongs to the browser's tab, and the game's icon files are not packed
edit("com/mojang/blaze3d/platform/Window",
     ("		RenderSystem.assertInInitPhase();\n		if (Minecraft.ON_OSX) {\n			MacosUtil.loadIcon(", "		RenderSystem.assertInInitPhase();\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return;\n		}\n\n		if (Minecraft.ON_OSX) {\n			MacosUtil.loadIcon("))

# --- since 1.20.2 the game draws the background of every screen by itself. Here ours have to ask for it.
edit("net/minecraft/client/gui/screens/Screen",
     ("	public void render(GuiGraphics v0, int v1, int v2, float v3) {\n", "	public void render(GuiGraphics v0, int v1, int v2, float v3) {\n		if (this instanceof eaglercraftonline.OwnScreen) {\n			this.renderBackground(v0);\n		}\n\n"))

# --- the reader of JSON in commands is in another place
src = (ROOT / "scripts/edits_1204.py").read_text()
json = src[src.index("	/** Length of the first JSON value"):src.index('""" + s[b:]')].replace("\\\\", "\\").replace("	static int jsonLength", "	private static int jsonLength").rstrip()
f = R / "net/minecraft/network/chat/Component.java"
s = f.read_text()
a, b = s.index("		private static final Field JSON_READER_POS"), s.index("		private static final Field JSON_READER_LINESTART")
c = s.index("\n		});\n", b) + len("\n		});\n")
s = s[:a] + s[c:]
a = s.index("		private static int getPos(JsonReader")
s = s[:a] + json.replace("\n	", "\n		").replace("	/** Length", "		/** Length", 1) + "\n	}\n}\n"
f.write_text(s)
edit("net/minecraft/network/chat/Component",
     ("vw0.setCursor(vw0.getCursor() + getPos(vw1));", "vw0.setCursor(vw0.getCursor() + length);"),
     ("				JsonReader vw1 = new JsonReader(new StringReader(vw0.getRemaining()));", "				String text = vw0.getRemaining();\n				int length = jsonLength(text);\n				JsonReader vw1 = new JsonReader(new StringReader(text.substring(0, length)));"),
     ("import java.lang.reflect.Field;\n", ""))

# --- Realms: who is a guest
edit("net/minecraft/server/network/ServerGamePacketListenerImpl",
     ("	private void performChatCommand(", "	/** Joined from outside, not the player in this browser. */\n	public boolean eoIsGuest() {\n		return !this.connection.isMemoryConnection();\n	}\n\n	private void performChatCommand("))

edit("net/minecraft/server/network/ServerGamePacketListenerImpl",
     ("		if (v0 - this.keepAliveTime >= 15000L) {\n", "		if (v0 - this.keepAliveTime >= 15000L && this.eoIsGuest()) {\n"))

# --- crashes that are on the screen already
edit(MC,
     ("		} catch (Throwable var6) {\n			CrashReport v6 = this.fillReport(new CrashReport(\"Unexpected error\", var6));", f"		}} catch (Throwable var6) {{\n			if ({HOSTED}EaglerHosted.Stopped.in(var6)) {{\n				return; // already shown\n			}}\n\n			CrashReport v6 = this.fillReport(new CrashReport(\"Unexpected error\", var6));"),
     ("		} catch (ReportedException var5) {\n			this.fillReport(var5.getReport());", f"		}} catch (ReportedException var5) {{\n			if ({HOSTED}EaglerHosted.Stopped.in(var5)) {{\n				return; // already shown\n			}}\n\n			this.fillReport(var5.getReport());"))

# --- skins: your own from Edit Profile, those of others through the tunnel
PROFILE = "net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile"
edit("net/minecraft/client/multiplayer/PlayerInfo",
     ("				}, true);", "				}, !" + HOSTED + "EaglerHosted.isActive()); // signatures can't be checked here, and a skin is only a picture"),
     ("""		return this.skinModel == null ? DefaultPlayerSkin.getSkinModelName(this.profile.getId()) : this.skinModel;
	}
""", """		return this.eoSkin().model().id();
	}

	private net.minecraft.client.resources.PlayerSkin eoGiven;

	/** What this player is drawn with: your own skin from Edit Profile, the server's one, or what they picked in the launcher's Wardrobe. */
	private net.minecraft.client.resources.PlayerSkin eoSkin() {
		if (HOSTEDEaglerHosted.isActive() && this.profile.getId() != null && (this.profile.getId().equals(Minecraft.getInstance().getUser().getProfileId())
			|| Minecraft.getInstance().getConnection() != null && this.profile.getId().equals(Minecraft.getInstance().getConnection().getLocalGameProfile().getId()))) { // servers may give another id
			return eaglercraftonline.ChromiumLook.of(this.profile, PROFILE.getPlayerSkin());
		}

		this.registerTextures();
		ResourceLocation skin = MoreObjects.firstNonNull(this.textureLocations.get(Type.SKIN), DefaultPlayerSkin.getDefaultSkin(this.profile.getId()));
		ResourceLocation cape = this.textureLocations.get(Type.CAPE), elytra = this.textureLocations.get(Type.ELYTRA);
		boolean slim = "slim".equals(this.skinModel == null ? DefaultPlayerSkin.getSkinModelName(this.profile.getId()) : this.skinModel);
		net.minecraft.client.resources.PlayerSkin.Model model = slim ? net.minecraft.client.resources.PlayerSkin.Model.SLIM : net.minecraft.client.resources.PlayerSkin.Model.WIDE;
		if (this.eoGiven == null || this.eoGiven.texture() != skin || this.eoGiven.capeTexture() != cape || this.eoGiven.elytraTexture() != elytra || this.eoGiven.model() != model) {
			this.eoGiven = new net.minecraft.client.resources.PlayerSkin(skin, null, cape, elytra, model, false);
		}

		return HOSTEDEaglerHosted.isActive() ? eaglercraftonline.ChromiumLook.of(this.profile, this.eoGiven) : this.eoGiven;
	}
""".replace("HOSTED", HOSTED).replace("PROFILE", PROFILE)),
     ("""		this.registerTextures();
		return MoreObjects.firstNonNull(this.textureLocations.get(Type.SKIN), DefaultPlayerSkin.getDefaultSkin(this.profile.getId()));
""", "		return this.eoSkin().texture();\n"),
     ("		this.registerTextures();\n		return this.textureLocations.get(Type.CAPE);\n", "		return this.eoSkin().capeTexture();\n"),
     ("		this.registerTextures();\n		return this.textureLocations.get(Type.ELYTRA);\n", "		return this.eoSkin().elytraTexture();\n"))

# --- downloads: the size is known when everything is here
edit("net/minecraft/util/HttpUtil",
     ("					v6.setRequestProperty(v12.getKey(), v12.getValue());\n", ""),
     ("				v7 = v6.getInputStream();\n				v11 = v6.getContentLength();\n				int v13 = v6.getContentLength();\n", "				v7 = new java.io.ByteArrayInputStream(all);\n				v11 = all.length;\n				int v13 = all.length;\n"))

# --- our own files of 1.20.4 (versions/1.20.4/overlay), where they touch something that is different here
for f in OURS.rglob("*.java"):
    s = old = f.read_text()
    s = re.sub(r"(class \w+) extends Screen \{", r"\1 extends Screen implements eaglercraftonline.OwnScreen {", s)
    s = re.sub(r"renderBackground\(GuiGraphics (\w+), int \w+, int \w+, float \w+\)", r"renderBackground(GuiGraphics \1)", s)
    s = re.sub(r"mouseScrolled\(double (\w+), double (\w+), double scrollX, double scrollY\)", r"mouseScrolled(double \1, double \2, double scrollY)", s)
    s = re.sub(r"mouseScrolled\((\w+), (\w+), scrollX, scrollY\)", r"mouseScrolled(\1, \2, scrollY)", s)
    s = s.replace("NbtAccounter.unlimitedHeap()", "NbtAccounter.UNLIMITED").replace("ServerData.Type.OTHER", "false").replace("SystemToast.SystemToastId.", "SystemToast.SystemToastIds.")
    if s != old:
        f.write_text(s)
ours("eaglercraftonline/RealmGuard",
     ("		static final SavedData.Factory<Accounts> FACTORY = new SavedData.Factory<>(Accounts::new, Accounts::load, null);\n", ""),
     ("computeIfAbsent(Accounts.FACTORY, ", "computeIfAbsent(Accounts::load, Accounts::new, "))
ours("eaglercraftonline/RealmPeers",
     ("PacketFlow.SERVERBOUND, null)", "PacketFlow.SERVERBOUND)"),
     ("		c.configurePacketHandler(pipeline);\n		c.setListenerForServerboundHandshake(", "		pipeline.addLast(\"packet_handler\", c);\n		c.setListener("))
ours("eaglercraftonline/mods/Game", ("formatDuration(e, 1.0F, mc.level == null ? 20.0F : mc.level.tickRateManager().tickrate())", "formatDuration(e, 1.0F)"), ("		Minecraft mc = Minecraft.getInstance();\n", ""))
ours("eaglercraftonline/mods/Mods", ("mc.getDebugOverlay().showDebugScreen()", "mc.options.renderDebug"))
ours("eaglercraftonline/mods/FlatScreen", ("mouseScrolled(double x, double y, double dx, double by)", "mouseScrolled(double x, double y, double by)"))
ours("eaglercraftonline/mods/Game",  # where the pictures are in icons.png
     ('{ new ResourceLocation("hud/food_empty"), new ResourceLocation("hud/food_half"), new ResourceLocation("hud/food_full") }', "{ 16 << 8 | 27, 61 << 8 | 27, 52 << 8 | 27 }"),
     ('{ new ResourceLocation("hud/food_empty_hunger"), new ResourceLocation("hud/food_half_hunger"), new ResourceLocation("hud/food_full_hunger") }', "{ 133 << 8 | 27, 97 << 8 | 27, 88 << 8 | 27 }"),
     ('HEART = new ResourceLocation("hud/heart/full"), HALF_HEART = new ResourceLocation("hud/heart/half")', "HEART = 52 << 8, HALF_HEART = 61 << 8"),
     ("	private static final ResourceLocation[] FOOD", '	private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");\n	private static final int[] FOOD'),
     ("	private static final ResourceLocation[] HUNGER", "	private static final int[] HUNGER"), ("	private static final ResourceLocation HEART", "	private static final int HEART"),
     ("	private static void picture(ResourceLocation p,", "	private static void picture(int p,"),
     ("Flat.g.blitSprite(p, x, y, 9, 9);", "Flat.g.blit(ICONS, x, y, p >> 8, p & 255, 9, 9);"))
ours("eaglercraftonline/RealmsScreen", ("super(mc, width, height, y, 36);", "super(mc, width, height, y, y + height, 36);"))
ours("eaglercraftonline/EaglercraftOnlineAccounts",
     ("new User(name, id == null ? UUIDUtil.createOfflinePlayerUUID(name) : id, start", "new User(name, UndashedUuid.toString(id == null ? UUIDUtil.createOfflinePlayerUUID(name) : id), start"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WebLink", ("		Connection.setInitialProtocolAttributes(link);\n", ""))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient",
     ("getLevelSource().getLevelPath(level)", "getLevelSource().getBaseDir().resolve(level)"),
     ("PacketFlow.CLIENTBOUND, null)", "PacketFlow.CLIENTBOUND)"),
     ("		c.configurePacketHandler(pipeline);\n", "		pipeline.addLast(\"packet_handler\", c);\n"),
     ("mc.disconnect(screen);", "mc.clearLevel(screen);"))
ours("eaglercraftonline/ChromiumLook", ("texture(p.getSkin())", "p.getSkinTextureLocation()"))
ours("eaglercraftonline/voice/Flat", ("DefaultPlayerSkin.getDefaultTexture()", "DefaultPlayerSkin.getDefaultSkin()"), ("i.getSkin()", "i.getSkinLocation()"))
ours("eaglercraftonline/Room", ("mc.getDebugOverlay().showDebugScreen()", "mc.options.renderDebug"))
OLD = (("SectionRenderDispatcher", "ChunkRenderDispatcher"), ("SectionBufferBuilderPack", "ChunkBufferBuilderPack"), ("CompiledSection", "CompiledChunk"), ("RenderSection", "RenderChunk"))
edit("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher", *pairs("1.20.4", "edit(DISPATCH,", *OLD))
edit("net/minecraft/client/renderer/"  "LevelRenderer", ("	static class RenderChunkInfo {\n		final ChunkRenderDispatcher.RenderChunk chunk;\n", "	public static class RenderChunkInfo {\n		public final ChunkRenderDispatcher.RenderChunk chunk;\n"))
rename("eaglercraftonline/Terrain",
     ("import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;\n", "import net.minecraft.client.renderer.LevelRenderer.RenderChunkInfo;\nimport net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk;\n"),
     ("List<RenderSection> visible", "List<RenderChunkInfo> visible"), ("RenderSection s = visible.get(i);", "RenderChunk s = visible.get(i).chunk;"), ("visible.get(i).eoSlot", "visible.get(i).chunk.eoSlot"), ("RenderSection", "RenderChunk"))
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerProfile", ("readCompressed(new EaglerInputStream(profileStorage), NbtAccounter.UNLIMITED)", "readCompressed(new EaglerInputStream(profileStorage))"))
T = '		COUNTS.put("net.minecraft.world.entity.'
ours("net/minecraft/network/syncher/EntityDataLayout",  # scripts/dev/entity_layout.py 1.20.1
     (T + 'Display", 15);', T + 'Display", 14);'), (T + 'item.PrimedTnt", 2);', T + 'item.PrimedTnt", 1);'),
     (T + 'vehicle.AbstractMinecart", 3);', T + 'vehicle.AbstractMinecart", 6);'), (T + 'vehicle.Boat", 4);', T + 'vehicle.Boat", 7);'),
     (T + 'vehicle.VehicleEntity", 3);\n', ""), ("protocol 765", "protocol 763"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.4", "1.20.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20.4"', '"made_in_1.20.1"'))
ours("net/minecraft/client/main/WebMain",
     ("UUIDUtil.createOfflinePlayerUUID(username)", "UUIDUtil.createOfflinePlayerUUID(username).toString()"),
     ("Minecraft.crash(game, dir, report);", "Minecraft.crash(report);"))
ours("com/mojang/blaze3d/platform/MacosUtil",
     ("	public static void exitNativeFullscreen(long window) {\n", "	public static void toggleFullscreen(long window) {\n"))
ours("net/minecraft/client/gui/components/TestView",
     ("l.getX(), l.getY(), l.getWidth(), l.getHeight()", "l.x0, l.y0, l.x1 - l.x0, l.y1 - l.y0"),
     ("top + l.itemHeight < l.getY() || top > l.getBottom()", "top + l.itemHeight < l.y0 || top > l.y1"),
     ("countRenderedSections()", "countRenderedChunks()"), ("hasRenderedAllSections()", "hasRenderedAllChunks()"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("import net.minecraft.world.level.storage.LevelDataAndDimensions;\n", ""),
     ("		Dynamic<?> data = access.getDataTag();\n", ""),
     ("new WorldLoader.InitConfig(LevelStorageSource.getPackConfig(data, packs, safeMode),", "new WorldLoader.InitConfig(new WorldLoader.PackConfig(packs, access.getDataConfiguration(), safeMode, false),"),
     ("			LevelDataAndDimensions d = LevelStorageSource.getLevelDataAndDimensions(data, context.dataConfiguration(), dimensions, context.datapackWorldgen());\n			return new WorldLoader.DataLoadOutput<>(d.worldData(), d.dimensions().dimensionsRegistryAccess());\n",
      "			var d = access.getDataTag(net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, context.datapackWorldgen()), context.dataConfiguration(), dimensions,\n				context.datapackWorldgen().allRegistriesLifecycle());\n			if (d == null) {\n				throw new IllegalStateException(\"Failed to load world\");\n			}\n\n			return new WorldLoader.DataLoadOutput<>(d.getFirst(), d.getSecond().dimensionsRegistryAccess());\n"),
     ("		Connection.configureSerialization(pipeline, PacketFlow.SERVERBOUND, null);\n", "		Connection.configureSerialization(pipeline, PacketFlow.SERVERBOUND);\n"),
     ("		c.configurePacketHandler(pipeline);\n		c.setListenerForServerboundHandshake(", "		pipeline.addLast(\"packet_handler\", c);\n		c.setListener("))

# --- a damaged level.dat: 1.20.1 has a copy (level.dat_old) but stops at the first file. Later versions use the copy, and so do we.
edit("net/minecraft/world/level/storage/LevelStorageSource",
     ("			} catch (IOException var17) {\n				throw new UncheckedIOException(var17);\n", "			} catch (IOException var17) {\n				LOGGER.error(\"Exception reading {}\", v4, var17);\n				return null; // the copy is next\n"))

# --- the drawing buffers of the chunk builder are never given back in 1.20.1 (100 MB for every world or server that is left).
# So the builder stays, as it does when the dimension changes.
edit("net/minecraft/client/renderer/LevelRenderer",
     ("				this.chunkRenderDispatcher.dispose();\n			}\n\n			this.chunkRenderDispatcher = null;\n", "				this.chunkRenderDispatcher.blockUntilClear();\n				this.chunkRenderDispatcher.setLevel(null);\n			}\n\n"))

# the main menu is there before the shapes of players are loaded, up to this version. When they are, the game lays it out once more (LoadingOverlay)
f = R / "net/minecraft/client/gui/screens/TitleScreen.java"
s = f.read_text()
s, n = re.subn(r"\t\t(this\.add\w+\(new eaglercraftonline\.MenuPlayer\()", r"\t\tif (eaglercraftonline.MenuPlayer.ready()) \1", s)
if n != 1:
    FAILED.append("TitleScreen: no MenuPlayer")
f.write_text(s)
ours("eaglercraftonline/MenuPlayer", ("	private static Component name() {\n", """	/** Are the shapes of players loaded? */
	public static boolean ready() {
		try {
			Minecraft.getInstance().getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER);
			return true;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	private static Component name() {
"""))
finish()
