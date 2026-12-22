package eaglercraftonline;

import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Is the land where the player is going already here? Only asked in the player's own world: a server decides that by itself. */
public final class LandAhead {

	private LandAhead() {
	}

	public static boolean isThere(Entity who, Vec3 way) {
		if (!Minecraft.getInstance().hasSingleplayerServer()) {
			return true;
		}
		// One block further than the step, because the world also looks at the blocks next to the player.
		double x = who.getX() + way.x;
		double z = who.getZ() + way.z;
		double side = who.getBbWidth() / 2.0 + 1.0;
		return isThere(who.level(), x + Math.copySign(side, way.x), z + Math.copySign(side, way.z));
	}

	private static boolean isThere(Level level, double x, double z) {
		return level.getChunkSource().getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z), false) != null;
	}

}
