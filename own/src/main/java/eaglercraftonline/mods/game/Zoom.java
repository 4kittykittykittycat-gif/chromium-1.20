package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class Zoom extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "Key", g -> g.keyBindZoom));
	public final Setting.Amount much = this.add(new Setting.Amount("much", "How Close", 2, 10, 1, 4, "x"));

	public Zoom() {
		super("zoom", "Zoom", "Hold the key, the wheel goes closer", true);
	}

	public double target() {
		return 1.0 / this.much.value;
	}
}
