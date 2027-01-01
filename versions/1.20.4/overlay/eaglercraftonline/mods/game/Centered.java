package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;

public final class Centered extends Mod {
	public Centered() {
		super("centered", "Centered Crosshair", "Puts the crosshair on the exact middle of the screen", false);
		this.group("PvP");
	}

	/** How far the crosshair has to move, in units of the menu, so that its middle is the middle of the window. */
	public double x() {
		return this.isOn() ? mc.getWindow().getWidth() / 2.0 / mc.getWindow().getGuiScale() - (mc.getWindow().getGuiScaledWidth() - 15) / 2 - 7.5 : 0.0;
	}

	public double y() {
		return this.isOn() ? mc.getWindow().getHeight() / 2.0 / mc.getWindow().getGuiScale() - (mc.getWindow().getGuiScaledHeight() - 15) / 2 - 7.5 : 0.0;
	}
}
