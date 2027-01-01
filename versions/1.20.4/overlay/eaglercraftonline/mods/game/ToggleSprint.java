package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

/** Runs without holding the sprint key. Everything that stops a sprint still does. The same switch as Minecraft's own option. */
public final class ToggleSprint extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "On/Off Key", g -> g.keySprintMod));

	public ToggleSprint() {
		super("sprint", "Toggle Sprint", "Always sprint when you walk", true);
	}

	@Override
	protected void switched() {
		mc.options.toggleSprint().set(this.isOn());
	}
}
