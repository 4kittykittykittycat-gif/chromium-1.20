package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;

public final class Fps extends HudMod.Lines {
	public Fps() {
		super("fps", "FPS", "Frames per second", true, 0.0, 0.0);
	}

	@Override
	protected String[] lines(boolean example) {
		return new String[] { mc.getFps() + " FPS" };
	}
}
