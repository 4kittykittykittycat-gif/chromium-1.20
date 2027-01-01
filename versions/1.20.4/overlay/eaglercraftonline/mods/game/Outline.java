package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ThickLines;

public final class Outline extends Mod {
	private final Setting.Color color = this.add(new Setting.Color("color", "Color", 10));
	private final Setting.Amount wide = this.add(new Setting.Amount("wide", "Line", 1, 6, 0.5, 2.5, ""));

	public Outline() {
		super("outline", "Block Outline", "The lines around the block you look at", false);
	}

	public RenderType line() {
		return this.isOn() ? ThickLines.of(this.wide.value) : RenderType.lines();
	}

	/** One part of its color, 0 to 1. part: 16 red, 8 green, 0 blue. */
	public float part(int part) {
		return this.isOn() ? (this.color.rgb() >> part & 255) / 255.0F : 0.0F;
	}

	public float alpha() {
		return this.isOn() ? 0.9F : 0.4F;
	}
}
