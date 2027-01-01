package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class TotemPop extends Mod {
	public final Setting.Amount size = this.add(new Setting.Amount("size", "Size", 0, 100, 10, 30, "%"));
	public final Setting.Amount speed = this.add(new Setting.Amount("speed", "Speed", 1, 4, 0.5, 2, "x"));
	public final Setting.Toggle dust = this.add(new Setting.Toggle("dust", "Fewer Particles", true));

	public TotemPop() {
		super("totempop", "Totem Pop", "A totem that saves you does not fill the whole screen", false);
		this.group("PvP");
	}
}
