package eaglercraftonline;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;

/**
 * The colors of grass, leaves and water are a mix of the places around a block. For a whole section the game asked 6,400 times which
 * biome is somewhere, for only 400 places: more than half of what there was to do while one moves. Here the answers stay until a
 * chunk changes (BlockTintCache forgets then too), so the colors are the same as before.
 */
public final class TintMemo {
	private static final int SIZE = 8192;
	private static final ColorResolver[] resolvers = new ColorResolver[8];
	private static final long[][] places = new long[8][];
	private static final int[][] colors = new int[8][], when = new int[8][];
	private static int now = 1, count;
	// where put() writes
	private static int memo, slot;
	private static long place;
	/** What at() has found. */
	public static int color;

	private TintMemo() {
	}

	/** Chunks or biomes are others now. */
	public static void forget() {
		++now;
	}

	public static boolean at(ColorResolver r, BlockPos p) {
		int m = 0;
		while (m < count && resolvers[m] != r) ++m;
		if (m == count) {
			if (m == resolvers.length) m = count = 0;
			resolvers[m] = r;
			places[m] = new long[SIZE];
			colors[m] = new int[SIZE];
			when[m] = new int[SIZE];
			++count;
		}
		int x = p.getX(), y = p.getY(), z = p.getZ(), i = x & 31 | (z & 31) << 5 | ((y >> 4 ^ y) & 7) << 10;
		memo = m;
		slot = i;
		place = p.asLong();
		if (when[m][i] != now || places[m][i] != place) return false;
		color = colors[m][i];
		return true;
	}

	/** The color of the place that was asked for last. */
	public static void put(int c) {
		places[memo][slot] = place;
		colors[memo][slot] = color = c;
		when[memo][slot] = now;
	}
}
