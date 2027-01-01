package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;
import net.minecraft.util.math.MathHelper;

public final class Direction extends HudMod.Lines {
	private static final String[] NAMES = { "South", "South West", "West", "North West", "North", "North East", "East", "South East" };

	public Direction() {
		super("direction", "Direction", "Which way you look", false, 0.5, 0.0);
	}

	@Override
	protected String[] lines(boolean example) {
		if (mc.player == null) return new String[] { "North" };
		return new String[] { NAMES[MathHelper.floor(mc.player.rotationYaw / 45.0F + 0.5F) & 7] };
	}
}
