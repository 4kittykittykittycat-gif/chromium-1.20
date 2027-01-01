package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;
import net.minecraft.client.Minecraft;

public final class Fps extends HudMod.Lines {
	public Fps() {
		super("fps", "FPS", "Frames per second", true, 0.0, 0.0);
	}

	@Override
	protected void switched() {
		if (mc.gameSettings != null) mc.gameSettings.showFps = this.isOn(); // the switch in the game's own options
	}

	@Override
	protected String[] lines(boolean example) {
		return new String[] { Minecraft.getDebugFPS() + " FPS" };
	}
}
