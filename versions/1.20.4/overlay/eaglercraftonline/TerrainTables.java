package eaglercraftonline;

import org.apache.commons.lang3.tuple.Pair;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What block states look like, as numbers for the chunk thread (terrain/src/lib.rs, learn()). Each state once, when it first turns up. */
final class TerrainTables {
	static final ColorResolver[] COLORS = { BiomeColors.GRASS_COLOR_RESOLVER, BiomeColors.FOLIAGE_COLOR_RESOLVER, BiomeColors.WATER_COLOR_RESOLVER, BiomeColors.GRASS_COLOR_RESOLVER };
	private static final Direction[] SIDES = Direction.values();
	private static final BlockPos SPOT = new BlockPos(0, 0, 0);

	// what the thread reads
	private static final int MODEL = 1, SOLID_RENDER = 2, EMISSIVE = 4, OCCLUDES = 8, BLOCKS_LIGHT = 16, FULL_COLLISION = 32, SMOOTH = 64, PICKY = 128, OVERLAY = 256, SOLID = 512,
			MOVES_NOT = 1024, FOREIGN = 2048;

	private byte[] out = new byte[65536];
	private int n;
	private final Map<String, Integer> masks = new HashMap<>();
	private final Reference2IntOpenHashMap<BakedModel> shapes = new Reference2IntOpenHashMap<>(), models = new Reference2IntOpenHashMap<>();
	private int shapeCount, modelCount;
	/** Which biome colors a state needs, by its number. */
	private static byte[] needs = new byte[1024];

	TerrainTables() {
		this.shapes.defaultReturnValue(-1);
		this.models.defaultReturnValue(-1);
	}

	byte[] take() {
		if (this.n == 0) return null;
		byte[] b = Arrays.copyOf(this.out, this.n);
		this.n = 0;
		return b;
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

	/** First of all: shades, water and lava pictures, soft shading or not. Everything from before is forgotten. */
	void general(ClientLevel level) {
		u8(9);
		u8(1);
		u8((Minecraft.useAmbientOcclusion() ? 1 : 0) | (level.dimensionType().hasSkyLight() ? 4 : 0));
		for (Direction d : SIDES) f32(level.getShade(d, true));
		f32(level.getShade(Direction.UP, false));
		var blocks = Minecraft.getInstance().getModelManager().getBlockModelShaper();
		sprite(blocks.getBlockModel(Blocks.WATER.defaultBlockState()).getParticleIcon());
		sprite(ModelBakery.WATER_FLOW.sprite());
		sprite(ModelBakery.WATER_OVERLAY.sprite());
		sprite(blocks.getBlockModel(Blocks.LAVA.defaultBlockState()).getParticleIcon());
		sprite(ModelBakery.LAVA_FLOW.sprite());
		mask(new short[16]); // number 0: nothing
	}

	private void sprite(TextureAtlasSprite s) {
		f32(s.getU0());
		f32(s.getU1());
		f32(s.getV0());
		f32(s.getV1());
		f32(s.uvShrinkRatio());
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
		for (AABB b : shape.toAabbs()) {
			double x0, x1, y0, y1; // across and up, the same for both sides of a place
			switch (d.getAxis()) {
				case X -> { x0 = b.minZ; x1 = b.maxZ; y0 = b.minY; y1 = b.maxY; }
				case Y -> { x0 = b.minX; x1 = b.maxX; y0 = b.minZ; y1 = b.maxZ; }
				default -> { x0 = b.minX; x1 = b.maxX; y0 = b.minY; y1 = b.maxY; }
			}
			for (int y = 0; y < 16; ++y) {
				if ((y + 0.5) / 16.0 < y0 || (y + 0.5) / 16.0 > y1) continue;
				for (int x = 0; x < 16; ++x) if ((x + 0.5) / 16.0 >= x0 && (x + 0.5) / 16.0 <= x1) rows[y] |= (short) (1 << x);
			}
		}
		return rows;
	}

	void state(ClientLevel level, int id, BlockState s) {
		int flags = 0, layer = 0, model = 0, fluid = 0, fluidLayer = 0, offset = 0, emission = 0;
		float shade = 1.0F, fluidHeight = 0.0F, offsetH = 0.0F, offsetV = 0.0F;
		int[] seed = new int[3], faces = new int[6];
		List<int[]> tints = new ArrayList<>();
		byte need = 0;
		try {
			EmptyBlockGetter none = EmptyBlockGetter.INSTANCE;
			if (s.isSolidRender(none, SPOT)) flags |= SOLID_RENDER;
			if (s.emissiveRendering(none, SPOT)) flags |= EMISSIVE;
			if (s.isViewBlocking(none, SPOT) && s.getLightBlock(none, SPOT) != 0) flags |= BLOCKS_LIGHT;
			if (s.isCollisionShapeFullBlock(none, SPOT)) flags |= FULL_COLLISION;
			if (s.isSolid()) flags |= SOLID;
			if (s.blocksMotion()) flags |= MOVES_NOT;
			if (s.getBlock() instanceof HalfTransparentBlock || s.getBlock() instanceof LeavesBlock) flags |= OVERLAY;
			emission = s.getLightEmission();
			if (emission == 0) flags |= SMOOTH;
			shade = s.getShadeBrightness(none, SPOT);
			if (s.canOcclude()) flags |= OCCLUDES;
			for (Direction d : SIDES) faces[d.get3DDataValue()] = mask(side(s.getFaceOcclusionShape(none, SPOT, d), d));
			FluidState f = s.getFluidState();
			if (!f.isEmpty()) {
				fluid = f.getType().isSame(Fluids.WATER) ? 1 : f.getType().isSame(Fluids.LAVA) ? 2 : 0;
				if (fluid == 0) flags |= FOREIGN;
				if (fluid == 1) need |= 4;
				fluidHeight = f.getOwnHeight();
				fluidLayer = Terrain.layer(ItemBlockRenderTypes.getRenderLayer(f));
			}
			if (s.getRenderShape() == RenderShape.MODEL) {
				flags |= MODEL;
				layer = Terrain.layer(ItemBlockRenderTypes.getChunkRenderType(s));
				model = model(Minecraft.getInstance().getBlockRenderer().getBlockModel(s), s) + 1;
				if (model == 0) flags |= FOREIGN;
				for (Direction d : SIDES) if (s.skipRendering(s, d)) flags |= PICKY;
				if (s.hasOffsetFunction()) {
					offset = 1;
					offsetH = 0.25F;
					float most = 0.0F;
					for (int i = 0; i < 64; ++i) {
						BlockPos p = new BlockPos(i * 7, 0, i * 13);
						Vec3 v = s.getOffset(none, p);
						most = Math.max(most, (float) Math.max(Math.abs(v.x), Math.abs(v.z)));
						long r = Mth.getSeed(p.getX(), 0, p.getZ());
						if (v.y != 0.0) {
							offset = 2;
							offsetV = (float) (v.y / ((r >> 4 & 15L) / 15.0F - 1.0));
						}
					}
					if (most < 0.2F) offsetH = most; // kept closer to the middle
				}
				for (int[] o : new int[][] { { 0, 0, 0 }, { 0, -1, 0 }, { 0, 1, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 } }) {
					BlockPos p = new BlockPos(371, 64, -1213);
					if (s.getSeed(p) == Mth.getSeed(p.offset(o[0], o[1], o[2]))) {
						seed = o;
						break;
					}
				}
				need |= tints(s, tints);
			}
		} catch (RuntimeException e) {
			flags |= FOREIGN;
		}
		if ((flags & FOREIGN) != 0) System.out.println("the game builds sections with this block itself: " + s);
		if (needs.length <= id) needs = Arrays.copyOf(needs, id * 2);
		needs[id] = need;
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
		f32(offsetH);
		f32(offsetV);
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
			int kind = (c & 0xFFFFF0) == MARK ? (c & 15) + 1 : 0;
			if (kind != 0) need |= 1 << kind - 1;
			out.add(new int[] { kind, c & 0xFFFFFF });
		}
		return need;
	}

	private static final int MARK = 0x5A3C70;
	private static final BlockAndTintGetter ASKING = new BlockAndTintGetter() {
		@Override
		public float getShade(Direction d, boolean shade) {
			return 1.0F;
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return Minecraft.getInstance().level.getLightEngine();
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver r) {
			for (int i = 0; i < COLORS.length; ++i) if (r == COLORS[i]) return MARK + i;
			throw new IllegalStateException("a color the chunk thread doesn't know");
		}

		@Nullable
		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return Blocks.AIR.defaultBlockState();
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return Fluids.EMPTY.defaultFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinBuildHeight() {
			return -64;
		}
	};

	/** The number of a model, -1: one that isn't made of fixed pieces. */
	private int model(BakedModel m, BlockState s) {
		int known = this.models.getInt(m);
		if (known >= 0) return known;
		List<List<int[]>> parts = new ArrayList<>();
		boolean multi = m instanceof MultiPartBakedModel;
		if (multi) {
			for (Pair<Predicate<BlockState>, BakedModel> p : ((MultiPartBakedModel) m).eoSelectors()) {
				if (p.getLeft().test(s) && !variants(p.getRight(), s, parts)) return -1;
			}
		} else if (!variants(m, s, parts)) {
			return -1;
		}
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

	private boolean variants(BakedModel m, BlockState s, List<List<int[]>> parts) {
		List<int[]> out = new ArrayList<>();
		if (m instanceof WeightedBakedModel w) {
			for (var v : w.eoVariants()) {
				if (!(v.getData() instanceof SimpleBakedModel)) return false;
				out.add(new int[] { v.getWeight().asInt(), shape(v.getData(), s) });
			}
		} else if (m instanceof SimpleBakedModel) {
			out.add(new int[] { 1, shape(m, s) });
		} else {
			return false;
		}
		parts.add(out);
		return true;
	}

	private int shape(BakedModel m, BlockState s) {
		int known = this.shapes.getInt(m);
		if (known >= 0) return known;
		u8(3);
		u8(m.useAmbientOcclusion() ? 1 : 0);
		RandomSource r = RandomSource.create(42L);
		for (int i = 0; i < 7; ++i) {
			List<BakedQuad> quads = m.getQuads(s, i < 6 ? Direction.from3DDataValue(i) : null, r);
			u16(quads.size());
			for (BakedQuad q : quads) {
				int[] v = q.getVertices();
				for (int c = 0; c < 4; ++c) for (int j = 0; j < 6; ++j) u32(v[c * 8 + j]); // position, color, place in the texture
				u8(q.getDirection().get3DDataValue() | (q.isShade() ? 8 : 0));
				u8(q.getTintIndex());
			}
		}
		this.shapes.put(m, this.shapeCount);
		return this.shapeCount++;
	}

	/** Glass against glass: does a's side show when b is there? */
	void side(List<BlockState> states, int a, int b, int d) {
		BlockState x = states.get(a), y = states.get(b);
		u8(6);
		u16(a);
		u16(b);
		u8(d);
		u8(x.skipRendering(y, Direction.from3DDataValue(d)) ? 1 : 0);
	}

	private static int[] raw = new int[4096];

	/** The numbers of all blocks in a section. Returns which biome colors they need. */
	static int blocks(LevelChunkSection s, short[] to) {
		s.getStates().eoStorage().unpack(raw);
		var palette = s.getStates().eoPalette();
		int need = 0, lastRaw = -1, lastId = 0;
		int[] known = new int[64];
		for (int i = 0; i < 4096; ++i) {
			int v = raw[i];
			if (v != lastRaw) {
				lastRaw = v;
				int k = v < 64 ? known[v] : 0;
				if (k == 0) {
					k = Terrain.id(palette.valueFor(v)) + 1;
					need |= needs[k - 1];
					if (v < 64) known[v] = k;
				}
				lastId = k - 1;
			}
			to[i] = (short) lastId;
		}
		return need;
	}

	static <E extends BlockEntity> void blockEntity(E e, List<BlockEntity> all, List<BlockEntity> far) {
		BlockEntityRenderer<E> r = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(e);
		if (r == null) return;
		all.add(e);
		if (r.shouldRenderOffScreen(e)) far.add(e);
	}
}
