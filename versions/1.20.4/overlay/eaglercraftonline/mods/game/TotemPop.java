package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class TotemPop extends Mod {
	private final Setting.Amount size = this.add(new Setting.Amount("size", "Size", 0, 100, 10, 30, "%"));
	private final Setting.Amount speed = this.add(new Setting.Amount("speed", "Speed", 1, 4, 0.5, 2, "x"));
	private final Setting.Toggle dust = this.add(new Setting.Toggle("dust", "Fewer Particles", true));

	public TotemPop() {
		super("totempop", "Totem Pop", "A totem that saves you does not fill the whole screen", false);
		this.group("PvP");
	}

	/** How far it goes in one tick, of 40. */
	public int step() {
		return this.isOn() ? (int) Math.round(this.speed.value) : 1;
	}

	public float size() {
		return this.isOn() ? (float) this.size.value / 100.0F : 1.0F;
	}

	public int dust() {
		return this.isOn() && this.dust.on ? 4 : 30;
	}
}
