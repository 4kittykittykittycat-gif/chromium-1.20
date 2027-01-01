package eaglercraftonline;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderContainer;
import me.jellysquid.mods.sodium.client.render.chunk.backends.multidraw.MultidrawChunkRenderBackend;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.internal.buffer.IntBuffer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkRender;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.SectionPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.lighting.IWorldLightListener;
import net.minecraft.world.lighting.LightEngine;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Chunks are built outside the game: chromium-terrain.js hands blocks and light to a thread of its own, where Rust makes the
 * corners for the graphics card. This side says what changed and what blocks look like (TerrainTables), and puts the finished
 * sections into the game's own buffers. If the thread can't run, the game builds its chunks itself like before.
 */
public final class Terrain {
	private static final Logger LOGGER = LogManager.getLogger("Terrain");
	/** Nanoseconds a frame may spend on handing over sections, and on taking finished ones. */
	private static final long HAND_OVER = 3_000_000L, TAKE = 3_000_000L;
	private static final int AHEAD = 64;

	private static int state; // 0 not tried, 1 works, -1 can't
	private static boolean stale = true;
	private static long handOver;

	private Terrain() {
	}

	/** Is this the way chunks are built? Settled before the first section is made. */
	public static boolean active() {
		if (state == 0) {
			try {
				state = MultidrawChunkRenderBackend.isSupported() && TerrainPage.start() ? 1 : -1;
			} catch (Throwable t) {
				state = -1;
			}
			if (state == 1) LOGGER.info("Chunks are built in their own thread");
		}
		return state > 0;
	}

	public static String stats() {
		return active() ? "Chunk thread: " + TerrainPage.stats() : "Chunks are built by the game";
	}

	// ---- the sections the game has places for ----

	private static final List<ChunkRender> slots = new ArrayList<>();
	private static final List<Integer> free = new ArrayList<>();

	/** What was asked for this section isn't wanted anymore. */
	public static void forgetJob(ChunkRender s) {
		if (!s.eoWaiting) return;
		s.eoWaiting = false;
		if (state > 0) TerrainPage.clear(s.eoSlot);
	}

	public static void release(ChunkRender s) {
		forgetJob(s);
		if (s.eoSlot < 0) return;
		slots.set(s.eoSlot, null);
		free.add(s.eoSlot);
		s.eoSlot = -1;
		s.eoPlace = Long.MIN_VALUE;
	}

	// ---- what the thread knows of the world ----

	/** What was sent of a section. */
	private static final class Sent {
		private ChunkSection blocks;
		private int version;
		private NibbleArray light, sky;
		private boolean lit;
		private int colors, near = -1;
		private TextureAtlasSprite[] moving = TerrainTables.NONE;
	}

	private static final Long2ObjectOpenHashMap<Sent> sent = new Long2ObjectOpenHashMap<>();
	private static ClientWorld world;
	private static boolean sky;
	private static final List<BlockState> states = new ArrayList<>();
	private static TerrainTables tables = new TerrainTables();
	private static final BlockState AIR = Blocks.AIR.getDefaultState();

	/** Another world, or none. */
	public static void world(ClientWorld now) {
		world = now;
		sky = now != null && now.dimension.hasSkyLight();
		if (state <= 0) return;
		sent.clear();
		TerrainTables.forgetColors();
		stale = true;
		TerrainPage.forgetAll();
	}

	/** Everything is built again: other models or settings. */
	public static void everything() {
		stale = true;
	}

	public static void unload(int x, int z) {
		if (state <= 0) return;
		for (int y = -1; y <= 16; ++y) sent.remove(SectionPos.asLong(x, y, z));
		TerrainTables.forgetColors(x, z);
		TerrainPage.forget(x, Integer.MIN_VALUE, z);
	}

	static int id(BlockState s) {
		int i = s.eoId;
		if (i >= 0) return i;
		if (states.isEmpty() && s != AIR) id(AIR); // number 0: what sections are made of that nobody sent
		i = states.size();
		if (i > 65535) return 0;
		s.eoId = i;
		states.add(s);
		tables.state(i, s);
		return i;
	}

	private static void tell() {
		if (stale) {
			stale = false;
			tables = new TerrainTables();
			tables.general(sky);
			if (states.isEmpty()) id(AIR);
			else for (int i = 0; i < states.size(); ++i) tables.state(i, states.get(i));
			TerrainTables.forgetColors();
			for (Sent s : sent.values()) s.near = -1;
		}
		tables.send();
	}

	private static ByteBuffer packet;

	private static Chunk chunk(int x, int z) {
		return world.getChunkProvider().getChunk(x, z, ChunkStatus.FULL, false);
	}

	/** The light as it is shown, not what waits to be worked in. */
	private static NibbleArray light(LightType t, long key) {
		IWorldLightListener l = world.getChunkProvider().getLightManager().getLightEngine(t);
		return l instanceof LightEngine ? ((LightEngine<?, ?>) l).eoShown(key) : null;
	}

	/** Sends what changed of a section since the last time. */
	private static void sync(Chunk chunk, int x, int y, int z) {
		if (y < -1 || y > 16) return;
		ChunkSection s = y >= 0 && y < 16 ? chunk.getSections()[y] : null;
		if (s != null && s.isEmpty()) s = null;
		long key = SectionPos.asLong(x, y, z);
		Sent was = sent.get(key);
		if (was == null) sent.put(key, was = new Sent());
		ByteBuffer p = packet;
		int flags = 0, n = 0;
		if (s != was.blocks || s != null && s.eoVersion != was.version) {
			was.blocks = s;
			was.near = -1;
			if (s != null) {
				was.version = s.eoVersion;
				was.colors = TerrainTables.blocks(s, p);
				was.moving = TerrainTables.found();
			} else {
				was.colors = 0;
				was.moving = TerrainTables.NONE;
				for (int i = 0; i < 8192; i += 4) p.putInt(i, 0);
			}
			n = 8192;
			flags = 1;
		}
		NibbleArray l = light(LightType.BLOCK, key), k = sky ? light(LightType.SKY, key) : null;
		if (l != was.light || !was.lit) {
			n = put(l == null ? null : l.getData(), n);
			flags |= 2;
		}
		if (sky && (k != was.sky || !was.lit || k == null)) {
			if (k != null) n = put(k.getData(), n);
			else n = above(x, y, z, n);
			flags |= 4;
		}
		was.light = l;
		was.sky = k;
		was.lit = true;
		if (was.colors != 0) {
			int near = 0;
			for (int j = 0; j < 9; ++j) if (j == 4 || chunk(x + j % 3 - 1, z + j / 3 - 1) != null) near |= 1 << j;
			if (near != was.near) {
				was.near = near;
				for (int t = 0; t < 3; ++t) {
					if ((was.colors >> t & 1) == 0) continue;
					int[] c = TerrainTables.colors(world, t, x, y, z, near);
					for (int i = 0; i < 256; ++i) p.putInt(n + i * 4, c[i]);
					n += 1024;
					flags |= 8 << t;
				}
			}
		}
		if (flags == 0) return;
		tell();
		p.position(0);
		p.limit(n);
		TerrainPage.section(x, y, z, flags, p);
		p.limit(p.capacity());
	}

	private static int put(byte[] d, int n) {
		ByteBuffer p = packet;
		if (d == null) {
			for (int i = 0; i < 2048; i += 4) p.putInt(n + i, 0);
		} else {
			for (int i = 0; i < 2048; i += 4) p.putInt(n + i, d[i] & 255 | (d[i + 1] & 255) << 8 | (d[i + 2] & 255) << 16 | d[i + 3] << 24);
		}
		return n + 2048;
	}

	/** A section without sky light of its own: what comes down from the next one that has some. */
	private static int above(int x, int y, int z, int n) {
		ByteBuffer p = packet;
		for (int up = y + 1; up <= 16; ++up) {
			NibbleArray k = light(LightType.SKY, SectionPos.asLong(x, up, z));
			if (k == null) continue;
			byte[] d = k.getData();
			for (int i = 0; i < 128; i += 4) {
				int v = d[i] & 255 | (d[i + 1] & 255) << 8 | (d[i + 2] & 255) << 16 | d[i + 3] << 24;
				for (int j = 0; j < 2048; j += 128) p.putInt(n + i + j, v);
			}
			return n + 2048;
		}
		for (int i = 0; i < 2048; i += 4) p.putInt(n + i, -1);
		return n + 2048;
	}

	/** Blocks and light of a section and everything around it go to the thread, then the order to build it. False: not this frame. */
	public static boolean build(ChunkRender s, boolean now) {
		if (world == null) return true;
		if (!now && (System.nanoTime() - handOver > HAND_OVER || TerrainPage.waiting() >= AHEAD)) return false;
		if (packet == null) packet = EagRuntime.allocateByteBuffer(8192 + 4096 + 4096);
		BlockPos o = s.getPosition();
		int x = o.getX() >> 4, y = o.getY() >> 4, z = o.getZ() >> 4;
		if (s.eoSlot < 0) {
			if (!free.isEmpty()) {
				s.eoSlot = free.remove(free.size() - 1);
				slots.set(s.eoSlot, s);
			} else {
				s.eoSlot = slots.size();
				slots.add(s);
			}
		}
		long place = SectionPos.asLong(x, y, z);
		if (place != s.eoPlace) {
			s.eoPlace = place;
			TerrainPage.place(s.eoSlot, x, y, z);
		}
		for (int dx = -1; dx <= 1; ++dx) {
			for (int dz = -1; dz <= 1; ++dz) {
				Chunk c = chunk(x + dx, z + dz);
				if (c == null) continue;
				for (int dy = -1; dy <= 1; ++dy) sync(c, x + dx, y + dy, z + dz);
			}
		}
		tell();
		send(s);
		return true;
	}

	private static void send(ChunkRender s) {
		Vec3d c = camera();
		TerrainPage.build(s.eoSlot, c.x, c.y, c.z);
		s.eoWaiting = true;
	}

	private static Vec3d camera() {
		return Minecraft.getInstance().gameRenderer.getActiveRenderInfo().getProjectedView();
	}

	// ---- every frame ----

	private static IntBuffer result;
	private static double sortX, sortY, sortZ;

	/** Takes finished sections. True: there were some. */
	public static boolean take(ChunkRenderDispatcher d) {
		handOver = System.nanoTime();
		if (world == null) return false;
		if (TerrainPage.isBroken()) {
			LOGGER.error("The chunk thread stopped, the game builds its chunks itself now: {}", TerrainPage.broken());
			state = -1;
			Minecraft.getInstance().worldRenderer.loadRenderers();
			return false;
		}
		if (result == null) result = EagRuntime.allocateIntBuffer(16);
		boolean any = false;
		while (TerrainPage.next(result)) {
			any |= done(d);
			if (System.nanoTime() - handOver > TAKE) break;
		}
		handOver = System.nanoTime();
		return any;
	}

	private static boolean done(ChunkRenderDispatcher d) {
		ChunkRender s = slots.get(result.get(0));
		int status = result.get(1);
		if (s == null) return false;
		if (result.get(4) != 0) { // only the see-through things, sorted for where the camera is now
			if (!s.compiledChunk.isLayerEmpty(BlockRenderLayer.TRANSLUCENT)) ((ChunkRenderContainer) s).eoUpload(3, result.get(5 + 3));
			return false;
		}
		if (status == 2) {
			int n = TerrainPage.asks();
			for (int i = 0; i < n; i += 2) {
				int q = TerrainPage.ask(i);
				tables.side(states, q & 65535, q >>> 16, TerrainPage.ask(i + 1));
			}
			tell();
			send(s);
			return false;
		}
		s.eoWaiting = false;
		if (status == 1) {
			checking = TerrainPage.checking();
			d.eoBuildHere(s);
			BlockPos at = s.getPosition();
			boolean inside = true; // at the edge of the world that is here the light of the other side isn't known
			for (int i = 0; i < 9; ++i) inside &= chunk((at.getX() >> 4) + i % 3 - 1, (at.getZ() >> 4) + i / 3 - 1) != null;
			if (checking && inside) TerrainPage.ownDone(s.eoSlot);
			checking = false;
			return true;
		}
		CompiledChunk c = s.compiledChunk;
		if (c == CompiledChunk.DUMMY) c = new CompiledChunk();
		else c.reset();
		for (int i = 0; i < 4; ++i) {
			int size = result.get(5 + i);
			if (size == 0) continue;
			((ChunkRenderContainer) s).eoUpload(i, size);
			c.eoLayer(BlockRenderLayer._VALUES[i]);
		}
		c.getVisibility().eoSet(result.get(2) & 0xFFFFFFFFL | (long) result.get(3) << 32);
		BlockPos o = s.getPosition();
		int y = o.getY() >> 4;
		Sent was = sent.get(SectionPos.asLong(o.getX() >> 4, y, o.getZ() >> 4));
		if (was != null) for (TextureAtlasSprite t : was.moving) c.getAnimatedSprites().add(t);
		Set<TileEntity> far = null;
		Chunk chunk = chunk(o.getX() >> 4, o.getZ() >> 4);
		if (chunk != null && !chunk.getTileEntityMap().isEmpty()) {
			for (TileEntity e : chunk.getTileEntityMap().values()) {
				if (e.getPos().getY() >> 4 != y || e.isRemoved()) continue;
				TileEntityRenderer<TileEntity> r = TileEntityRendererDispatcher.instance.getRenderer(e);
				if (r == null) continue;
				c.addTileEntity(e);
				if (!r.isGlobalRenderer(e)) continue;
				if (far == null) far = new HashSet<>();
				far.add(e);
			}
		}
		s.eoDone(c, far);
		return true;
	}

	/** The camera moved: see-through things of the nearest sections are sorted again. */
	public static void sort(List<ChunkRender> near) {
		Vec3d c = camera();
		sortX = c.x;
		sortY = c.y;
		sortZ = c.z;
		for (ChunkRender s : near) if (s.eoSlot >= 0 && !s.eoWaiting) TerrainPage.resort(s.eoSlot, c.x, c.y, c.z);
	}

	public static boolean moved() {
		if (state <= 0) return false;
		Vec3d c = camera();
		double x = c.x - sortX, y = c.y - sortY, z = c.z - sortZ;
		return x * x + y * y + z * z > 1.0D;
	}

	public static boolean idle() {
		return state <= 0 || TerrainPage.waiting() == 0;
	}

	/** One layer of the section that is being taken, into the array buffer that is bound. */
	public static void part(int layer) {
		TerrainPage.part(layer);
	}

	// ---- for the test that compares both builders ----

	private static boolean checking;

	public static void own(ChunkRender s, BlockRenderLayer layer, BufferBuilder b) {
		if (!checking || b.getVertexCount() == 0) return;
		ByteBuffer all = b.getByteBuffer();
		all.position(0);
		all.limit(b.getVertexCount() * 20);
		TerrainPage.ownPart(s.eoSlot, layer.ordinal(), all);
	}
}
