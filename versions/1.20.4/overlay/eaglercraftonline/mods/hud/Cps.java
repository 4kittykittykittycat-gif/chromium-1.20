package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.Clicks;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;

public final class Cps extends HudMod.Lines {
	private final Setting.Toggle right = this.add(new Setting.Toggle("right", "Right Button Too", true));

	public Cps() {
		super("cps", "CPS", "Clicks per second", false, 0.0, 0.19);
	}

	@Override
	protected String[] lines(boolean example) {
		return new String[] { Clicks.perSecond(0) + (this.right.on ? " | " + Clicks.perSecond(1) : "") + " CPS" };
	}
}
