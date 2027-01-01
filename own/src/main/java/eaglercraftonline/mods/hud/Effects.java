package eaglercraftonline.mods.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.EffectUtils;

public final class Effects extends HudMod {
	private final Setting.Toggle names = this.add(new Setting.Toggle("names", "Names", true));

	public Effects() {
		super("effects", "Potion Effects", "What works on you, and how long", false, 1.0, 0.02);
	}

	private List<EffectInstance> list(boolean example) {
		List<EffectInstance> l = mc.player == null ? new ArrayList<>() : new ArrayList<>(mc.player.getActivePotionEffects());
		if (l.isEmpty() && example) {
			l.add(new EffectInstance(net.minecraft.potion.Effects.SPEED, 1800, 1));
			l.add(new EffectInstance(net.minecraft.potion.Effects.STRENGTH, 900, 0));
		}
		return l;
	}

	private static String title(EffectInstance e) {
		int n = e.getAmplifier();
		return I18n.format(e.getPotion().getName()) + (n > 0 && n < 10 ? " " + I18n.format("enchantment.level." + (n + 1)) : "");
	}

	private static String time(EffectInstance e) {
		return EffectUtils.getPotionDurationString(e, 1.0F);
	}

	@Override
	public int width(boolean example) {
		int w = 0;
		for (EffectInstance e : this.list(example)) w = Math.max(w, 21 + Math.max(this.names.on ? wide(title(e)) : 0, wide(time(e))));
		return w;
	}

	@Override
	public int height(boolean example) {
		return this.list(example).size() * 21 - 3;
	}

	@Override
	protected void draw(boolean example) {
		List<EffectInstance> l = this.list(example);
		GlStateManager.enableBlend();
		mc.getTextureManager().bindTexture(AtlasTexture.LOCATION_EFFECTS_TEXTURE);
		for (int i = 0; i < l.size(); ++i) AbstractGui.blit(0, i * 21, 0, 18, 18, mc.getPotionSpriteUploader().getSprite(l.get(i).getPotion()));
		for (int i = 0; i < l.size(); ++i) {
			EffectInstance e = l.get(i);
			boolean soon = e.getDuration() < 200 && (e.getDuration() / 5 & 1) == 0;
			if (this.names.on) text(title(e), 21, i * 21, 0xFFFFFF);
			text(time(e), 21, i * 21 + (this.names.on ? 10 : 5), soon ? 0xFF5555 : 0xAAAAAA);
		}
	}
}
