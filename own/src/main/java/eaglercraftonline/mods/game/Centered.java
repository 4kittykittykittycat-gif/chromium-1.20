package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;

public final class Centered extends Mod {
	public Centered() {
		super("centered", "Centered Crosshair", "Puts the crosshair on the exact middle of the screen", false);
		this.group("PvP");
	}

	/** How far the crosshair has to move, in units of the menu, so that its middle is the middle of the window. */
	public double x() {
		return this.isOn() ? mc.mainWindow.getFramebufferWidth() / 2.0 / mc.mainWindow.getGuiScaleFactor() - (mc.mainWindow.getScaledWidth() - 15) / 2 - 7.5 : 0.0;
	}

	public double y() {
		return this.isOn() ? mc.mainWindow.getFramebufferHeight() / 2.0 / mc.mainWindow.getGuiScaleFactor() - (mc.mainWindow.getScaledHeight() - 15) / 2 - 7.5 : 0.0;
	}
}
