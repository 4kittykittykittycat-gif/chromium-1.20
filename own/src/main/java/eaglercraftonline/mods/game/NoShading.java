package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;

public final class NoShading extends Mod {
	public NoShading() {
		super("noshading", "No Shading", "Every side of a block is equally bright", false);
		this.group("Visuals");
	}

	@Override
	protected void switched() {
		if (mc.currentScreen instanceof eaglercraftonline.mods.ModsScreen) mc.execute(() -> mc.reloadResources()); // the sides' brightness is part of the block models
	}
}
