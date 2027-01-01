package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class Fullbright extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "On/Off Key", g -> g.keyBindFullbright));
	public Fullbright() {
		super("fullbright", "Fullbright", "See in the dark", false);
	}
}
