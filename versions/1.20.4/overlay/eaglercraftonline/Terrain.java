package eaglercraftonline;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * Chunks for the graphics card, built outside the game: chromium-terrain.js hands blocks and light to a thread of its own, where Rust
 * builds the sections, and draws whole regions at once. This side says what changed, what is in view, and what blocks look like
 * (TerrainTables). If the thread can't run, the game's own way is used.
 */
public final class Terrain {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("Terrain");
	/** Nanoseconds a frame may spend on handing over sections, and on taking finished ones. */
	private static final long HAND_OVER = 3_000_000L, TAKE = 4_000_000L;
	private static final int AHEAD = 96;

	@JSBody(params = {}, script = "var l = document.getElementsByTagName('canvas'), g = null; for (var i = 0; i < l.length && !g; i++) { try { g = l[i].getContext('webgl2'); } catch (e) { } } return !!(window.__eoTerrain && g && __eoTerrain.start(g));")
	private static native boolean start();

	@JSBody(params = {}, script = "return __eoTerrain.broken();")
	private static native String broken();

	@JSBody(params = { "a" }, script = "__eoTerrain.tables(a);")
	private static native void tables(Int8Array a);

	@JSBody(params = { "x", "y", "z", "flags", "a" }, script = "__eoTerrain.section(x, y, z, flags, a);")
	private static native void section(int x, int y, int z, int flags, Int8Array a);

	@JSBody(params = { "x", "y", "z" }, script = "__eoTerrain.forget(x, y, z);")
	private static native void forget(int x, int y, int z);

	@JSBody(params = {}, script = "return __eoTerrain.waiting();")
	private static native int waiting();

	@JSBody(params = { "slot", "x", "y", "z" }, script = "__eoTerrain.place(slot, x, y, z);")
	private static native void place(int slot, int x, int y, int z);

	@JSBody(params = { "slot" }, script = "__eoTerrain.clear(slot);")
	private static native void clear(int slot);

	@JSBody(params = { "slot", "x", "y", "z" }, script = "__eoTerrain.build(slot, x, y, z);")
	private static native void build(int slot, double x, double y, double z);

	@JSBody(params = { "slot", "x", "y", "z" }, script = "return __eoTerrain.resort(slot, x, y, z);")
	private static native boolean resort(int slot, double x, double y, double z);

	@JSBody(params = { "into" }, script = "return __eoTerrain.next(into);")
	private static native boolean next(Int32Array into);

	@JSBody(params = {}, script = "return __eoTerrain.asks();")
	private static native Int32Array asks();

	@JSBody(params = { "slot", "size", "a" }, script = "__eoTerrain.own(slot, size, a);")
	private static native void own(int slot, Int32Array size, Int8Array a);

	@JSBody(params = { "list", "n" }, script = "__eoTerrain.look(list, n);")
	private static native void look(Int32Array list, int n);

	@JSBody(params = { "layer", "x", "y", "z" }, script = "__eoTerrain.draw(layer, x, y, z);")
	private static native void draw(int layer, double x, double y, double z);

	@JSBody(params = {}, script = "return __eoTerrain.stats();")
	private static native String stats0();

	private static int state; // 0 not tried, 1 works, -1 can't
	private static boolean stale;

	private Terrain() {
	}

	/** Is this the way chunks are built and drawn? Settled before the first section is made. */
	public static boolean active() {
		if (state == 0) {
			state = net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.isActive() && start() ? 1 : -1;
			if (state == 1) LOGGER.info("Chunks are built in their own thread");
		}
		return state > 0;
	}

	public static String stats() {
		return stats0();
	}

	// ---- the sections the game has places for ----

	private static final List<RenderSection> slots = new ArrayList<>();
	private static final List<Integer> free = new ArrayList<>();

	public static int slot(RenderSection s) {
		if (!active()) return -1;
		if (!free.isEmpty()) {
			int i = free.remove(free.size() - 1);
			slots.set(i, s);
			return i;
		}
		slots.add(s);
		return slots.size() - 1;
	}

	public static void moved(int slot, int x, int y, int z) {
		if (slot >= 0) place(slot, x >> 4, y >> 4, z >> 4);
	}

	public static void release(RenderSection s) {
		int slot = s.eoSlot;
		if (slot < 0 || slots.get(slot) != s) return;
		clear(slot);
		slots.set(slot, null);
		free.add(slot);
	}

	// ---- what the thread knows of the world ----

	/** What was sent of a section. */
	private static final class Sent {
		private LevelChunkSection blocks;
		private int version;
		private DataLayer light, sky;
		private boolean lit;
		private int colors, neighbors = -1;
	}

	private static final Long2ObjectOpenHashMap<Sent> sent = new Long2ObjectOpenHashMap<>();
	private static ClientLevel level;
	private static final Reference2IntOpenHashMap<BlockState> ids = new Reference2IntOpenHashMap<>();
	private static final List<BlockState> states = new ArrayList<>();
	private static TerrainTables tables = new TerrainTables();
	private static final BlockState AIR = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();

	static {
		ids.defaultReturnValue(-1);
	}

	/** Another world, or none. */
	public static void world(ClientLevel now) {
		level = now;
		if (state <= 0) return;
		sent.clear();
		stale = true;
		forgetAll();
	}

	@JSBody(params = {}, script = "__eoTerrain.tables(new Int8Array([10]));")
	private static native void forgetAll();

	/** Everything is built again: other models or settings. */
	public static void everything() {
		stale = true;
	}

	public static void unload(int x, int z) {
		if (state <= 0 || level == null) return;
		for (int y = level.getMinSection() - 1; y <= level.getMaxSection(); ++y) sent.remove(SectionPos.asLong(x, y, z));
		forget(x, Integer.MIN_VALUE, z);
	}

	static int id(BlockState s) {
		int i = ids.getInt(s);
		if (i >= 0) return i;
		if (states.isEmpty() && s != AIR) id(AIR); // number 0: what sections are made of that nobody sent
		i = states.size();
		if (i > 65535) return 0;
		ids.put(s, i);
		states.add(s);
		tables.state(level, i, s);
		return i;
	}

	private static void tell() {
		if (stale) {
			stale = false;
			tables = new TerrainTables();
			tables.general(level);
			if (states.isEmpty()) id(AIR);
			else for (int i = 0; i < states.size(); ++i) tables.state(level, i, states.get(i));
			sent.values().forEach(s -> s.neighbors = -1); // colors may be others too
		}
		byte[] b = tables.take();
		if (b != null) tables(Int8Array.fromJavaArray(b));
	}

	private static final byte[] packet = new byte[8192 + 4096 + 4096];
	private static final short[] blockIds = new short[4096];
	private static final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

	private static LevelChunk chunk(int x, int z) {
		return (LevelChunk) level.getChunk(x, z, ChunkStatus.FULL, false);
	}

	private static DataLayer light(LightLayer l, int x, int y, int z) {
		return level.getLightEngine().getLayerListener(l) instanceof net.minecraft.world.level.lighting.LightEngine<?, ?> e ? e.eoShown(SectionPos.asLong(x, y, z)) : null;
	}

	/** Sends what changed of a section since the last time. */
	private static void sync(LevelChunk chunk, int x, int y, int z) {
		int i = y - level.getMinSection();
		if (i < -1 || i > level.getSectionsCount()) return;
		LevelChunkSection s = i >= 0 && i < level.getSectionsCount() ? chunk.getSections()[i] : null;
		long key = SectionPos.asLong(x, y, z);
		Sent was = sent.get(key);
		if (was == null) sent.put(key, was = new Sent());
		int flags = 0, n = 0;
		if (s != null && (s != was.blocks || s.eoVersion != was.version)) {
			boolean first = was.blocks == null;
			was.blocks = s;
			was.version = s.eoVersion;
			if (!first || !s.hasOnlyAir()) {
				was.colors = TerrainTables.blocks(s, blockIds);
				was.neighbors = -1;
				for (int j = 0; j < 4096; ++j) {
					packet[n++] = (byte) blockIds[j];
					packet[n++] = (byte) (blockIds[j] >> 8);
				}
				flags |= 1;
			}
		}
		DataLayer l = light(LightLayer.BLOCK, x, y, z), k = level.dimensionType().hasSkyLight() ? light(LightLayer.SKY, x, y, z) : null;
		if (l != was.light || !was.lit) {
			if (l != null) System.arraycopy(l.getData(), 0, packet, n, 2048);
			else java.util.Arrays.fill(packet, n, n + 2048, (byte) 0);
			n += 2048;
			flags |= 2;
		}
		if (k != was.sky || !was.lit || k == null && level.dimensionType().hasSkyLight()) {
			if (k != null) System.arraycopy(k.getData(), 0, packet, n, 2048);
			else above(x, y, z, n);
			n += 2048;
			flags |= 4;
		}
		was.light = l;
		was.sky = k;
		was.lit = true;
		if (was.colors != 0) {
			int near = 0;
			for (int j = 0; j < 9; ++j) if (j != 4 && level.hasChunk(x + j % 3 - 1, z + j / 3 - 1)) near |= 1 << j;
			if ((near & ~was.neighbors) != 0 || was.neighbors == -1) {
				was.neighbors = near;
				for (int t = 0; t < 4; ++t) {
					if ((was.colors >> t & 1) == 0) continue;
					tints(TerrainTables.COLORS[t], x << 4, (y << 4) + 8, z << 4);
					for (int c = 0; c < 256; ++c) {
						int rgb = tints[c];
						packet[n++] = (byte) rgb;
						packet[n++] = (byte) (rgb >> 8);
						packet[n++] = (byte) (rgb >> 16);
						packet[n++] = 0;
					}
					flags |= 8 << t;
				}
			}
		}
		if (flags == 0) return;
		tell();
		byte[] b = new byte[n];
		System.arraycopy(packet, 0, b, 0, n);
		section(x, y, z, flags, Int8Array.fromJavaArray(b));
	}

	private static final int[] tints = new int[256], red = new int[31 * 31], green = new int[31 * 31], blue = new int[31 * 31];

	/** ClientLevel.calculateBlockTint for 16 by 16 blocks at once: every place is asked and added up only once. */
	private static void tints(ColorResolver c, int x, int y, int z) {
		int r = Minecraft.getInstance().options.biomeBlendRadius().get(), w = 17 + 2 * r, n = (2 * r + 1) * (2 * r + 1);
		for (int j = 1; j < w; ++j) {
			int sumR = 0, sumG = 0, sumB = 0;
			for (int i = 1; i < w; ++i) {
				at.set(x - r + i - 1, y, z - r + j - 1);
				if (!TintMemo.at(c, at)) TintMemo.put(c.getColor(level.getBiome(at).value(), at.getX(), at.getZ()));
				int rgb = TintMemo.color, k = j * 31 + i;
				red[k] = red[k - 31] + (sumR += rgb >> 16 & 255);
				green[k] = green[k - 31] + (sumG += rgb >> 8 & 255);
				blue[k] = blue[k - 31] + (sumB += rgb & 255);
			}
		}
		int d = 2 * r + 1;
		for (int j = 0; j < 16; ++j) for (int i = 0; i < 16; ++i) {
			int k = j * 31 + i, q = k + d * 31;
			tints[j << 4 | i] = (red[q + d] - red[q] - red[k + d] + red[k]) / n << 16 | (green[q + d] - green[q] - green[k + d] + green[k]) / n << 8 | (blue[q + d] - blue[q] - blue[k + d] + blue[k]) / n;
		}
	}

	/** A section without sky light of its own: what comes down from the next one that has some. */
	private static void above(int x, int y, int z, int n) {
		byte all = (byte) (level.dimensionType().hasSkyLight() ? 0xFF : 0);
		if (all != 0) {
			for (int up = y + 1; up <= level.getMaxSection(); ++up) {
				DataLayer k = light(LightLayer.SKY, x, up, z);
				if (k == null) continue;
				byte[] d = k.getData();
				for (int i = 0; i < 16; ++i) System.arraycopy(d, 0, packet, n + i * 128, 128);
				return;
			}
		}
		java.util.Arrays.fill(packet, n, n + 2048, all);
	}

	/** Blocks and light of a section and everything around it go to the thread, then the order to build it. */
	private static void build(RenderSection s, Vec3 camera) {
		BlockPos o = s.getOrigin();
		int x = o.getX() >> 4, y = o.getY() >> 4, z = o.getZ() >> 4;
		for (int dx = -1; dx <= 1; ++dx) {
			for (int dz = -1; dz <= 1; ++dz) {
				LevelChunk c = chunk(x + dx, z + dz);
				if (c == null) continue;
				for (int dy = -1; dy <= 1; ++dy) sync(c, x + dx, y + dy, z + dz);
			}
		}
		tell();
		build(s.eoSlot, camera.x, camera.y, camera.z);
	}

	// ---- every frame ----

	private static final Int32Array result = Int32Array.create(6);
	private static int[] seen = new int[1024], last = new int[1024];
	private static int lastN = -1;

	/** Takes finished sections, asks for changed ones that are in view, and says what is in view. */
	public static boolean frame(List<RenderSection> visible, Vec3 camera) {
		if (state <= 0 || level == null) return false;
		String why = broken();
		if (!why.isEmpty()) {
			LOGGER.error("The chunk thread stopped, the game builds its chunks itself now: {}", why);
			state = -1;
			Minecraft.getInstance().levelRenderer.allChanged();
			return true;
		}
		long start = System.nanoTime();
		while (next(result)) {
			done(camera);
			if (System.nanoTime() - start > TAKE) break;
		}
		start = System.nanoTime();
		int room = AHEAD - waiting(), n = visible.size();
		boolean time = true;
		for (int i = 0; i < n; ++i) {
			RenderSection s = visible.get(i);
			if (!s.isDirty()) continue;
			boolean now = s.isDirtyFromPlayer();
			if (!now && (!time || room <= 0)) continue;
			if (!s.hasAllNeighbors() || !level.getLightEngine().lightOnInSection(SectionPos.of(s.getOrigin()))) continue;
			s.setNotDirty();
			LevelChunk c = chunk(s.getOrigin().getX() >> 4, s.getOrigin().getZ() >> 4);
			int j = (s.getOrigin().getY() >> 4) - level.getMinSection();
			if (c == null || j < 0 || j >= level.getSectionsCount() || c.getSections()[j].hasOnlyAir()) {
				clear(s.eoSlot);
				s.eoDone(ALL, 0, List.of(), List.of()); // nothing to build, and one can look through
				continue;
			}
			build(s, camera);
			--room;
			time = System.nanoTime() - start < HAND_OVER;
		}
		if (seen.length < n) {
			seen = new int[n * 2];
			last = new int[n * 2];
			lastN = -1;
		}
		boolean same = n == lastN;
		for (int i = 0; i < n; ++i) {
			int v = seen[i] = visible.get(i).eoSlot;
			same &= v == last[i];
		}
		if (!same) {
			int[] t = last;
			last = seen;
			seen = t;
			lastN = n;
			look(Int32Array.fromJavaArray(java.util.Arrays.copyOf(last, n)), n);
		}
		return true;
	}

	private static final long ALL = (1L << 36) - 1;

	private static void done(Vec3 camera) {
		RenderSection s = slots.get(result.get(0));
		if (s == null) return;
		if (result.get(1) == 2) {
			int[] q = asks().copyToJavaArray();
			for (int i = 0; i < q.length; i += 2) tables.side(states, q[i] & 65535, q[i] >>> 16, q[i + 1]);
			tell();
			build(s.eoSlot, camera.x, camera.y, camera.z);
			return;
		}
		if (result.get(1) == 1) {
			s.eoBuildHere();
			return;
		}
		List<BlockEntity> all = new ArrayList<>(), far = new ArrayList<>();
		blockEntities(s, all, far);
		s.eoDone(result.get(2) & 0xFFFFFFFFL | (long) result.get(3) << 32, result.get(4), all, far);
	}

	/** Chests, signs and the like of a section, and those that are drawn from any distance. */
	private static void blockEntities(RenderSection s, List<BlockEntity> all, List<BlockEntity> far) {
		BlockPos o = s.getOrigin();
		LevelChunk c = chunk(o.getX() >> 4, o.getZ() >> 4);
		if (c == null || c.getBlockEntities().isEmpty()) return;
		for (BlockEntity e : c.getBlockEntities().values()) {
			if (e.getBlockPos().getY() >> 4 == o.getY() >> 4) TerrainTables.blockEntity(e, all, far);
		}
	}

	/** A section the game built itself. */
	public static void own(int slot, int[] size, byte[] all) {
		own(slot, Int32Array.fromJavaArray(size), Int8Array.fromJavaArray(all));
	}

	public static boolean resort(int slot) {
		Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		return resort(slot, c.x, c.y, c.z);
	}

	public static boolean idle() {
		return state <= 0 || waiting() == 0;
	}

	public static int layer(RenderType t) {
		return t == RenderType.solid() ? 0 : t == RenderType.cutoutMipped() ? 1 : t == RenderType.cutout() ? 2 : t == RenderType.translucent() ? 3 : 4;
	}

	public static RenderType layer(int i) {
		return i == 0 ? RenderType.solid() : i == 1 ? RenderType.cutoutMipped() : i == 2 ? RenderType.cutout() : i == 3 ? RenderType.translucent() : RenderType.tripwire();
	}

	/** Draws one layer. The game has set up its shader, textures and blending. */
	public static boolean draw(RenderType t, double x, double y, double z) {
		if (state <= 0) return false;
		draw(layer(t), x, y, z);
		return true;
	}
}
