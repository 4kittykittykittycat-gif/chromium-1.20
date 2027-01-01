package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class Outline extends Mod {
	public final Setting.Color color = this.add(new Setting.Color("color", "Color", 10));
	public final Setting.Amount wide = this.add(new Setting.Amount("wide", "Line", 1, 6, 0.5, 2.5, ""));

	public Outline() {
		super("outline", "Block Outline", "The lines around the block you look at", false);
	}
}
