package eaglercraftonline.mods.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Food;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;

/** What food does, shown where the hunger is: saturation as a gold edge, and what the food in your hand would give. */
public final class AppleSkin extends Mod {
	private final Setting.Toggle saturation = this.add(new Setting.Toggle("saturation", "Show Saturation", true));
	private final Setting.Toggle food = this.add(new Setting.Toggle("food", "Food Preview", true));
	private final Setting.Toggle health = this.add(new Setting.Toggle("health", "Health Preview", true));
	private final Setting.Toggle items = this.add(new Setting.Toggle("items", "Values on Items", true));
	private final Setting.Amount speed = this.add(new Setting.Amount("speed", "Flash Speed", 0, 3, 0.5, 1, "x"));
	// the edge of the hunger picture, 9 rows of 9: where the gold goes
	private static final int[] EDGE = { 0x060, 0x090, 0x108, 0x104, 0x084, 0x044, 0x03b, 0x005, 0x006 };

	public AppleSkin() {
		super("appleskin", "AppleSkin", "What food gives you, on the hunger bar", true);
	}

	private static Food held(PlayerEntity p) {
		ItemStack s = p.getHeldItemMainhand();
		if (!s.isFood()) s = p.getHeldItemOffhand();
		if (!s.isFood()) return null;
		Food f = s.getItem().getFood();
		return f != null && p.canEat(f.canEatWhenFull()) ? f : null;
	}

	private float flash() {
		if (this.speed.value == 0) return 0.6F;
		double t = (System.nanoTime() / 1.0e9) * this.speed.value * Math.PI;
		return (float) (0.35 + 0.35 * Math.sin(t));
	}

	/** After the hunger bar. right, top: where the bar ends and begins. */
	public void food(AbstractGui gui, PlayerEntity p, int right, int top) {
		int have = p.getFoodStats().getFoodLevel();
		float sat = p.getFoodStats().getSaturationLevel();
		Food f = this.food.on ? held(p) : null;
		if (f != null && have < 20) {
			int then = Math.min(20, have + f.getHealing()), at = p.isPotionActive(Effects.HUNGER) ? 52 : 16;
			GlStateManager.enableBlend();
			GlStateManager.color4f(1.0F, 1.0F, 1.0F, this.flash());
			for (int k = have / 2; k < 10 && k * 2 < then; ++k) gui.blit(right - k * 8 - 9, top, k * 2 + 1 == then ? at + 45 : at + 36, 27, 9, 9);
			GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		}
		if (!this.saturation.on) return;
		gold(sat, right, top, 0xFF);
		if (f != null) {
			float then = Math.min(Math.min(20, have + f.getHealing()), sat + f.getHealing() * f.getSaturation() * 2.0F);
			if (then > sat) gold(then, right, top, (int) (this.flash() * 255.0F));
		}
	}

	private static void gold(float sat, int right, int top, int alpha) {
		if (alpha < 8) return;
		int c = alpha << 24 | 0xFFC83C;
		for (int k = 0; k < 10 && k * 2 < sat; ++k) {
			int x = right - k * 8 - 9, cols = Math.min(9, (int) Math.ceil((sat / 2.0F - k) * 9.0F));
			for (int r = 0; r < 9; ++r) for (int q = 0; q < 9; ++q) {
				if ((EDGE[r] >> 8 - q & 1) == 0 || 9 - q > cols) continue;
				int to = q + 1;
				while (to < 9 && (EDGE[r] >> 8 - to & 1) != 0) ++to;
				AbstractGui.fill(x + q, top + r, x + to, top + r + 1, c);
				q = to;
			}
		}
		GlStateManager.enableBlend();
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		mc.getTextureManager().bindTexture(AbstractGui.GUI_ICONS_LOCATION);
	}

	/** Hearts that come back from this food, in half hearts. */
	private static float heals(PlayerEntity p, Food f) {
		float h = 0.0F;
		for (org.apache.commons.lang3.tuple.Pair<EffectInstance, Float> e : f.getEffects())
			if (e.getLeft() != null && e.getLeft().getPotion() == Effects.REGENERATION) h += e.getLeft().getDuration() / Math.max(1, 50 >> e.getLeft().getAmplifier());
		int food = Math.min(20, p.getFoodStats().getFoodLevel() + f.getHealing());
		float sat = Math.min(food, p.getFoodStats().getSaturationLevel() + f.getHealing() * f.getSaturation() * 2.0F);
		if (food >= 18) h += sat / 6.0F + Math.max(0, food - 17) * 4.0F / 6.0F;
		return h;
	}

	/** After the hearts. left, top: the first heart of the lowest row. rows lie step apart. */
	public void health(AbstractGui gui, PlayerEntity p, int left, int top, int step) {
		if (!this.health.on || p.getHealth() >= p.getMaxHealth() || p.isPotionActive(Effects.POISON) || p.isPotionActive(Effects.WITHER)) return;
		Food f = held(p);
		if (f == null) return;
		int have = (int) Math.ceil(p.getHealth()), then = (int) Math.ceil(Math.min(p.getMaxHealth(), p.getHealth() + heals(p, f)));
		if (then <= have) return;
		GlStateManager.enableBlend();
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, this.flash());
		for (int k = have / 2; k * 2 < then; ++k) gui.blit(left + k % 10 * 8, top - k / 10 * step, k * 2 + 1 == then ? 61 : 52, 0, 9, 9);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** One more line on an item you can eat. */
	public String line(ItemStack s) {
		if (!this.isOn() || !this.items.on || !s.isFood() || s.getItem().getFood() == null) return null;
		Food f = s.getItem().getFood();
		float sat = Math.round(f.getHealing() * f.getSaturation() * 20.0F) / 10.0F;
		return "\u00a77+" + f.getHealing() + " food  \u00a76+" + (sat == (int) sat ? Integer.toString((int) sat) : Float.toString(sat)) + " saturation";
	}

	@Override
	protected int previewTall() {
		return 44;
	}

	@Override
	protected void preview(int w, int h) {
		int r = w / 2 + 41, y = 11;
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		mc.getTextureManager().bindTexture(AbstractGui.GUI_ICONS_LOCATION);
		for (int k = 0; k < 10; ++k) AbstractGui.blit(r - k * 8 - 9, y, 16, 27, 9, 9, 256, 256);
		for (int k = 0; k < 6; ++k) AbstractGui.blit(r - k * 8 - 9, y, 52, 27, 9, 9, 256, 256);
		if (this.food.on) {
			GlStateManager.color4f(1.0F, 1.0F, 1.0F, this.flash());
			for (int k = 6; k < 8; ++k) AbstractGui.blit(r - k * 8 - 9, y, 52, 27, 9, 9, 256, 256);
			GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		}
		if (this.saturation.on) gold(9.0F, r, y, 0xFF);
		String s = "+4 food  +9.6 saturation";
		mc.fontRenderer.drawString(s, (w - mc.fontRenderer.getStringWidth(s)) / 2, y + 16, 0xA0A5B0);
	}
}
