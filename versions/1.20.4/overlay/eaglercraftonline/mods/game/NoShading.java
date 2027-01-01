package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;

public final class NoShading extends Mod {
	public NoShading() {
		super("noshading", "No Shading", "Every side of a block is equally bright", false);
		this.group("Visuals");
	}

	@Override
	protected void switched() {
		if (mc.level != null && mc.levelRenderer != null) mc.levelRenderer.allChanged(); // the sides' brightness is part of the chunks
	}
}
