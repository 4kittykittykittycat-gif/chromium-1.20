package eaglercraftonline.mods.hud;

import eaglercraftonline.EaglercraftOnlineNet;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;

public final class Clock extends HudMod.Lines {
	private final Setting.Choice form = this.add(new Setting.Choice("form", "Shows", 0, "9:41 PM", "21:41"));

	public Clock() {
		super("clock", "Clock", "The time where you live", false, 1.0, 1.0);
	}

	@Override
	protected String[] lines(boolean example) {
		String t = EaglercraftOnlineNet.call("__eaglercraftOnlineClock", this.form.value == 0 ? "12" : "24");
		return t == null || t.isEmpty() ? new String[0] : new String[] { t };
	}
}
