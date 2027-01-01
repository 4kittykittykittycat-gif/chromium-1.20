#!/usr/bin/env python3
"""1.21.8: all edits of 1.21.1 (edits_1211.py), except where the game is different. Those are here.

This is the first one here with Mojang's new renderer (GpuDevice, since 1.21.5). Ours for WebGL2 is overlay/net/lax1dude/eaglercraft/v1_8/gpu.

Usage: python3 -I scripts/edits_1218.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
begin()


def prepare(name, old, new):
    """Gives a place its old shape, so a statement of edits_1204.py that works on text finds it."""
    f = R / (name + ".java")
    s = f.read_text()
    if s.count(old) != 1:
        FAILED.append(f"prepare {name}: found {s.count(old)} times: {old[:120]!r}")
    f.write_text(s.replace(old, new))


other("net/minecraft/util/thread/BlockableEventLoop", "	protected void doRunTask(R v0) {\n", swap(("		try {\n", '		try (Zone v1 = TracyClient.beginZone("Task", SharedConstants.IS_RUNNING_IN_IDE)) {\n')))

# --- threads: an executor has a wrapper for Mojang's profiler now
for kind in ("makeExecutor(String v0)", "makeIoExecutor(String v0, boolean v1)"):
    other("net/minecraft/Util", f"	private static ExecutorService {kind} {{\n", swap(
        ("private static ExecutorService make", "private static TracingExecutor make"), ("GreenExecutor(v0, 4);", "GreenExecutor(v0, 4));"), ("return new net.lax", "return new TracingExecutor(new net.lax")))
other("net/minecraft/server/packs/VanillaPackResourcesBuilder", "		return new VanillaPackResources(v0, this.metadata,", swap(
    ("return new VanillaPackResources(v0, this.metadata,", "return new VanillaPackResources(\n			v0,\n			this.metadata,")))

# --- things that ask the computer about itself
prepare("com/mojang/blaze3d/platform/GLX", """			try {
				CentralProcessor v0 = new SystemInfo().getHardware().getProcessor();
				cpuInfo = String.format(Locale.ROOT, "%dx %s", v0.getLogicalProcessorCount(), v0.getProcessorIdentifier().getName()).replaceAll("\\\\s+", " ");
			} catch (Throwable var1) {
			}
""", "		try {\n			CentralProcessor\n		GlDebug.enableDebugCallback(\n")

# --- JSON in commands: the game has its own reader for it now
skip('f = R / "net/minecraft/commands/ParserUtils.java"', 'edit("net/minecraft/commands/ParserUtils"')

# --- Minecraft
other(MC, "		if (v9 < 260) {\n", swap(("v9", "v10")))
other(MC, "		this.window.updateDisplay();\n", swap(("this.window.updateDisplay();", "this.window.updateDisplay(this.tracyFrameCapture);")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n", swap(("this.timer.updatePauseState(this.pause);", "if (!v11 && this.pause) {")))
other(MC, "		RenderSystem.clear(16640, ON_OSX);\n", None)  # only the game's own target is wiped now, never the page (B-208)

# --- the player waits for the ground
other("net/minecraft/client/player/LocalPlayer", "		if (this.level().hasChunkAt(", lambda o, n: (
    "		if (this.hasClientLoaded()) {\n			this.dropSpamThrottler.tick();\n			super.tick();",
    "		if (this.hasClientLoaded()\n			&& (this.level().getChunkSource().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)\n"
    "				|| this.getAbilities().flying || this.isFallFlying() || this.isSpectator() || this.isPassenger())) {\n			this.dropSpamThrottler.tick();\n			super.tick();"))

# --- our Realms, the tag
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v20", swap(("		this.broadcast", "			this.broadcast"), ("v20", "v22"), ("		eaglercraftonline", "			eaglercraftonline")))
other("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()", lambda o, n: (  # drawn from a copy of what it needs since 1.21.2
    "			v1.nameTag = this.getNameTag(v0);\n",
    "			v1.nameTag = this.getNameTag(v0);\n			if (v1.nameTag != null && v0 instanceof net.minecraft.world.entity.player.Player p) {\n"
    "				v1.nameTag = eaglercraftonline.ChromiumTag.name(p.getGameProfile().getName(), v1.nameTag);\n			}\n"))

# --- pause menu: a server's own links and dialogs stay
skip('prepare(SCREENS + "PauseScreen"')
prepare(SCREENS + "PauseScreen", """		if (v2.isEmpty()) {
			addFeedbackButtons(this, v1);
		} else {
			this.addFeedbackSubscreenAndCustomDialogButtons(this.minecraft, (Holder<Dialog>)v2.get(), v1);
		}
""", "		v1.addChild(\n			this.openLinkButton(\n				SEND_FEEDBACK\n")
other(SCREENS + "PauseScreen", "		v1.addChild(this.openScreenButton(OPTIONS,", lambda o, n: (o, """		if (v2.isPresent()) {
			Holder<Dialog> v3 = (Holder<Dialog>)v2.get();
			v1.addChild(Button.builder(v3.value().common().computeExternalTitle(), v1x -> this.minecraft.player.connection.showDialog(v3, this)).width(204).build(), 2);
		}

""" + o))

# --- screens
other(SCREENS + "TitleScreen", "			if (Minecraft.checkModStatus()", lambda o, n: (
    "		if (Minecraft.checkModStatus().shouldReportAsModified()) {\n			v6 = v6 + I18n.get(\"menu.modded\");\n		}\n",
    """		v6 = eaglercraftonline.EaglercraftOnlineBuild.versionLine();
		if (this.font.width(v6) + this.font.width(COPYRIGHT_TEXT) + 10 > this.width) { // a small window: both lines have to fit next to each other
			v6 = v6.replace("Minecraft ", "");
		}

		v0.drawCenteredString(this.font, "Current Account: " + this.minecraft.getUser().getName(), this.width / 2, this.height / 4 + 48 + 72 + 12 + 24, ARGB.color(v4, 0xB070C0));
"""))
other(SCREENS + "TitleScreen", "			v7 = eaglercraftonline", None)
other(SCREENS + "multiplayer/JoinMultiplayerScreen", "v0.drawCenteredString(this.font, this.title,", swap(("16777215", "-1")))
other(SCREENS + "Screen", "		this.renderBlurredBackground(v3);", swap(("renderBlurredBackground(v3)", "renderBlurredBackground(v0)")))

# --- the graphics card: pictures are read back in another way now, and the workaround for old drivers is gone
other("com/mojang/blaze3d/platform/NativeImage", "		GlStateManager._getTexImage(", None)
skip('edit("com/mojang/blaze3d/platform/GlStateManager"')

# --- animated textures
other("net/minecraft/client/renderer/texture/TextureAtlasSprite", "				v0.tickAndUpload(", swap(("TextureAtlasSprite.this.y);", "TextureAtlasSprite.this.y, vw0);")))
other("net/minecraft/client/renderer/texture/SpriteContents", "				if (vw3 != vw4) {", swap(("vw3 != vw4", "vw4 != vw5")))
other("com/mojang/blaze3d/vertex/VertexConsumer", "		int[] v10 = v1.getVertices();\n", swap(("getVertices()", "vertices()"), ("getSprite()", "sprite()")))

# --- skins of others are loaded somewhere else, see below
skip('edit("net/minecraft/client/renderer/texture/HttpTexture"')

# --- the world
other("net/minecraft/world/level/chunk/ChunkGeneratorStructureState", "						},\n						Util.backgroundExecutor()\n", swap(("Util.backgroundExecutor()\n", "Util.backgroundExecutor().forName(\"structureRings\")\n")))
other("net/minecraft/server/level/ChunkMap", "			this.visibleChunkMap.values().forEach(", lambda o, n: (
    "			for (ChunkHolder v4 : this.visibleChunkMap.values()) {\n				this.saveChunkIfNeeded(v4, v3);\n",
    "			// what the players are building first: a browser can be closed before all of it is written\n			java.util.List<ChunkHolder> eoAll = new java.util.ArrayList<>(this.visibleChunkMap.values());\n"
    "			eoAll.sort(java.util.Comparator.comparingInt(this::eoFromPlayers));\n\n			for (ChunkHolder v4 : eoAll) {\n				this.saveChunkIfNeeded(v4, v3);\n"))
other("net/minecraft/server/level/ChunkMap", "|| this.toDrop.size() > 2000)", None)  # chunks to unload don't pile up any more

# whoever joins waits for the land and the mobs around them. The game only works on land while its tick isn't late, and here nothing else says
# that it must: in Java a joining player is a task, here the packet is read by the world itself. A late world waited forever (B-902)
WAIT = ("		this.server.managedBlock(() -> {\n			this.entityManager.processPendingLoads();\n",
        "		this.server.managedBlock(() -> {\n			this.chunkSource.pollTask();\n			this.entityManager.processPendingLoads();\n")

other("net/minecraft/world/entity/Entity", "	public void move(MoverType v0, Vec3 v1) {", swap(("isControlledByLocalInstance()", "isLocalInstanceAuthoritative()")))

skip('edit("com/mojang/blaze3d/vertex/VertexBuffer"')  # land and its sorted water belong together since 1.21.5 (B-806)

other("net/minecraft/client/renderer/entity/player/PlayerRenderer", "	private void setModelProperties(AbstractClientPlayer v0) {", None)
other("net/minecraft/client/renderer/entity/EntityRenderer", "Vec3 v7 = v0.getAttachments()", lambda o, n: ("v1.nameTagAttachment = v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getYRot(v2));", "v1.nameTagAttachment = eaglercraftonline.ChromiumLook.lift(v0, v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getYRot(v2)));"))
# --- chunks in Rust draw with WebGL themselves, next to the game. Here the game draws through its new renderer, so it goes on building chunks itself
# ("without" in version.json: Terrain and TerrainTables)
DISPATCH = "net/minecraft/client/renderer/chunk/SectionRenderDispatcher"
for start in ("		private final Map<RenderType, VertexBuffer> buffers", "			this.origin.set(vw0, vw1, vw2);\n", "			this.buffers.values().forEach(VertexBuffer::close);\n", "		public boolean resortTransparency(",
              "		return this.toBatchCount == 0 &&", "		return String.format(Locale.ROOT, \"pC:"):
    other(DISPATCH, start, None)
for start in ("		this.level = v0;\n		if (v0 != null) {\n			this.allChanged();", "			this.graphicsChanged();\n			this.level.clearTintCaches();\n", "		this.minecraft.getProfiler().push(\"populate_sections", "		while (v15 ? v16.hasNext()"):
    other("net/minecraft/client/renderer/LevelRenderer", start, None)
other("net/minecraft/client/multiplayer/ClientLevel", "	public void unload(LevelChunk v0) {\n", None)
skip('edit("net/minecraft/client/resources/model/WeightedBakedModel"', 'edit("net/minecraft/client/resources/model/MultiPartBakedModel"')

# --- voice chat. G is the game's own key for quick actions since 1.21.6, so push to talk begins without one
other("net/minecraft/client/Options", "			this.keyAdvancements\n", swap(("this.keyAdvancements", "this.keyQuickActions")))
other("net/minecraft/client/Options", "	public final KeyMapping[] keyMappings =", swap(("\"Push to Talk\", 71,", "\"Push to Talk\", InputConstants.UNKNOWN.getValue(),")))
other("net/minecraft/client/gui/Gui", "			.add(this::renderChat)\n", lambda o, n: ("				this.renderChat(v0, v1);\n", "				eaglercraftonline.Room.draw(v0);\n				this.renderChat(v0, v1);\n"))
base("1.21.1")
for gone in ("Terrain", "TerrainTables"):
    (OURS / "eaglercraftonline" / (gone + ".java")).unlink()

edit("net/minecraft/server/level/ServerLevel", WAIT)
# Mojang counts jobs that were called off as if they still had to be done, so "everything is drawn" is never true again
edit("net/minecraft/client/renderer/chunk/CompileTaskDynamicQueue", ("			if (v7.isCancelled.get()) {\n				v5.remove();\n", "			if (v7.isCancelled.get()) {\n				v5.remove();\n				this.size--;\n"))
# the world's own way to rest. It takes the time until its next tick, and a late world gets a negative one: then it comes back at once and nobody
# else gets a turn. Whoever joins waits like that for mobs that the others have to load, so a late world waited forever (B-902)
edit("net/minecraft/server/MinecraftServer", ('		LockSupport.parkNanos("waiting for tasks", v2);\n', """		if (v2 > 100000L) {
			LockSupport.parkNanos("waiting for tasks", v2);
			net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.rested();
		} else {
			net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.waitForTasks(() -> this.getPendingTasksCount() > 0);
		}
"""))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/GreenExecutor", ("	/** Called between two pieces of work:", "	public static void rested() {\n		lastTurn = lastRest = EagRuntime.steadyTimeMillis();\n		workDone = 0;\n	}\n\n	/** Called between two pieces of work:"))

prepare("com/mojang/blaze3d/platform/GLX", "		GlDebug.enableDebugCallback(\n", "")

# --- Mojang's new renderer on WebGL2
edit("com/mojang/blaze3d/systems/RenderSystem",
     ("		DEVICE = new GlDevice(v0, v1, v2, v3, v4);\n", "		DEVICE = new net.lax1dude.eaglercraft.v1_8.gpu.WebDevice(v3);\n"),
     ("import com.mojang.blaze3d.opengl.GlDevice;\n", ""))

# --- skins of other players, through the tunnel
edit("net/minecraft/client/renderer/texture/SkinTextureDownloader",
     ("			HttpURLConnection v3 = null;\n", """			if (net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.isActive()) {
				byte[] png = net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp.texture(v1);
				if (png == null) {
					throw new IOException("This skin can't be loaded here");
				}

				try {
					FileUtil.createDirectoriesSafe(v0.getParent());
					Files.write(v0, png);
				} catch (IOException var14) {
					LOGGER.warn("Could not keep a skin for later: {}", var14.toString());
				}

				return NativeImage.read(png);
			}

			HttpURLConnection v3 = null;
"""))

# --- the player's own name is over their head in F5, but not in the picture of the inventory. That picture is only drawn later now.
edit(SCREENS + "inventory/InventoryScreen",
     ("		v12.hitboxesRenderState = null;\n", "		v12.hitboxesRenderState = null;\n		if (v9 == Minecraft.getInstance().player) {\n			v12.nameTag = null;\n		}\n\n"))

# --- decompiler: generics, and a note for programmers whose library isn't here
# checksums of items in container clicks (since 1.21.5): Guava's own plain Java instead of a method handle
edit("net/minecraft/util/HashOps", ("new HashOps(Hashing.crc32c())", "new HashOps(com.google.common.hash.PlainCrc32c.INSTANCE)"), ("import com.google.common.hash.Hashing;\n", ""),
     ("Comparator.comparing(Pair::getFirst, HASH_COMPARATOR)", "Comparator.<Pair<HashCode, HashCode>, HashCode>comparing(Pair::getFirst, HASH_COMPARATOR)"))
edit("net/minecraft/Util", ("(Enum[])v0.getEnumConstants()", "v0.getEnumConstants()"))
edit("net/minecraft/world/entity/Entity", ("import org.jetbrains.annotations.Contract;\n", ""), ('	@Contract("_,!null->!null;_,_->_")\n', ""))

# --- our own files
P = "net/lax1dude/eaglercraft/v1_8/profile/"
GAME = "net/lax1dude/eaglercraft/v1_8/minecraft/"
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.1", "1.21.8"))
ours(GAME + "WorldHost", ('"made_in_1.21.1"', '"made_in_1.21.8"'), ("context.datapackDimensions().registryOrThrow(", "context.datapackDimensions().lookupOrThrow("))

# a text without alpha in its color isn't drawn at all since 1.21.6
for name in ("ImportWorldScreen", "ImportPackScreen", "WorkScreen", "WorldCrashedScreen"):
    f = OURS / "eaglercraftonline" / (name + ".java")
    s, n = re.subn(r", 0x([0-9A-F]{6})\);", r", 0xFF\1);", f.read_text())
    if not n:
        FAILED.append(name + ": no colors")
    f.write_text(s)

# screens are drawn flat now: no depth, a later layer is on top
FLAT = ("g.pose().pushPose();", "g.pose().pushMatrix();"), ("g.pose().scale(scale, scale, 1.0F);", "g.pose().scale(scale, scale);"), ("g.pose().popPose();", "g.pose().popMatrix();")
ours("eaglercraftonline/AccountsScreen", *FLAT, ("g.pose().translate(cx, y, 0.0F);", "g.pose().translate(cx, y);"))
ours("eaglercraftonline/RealmHostScreen", *FLAT, ("g.pose().translate((float) cx, (float) y, 0.0F);", "g.pose().translate((float) cx, (float) y);"))
ours(P + "EaglerDropdownWidget", ("			graphics.pose().pushPose();\n			graphics.pose().translate(0.0F, 0.0F, 400.0F);\n", "			graphics.nextStratum();\n"), ("			graphics.pose().popPose();\n", ""))

# versions, texts that do something, notes
ours("eaglercraftonline/EaglercraftOnlineBuild", ("getCurrentVersion().getName()", "getCurrentVersion().name()"))
ours("eaglercraftonline/RealmHost", ("getCurrentVersion().getName()", "getCurrentVersion().name()"))
ours("eaglercraftonline/EaglercraftOnline", ("mc.getToasts()", "mc.getToastManager()"))
ours(GAME + "WorldClient", ("Minecraft.getInstance().getToasts()", "Minecraft.getInstance().getToastManager()"), ("			mc.tell(() -> {", "			mc.schedule(() -> {"), ("mc.disconnect(screen);", "mc.disconnect(screen, false);"))
ours("eaglercraftonline/ChromiumTag",
     ("		if (click != null && (click.getAction() == ClickEvent.Action.SUGGEST_COMMAND || click.getAction() == ClickEvent.Action.RUN_COMMAND)) {\n			String[] w = click.getValue().trim().split(\" \");\n",
      "		String does = click instanceof ClickEvent.SuggestCommand a ? a.command() : click instanceof ClickEvent.RunCommand b ? b.command() : null;\n		if (does != null) {\n			String[] w = does.trim().split(\" \");\n"),
     ("hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY);", "hover instanceof HoverEvent.ShowEntity h ? h.entity() : null;"),
     ("e.id == null ? null : mc.getConnection().getPlayerInfo(e.id);", "e.uuid == null ? null : mc.getConnection().getPlayerInfo(e.uuid);"))

# pictures
for name in (P + "CustomSkin", P + "CustomCape", "eaglercraftonline/RealmsScreen"):
    ours(name, ("img.setPixelRGBA(", "img.setPixelABGR("), ("new DynamicTexture(img)", "new DynamicTexture(loc::toString, img)"))
ours("eaglercraftonline/RealmsScreen", ("g.blit(this.iconTex,", "g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, this.iconTex,"))

# saved data: every value may be missing, and says so
ours(P + "EaglerProfile",
     *[(f'(profile.contains("{k}") ? profile.getInt("{k}") : {d})', f'profile.getIntOr("{k}", {d})') for k, d in (("presetSkin", 0), ("customSkin", 0), ("presetCape", "presetCapeId"), ("customCape", "customCapeId"))],
     ('profile.getBoolean("hideDefaultUsernameWarning26")', 'profile.getBooleanOr("hideDefaultUsernameWarning26", false)'), ('profile.getString("username")', 'profile.getStringOr("username", "")'),
     *[(f'profile.getList("{k}", 10)', f'profile.getListOrEmpty("{k}")') for k in ("skins", "capes")],
     *[(f"{k}sList.getCompound(i)", f"{k}sList.getCompoundOrEmpty(i)") for k in ("skin", "cape")],
     *[(f'{k}.getString("name")', f'{k}.getStringOr("name", "")') for k in ("skin", "cape")],
     *[(f'{k}.getByteArray("data")', f'{k}.getByteArray("data").orElse(null)') for k in ("skin", "cape")],
     ('skin.getByte("model")', 'skin.getByteOr("model", (byte) 0)'))
ours("eaglercraftonline/RealmGuard",
     ("		static final SavedData.Factory<Accounts> FACTORY = new SavedData.Factory<>(Accounts::new, Accounts::load, null);\n",
      "		/** The kind only says which converter reads files of older versions: one that keeps everything as it is. */\n"
      "		static final net.minecraft.world.level.saveddata.SavedDataType<Accounts> TYPE = new net.minecraft.world.level.saveddata.SavedDataType<>(\"eaglercraftonline_realm_accounts\", Accounts::new,\n"
      "			CompoundTag.CODEC.xmap(Accounts::load, Accounts::save), net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE);\n"),
     ("load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries)", "load(CompoundTag tag)"),
     ('tag.getCompound("accounts")', 'tag.getCompoundOrEmpty("accounts")'), ("accounts.getAllKeys()", "accounts.keySet()"), ("accounts.getString(name)", 'accounts.getStringOr(name, "")'),
     ('tag.getList("banned", Tag.TAG_STRING)', 'tag.getListOrEmpty("banned")'), ("a.banned.add(banned.getString(i))", 'a.banned.add(banned.getStringOr(i, ""))'),
     ("		@Override\n		public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {\n", "		CompoundTag save() {\n			CompoundTag tag = new CompoundTag();\n"),
     ('computeIfAbsent(Accounts.FACTORY, "eaglercraftonline_realm_accounts")', "computeIfAbsent(Accounts.TYPE)"), ("import net.minecraft.nbt.Tag;\n", ""))

# the rest
ours("com/mojang/realmsclient/client/FileUpload",
     ("	public void upload(Consumer<UploadResult> done) {\n		done.accept(new UploadResult.Builder().withErrorMessage(\"Not available\").build());", "	public UploadResult upload() {\n		return new UploadResult.Builder().withErrorMessage(\"Not available\").build();"),
     ("import java.util.function.Consumer;\n", ""))
ours("net/minecraft/server/packs/AssetMapPack", ("metadata.MetadataSectionSerializer;", "metadata.MetadataSectionType;"), ("getMetadataSection(MetadataSectionSerializer<T>", "getMetadataSection(MetadataSectionType<T>"))
ours("com/mojang/blaze3d/platform/MacosUtil", ("public class MacosUtil {\n", "public class MacosUtil {\n	public static final boolean IS_MACOS = false;\n\n"))
ours("net/minecraft/client/sounds/SoundEngineExecutor", ("protected Runnable wrapRunnable(", "public Runnable wrapRunnable("))
ours("net/minecraft/client/gui/components/TestView",
     ("mc.player.getInventory().selected", "mc.player.getInventory().getSelectedSlot()"), ("v.isControlledByLocalInstance()", "v.isLocalInstanceAuthoritative()"),
     ("mc.player.input.up + mc.player.input.getMoveVector().y", "mc.player.input.keyPresses.forward() + mc.player.input.getMoveVector().y"), ("vehicle.Boat boat", "vehicle.AbstractBoat boat"))
ours("com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService",
     ("		return (names, callback) -> {\n			// what a server without account checks does: the same made-up id for the same name every time\n			for (String name : names) {\n				callback.onProfileLookupSucceeded(new GameProfile(offlineId(name), name));\n			}\n		};\n",
      """		return new GameProfileRepository() {
			// what a server without account checks does: the same made-up id for the same name every time
			@Override
			public void findProfilesByNames(String[] names, com.mojang.authlib.ProfileLookupCallback callback) {
				for (String name : names) {
					callback.onProfileLookupSucceeded(new GameProfile(offlineId(name), name));
				}
			}

			@Override
			public java.util.Optional<GameProfile> findProfileByName(String name) {
				return java.util.Optional.of(new GameProfile(offlineId(name), name));
			}
		};
"""))
ours("net/minecraft/client/main/WebMain",
     ("import com.mojang.blaze3d.vertex.BufferUploader;\n", ""), ("		BufferUploader.reset();\n", ""), ("			RenderSystem.beginInitialization();\n", ""), ("			RenderSystem.finishInitialization();\n", ""),
     ("			Bootstrap.bootStrap();\n", "			Bootstrap.bootStrap();\n			net.minecraft.client.ClientBootstrap.bootstrap();\n"),
     ('getCurrentVersion().getName(), "release", false, false)', 'getCurrentVersion().name(), "release", false, false, false, false)'),
     ("new GameConfig.QuickPlayData(null, null, null, null)", "new GameConfig.QuickPlayData(null, GameConfig.QuickPlayVariant.DISABLED)"))
ours("com/mojang/blaze3d/font/TrueTypeGlyphProvider",
     ("		public void upload(int x, int y) {\n", "		public void upload(int x, int y, com.mojang.blaze3d.textures.GpuTexture sheet) {\n"),
     ("			NativeImage picture = new NativeImage(NativeImage.Format.LUMINANCE, this.width, this.height, false);\n			picture.eoDrawLetter(p.font, this.glyph, p.scale, p.shiftX, p.shiftY);\n			picture.upload(0, x, y, 0, 0, this.width, this.height, false, true);\n",
      "			try (NativeImage picture = new NativeImage(NativeImage.Format.LUMINANCE, this.width, this.height, false)) {\n				picture.eoDrawLetter(p.font, this.glyph, p.scale, p.shiftX, p.shiftY);\n"
      "				com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(sheet, picture, 0, 0, x, y, this.width, this.height, 0, 0);\n			}\n"))

# --- hats: players are drawn from a description of them
edit("net/minecraft/client/model/PlayerModel",
     ("		this.hat.visible = v0.showHat;\n", "		this.hat.visible = v0.showHat;\n		eaglercraftonline.Hats.show(this, v0.skin.texture(), v0);\n"))
rename("eaglercraftonline/Hats", ("PlayerModel<?>", "PlayerModel"),
     ("LivingEntity who) {\n		ItemStack head = who.getItemBySlot(EquipmentSlot.HEAD);\n		model.eoHat.wear(head.isEmpty() || head.getItem() instanceof ArmorItem ? ChromiumLook.hat(skin) : \"\", !head.isEmpty());",
      "PlayerRenderState who) {\n		model.eoHat.wear(who.headItem.isEmpty() && who.wornHeadType == null ? ChromiumLook.hat(skin) : \"\", !who.headEquipment.isEmpty());"),
     ("import net.minecraft.world.entity.EquipmentSlot;\nimport net.minecraft.world.entity.LivingEntity;\nimport net.minecraft.world.item.ArmorItem;\nimport net.minecraft.world.item.ItemStack;\n", "import net.minecraft.client.renderer.entity.state.PlayerRenderState;\n"))
ours("eaglercraftonline/voice/Flat",
     ("		RenderSystem.enableBlend();\n		g.setColor(1.0F, 1.0F, 1.0F, alpha);\n		g.blit(ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16, Math.round(alpha * 255.0F) << 24 | 0xFFFFFF);\n"),
     ("import com.mojang.blaze3d.systems.RenderSystem;\n", ""),
     ("		float c = bright ? 1.0F : 0.45F;\n		g.setColor(c, c, c, 1.0F);\n		if (i == null) PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultTexture(), x, y, 16);\n		else PlayerFaceRenderer.draw(g, i.getSkin(), x, y, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		PlayerFaceRenderer.draw(g, i == null ? DefaultPlayerSkin.getDefaultSkin() : i.getSkin(), x, y, 16, bright ? -1 : 0xFF737373);\n"))
finish()
