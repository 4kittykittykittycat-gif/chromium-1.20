package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import net.minecraft.util.math.MathHelper;

public final class Coordinates extends HudMod.Lines {
	private final Setting.Toggle whole = this.add(new Setting.Toggle("whole", "Whole Numbers", false));
	private final Setting.Toggle biome = this.add(new Setting.Toggle("biome", "Biome", false));

	public Coordinates() {
		super("coordinates", "Coordinates", "Where you are", true, 0.0, 0.05);
	}

	private String number(double v) {
		if (this.whole.on) return Integer.toString(MathHelper.floor(v));
		long n = Math.round(Math.abs(v) * 10.0);
		return (v < 0 && n != 0 ? "-" : "") + n / 10 + "." + n % 10;
	}

	@Override
	protected void switched() {
		if (mc.gameSettings != null) mc.gameSettings.showXYZ = this.isOn();
	}

	@Override
	protected String[] lines(boolean example) {
		if (mc.player == null || mc.world == null) return this.biome.on ? new String[] { this.number(128.5) + "  " + this.number(64.0) + "  " + this.number(-256.5), "Plains" } : new String[] { this.number(128.5) + "  " + this.number(64.0) + "  " + this.number(-256.5) };
		String at = this.number(mc.player.posX) + "  " + this.number(mc.player.posY) + "  " + this.number(mc.player.posZ);
		return this.biome.on ? new String[] { at, mc.world.getBiome(mc.player.getPosition()).getDisplayName().getFormattedText() } : new String[] { at };
	}
}
