package eaglercraftonline;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import static net.lax1dude.eaglercraft.opengl.ImageData.swapRB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Random;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StainedGlassBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.model.ModelBakery;
import net.minecraft.client.renderer.model.MultipartBakedModel;
import net.minecraft.client.renderer.model.SimpleBakedModel;
import net.minecraft.client.renderer.model.WeightedBakedModel;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.Fluids;
import net.minecraft.fluid.IFluidState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.EmptyBlockReader;
import net.minecraft.world.IEnviromentBlockReader;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.Biomes;
import net.minecraft.world.chunk.ChunkSection;
import org.apache.commons.lang3.tuple.Pair;

/** What block states look like, as numbers for the chunk thread (terrain/src/lib.rs, learn()). Each state once, when it first turns up. */
public final class TerrainTables {
	static final TextureAtlasSprite[] NONE = new TextureAtlasSprite[0];
	private static final Direction[] SIDES = Direction.values();
	private static final BlockPos SPOT = BlockPos.ZERO;

	// what the thread reads
	private static final int MODEL = 1, SOLID_RENDER = 2, EMISSIVE = 4, OCCLUDES = 8, BLOCKS_LIGHT = 16, FULL_COLLISION = 32, SMOOTH = 64, PICKY = 128, OVERLAY = 256, SOLID = 512,
			MOVES_NOT = 1024, FOREIGN = 2048;

	private byte[] out = new byte[65536];
	private int n;
	private final Map<String, Integer> masks = new HashMap<>();
	private final Map<IBakedModel, Integer> shapes = new IdentityHashMap<>(), models = new IdentityHashMap<>();
	private int shapeCount, modelCount;
	/** By the number of a state: which biome colors it needs, and its moving pictures. */
	private static byte[] needs = new byte[1024];
	private static TextureAtlasSprite[][] moving = new TextureAtlasSprite[1024][];

	/** To the thread with everything new. */
	void send() {
		if (this.n == 0) return;
		ByteBuffer b = EagRuntime.allocateByteBuffer(this.n);
		try {
			b.put(this.out, 0, this.n);
			b.flip();
			TerrainPage.tables(b);
		} finally {
			EagRuntime.freeByteBuffer(b);
		}
		this.n = 0;
	}

	private void u8(int v) {
		if (this.n == this.out.length) this.out = Arrays.copyOf(this.out, this.n * 2);
		this.out[this.n++] = (byte) v;
	}

	private void u16(int v) {
		u8(v);
		u8(v >> 8);
	}

	private void u32(int v) {
		u16(v);
		u16(v >> 16);
	}

	private void f32(float v) {
		u32(Float.floatToRawIntBits(v));
	}

	/** First of all: water and lava pictures, soft shading or not. Everything from before is forgotten. */
	void general(boolean sky) {
		u8(9);
		u8(1);
		// 1.14's ways: old water, corners of 20 bytes, sides without a shape hide, its own random numbers
		u8((Minecraft.isAmbientOcclusionEnabled() ? 1 : 0) | 2 | (sky ? 4 : 0) | 16 | 32 | 64);
		for (int i = 0; i < 7; ++i) f32(1.0F); // the pieces of a model have their shade in their color
		BlockModelShapes shapes = Minecraft.getInstance().getModelManager().getBlockModelShapes();
		AtlasTexture atlas = Minecraft.getInstance().getTextureMap();
		sprite(shapes.getModel(Blocks.WATER.getDefaultState()).getParticleTexture());
		sprite(atlas.getSprite(ModelBakery.LOCATION_WATER_FLOW));
		sprite(atlas.getSprite(ModelBakery.LOCATION_WATER_OVERLAY));
		sprite(shapes.getModel(Blocks.LAVA.getDefaultState()).getParticleTexture());
		sprite(atlas.getSprite(ModelBakery.LOCATION_LAVA_FLOW));
		mask(new short[16]); // number 0: nothing
	}

	private void sprite(TextureAtlasSprite s) {
		f32(s.getMinU());
		f32(s.getMaxU());
		f32(s.getMinV());
		f32(s.getMaxV());
		f32(4.0F / Math.max(s.getHeight() / (s.getMaxV() - s.getMinV()), s.getWidth() / (s.getMaxU() - s.getMinU())));
	}

	/** 16 x 16 dots that a side covers. */
	private int mask(short[] rows) {
		String key = Arrays.toString(rows);
		Integer i = this.masks.get(key);
		if (i != null) return i;
		u8(2);
		for (short r : rows) u16(r);
		this.masks.put(key, this.masks.size());
		return this.masks.size() - 1;
	}

	private static short[] side(VoxelShape shape, Direction d) {
		short[] rows = new short[16];
		if (shape.isEmpty()) return rows;
		for (AxisAlignedBB b : shape.toBoundingBoxList()) {
			double x0, x1, y0, y1; // across and up, the same for both sides of a place
			switch (d.getAxis()) {
			case X:
				x0 = b.minZ; x1 = b.maxZ; y0 = b.minY; y1 = b.maxY;
				break;
			case Y:
				x0 = b.minX; x1 = b.maxX; y0 = b.minZ; y1 = b.maxZ;
				break;
			default:
				x0 = b.minX; x1 = b.maxX; y0 = b.minY; y1 = b.maxY;
			}
			for (int y = 0; y < 16; ++y) {
				if ((y + 0.5) / 16.0 < y0 || (y + 0.5) / 16.0 > y1) continue;
				for (int x = 0; x < 16; ++x) if ((x + 0.5) / 16.0 >= x0 && (x + 0.5) / 16.0 <= x1) rows[y] |= (short) (1 << x);
			}
		}
		return rows;
	}

	private Set<TextureAtlasSprite> pictures;

	void state(int id, BlockState s) {
		int flags = 0, layer = 0, model = 0, fluid = 0, fluidLayer = 0, offset = 0, emission = 0;
		float shade = 1.0F, fluidHeight = 0.0F;
		int[] seed = new int[3], faces = new int[6];
		List<int[]> tints = new ArrayList<>();
		this.pictures = new LinkedHashSet<>();
		byte need = 0;
		try {
			EmptyBlockReader none = EmptyBlockReader.INSTANCE;
			if (s.isOpaqueCube(none, SPOT)) flags |= SOLID_RENDER;
			if (s.getPackedLightmapCoords(ASKING, SPOT) == 15728880) flags |= EMISSIVE;
			if (s.getOpacity(none, SPOT) != 0) flags |= BLOCKS_LIGHT;
			if (s.func_224756_o(none, SPOT)) flags |= FULL_COLLISION;
			if (s.getMaterial().isSolid()) flags |= SOLID;
			if (s.getMaterial().blocksMovement()) flags |= MOVES_NOT;
			if (s.getBlock() == Blocks.GLASS || s.getBlock() instanceof StainedGlassBlock) flags |= OVERLAY;
			emission = s.getLightValue();
			if (emission == 0) flags |= SMOOTH;
			shade = s.func_215703_d(none, SPOT);
			if (s.isSolid()) flags |= OCCLUDES;
			for (Direction d : SIDES) faces[d.getIndex()] = mask(side(s.func_215702_a(none, SPOT, d), d));
			IFluidState f = s.getFluidState();
			if (!f.isEmpty()) {
				fluid = f.getFluid().isEquivalentTo(Fluids.WATER) ? 1 : f.getFluid().isEquivalentTo(Fluids.LAVA) ? 2 : 0;
				if (fluid == 0) flags |= FOREIGN;
				if (fluid == 1) need |= 4;
				fluidHeight = f.func_223408_f();
				fluidLayer = f.getRenderLayer().ordinal();
				BlockState whole = (fluid == 2 ? Blocks.LAVA : Blocks.WATER).getDefaultState();
				this.pictures.add(Minecraft.getInstance().getModelManager().getBlockModelShapes().getModel(whole).getParticleTexture());
				this.pictures.add(Minecraft.getInstance().getTextureMap().getSprite(fluid == 2 ? ModelBakery.LOCATION_LAVA_FLOW : ModelBakery.LOCATION_WATER_FLOW));
			}
			if (s.getRenderType() == BlockRenderType.MODEL) {
				flags |= MODEL;
				layer = s.getBlock().getRenderLayer().ordinal();
				model = model(Minecraft.getInstance().getBlockRendererDispatcher().getModelForState(s), s) + 1;
				if (model == 0) flags |= FOREIGN;
				for (Direction d : SIDES) if (s.isSideInvisible(s, d)) flags |= PICKY;
				Block.OffsetType t = s.getBlock().getOffsetType();
				offset = t == Block.OffsetType.NONE ? 0 : t == Block.OffsetType.XYZ ? 2 : 1;
				for (int[] o : new int[][] { { 0, 0, 0 }, { 0, -1, 0 }, { 0, 1, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 } }) {
					BlockPos p = new BlockPos(371, 64, -1213);
					if (s.getPositionRandom(p) == MathHelper.getPositionRandom(p.add(o[0], o[1], o[2]))) {
						seed = o;
						break;
					}
				}
				need |= tints(s, tints);
			}
		} catch (RuntimeException e) {
			flags |= FOREIGN;
		}
		if (needs.length <= id) {
			needs = Arrays.copyOf(needs, id * 2);
			moving = Arrays.copyOf(moving, id * 2);
		}
		needs[id] = need;
		this.pictures.removeIf(p -> p == null || !p.hasAnimationMetadata());
		moving[id] = this.pictures.isEmpty() ? null : this.pictures.toArray(NONE);
		u8(5);
		u16(id);
		u32(flags);
		u8(emission);
		u8(layer);
		f32(shade);
		u32(model);
		u8(fluid);
		u8(fluidLayer);
		f32(fluidHeight);
		u8(offset);
		f32(0.25F);
		f32(0.2F);
		for (int v : seed) u8(v);
		for (int v : faces) u16(v);
		u8(tints.size());
		for (int[] t : tints) {
			u8(t[0]);
			u32(t[1]);
		}
	}

	/** Asks the block's color with a world that answers "the grass color here" with a number of its own. */
	private static byte tints(BlockState s, List<int[]> out) {
		byte need = 0;
		for (int i = 0; i < 4; ++i) {
			int c = Minecraft.getInstance().getBlockColors().getColor(s, ASKING, SPOT, i);
			if (c == -1) {
				out.add(new int[] { 0, 0xFFFFFF });
				continue;
			}
			// BlockColors turns grass and leaves around (red and blue), and leaves water as it is
			int turned = swapRB(c) & 0xFFFFFF, kind = (turned & 0xFFFFFC) == MARK && (turned & 3) < 2 ? (turned & 3) + 1 : (c & 0xFFFFFF) == MARK + 2 ? 3 : 0;
			if (kind != 0) need |= 1 << kind - 1;
			out.add(new int[] { kind, c & 0xFFFFFF });
		}
		return need;
	}

	private static final int MARK = 0x5A3C70;

	/** A world for asking: BiomeColors gives it 0: grass, 1: leaves, 2: water. */
	public static final class Asking implements IEnviromentBlockReader {
		public int color(int kind) {
			return MARK + kind;
		}

		@Override
		public Biome getBiome(BlockPos pos) {
			return Biomes.PLAINS;
		}

		@Override
		public int getLightFor(LightType type, BlockPos pos) {
			return 0;
		}

		@Override
		public TileEntity getTileEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return Blocks.AIR.getDefaultState();
		}

		@Override
		public IFluidState getFluidState(BlockPos pos) {
			return Fluids.EMPTY.getDefaultState();
		}
	}

	private static final Asking ASKING = new Asking();

	/** The number of a model, -1: one that isn't made of fixed pieces. */
	private int model(IBakedModel m, BlockState s) {
		if (m == null) return -1;
		int known = this.models.getOrDefault(m, -1);
		List<List<int[]>> parts = new ArrayList<>();
		boolean multi = m instanceof MultipartBakedModel;
		if (multi) {
			for (Pair<Predicate<BlockState>, IBakedModel> p : ((MultipartBakedModel) m).eoSelectors()) {
				if (p.getLeft().test(s) && !variants(p.getRight(), s, parts)) return -1;
			}
		} else if (!variants(m, s, parts)) {
			return -1;
		}
		if (known >= 0) return known;
		u8(4);
		u8(multi ? 1 : 0);
		u8(parts.size());
		for (List<int[]> p : parts) {
			u16(p.size());
			for (int[] v : p) {
				u32(v[0]);
				u32(v[1]);
			}
		}
		if (!multi) this.models.put(m, this.modelCount);
		return this.modelCount++;
	}

	private boolean variants(IBakedModel m, BlockState s, List<List<int[]>> parts) {
		List<int[]> out = new ArrayList<>();
		if (m instanceof WeightedBakedModel) {
			WeightedBakedModel w = (WeightedBakedModel) m;
			for (int i = 0; i < w.eoCount(); ++i) {
				if (!(w.eoModel(i) instanceof SimpleBakedModel)) return false;
				out.add(new int[] { w.eoWeight(i), shape(w.eoModel(i), s) });
			}
		} else if (m instanceof SimpleBakedModel) {
			out.add(new int[] { 1, shape(m, s) });
		} else {
			return false;
		}
		parts.add(out);
		return true;
	}

	private int shape(IBakedModel m, BlockState s) {
		int known = this.shapes.getOrDefault(m, -1);
		if (known < 0) {
			u8(3);
			u8(m.isAmbientOcclusion() ? 1 : 0);
		}
		Random r = new Random(42L);
		for (int i = 0; i < 7; ++i) {
			List<BakedQuad> quads = m.getQuads(s, i < 6 ? Direction.byIndex(i) : null, r);
			if (known < 0) u16(quads.size());
			for (BakedQuad q : quads) {
				this.pictures.add(q.getSprite());
				if (known >= 0) continue;
				int[] v = q.getVertexData();
				for (int c = 0; c < 4; ++c) for (int j = 0; j < 6; ++j) u32(v[c * 7 + j]); // position, color, place in the texture
				u8(q.getFace().getIndex());
				u8(q.hasTintIndex() ? q.getTintIndex() : -1);
			}
		}
		if (known >= 0) return known;
		this.shapes.put(m, this.shapeCount);
		return this.shapeCount++;
	}

	/** Glass against glass: does a's side show when b is there? */
	void side(List<BlockState> states, int a, int b, int d) {
		u8(6);
		u16(a);
		u16(b);
		u8(d);
		u8(states.get(a).isSideInvisible(states.get(b), Direction.byIndex(d)) ? 1 : 0);
	}

	private static final Set<TextureAtlasSprite> found = new LinkedHashSet<>();

	/** The numbers of all blocks in a section. Returns which biome colors they need; found() has their moving pictures. */
	static int blocks(ChunkSection s, ByteBuffer to) {
		found.clear();
		int need = 0, lastId = 0, half = 0;
		BlockState last = null;
		for (int i = 0; i < 4096; ++i) {
			BlockState b = s.getData().eoGet(i);
			if (b != last) {
				last = b;
				lastId = Terrain.id(b);
				need |= needs[lastId];
				TextureAtlasSprite[] m = moving[lastId];
				if (m != null) for (TextureAtlasSprite t : m) found.add(t);
			}
			if ((i & 1) == 0) half = lastId;
			else to.putInt(i - 1 << 1, half | lastId << 16);
		}
		return need;
	}

	static TextureAtlasSprite[] found() {
		return found.isEmpty() ? NONE : found.toArray(NONE);
	}

	// ---- biome colors ----

	/** Up to 64 blocks high the colors are the same at every height: kept once for a column of chunks. */
	private static final class Column {
		private int near;
		private final int[][] low = new int[3][];
	}

	private static final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();

	static void forgetColors() {
		columns.clear();
	}

	static void forgetColors(int x, int z) {
		columns.remove((long) x << 32 | z & 0xFFFFFFFFL);
	}

	/** What BiomeColors says for every column of a section, 0: grass, 1: leaves, 2: water. Near: which chunks around it are there. */
	static int[] colors(ClientWorld w, int kind, int cx, int cy, int cz, int near) {
		Column c = null;
		if (cy < 4) {
			long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
			c = columns.get(key);
			if (c == null || c.near != near) {
				columns.put(key, c = new Column());
				c.near = near;
			}
			if (c.low[kind] != null) return c.low[kind];
		}
		int r = Minecraft.getInstance().gameSettings.biomeBlendRadius, size = 16 + 2 * r, all = (2 * r + 1) * (2 * r + 1);
		int[] raw = new int[size * size], out = new int[256];
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		boolean one = true;
		for (int z = 0, i = 0; z < size; ++z) {
			for (int x = 0; x < size; ++x, ++i) {
				p.setPos((cx << 4) + x - r, (cy << 4) + 8, (cz << 4) + z - r);
				Biome b = w.getBiome(p);
				raw[i] = (kind == 0 ? swapRB(b.getGrassColor(p)) : kind == 1 ? swapRB(b.getFoliageColor(p)) : b.getWaterColor()) & 0xFFFFFF;
				one &= raw[i] == raw[0];
			}
		}
		if (one) {
			Arrays.fill(out, raw[0]);
		} else {
			for (int z = 0; z < 16; ++z) {
				int red = 0, green = 0, blue = 0;
				for (int x = -1; x < 16; ++x) { // the square moves on: one line of it comes, one goes
					for (int k = 0; k <= 2 * r; ++k) {
						int line = (z + k) * size;
						if (x < 0) {
							for (int j = 0; j < 2 * r; ++j) {
								int v = raw[line + j];
								red += v >> 16;
								green += v >> 8 & 255;
								blue += v & 255;
							}
							continue;
						}
						int v = raw[line + x + 2 * r];
						red += v >> 16;
						green += v >> 8 & 255;
						blue += v & 255;
						if (x == 0) continue;
						v = raw[line + x - 1];
						red -= v >> 16;
						green -= v >> 8 & 255;
						blue -= v & 255;
					}
					if (x >= 0) out[x + z * 16] = (red / all & 255) << 16 | (green / all & 255) << 8 | blue / all & 255;
				}
			}
		}
		if (c != null) c.low[kind] = out;
		return out;
	}
}
