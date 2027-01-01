package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

/** Runs without holding the sprint key. Everything that stops a sprint still does. */
public final class ToggleSprint extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "On/Off Key", g -> g.keyBindSprintMod));
	public ToggleSprint() {
		super("sprint", "Toggle Sprint", "Always sprint when you walk", true);
	}
}
