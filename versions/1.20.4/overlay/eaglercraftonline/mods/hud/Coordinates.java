package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import net.minecraft.Util;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

public final class Coordinates extends HudMod.Lines {
	private final Setting.Toggle whole = this.add(new Setting.Toggle("whole", "Whole Numbers", false));
	private final Setting.Toggle biome = this.add(new Setting.Toggle("biome", "Biome", false));

	public Coordinates() {
		super("coordinates", "Coordinates", "Where you are", true, 0.0, 0.05);
	}

	private String number(double v) {
		if (this.whole.on) return Integer.toString(Mth.floor(v));
		long n = Math.round(Math.abs(v) * 10.0);
		return (v < 0 && n != 0 ? "-" : "") + n / 10 + "." + n % 10;
	}

	private String biome(BlockPos at) {
		return mc.level.getBiome(at).unwrapKey().map(k -> I18n.get(Util.makeDescriptionId("biome", k.location()))).orElse("");
	}

	@Override
	protected String[] lines(boolean example) {
		if (mc.player == null || mc.level == null) return this.biome.on ? new String[] { this.number(128.5) + "  " + this.number(64.0) + "  " + this.number(-256.5), "Plains" } : new String[] { this.number(128.5) + "  " + this.number(64.0) + "  " + this.number(-256.5) };
		String at = this.number(mc.player.getX()) + "  " + this.number(mc.player.getY()) + "  " + this.number(mc.player.getZ());
		return this.biome.on ? new String[] { at, this.biome(mc.player.blockPosition()) } : new String[] { at };
	}
}
