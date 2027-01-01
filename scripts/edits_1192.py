#!/usr/bin/env python3
"""1.19.2: all edits of 1.19.3 (edits_1193.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1192.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
WC = HOSTED + "WorldClient"
LISTENER = "net/minecraft/server/network/ServerGamePacketListenerImpl"
CHAT = "net/minecraft/client/multiplayer/chat/ChatListener"
TITLE = "net/minecraft/client/gui/screens/TitleScreen"
PACKS = "net/minecraft/client/gui/screens/packs/PackSelectionScreen"
EDIT_WORLD = "net/minecraft/client/gui/screens/worldselection/EditWorldScreen"

begin()

# --- the game's own files: see the end of this script
gone("net/minecraft/server/packs/VanillaPackResourcesBuilder", "net/minecraft/server/packs/repository/BuiltInPackSource")

# --- Minecraft
other(MC, "		if (v10 < 260) {\n", swap(("v10", "v9")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n		if (this.pause != v11)", swap(("v11", "v10")))
other(MC, "			v1.saveDataTag(v3.registries().compositeAccess()", swap(("v3.registries().compositeAccess()", "v3.registryAccess()"), ("Services v6", "Services v5"), ("this.eoLoadWorld(v1.getLevelId(), v4, v5);", "this.eoLoadWorld(v1.getLevelId(), eoNew);")))
other(MC, "	public void doWorldLoad(", swap(
    ("ClientHandshakePacketListenerImpl(c, this, null, null, isNew, took, text -> {})", "ClientHandshakePacketListenerImpl(c, this, null, text -> {})"),
    ("		Duration took = Duration.between(began, Instant.now());\n", ""), (", boolean isNew, Instant began)", ", boolean isNew)"),
    ("this.getUser().getName(), Optional.ofNullable(", "this.getUser().getName(), Optional.empty(), Optional.ofNullable(")))
other(MC, "		return v0 != null && !v0.isPublished();", None)
other(MC, "this.user.getGameProfile()", lambda o, n: ("fillProfileProperties(this.user.getGameProfile()", "fillProfileProperties(this.getUser().getGameProfile()"))

# --- screens
other(TITLE, 'Component.translatable("menu.online"), v0x -> this.realmsButtonClicked())', lambda o, n: (
    'Component.translatable("menu.online"), v0x -> this.realmsButtonClicked(), v4)', 'Component.literal("Realms"), v0x -> eaglercraftonline.Screens.realms(this), v4)'))
other("net/minecraft/client/gui/screens/PauseScreen", "			v1.addChild(this.openScreenButton(SHARE_TO_LAN", lambda o, n: (
    """Component.translatable("menu.shareToLan"),
					v0x -> this.minecraft.setScreen(new ShareToLanScreen(this))""", """Component.literal("Realms"),
					v0x -> this.minecraft.setScreen(new eaglercraftonline.RealmHostScreen(this))"""))
other("net/minecraft/client/gui/screens/OptionsScreen", "		v1.addChild(this.openScreenButton(TELEMETRY", None)
other("net/minecraft/client/gui/screens/OnlineOptionsScreen", "		v3.add(v2.realmsNotifications());", None)
other(PACKS, '			Button.builder(Component.translatable("pack.openFolder")', lambda o, n: (
    """				Component.translatable("pack.openFolder"),
				v0 -> Util.getPlatform().openFile(this.packDir),
				new Button.OnTooltip() {
					@Override
					public void onTooltip(Button vw0, PoseStack vw1, int vw2, int vw3) {
						PackSelectionScreen.this.renderTooltip(vw1, PackSelectionScreen.DIRECTORY_BUTTON_TOOLTIP, vw2, vw3);
					}

					@Override
					public void narrateTooltip(Consumer<Component> vw0) {
						vw0.accept(PackSelectionScreen.DIRECTORY_BUTTON_TOOLTIP);
					}
				}
""", """				Component.literal("Import Pack"),
				v0 -> this.minecraft.setScreen(new eaglercraftonline.ImportPackScreen(this, this.packDir.toPath()))
"""))


def edit_world(o, n):
    old = '		this.addRenderableWidget(\n			new Button(\n				this.width / 2 - 100,\n				this.height / 4 + 24 + 5,\n				200,\n				20,\n				Component.translatable("selectWorld.edit.openFolder")'
    head = "		this.addRenderableWidget(\n			Button.builder(\n"
    if n.count(head) != 1:
        sys.exit("edit_world: the edit of 1.19.3 looks different now")
    return old, n[:n.index(head)] + old


other(EDIT_WORLD, "		this.addRenderableWidget(\n			Button.builder(\n", edit_world)

# --- the tab list, chat, animated textures
other("net/minecraft/client/gui/Gui", "			if (!this.minecraft.options.keyPlayerList.isDown()", swap(("getListedOnlinePlayers", "getOnlinePlayers"), ("v27", "v25")))
other(CHAT, "addMessage(v3);", lambda o, n: ("getChat().addMessage(v2);", "getChat().addMessage(eaglercraftonline.ChromiumTag.chat(v2, v0.name()));"))
gone("net/minecraft/client/renderer/texture/SpriteContents")
other("net/minecraft/client/renderer/texture/TextureAtlasSprite", "				v0.tickAndUpload(", lambda o, n: (
    "				if (vw1 != vw2) {\n					this.uploadFrame(vw2);", "				if (vw1 != vw2 && this.eoSeen()) {\n					this.uploadFrame(vw2);"))

# --- Secure Mode: a guest's chat and commands
other(LISTENER, "				this.server.submit(() -> {\n					PlayerChatMessage v2;", swap(("PlayerChatMessage v2;", "PlayerChatMessage v1 = this.getSignedMessage(v0);")))
other(LISTENER, "				this.server.submit(() -> {\n					this.performChatCommand(", swap(("performChatCommand(v0, v1.get())", "performChatCommand(v0)")))

# --- strongholds: see below
gone("net/minecraft/world/level/chunk/ChunkGeneratorStructureState")
other("net/minecraft/world/level/levelgen/structure/placement/ConcentricRingsStructurePlacement", "		List<ChunkPos> v3 = ", lambda o, n: (
    "		List<ChunkPos> v5 = v0.getRingPositionsFor(this, v1);\n		return v5 == null ? false : v5.contains(new ChunkPos(v3, v4));", "		return v0.eoIsRing(this, v1, v3, v4);"))
other("net/minecraft/world/level/chunk/ChunkGenerator", "		List<ChunkPos> v6 = v1.getChunkSource()", lambda o, n: (
    "		List<ChunkPos> v6 = this.getRingPositionsFor(v5, v1.getChunkSource().randomState());\n", "		List<ChunkPos> v6 = this.eoNearest(v5, v1.getChunkSource().randomState(), v3);\n"))

# --- the rest
other("net/minecraft/FileUtil", "		Files.createDirectories(Files.exists(v0)", None)
other("net/minecraft/client/multiplayer/ClientPacketListener", "		RemoteChatSession.Data v3 = v0.chatSession();", None)
other(LISTENER, "					SignatureValidator v4 = this.server.getServiceSignatureValidator();", None)
skip('cut("net/minecraft/client/gui/screens/PauseScreen"',
     'f = R / "net/minecraft/server/packs/FilePackResources.java"')

other("net/minecraft/world/level/storage/LevelStorageSource", "			} catch (IOException var17) {\n", None)  # it says so by itself here

other("net/minecraft/client/Minecraft", '				this.window.setIcon(this.getIconFile("icons"', None)
# --- client mods, emotes, voice chat (the pause menu: see pause_rows)
other("net/minecraft/client/gui/Gui", "			this.chat.render(", lambda o, n: ("			v0.pushPose();\n			v0.translate(0.0, this.screenHeight - 48, 0.0);\n", "			eaglercraftonline.Room.draw(v0);\n			v0.pushPose();\n			v0.translate(0.0, this.screenHeight - 48, 0.0);\n"))
other("net/minecraft/client/gui/screens/PauseScreen", "		this.addRenderableWidget(v0);\n", None)
other("net/minecraft/client/gui/screens/PauseScreen", "		Component v2 = this.minecraft.isLocalServer() ?", None)
other("net/minecraft/client/renderer/ScreenEffectRenderer", "* 0.24F, -0.3F,", swap(("0.0F);", "0.0);")))
base("1.19.3")
# the game's own math classes instead of a library: what the emotes need of them
def rows(n):
    return "".join(f"		this.m{r}{c} = v0[{c * 4 + r}];\n" for c in range(n) for r in range(n))


edit("com/mojang/math/Matrix4f", ("	public void setIdentity() {\n", """	/** Column after column. */
	public Matrix4f eoSet(float[] v0) {
""" + rows(4) + """		return this;
	}

	public void eoMove(Vector3f v0) {
		float v1 = v0.x(), v2 = v0.y(), v3 = v0.z();
		v0.set(this.m00 * v1 + this.m01 * v2 + this.m02 * v3 + this.m03, this.m10 * v1 + this.m11 * v2 + this.m12 * v3 + this.m13, this.m20 * v1 + this.m21 * v2 + this.m22 * v3 + this.m23);
	}

	public void setIdentity() {
"""))
edit("com/mojang/math/Matrix3f", ("	public void setIdentity() {\n", "	/** The turn in such a one of 4 by 4. */\n	public Matrix3f eoSet(float[] v0) {\n" + rows(3) + "		return this;\n	}\n\n	public void setIdentity() {\n"))
f = OURS / "eaglercraftonline/emotes/Dancer.java"
s = re.sub(r"\.pos\.([xyz])\b", r".pos.\1()", f.read_text())
f.write_text(re.sub(r"\bP\.([xyz])\b", r"P.\1()", s))
ours("eaglercraftonline/emotes/Dancer",
     ("p.last().pose().mul(TURN.set(M));", "p.last().pose().multiply(TURN.eoSet(M));"), ("p.last().normal().mul(NORMAL.set(TURN));", "p.last().normal().mul(NORMAL.eoSet(M));"),
     ("		P.set(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx).mul(pose.last().normal());\n		float l = P.lengthSquared();\n", "		P.set(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx);\n		P.transform(pose.last().normal());\n		float l = P.x() * P.x() + P.y() * P.y() + P.z() * P.z();\n"),
     ("R[AT[i] + 2] * 0.0625F).mulPosition(pose.last().pose());\n", "R[AT[i] + 2] * 0.0625F);\n			pose.last().pose().eoMove(P);\n"))
ours("eaglercraftonline/emotes/Emotes", ("mc.isSingleplayer()", "mc.hasSingleplayerServer() && !eaglercraftonline.RealmHost.isHosting()"))
ours("eaglercraftonline/emotes/Picture", ("p.last().pose().scale(1.0F, 1.0F, -1.0F);", "p.last().pose().multiply(com.mojang.math.Matrix4f.createScaleMatrix(1.0F, 1.0F, -1.0F));"))
ours("net/minecraft/client/gui/GuiGraphics", ("sprite.atlasLocation()", "sprite.atlas().location()"))
ours("eaglercraftonline/voice/VoiceButton", ("b -> Minecraft.getInstance().setScreen(new VoiceScreen(back)), DEFAULT_NARRATION);\n		this.setTooltip(Tooltip.create(this.getMessage()));\n",
     "b -> Minecraft.getInstance().setScreen(new VoiceScreen(back)), (b, pose, mouseX, mouseY) -> back.renderTooltip(pose, NAME, mouseX, mouseY));\n"),
     ("	public VoiceButton(", "	private static final Component NAME = Component.literal(\"Voice Chat\");\n\n	public VoiceButton("), ("import net.minecraft.client.gui.components.Tooltip;\n", ""))
for f in OURS.rglob("*.java"):
    s = t = f.read_text()
    s = re.sub(r"import org\.joml\.(Matrix[34]f|Vector3f);", r"import com.mojang.math.\1;", s).replace(", DEFAULT_NARRATION)", ")")
    s = s.replace("import com.mojang.math.Axis;", "import com.mojang.math.Vector3f;")
    s = re.sub(r"\bAxis\.([XYZ]P)\b", r"Vector3f.\1", s)
    s = re.sub(r"\bRenderable\b", "Widget", s) if "components.Renderable;" in s else s
    if s != t:
        f.write_text(s)
ours("eaglercraftonline/mods/ModsScreen", ("	ModsScreen(Screen back, Mod m) {\n", """	/** The button in the pause menu. */
	public static net.minecraft.client.gui.components.Button button(Screen back, int x, int y) {
		return net.minecraft.client.gui.components.Button.builder(Component.literal("Client Mods"), b -> net.minecraft.client.Minecraft.getInstance().setScreen(new ModsScreen(back))).bounds(x, y, 204, 20).build();
	}

	ModsScreen(Screen back, Mod m) {
"""))

# --- the game's own files come from the page's asset map (AssetMapPack in this version's overlay)
AMP = "net.minecraft.server.packs.AssetMapPack"
ACTIVE = "		if (" + HOSTED + "EaglerHosted.isActive()) {\n"
edit("net/minecraft/server/packs/VanillaPackResources",
     ("ROOT_DIR_BY_TYPE = Util.make(() -> {", "ROOT_DIR_BY_TYPE = " + HOSTED + "EaglerHosted.isActive() ? Map.of() : Util.make(() -> {"),
     ("	public Collection<ResourceLocation> getResources(PackType v0, String v1, String v2, Predicate<ResourceLocation> v3) {\n",
      "	public Collection<ResourceLocation> getResources(PackType v0, String v1, String v2, Predicate<ResourceLocation> v3) {\n" + ACTIVE + "			return AssetMapPack.list(v0, v1, v2, v3);\n		}\n\n"),
     ("	protected InputStream getResourceAsStream(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n",
      "	protected InputStream getResourceAsStream(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n" + ACTIVE + "			return AssetMapPack.open(v2);\n		}\n\n"),
     ("		return VanillaPackResources.class.getResourceAsStream(\"/\" + v0);", "		return " + HOSTED + "EaglerHosted.isActive() ? AssetMapPack.open(v0) : VanillaPackResources.class.getResourceAsStream(\"/\" + v0);"),
     ("	public boolean hasResource(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n",
      "	public boolean hasResource(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n" + ACTIVE + "			return AssetMapPack.has(v2);\n		}\n\n"))
edit("net/minecraft/client/main/GameConfig",  # no folder with downloaded sounds: they are in the asset map too
     ("		public AssetIndex getAssetIndex() {\n", "		public AssetIndex getAssetIndex() {\n			if (" + HOSTED + "EaglerHosted.isActive()) {\n				return new AssetIndex() {\n				};\n			}\n\n"))

# --- TeaVM fails on a folder that is already there (1.19.3 has one method for it)
edit("net/minecraft/FileUtil",
     ("public class FileUtil {\n", "public class FileUtil {\n	public static void createDirectoriesSafe(Path v0) throws IOException {\n		if (!Files.isDirectory(v0)) {\n			Files.createDirectories(v0);\n		}\n	}\n\n"))
for name in ("net/minecraft/util/DirectoryLock", "net/minecraft/world/level/chunk/storage/RegionFileStorage", "net/minecraft/world/level/storage/LevelStorageSource", "net/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager",
             "net/minecraft/client/gui/screens/worldselection/EditWorldScreen", "net/minecraft/client/gui/screens/worldselection/CreateWorldScreen"):
    f = R / (name + ".java")
    s, n = re.subn(r"\bFiles\.createDirectories\((?:Files\.exists\((\w+)\) \? \1\.toRealPath\(\) : )?([\w.]+)\);", r"net.minecraft.FileUtil.createDirectoriesSafe(\2);", f.read_text())
    if not n:
        sys.exit(name + ": makes no folders")
    f.write_text(s)

# --- packs in .zip files, imported by the player or asked for by a server
f = R / "net/minecraft/server/packs/FilePackResources.java"
s = f.read_text()
for a, b in (("import java.util.zip.ZipEntry;\nimport java.util.zip.ZipFile;\n", "import eaglercraftonline.PackZip;\nimport eaglercraftonline.ZipReader;\n"),
             ("return v1.getInputStream(v2);", "return v1.open(v2);"),
             ("new ZipFile(", "new PackZip("), ("ZipEntry", "ZipReader.Entry"), ("Enumeration<? extends ZipReader.Entry>", "Enumeration<ZipReader.Entry>")):
    if a not in s:
        sys.exit("FilePackResources: " + a)
    s = s.replace(a, b)
f.write_text(re.sub(r"\bZipFile\b", "PackZip", s))

# --- pause menu: no links to Mojang's pages, the rows below move up
f = R / "net/minecraft/client/gui/screens/PauseScreen.java"
s = f.read_text()
a, b = s.index("		String v2 = SharedConstants.getCurrentVersion().isStable() ?"), s.index("		v3.active = !SharedConstants.getCurrentVersion()")
b = s.index("\n", b) + 1
f.write_text(pause_rows(s, (a, b)))

# --- textures that nothing in this world shows don't have to move
edit("net/minecraft/client/renderer/texture/TextureAtlasSprite",
     ("			} else if (this.interpolationData != null) {", "			} else if (this.interpolationData != null && this.eoSeen()) {"),
     ("		int getFrameX(int vw0) {\n", "		private boolean eoSeen() {\n			return TextureAtlasSprite.this.eoWorld == " + HOSTED + "EaglerHosted.world;\n		}\n\n		int getFrameX(int vw0) {\n"))

# --- chat keys: this page has none of Mojang's keys to check them with. An unknown key counts as no key.
edit("net/minecraft/client/multiplayer/PlayerInfo",
     ("			if (v4 != null) {\n				v3 = ProfilePublicKey.createValidated(", "			if (v4 != null && v1 != null) {\n				v3 = ProfilePublicKey.createValidated("),
     ("SignedMessageValidator.create(v3, v2)", "SignedMessageValidator.create(v3, v2 && v1 != null)"))
edit("net/minecraft/server/network/ServerLoginPacketListenerImpl",
     ("		if (v0 == null) {\n			if (v3) {\n", "		if (v2 == null) {\n			return null;\n		} else if (v0 == null) {\n			if (v3) {\n"))

# --- the server's preview of what somebody is writing, not before a guest has logged in
edit(LISTENER, ("		if (this.handlesPreviewRequests()) {\n", "		if (this.handlesPreviewRequests() && !eaglercraftonline.RealmGuard.blocked(this.player)) {\n"))

# --- strongholds: Minecraft searches a place for all 128 of them whenever a world opens, a third of the whole time here.
# They lie in rings around the middle of the world. A ring is only searched when somebody gets near it. Each search uses the
# random numbers after the one before, so they are always made in the same order and end up in the same places as in Java.
CG = "net/minecraft/world/level/chunk/ChunkGenerator"
f = R / (CG + ".java")
s = f.read_text()
a, b = s.index("	private CompletableFuture<List<ChunkPos>> generateRingPositions("), s.index("	protected abstract Codec<? extends ChunkGenerator> codec();")
s = s[:a] + """	private ChunkGenerator.EoRings generateRingPositions(Holder<StructureSet> v0, RandomState v1, ConcentricRingsStructurePlacement v2) {
		return new ChunkGenerator.EoRings(this, v1, v2);
	}

	/** The strongholds of a world, made ring by ring. */
	private static final class EoRings {
		private final ChunkGenerator generator;
		private final RandomState state;
		private final HolderSet<Biome> biomes;
		private final RandomSource random = RandomSource.create();
		private final int distance;
		private final int count;
		private final List<ChunkPos> done = new ArrayList<>();
		private int inRing;
		private int ring;
		private int made;
		private double angle;

		EoRings(ChunkGenerator v0, RandomState v1, ConcentricRingsStructurePlacement v2) {
			this.generator = v0;
			this.state = v1;
			this.biomes = v2.preferredBiomes();
			this.distance = v2.distance();
			this.count = v2.count();
			this.inRing = v2.spread();
			this.random.setSeed(v0 instanceof FlatLevelSource ? 0L : v1.legacyLevelSeed());
			this.angle = this.random.nextDouble() * Math.PI * 2.0;
		}

		/** No stronghold that isn't made yet can be closer to the middle than this, in chunks. A biome search moves one by at most 8 along x and z. */
		private double nextFrom() {
			return this.done.size() >= this.count ? Double.MAX_VALUE : 4 * this.distance + this.distance * this.ring * 6 - this.distance * 1.25 - 13.0;
		}

		private void make() {
			double v14 = 4 * this.distance + this.distance * this.ring * 6 + (this.random.nextDouble() - 0.5) * (this.distance * 2.5);
			int v15 = (int)Math.round(Math.cos(this.angle) * v14);
			int v16 = (int)Math.round(Math.sin(this.angle) * v14);
			Pair<BlockPos, Holder<Biome>> v17 = this.generator.biomeSource
				.findBiomeHorizontal(SectionPos.sectionToBlockCoord(v15, 8), 0, SectionPos.sectionToBlockCoord(v16, 8), 112, this.biomes::contains, this.random, this.state.sampler());
			if (v17 != null) {
				v15 = SectionPos.blockToSectionCoord(v17.getFirst().getX());
				v16 = SectionPos.blockToSectionCoord(v17.getFirst().getZ());
			}

			int v13 = this.done.size();
			this.done.add(new ChunkPos(v15, v16));
			this.angle += (Math.PI * 2) / this.inRing;
			if (++this.made == this.inRing) {
				this.ring++;
				this.made = 0;
				this.inRing += 2 * this.inRing / (this.ring + 1);
				this.inRing = Math.min(this.inRing, this.count - v13);
				this.angle += this.random.nextDouble() * Math.PI * 2.0;
			}
		}

		synchronized List<ChunkPos> all() {
			while (this.done.size() < this.count) {
				this.make();
			}

			return List.copyOf(this.done);
		}

		synchronized boolean isOne(int x, int z) {
			double from = Math.hypot(x, z);
			while (this.nextFrom() <= from) {
				this.make();
			}

			return this.done.contains(new ChunkPos(x, z));
		}

		/** Every one that can be the nearest. */
		synchronized List<ChunkPos> near(double x, double z) {
			double from = Math.hypot(x, z), nearest = Double.MAX_VALUE;
			for (ChunkPos p : this.done) {
				nearest = Math.min(nearest, Math.hypot(p.x - x, p.z - z));
			}

			while (this.nextFrom() - from <= nearest) {
				this.make();
				ChunkPos p = this.done.get(this.done.size() - 1);
				nearest = Math.min(nearest, Math.hypot(p.x - x, p.z - z));
			}

			return List.copyOf(this.done);
		}
	}

	/** Is there one exactly in this chunk? */
	public boolean eoIsRing(ConcentricRingsStructurePlacement v0, RandomState v1, int x, int z) {
		this.ensureStructuresGenerated(v1);
		ChunkGenerator.EoRings v2 = this.ringPositions.get(v0);
		return v2 != null && v2.isOne(x, z);
	}

	private List<ChunkPos> eoNearest(ConcentricRingsStructurePlacement v0, RandomState v1, BlockPos from) {
		this.ensureStructuresGenerated(v1);
		ChunkGenerator.EoRings v2 = this.ringPositions.get(v0);
		return v2 == null ? null : v2.near(from.getX() / 16.0, from.getZ() / 16.0);
	}

""" + s[b:]
for a, b in (("Map<ConcentricRingsStructurePlacement, CompletableFuture<List<ChunkPos>>> ringPositions", "Map<ConcentricRingsStructurePlacement, ChunkGenerator.EoRings> ringPositions"),
             ("		CompletableFuture<List<ChunkPos>> v2 = this.ringPositions.get(v0);\n		return v2 != null ? v2.join() : null;", "		ChunkGenerator.EoRings v2 = this.ringPositions.get(v0);\n		return v2 != null ? v2.all() : null;")):
    if s.count(a) != 1:
        sys.exit("ChunkGenerator: " + a)
    s = s.replace(a, b)
f.write_text(s)

# --- buttons are made with a builder since 1.19.3, and their place has methods
edit("net/minecraft/client/gui/components/Button",
     ("	public interface OnPress {\n", """	public static Button.Builder builder(Component text, Button.OnPress press) {
		return new Button.Builder(text, press);
	}

	/** Ours, like the one of 1.19.3. */
	public static final class Builder {
		private final Component text;
		private final Button.OnPress press;
		private int x, y, width = 150, height = 20;

		Builder(Component text, Button.OnPress press) {
			this.text = text;
			this.press = press;
		}

		public Button.Builder bounds(int x, int y, int width, int height) {
			this.x = x;
			this.y = y;
			this.width = width;
			this.height = height;
			return this;
		}

		public Button build() {
			return new Button(this.x, this.y, this.width, this.height, this.text, this.press);
		}
	}

	public interface OnPress {
"""))
edit("net/minecraft/client/gui/components/AbstractWidget",
     ("	public int getHeight() {\n", """	public int getX() {
		return this.x;
	}

	public void setX(int v0) {
		this.x = v0;
	}

	public int getY() {
		return this.y;
	}

	public void setY(int v0) {
		this.y = v0;
	}

	public void setPosition(int v0, int v1) {
		this.x = v0;
		this.y = v1;
	}

	public int getHeight() {
"""))

edit(MC, ("		CompletableFuture<Optional<ProfilePublicKey.Data>> v4 = this.profileKeyPairManager.preparePublicKey();\n		this.clearLevel();\n",
          "		boolean eoNew = !java.nio.file.Files.exists(v1.getLevelPath(net.minecraft.world.level.storage.LevelResource.LEVEL_DATA_FILE));\n		CompletableFuture<Optional<ProfilePublicKey.Data>> v4 = this.profileKeyPairManager.preparePublicKey();\n		this.clearLevel();\n"))

edit(MC, ("	public double getGpuUtilization() {\n", "	public int getFps() {\n		return fps;\n	}\n\n	public double getGpuUtilization() {\n"))

# --- our own files: older names
for f in OURS.rglob("*.java"):
    s = t = f.read_text()
    s = re.sub(r"\bprotected void updateWidgetNarration\(", "public void updateNarration(", s)
    s = s.replace("import net.minecraft.core.registries.BuiltInRegistries;", "import net.minecraft.core.Registry;").replace("BuiltInRegistries.", "Registry.").replace("getListedOnlinePlayers()", "getOnlinePlayers()")
    if s.count("import net.minecraft.core.Registry;") > 1:
        s = s.replace("import net.minecraft.core.Registry;\n", "", 1)
    if s != t:
        f.write_text(s)
ours("eaglercraftonline/PackZip",
     ("	public IoSupplier<InputStream> open(ZipReader.Entry e) {\n		return () -> new ByteArrayInputStream(this.reader.read(e));", "	public InputStream open(ZipReader.Entry e) throws IOException {\n		return new ByteArrayInputStream(this.reader.read(e));"),
     ("import net.minecraft.server.packs.resources.IoSupplier;\n", ""))
ours("com/mojang/blaze3d/platform/MacosUtil", ("IoSupplier<InputStream> icon", "InputStream icon"), ("import net.minecraft.server.packs.resources.IoSupplier;\n", ""))
ours("eaglercraftonline/JavaSkinScreen",
     ('		box.setHint(Component.literal("Java username"));\n', '		box.setSuggestion(this.name.isEmpty() ? "Java username" : null);\n'),
     ("		box.setResponder(s -> this.name = s);\n", '		box.setResponder(s -> {\n			this.name = s;\n			box.setSuggestion(s.isEmpty() ? "Java username" : null);\n		});\n'))
ours("eaglercraftonline/RealmHost", ('if (mc.getConnection() != null) mc.getConnection().sendCommand("realm " + cmd);', 'if (mc.player != null) mc.player.commandUnsigned("realm " + cmd);'))
ours("eaglercraftonline/ChromiumTag",
     ("	/** A chat line without a signature:", "	public static Component chat(Component c, net.minecraft.client.multiplayer.PlayerInfo sender) {\n		return chat(c, sender == null ? null : sender.getProfile());\n	}\n\n	/** A chat line without a signature:"))
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget", ("new Matrix4f().scaling(1.0F, 1.0F, -1.0F)", "Matrix4f.createScaleMatrix(1.0F, 1.0F, -1.0F)"))
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost.java"
s = f.read_text()
a, b = s.index("		PackRepository packs = ServerPacksSource.createPackRepository(access);"), s.index("		Services services = Services.create(")
s = s[:a] + """		PackRepository packs = new PackRepository(net.minecraft.server.packs.PackType.SERVER_DATA, new ServerPacksSource(),
			new net.minecraft.server.packs.repository.FolderRepositorySource(access.getLevelPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).toFile(), net.minecraft.server.packs.repository.PackSource.WORLD));
		WorldLoader.InitConfig config = new WorldLoader.InitConfig(new WorldLoader.PackConfig(packs, access.getDataPacks(), safeMode), Commands.CommandSelection.INTEGRATED, 2);
		WorldStem stem = Util.<WorldStem>blockUntilDone(main -> WorldStem.load(config, (files, dataPacks) -> {
			net.minecraft.core.RegistryAccess.Writable registries = net.minecraft.core.RegistryAccess.builtinCopy();
			net.minecraft.world.level.storage.WorldData d = access.getDataTag(net.minecraft.resources.RegistryOps.createAndLoad(net.minecraft.nbt.NbtOps.INSTANCE, registries, files), dataPacks, registries.allElementsLifecycle());
			if (d == null) {
				throw new IllegalStateException("Failed to load world");
			}

			return com.mojang.datafixers.util.Pair.of(d, registries.freeze());
		}, Util.backgroundExecutor(), main)).get();
""" + s[b:]
s = s.replace("import net.minecraft.core.registries.Registries;\n", "").replace("import net.minecraft.world.level.dimension.LevelStem;\n", "")
f.write_text(s)

# --- our own files, where they say which version this is
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.19.3", "1.19.2"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.19.3"', '"made_in_1.19.2"'))

# --- no icon files in the page
edit("net/minecraft/client/Minecraft",
     ('\t\t\t\tInputStream v9 = this.getClientPackSource().getVanillaPack().getResource(PackType.CLIENT_RESOURCES, new ResourceLocation("icons/icon_16x16.png"));\n\t\t\t\tInputStream v10 = this.getClientPackSource().getVanillaPack().getResource(PackType.CLIENT_RESOURCES, new ResourceLocation("icons/icon_32x32.png"));\n\t\t\t\tthis.window.setIcon(v9, v10);\n', ""))

# --- four of these wait at the same time for their pictures. In the game's own pool of four nobody would be left to load them.
f = R / "net/minecraft/client/renderer/texture/TextureAtlas.java"
s = f.read_text()
if s.count("Util.backgroundExecutor()") != 2:
    sys.exit("TextureAtlas: other places")
s = s.replace("Util.backgroundExecutor()", "EO_PICTURES")
a = "	private static final Logger LOGGER = "
if s.count(a) != 1:
    sys.exit("TextureAtlas: LOGGER")
s = s.replace(a, "	private static final java.util.concurrent.Executor EO_PICTURES = new net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor(\"Pictures\", 2);\n" + a)
f.write_text(s)

# --- the game has only two default skins here. The other seven came with 1.19.3 and were pink. Alex has thin arms in the
# game's file: they are made wide when the picture is read, and everybody without a skin has the big arms too.
f = OURS / "net/lax1dude/eaglercraft/v1_8/profile/DefaultSkins.java"
s = f.read_text()
a, b = s.index("	STEVE(0"), s.index("	/** What can be picked. */")
s = s[:a] + """	STEVE(0, "Steve", "steve"),
	ALEX(1, "Alex", "alex");

""" + s[b:]
for x, y in (('"textures/entity/player/" + file', '"textures/entity/" + file'), ("1.20.4's own nine", "this version's own two"), ("	/** By number. There were two of each once, for both arm sizes: both numbers are the same skin now. */\n", "	/** By number. */\n"),
             ("new DefaultSkins[shown.length * 2]", "shown"), ("	static {\n		for (int i = 0; i < defaultSkinsMap.length; ++i) defaultSkinsMap[i] = shown[i >> 1];\n	}\n\n", "")):
    if s.count(x) != 1:
        sys.exit("DefaultSkins: " + x)
    s = s.replace(x, y)
f.write_text(s)
ours("net/lax1dude/eaglercraft/v1_8/profile/CustomSkin", ("	public void delete() {\n", """	/** One of the game's own skins for thin arms becomes one for the big arms. */
	public static void wide(NativeImage img) {
		if(img.getWidth() != 64 || img.getHeight() != 64) return;
		int[] px = new int[4096];
		for(int i = 0; i < 4096; ++i) px[i] = img.getPixelRGBA(i & 63, i >> 6);
		if(!SkinConverter.isSlim(px)) return;
		SkinConverter.bigArms(px);
		for(int i = 0; i < 4096; ++i) img.setPixelRGBA(i & 63, i >> 6, px[i]);
	}

	public void delete() {
"""))
edit("net/minecraft/client/renderer/texture/SimpleTexture",
     ("					vw4 = NativeImage.read(vw3);\n				}\n", "					vw4 = NativeImage.read(vw3);\n				}\n\n				if (vw1.getPath().equals(\"textures/entity/alex.png\")) {\n					net.lax1dude.eaglercraft.v1_8.profile.CustomSkin.wide(vw4);\n				}\n"))
edit("net/minecraft/client/resources/DefaultPlayerSkin", ('return isAlexDefault(v0) ? "slim" : "default";', 'return "default";'))

edit("net/minecraft/client/gui/screens/OnlineOptionsScreen", ("new OptionInstance[]{v1.realmsNotifications(), v1.allowServerListing()}", "new OptionInstance[]{v1.allowServerListing()}"))  # no notifications from Mojang's Realms

# --- nobody here has a chat key from Mojang, so that isn't an error
edit("net/minecraft/client/multiplayer/ProfileKeyPairManager",
     ('LOGGER.error("Failed to retrieve profile key pair", (Throwable)var3);', 'LOGGER.debug("No profile key pair");'))

finish()
