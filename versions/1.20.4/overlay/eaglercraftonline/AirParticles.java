package eaglercraftonline;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * The particles that float in the air of some biomes (in the Nether). Twenty times a second the game looked for them at 1,334 places
 * around you, and each time it worked out to the block which biome that is. Now it looks at the biome of these 4 by 4 by 4 blocks
 * first, and where there are no such particles that's all.
 */
public final class AirParticles {
	private AirParticles() {
	}

	public static boolean maybe(ClientLevel l, BlockPos p) {
		return l.getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).value().getAmbientParticle().isPresent();
	}
}
