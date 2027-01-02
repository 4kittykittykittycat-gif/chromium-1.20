package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class Glint extends Mod {
	private final Setting.Color color = this.add(new Setting.Color("color", "Color", 15));
	private final Setting.Amount much = this.add(new Setting.Amount("much", "Strength", 0, 100, 10, 50, "%"));
	private final Setting.Toggle armor = this.add(new Setting.Toggle("armor", "On Armor", true));
	private final Setting.Toggle items = this.add(new Setting.Toggle("items", "On Items", true));

	public Glint() {
		super("glint", "Enchant Glint", "The shine on enchanted things: color, strength or none", false);
		this.group("Visuals");
	}

	/** Nothing to draw at all. */
	public boolean none(boolean worn) {
		return this.isOn() && (this.much.value <= 0 || !(worn ? this.armor : this.items).on);
	}

	/** One part of its color, 0 to 1. The game draws the shine times itself, so the root of it is what one sees as chosen. part: 16 red, 8 green, 0 blue. */
	public float part(int part, float was) {
		return this.isOn() ? (float) Math.sqrt((this.color.rgb() >> part & 255) / 255.0F * this.much.value / 100.0F) : was;
	}

	public int argb(int was) {
		return this.isOn() ? 0xFF000000 | (int) (this.part(16, 0) * 255) << 16 | (int) (this.part(8, 0) * 255) << 8 | (int) (this.part(0, 0) * 255) : was;
	}
}
