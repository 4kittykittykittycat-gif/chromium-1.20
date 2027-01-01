#!/usr/bin/env python3
"""1.21.10: all edits of 1.21.11 (edits_12111.py), except where the game is still like 1.21.8. Those are here.

Usage: python3 -I scripts/edits_12110.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

VERSION = Path(__file__).stem.split("_")[1].replace("121", "1.21.", 1)
MC = "net/minecraft/client/Minecraft"
EH = "net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted"
SERVER = "net/minecraft/client/server/IntegratedServer"
SCREENS = "net/minecraft/client/gui/screens/"
LIST = SCREENS + "multiplayer/ServerSelectionList"
SPRITE = "net/minecraft/client/renderer/texture/SpriteContents"
begin()


def gone(name, *starts):
    for start in starts:
        other(name, start, None)


def once(name, pattern, new, times=1):
    """A change to a place whose variables have other numbers in each version."""
    f = R / (name + ".java")
    s, n = re.subn(pattern, new, f.read_text())
    if n != times:
        FAILED.append(f"once {name}: {n} places instead of {times}: {pattern[:120]}")
    f.write_text(s)


# --- two classes are still where they were before 1.21.11. Its script looks for them in the new place
MOVED = [name for name in ("Util", "FileUtil") if (R / f"net/minecraft/{name}.java").exists()]
for name in MOVED:
    (R / f"net/minecraft/{name}.java").rename(R / f"net/minecraft/util/{name}.java")

MODELS = ("PlayerModel", "PlayerCapeModel", "PlayerEarsModel")
(R / "net/minecraft/client/model/player").mkdir(exist_ok=True)
for name in MODELS:
    (R / f"net/minecraft/client/model/{name}.java").rename(R / f"net/minecraft/client/model/player/{name}.java")

other("net/minecraft/client/player/LocalPlayer", "		if (this.connection.hasClientLoaded()) {\n", swap(("this.connection.hasClientLoaded()", "this.hasClientLoaded()")))
gone(SERVER, "		return this.minecraft.options.useNativeTransport();\n", "			this.latestTicksGizmos = ")
gone(SCREENS + "inventory/InventoryScreen", "		EntityRenderState v3 = ")
other("net/minecraft/network/Connection", "	public static ChannelFuture connect(", swap(("EventLoopGroupHolder v1", "boolean v1")))
other("net/minecraft/client/multiplayer/ServerStatusPinger", "	void pingLegacyServer(", swap((", EventLoopGroupHolder v3)", ")")))

# --- textures that move are still sent one by one, as before 1.21.11
gone(SPRITE, "		private boolean isDirty = true;\n", "			this.isDirty = false;\n", "			return this.animationInfo.interpolateFrames")
gone("net/minecraft/client/renderer/texture/TextureAtlas", "					if (v11 != null) {\n")
gone("com/mojang/blaze3d/vertex/VertexConsumer", "		Vector3fc v9 = ")
gone("net/minecraft/client/renderer/block/LiquidBlockRenderer", "		TextureAtlasSprite v7 = ")

# --- the server list
other(LIST, "	public class OnlineServerEntry extends", swap((" implements SelectableEntry {", " {")))
gone(LIST, "				} else if (vw4 < ")

# --- no presets for the graphics yet
gone("net/minecraft/client/Options", "		GraphicsPreset.FANCY,", "		Codec.doubleRange(0.0, 2.0),")
skip('f = R / "net/minecraft/client/GraphicsPreset.java"')

# --- frames
other(MC, "			this.window.updateDisplay(this.tracyFrameCapture);\n", lambda o, n: (o.replace("\t\t\t", "\t\t"), n.replace("\t\t\t", "\t\t")))
gone(MC, "			if (v12 < 260) {\n")
other(MC, "			&& !this.singleplayerServer.isPublished();\n", lambda o, n: ("			&& !this.singleplayerServer.isPublished();\n", "			&& !eaglercraftonline.RealmHost.isHosting(); // a menu must not freeze the guests\n"))

# --- lines get their width in another way before 1.21.11
skip('f = R / "com/mojang/blaze3d/vertex/DefaultVertexFormat.java"')
skip('words("net/minecraft/server/level/ServerChunkCache"', 'words("net/minecraft/util/Util"')

skip('edit("net/minecraft/client/model/player/PlayerModel"')
# the list of keys is written as it was before
other("net/minecraft/client/Options", "	public final KeyMapping[] keyMappings = Stream.of(", swap(("Stream.of(", "ArrayUtils.addAll(")))
other("net/minecraft/client/Options", "				this.keyQuickActions,", lambda o, n: ("			this.keyQuickActions\n", "			this.keyQuickActions,\n			this.keyVoice,\n			this.keyTalk\n"))
# --- chunks in Rust: places are "DynamicTransforms" as before 1.21.11, pictures have no sampler of their own, and there is one layer more
VIEW = "net/minecraft/client/renderer/LevelRenderer"
other(VIEW, "		v1.push(\"populateSectionsToCompile\");\n", swap(("v0.position()", "v0.getPosition()")))
other(VIEW, "	private ChunkSectionsToRender prepareChunkRenders(", lambda o, n: (o, o + "		if (eaglercraftonline.Terrain.ready()) {\n			return new ChunkSectionsToRender(new EnumMap<>(ChunkSectionLayer.class), 0, eaglercraftonline.Terrain.places(v0, v1, v2, v3));\n		}\n\n"))
other("net/minecraft/client/renderer/chunk/ChunkSectionsToRender", "			for (ChunkSectionLayer v10 : v5) {\n", lambda o, n: ("			for (ChunkSectionLayer v9 : v4) {\n", """			for (ChunkSectionLayer v9 : v4) {
				if (eaglercraftonline.Terrain.ready()) {
					v8.setPipeline(v6 ? RenderPipelines.WIREFRAME : v9.pipeline());
					v8.bindSampler("Sampler0", v9.textureView());
					eaglercraftonline.Terrain.draw(v8, v9, this.dynamicTransforms);
					continue;
				}

"""))
# --- client mods and emotes: lines, hitboxes, the shine and the sky's time are still as in 1.21.8
MODS, EMOTES = "eaglercraftonline.mods.Mods.", "eaglercraftonline.emotes."
for last in ("keyTalk", "keyMods", "keyFreelook"):
    other("net/minecraft/client/Options", f"				this.{last},\n", lambda o, n: tuple(x.replace("				", "			")[:-2] + "\n" for x in (o, n)))
other("net/minecraft/client/renderer/LightTexture", "float v19 = this.minecraft", swap(("float v19", "float v24")))
LEVEL = "net/minecraft/client/multiplayer/ClientLevel"
other(LEVEL, "		DimensionType.CardinalLightType v2", swap(("DimensionType.CardinalLightType v2 = this.dimensionType().cardinalLightType();", "boolean v2 = this.effects().constantAmbientLight();")))
other(LEVEL, "	@Override\n	public float getShade(", lambda o, n: (o, f"""	@Override
	public float getTimeOfDay(float v0) {{
		long v1 = {MODS}SKY.time();
		return v1 < 0L ? super.getTimeOfDay(v0) : this.dimensionType().timeOfDay(v1);
	}}

""" + n.replace("this.canHaveWeather()", "this.dimensionType().hasSkyLight() && !this.dimensionType().hasCeiling()")))
other("net/minecraft/client/renderer/entity/player/PlayerRenderer", "		v1.skin = v0.getSkin();", swap(("HandItemState", "HandItem")))
other(VIEW, "				int v8 = v4.highContrast()", lambda o, n: (
    "				VertexConsumer v7 = v0.getBuffer(RenderType.lines());\n				int v8 = v4.highContrast() ?", f"				VertexConsumer v7 = v0.getBuffer({MODS}OUTLINE.line());\n				int v8 = {MODS}OUTLINE.isOn() ? {MODS}OUTLINE.argb() : v4.highContrast() ?"))
gone(VIEW, "		this.debugRenderer.emitGizmos(")
skip("edit(TYPE,", 'edit("net/minecraft/world/attribute/EnvironmentAttributeSystem"', 'edit("net/minecraft/client/renderer/debug/EntityHitboxDebugRenderer"')
other("net/minecraft/client/renderer/ItemInHandRenderer", "			float v3 = v0.getItemSwapScale(1.0F);\n", swap(("getItemSwapScale", "getAttackStrengthScale")))
other("net/minecraft/client/renderer/entity/layers/Deadmau5EarsLayer", "			v1.submitModel(", swap(("RenderTypes.", "RenderType.")))
other("net/minecraft/client/gui/GuiGraphics", "	final GuiRenderState", lambda o, n: ("	private " + o[1:], n))
gone("ours eaglercraftonline/mods/game/Outline", "	public RenderType line() {", "import net.minecraft.client.renderer.RenderType;")
base("1.21.11")
for name in MODELS:
    (R / f"net/minecraft/client/model/player/{name}.java").rename(R / f"net/minecraft/client/model/{name}.java")
(R / "net/minecraft/client/model/player").rmdir()
edit("net/minecraft/client/renderer/RenderType",
     ("		@Override\n		public void draw(MeshData vw0) {\n", '		/** The shine on enchanted things. 1: on items, 2: on armor, 0: something else. */\n		private final int eoGlint = !this.name.contains("glint") ? 0 : this.name.startsWith("armor") ? 2 : 1;\n\n		@Override\n		public void draw(MeshData vw0) {\n'),
     ("					new Vector4f(1.0F, 1.0F, 1.0F, 1.0F),\n", "					this.eoGlint == 0 ? new Vector4f(1.0F, 1.0F, 1.0F, 1.0F) : eaglercraftonline.mods.game.Glint.color(this.eoGlint == 2),\n"),
     ('vw11.bindSampler("Sampler" + vw13, vw14);', 'vw11.bindSampler("Sampler" + vw13, this.eoGlint == 0 || vw13 != 0 ? vw14 : eaglercraftonline.mods.game.Glint.picture(this.eoGlint == 2, vw14));'))
edit(VIEW, ("			v7.popPush(\"debug\");\n", f"			{MODS}HITBOXES.draw(v16, v17, v5.cameraRenderState.pos);\n			{MODS}ELYTRA_HITBOX.draw(v16, v17, v5.cameraRenderState.pos);\n			v7.popPush(\"debug\");\n"))
ours("eaglercraftonline/AirParticles", ("var a = net.minecraft.world.attribute.EnvironmentAttributes.AMBIENT_PARTICLES;\n		return l.getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).value().getAttributes().contains(a) || l.dimensionType().attributes().contains(a);",
     "return l.getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).value().getAmbientParticle().isPresent();"))
ours("eaglercraftonline/ServerPings", (", net.minecraft.server.network.EventLoopGroupHolder.remote(false));", ");"))
ours("eaglercraftonline/mods/game/Glint", ('		DynamicTexture t = new DynamicTexture(() -> "gray glint", p);\n', '		DynamicTexture t = new DynamicTexture(() -> "gray glint", p);\n		t.setFilter(true, false);\n'))
edit("net/minecraft/client/renderer/entity/EntityRenderer", ("!v1.isInvisible && !v31.showOnlyReducedInfo()) {", f"!v1.isInvisible && !v31.showOnlyReducedInfo()\n			&& !{MODS}HITBOXES.shows(v0) && !{MODS}ELYTRA_HITBOX.shows(v0)) {{"))
f = OURS / "eaglercraftonline/mods/game/Hitboxes.java"
s = f.read_text()
s = s[:s.index("	/** The game draws all of these lines")] + """	/** All of them, after the entities. p: as the world is seen from the camera, which is at from. */
	public void draw(PoseStack p, MultiBufferSource.BufferSource to, Vec3 from) {
		if (!this.isOn() || mc.level == null) return;
		float partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		VertexConsumer v = to.getBuffer(ThickLines.of(this.wide.value));
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!this.shows(e)) continue;
			Vec3 at = e.getPosition(partialTicks).subtract(from);
			int c = this.near.on && mc.crosshairPickEntity == e ? 0xFF4040 : this.color.rgb();
			double h = e.getBbWidth() / 2.0;
			float ey = e.getEyeHeight();
			p.pushPose();
			p.translate(at.x, at.y, at.z);
			ShapeRenderer.renderLineBox(p.last(), v, -h, 0.0, -h, h, e.getBbHeight(), h, (c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F, 1.0F);
			if (this.eyes.on && e instanceof LivingEntity) ShapeRenderer.renderLineBox(p.last(), v, -h, ey - 0.01, -h, h, ey + 0.01, h, 1.0F, 0.3F, 0.3F, 1.0F);
			if (this.facing.on) {
				Vec3 l = e.getViewVector(partialTicks);
				float x = (float) l.x, y = (float) l.y, z = (float) l.z;
				v.addVertex(p.last().pose(), 0.0F, ey, 0.0F).setColor(122, 190, 255, 255).setNormal(p.last(), x, y, z);
				v.addVertex(p.last().pose(), x * 2.0F, ey + y * 2.0F, z * 2.0F).setColor(122, 190, 255, 255).setNormal(p.last(), x, y, z);
			}
			p.popPose();
		}
		to.endLastBatch();
	}
}
"""
f.write_text(s.replace("import eaglercraftonline.mods.Mod;\n", "import com.mojang.blaze3d.vertex.PoseStack;\nimport com.mojang.blaze3d.vertex.VertexConsumer;\nimport eaglercraftonline.mods.Mod;\n")
             .replace("import net.minecraft.gizmos.GizmoStyle;\nimport net.minecraft.gizmos.Gizmos;\n", "import net.minecraft.client.renderer.MultiBufferSource;\nimport net.minecraft.client.renderer.ShapeRenderer;\nimport net.minecraft.client.renderer.ThickLines;\n")
             .replace("import net.minecraft.world.phys.AABB;\n", ""))
ours("eaglercraftonline/mods/hud/Coordinates", ("k.identifier()", "k.location()"))
for f in [*(OURS / "eaglercraftonline/mods").rglob("*.java"), *(OURS / "eaglercraftonline/emotes").glob("*.java")]:
    s = f.read_text().replace("renderContents(", "renderWidget(").replace("net.minecraft.client.model.player.", "net.minecraft.client.model.")
    f.write_text(s.replace("net.minecraft.client.renderer.rendertype.RenderTypes", "net.minecraft.client.renderer.RenderType").replace("RenderTypes.", "RenderType."))
T = "eaglercraftonline/Terrain"
rename(T, ("getMainCamera().position()", "getMainCamera().getPosition()"), ("t == ChunkSectionLayer.SOLID ? 0", "t == ChunkSectionLayer.SOLID ? 0 : t == ChunkSectionLayer.CUTOUT_MIPPED ? 1"), ("i == 1 ? null", "i == 1 ? ChunkSectionLayer.CUTOUT_MIPPED"),
       ('lend("ChunkSection"', 'lend("DynamicTransforms"'), ("double z, int width, int height) {\n", "double z) {\n		org.joml.Vector4f color = new org.joml.Vector4f(1.0F, 1.0F, 1.0F, 1.0F);\n		org.joml.Matrix4f texture = new org.joml.Matrix4f();\n"),
       ("			while (step(0.0, 0.0, 0.0)) { // blocks count from the world's middle, the shader takes the camera away\n", "			while (step(x, y, z)) {\n"),
       ("ChunkSectionInfo(view, (int) where(0), (int) where(1), (int) where(2), 1.0F, width, height)", "Transform(view, color, new org.joml.Vector3f((float) where(0), (float) where(1), (float) where(2)), texture, 1.0F)"),
       ("DynamicUniforms.ChunkSectionInfo", "DynamicUniforms.Transform"), ("writeChunkSections(", "writeTransforms("))
T = "eaglercraftonline/TerrainTables"
ours(T, ("		f32(0.0F); // water's picture isn't drawn smaller any more\n", "		f32(s.uvShrinkRatio());\n"))
f = OURS / (T + ".java")
s = f.read_text()
a = s.index("				for (int c = 0; c < 4; ++c) { // position, color")
b = s.index("\n				}\n", a) + 7
f.write_text(s[:a] + "				int[] v = q.vertices();\n				for (int c = 0; c < 4; ++c) for (int j = 0; j < 6; ++j) u32(v[c * 8 + j]); // position, color, place in the texture\n" + s[b:])

for name in MOVED:
    (R / f"net/minecraft/util/{name}.java").rename(R / f"net/minecraft/{name}.java")
once("net/minecraft/Util", r"\(Enum\[\]\)v0\.getEnumConstants\(\)", "v0.getEnumConstants()")
once(MC, r"\t\tif \((v\d+) < 260\) \{\n\t\t\tRenderSystem\.limitDisplayFPS\(\1\);\n\t\t\}\n", r"\t\t" + EH + r".fpsLimit = \1 < 260 ? \1 : 0;\n")
once(SCREENS + "inventory/InventoryScreen", r"\n(\t\t)(\w+(?:<[^\n]*>)? v\d+ = v\d+\.createRenderState\(v\d+, 1\.0F\);)\n",
     r"\n\1eaglercraftonline.ChromiumTag.picture = true;\n\1\2\n\1eaglercraftonline.ChromiumTag.picture = false;\n")
once(LIST, r"(vw\d+) < this\.screen\.getServers\(\)\.size\(\) - 1\b", r"!this.pinned && \1 < this.screen.getServers().size() - 1", 2)  # the mouse and the keyboard

# --- textures that move: only those that something shows
edit("net/minecraft/client/renderer/texture/TextureAtlasSprite",
     ("				v0.tickAndUpload(TextureAtlasSprite.this.x, TextureAtlasSprite.this.y, vw0);",
      "				boolean seen = TextureAtlasSprite.this.eoWorld == " + EH + ".world;\n				v0.tickAndUpload(seen ? TextureAtlasSprite.this.x : -1, TextureAtlasSprite.this.y, vw0);"))
edit(SPRITE,
     ("				if (vw4 != vw5) {", "				if (vw4 != vw5 && vw0 >= 0) { // below 0: not in use"),
     ("			} else if (this.interpolationData != null) {", "			} else if (this.interpolationData != null && vw0 >= 0) {"))
edit("com/mojang/blaze3d/vertex/VertexConsumer", ("		int[] v10 = v1.vertices();\n", "		v1.sprite().eoUse();\n		int[] v10 = v1.vertices();\n"))
once("net/minecraft/client/renderer/block/LiquidBlockRenderer", r"(\n\t\tTextureAtlasSprite\[\] (\w+) = [^\n]+;\n)", r"\1\n\t\tfor (TextureAtlasSprite sprite : \2) {\n\t\t\tsprite.eoUse();\n\t\t}\n\n")

# --- first settings for a weak school laptop. What a player changes is kept
edit("net/minecraft/client/Options",
     ("		GraphicsStatus.FANCY,\n		v0x -> {}", "		GraphicsStatus.FAST,\n		v0x -> {}"))
once("net/minecraft/client/Options", r"\t\tCloudStatus\.FANCY,\n", "\t\tCloudStatus.FAST,\n")
once("net/minecraft/client/Options", r"\t\t\t12,\n(\t\t\tv0x -> Minecraft)", r"\t\t\t6,\n\1")
once("net/minecraft/client/Options", r"\t\t\t12,\n(\t\t\tv0x -> \{\})", r"\t\t\t5,\n\1")

# ================ our own files

for f in OURS.rglob("*.java"):
    s = f.read_text()
    for old, new in (
            (r"\bIdentifier\b", "ResourceLocation"), (r"\bnet\.minecraft\.util\.(Util|FileUtil)\b", r"net.minecraft.\1"), (r"\bdimension\(\)\.identifier\(\)", "dimension().location()"),
            (r"import org\.jspecify\.annotations\.Nullable;", "import javax.annotation.Nullable;"), (r"\b(\w+)\.@Nullable (\w+)", r"@Nullable \1.\2")):
        s = re.sub(old, new, s)
    f.write_text(s)

ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.11"', f'"made_in_{VERSION}"'), ("net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER", "2"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.11", VERSION))
ours("net/minecraft/client/gui/components/TestView", ("net.minecraft.world.entity.vehicle.boat.AbstractBoat", "net.minecraft.world.entity.vehicle.AbstractBoat"))
ours("net/minecraft/network/syncher/EntityDataLayout", ("protocol 774", "protocol 773"))
f = OURS / "net/minecraft/network/syncher/EntityDataLayout.java"
s = f.read_text()
a, b = s.index("		COUNTS.put("), s.rindex("		COUNTS.put(")
f.write_text(s[:a] + (ROOT / "versions" / VERSION / "entity_layout.txt").read_text() + s[s.index("\n", b) + 1:])

# --- the renderer: before 1.21.11 a texture itself knows how it is read, there are no samplers of their own
G = "eaglercraftonline/gpu/"
ours(G + "WebDevice",
     ("import com.mojang.blaze3d.shaders.ShaderSource;\n", ""), ("import com.mojang.blaze3d.textures.AddressMode;\n", ""), ("import com.mojang.blaze3d.textures.FilterMode;\n", ""),
     ("import com.mojang.blaze3d.textures.GpuSampler;\n", ""), ("import java.util.OptionalDouble;\n", ""), ("import java.util.function.Supplier;\n", "import java.util.function.BiFunction;\nimport java.util.function.Supplier;\n"),
     ("source.get(key.id, key.type)", "source.apply(key.id, key.type)"))
f = OURS / (G + "WebDevice.java")
s = f.read_text().replace("ShaderSource", "BiFunction<ResourceLocation, ShaderType, String>")
a, b = s.index("	@Override\n	public GpuSampler createSampler("), s.index("	@Override\n	public GpuTexture createTexture(")
s = s[:a] + s[b:]
a = s.index("	@Override\n	public int getMaxSupportedAnisotropy() {")
b = s.index("	@Override\n", a + 10)
f.write_text(s[:a] + s[b:])
ours(G + "WebPass",
     ("import com.mojang.blaze3d.textures.GpuSampler;\n", ""), ("	record Bound(WebTextureView view, WebSampler sampler) {\n	}\n", "	record Bound(WebTextureView view) {\n		WebSampler sampler() {\n			return this.view.texture().sampler();\n		}\n	}\n"),
     ("	public void bindTexture(String name, @Nullable GpuTextureView view, @Nullable GpuSampler sampler) {\n		if (sampler == null || view == null) {\n", "	public void bindSampler(String name, @Nullable GpuTextureView view) {\n		if (view == null) {\n"),
     ("new Bound((WebTextureView)view, (WebSampler)sampler)", "new Bound((WebTextureView)view)"))
f = OURS / (G + "WebSampler.java")
f.write_text("""package eaglercraftonline.gpu;

import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.HashMap;
import java.util.Map;
import org.teavm.jso.webgl.WebGLSampler;

/** One way to read a texture. Few are needed, so they are kept. */
final class WebSampler {
	private static final Map<Integer, WebSampler> KNOWN = new HashMap<>();
	final WebGLSampler id;

	private WebSampler(GlContext gl, AddressMode u, AddressMode v, boolean minNear, boolean magNear, boolean smaller) {
		this.id = gl.createSampler();
		gl.samplerParameteri(this.id, Gl.TEXTURE_WRAP_S, Gl.of(u));
		gl.samplerParameteri(this.id, Gl.TEXTURE_WRAP_T, Gl.of(v));
		// a texture without smaller copies must not ask for them: some browsers then draw black (seen in 26.2)
		gl.samplerParameteri(this.id, Gl.TEXTURE_MIN_FILTER, smaller ? minNear ? Gl.NEAREST_MIPMAP_LINEAR : Gl.LINEAR_MIPMAP_LINEAR : minNear ? Gl.NEAREST : Gl.LINEAR);
		gl.samplerParameteri(this.id, Gl.TEXTURE_MAG_FILTER, magNear ? Gl.NEAREST : Gl.LINEAR);
	}

	/** A depth texture can't be smoothed in WebGL. */
	static WebSampler of(GlContext gl, AddressMode u, AddressMode v, FilterMode min, FilterMode mag, boolean smaller, boolean depth) {
		boolean minNear = depth || min == FilterMode.NEAREST, magNear = depth || mag == FilterMode.NEAREST;
		int key = u.ordinal() | v.ordinal() << 4 | (minNear ? 256 : 0) | (magNear ? 512 : 0) | (smaller ? 1024 : 0);
		return KNOWN.computeIfAbsent(key, k -> new WebSampler(gl, u, v, minNear, magNear, smaller));
	}
}
""")
ours(G + "WebTexture",
     ("	private int views;\n", "	private int views;\n	@Nullable\n	private WebSampler sampler;\n"),
     ("import org.teavm.jso.webgl.WebGLTexture;\n", "import javax.annotation.Nullable;\nimport org.teavm.jso.webgl.WebGLTexture;\n"),
     ("import com.mojang.blaze3d.textures.GpuTexture;\n", "import com.mojang.blaze3d.textures.AddressMode;\nimport com.mojang.blaze3d.textures.FilterMode;\nimport com.mojang.blaze3d.textures.GpuTexture;\n"),
     ("	void view(int change) {\n", """	/** How the game wants this texture to be read right now. */
	WebSampler sampler() {
		if (this.sampler == null) {
			this.sampler = WebSampler.of(this.gl, this.addressModeU, this.addressModeV, this.minFilter, this.magFilter, this.useMipmaps && this.getMipLevels() > 1, this.getFormat().hasDepthAspect());
		}
		return this.sampler;
	}

	@Override
	public void setAddressMode(AddressMode u, AddressMode v) {
		super.setAddressMode(u, v);
		this.sampler = null;
	}

	@Override
	public void setTextureFilter(FilterMode min, FilterMode mag, boolean smaller) {
		super.setTextureFilter(min, mag, smaller);
		this.sampler = null;
	}

	@Override
	public void setUseMipmaps(boolean smaller) {
		super.setUseMipmaps(smaller);
		this.sampler = null;
	}

	void view(int change) {
"""))

for name in ("WebDevice", "WebBuffer", "WebTexture", "Gl"):
    f = OURS / (G + name + ".java")
    f.write_text(re.sub(r"@Gpu(Texture|Buffer)\.Usage ", "", f.read_text()))
ours(G + "Gl", ("			case POINTS -> 0;\n", ""))
ours(G + "WebBuffer",
     ("int usage, long size, @Nullable ByteBuffer data)", "int usage, int size, @Nullable ByteBuffer data)"))
ours(G + "WebDevice", ("@Nullable Supplier<String> label, int usage, long size)", "@Nullable Supplier<String> label, int usage, int size)"), ("if (size <= 0L) {", "if (size <= 0) {"))
f = OURS / (G + "WebEncoder.java")
s = f.read_text().replace("GpuBuffer to, long offset, Runnable then", "GpuBuffer to, int offset, Runnable then").replace("import com.mojang.blaze3d.systems.GpuQuery;\n", "").replace("import java.util.OptionalLong;\n", "")
a, b = s.index("	/** Browsers don't say how long the graphics card worked. */"), s.index("	// ---- drawing\n")
f.write_text(s[:a] + s[b:])

# --- the rest of our screens
ours("com/mojang/realmsclient/client/FileUpload",
     ("	public java.util.concurrent.CompletableFuture<UploadResult> startUpload() {\n		return java.util.concurrent.CompletableFuture.completedFuture(new UploadResult(-1, \"Not available\"));\n",
      "	public UploadResult upload() {\n		return new UploadResult.Builder().withErrorMessage(\"Not available\").build();\n"))
ours("com/mojang/realmsclient/client/FileDownload",
     ("	public static java.util.OptionalLong contentLength(String url) {\n		return java.util.OptionalLong.empty();\n", "	public long contentLength(String url) {\n		return 0L;\n"))
f = OURS / "eaglercraftonline/RegionsScreen.java"
f.write_text(f.read_text().replace("protected void renderContents(", "protected void renderWidget("))
for f in sorted((OURS / "eaglercraftonline/voice").glob("*.java")):
    f.write_text(f.read_text().replace("renderContents(", "renderWidget("))
ours("eaglercraftonline/voice/VoiceButton", ("	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {\n		this.renderDefaultSprite(g);\n", "	public void renderString(GuiGraphics g, net.minecraft.client.gui.Font font, int color) {\n"))
ours("eaglercraftonline/Room", ("eye.yRot()", "eye.getYRot()"), ("eye.xRot()", "eye.getXRot()"))
# (lines that are drawn by themselves: MultiLineLabel is different in nearly every version)
ours("eaglercraftonline/WorldCrashedScreen",
     ("	private MultiLineLabel text = MultiLineLabel.EMPTY;\n", "	private java.util.List<net.minecraft.util.FormattedCharSequence> text = java.util.List.of();\n"),
     ("import net.minecraft.client.gui.components.MultiLineLabel;\n", ""),
     ("this.text = MultiLineLabel.create(this.font, Component", "this.text = this.font.split(Component"),
     ("		this.text.visitLines(net.minecraft.client.gui.TextAlignment.CENTER, this.width / 2, 60, 9, g.textRenderer());\n",
      "		int y = 60;\n		for (net.minecraft.util.FormattedCharSequence line : this.text) {\n			g.drawCenteredString(this.font, line, this.width / 2, y, 0xFFFFFFFF);\n			y += 9;\n		}\n"))
P = "net/lax1dude/eaglercraft/v1_8/profile/"

edit("net/minecraft/client/model/PlayerModel",  # moved in 1.21.11
     ("	private final boolean slim;\n", "	private final boolean slim;\n	public final eaglercraftonline.Hats.Hat eoHat;\n"),
     ("		this.slim = v1;\n", "		this.slim = v1;\n		this.eoHat = eaglercraftonline.Hats.on(this.head);\n"),
     ("		this.hat.visible = v0.showHat;\n", "		this.hat.visible = v0.showHat;\n		eaglercraftonline.Hats.show(this, v0.skin.body().texturePath(), v0);\n"))
ours("eaglercraftonline/Hats", ("net.minecraft.client.model.player.PlayerModel", "net.minecraft.client.model.PlayerModel"))

finish()
