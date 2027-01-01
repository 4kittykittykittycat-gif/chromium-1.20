package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.Flat;
import eaglercraftonline.mods.Game;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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

	/** What you hold and could eat now, or null. */
	private static ItemStack held(Player p) {
		ItemStack s = p.getMainHandItem();
		if (!Game.eatable(s)) s = p.getOffhandItem();
		return Game.eatable(s) && p.canEat(Game.eatableWhenFull(s)) ? s : null;
	}

	private float flash() {
		if (this.speed.value == 0) return 0.6F;
		double t = (System.nanoTime() / 1.0e9) * this.speed.value * Math.PI;
		return (float) (0.35 + 0.35 * Math.sin(t));
	}

	/** After the hunger bar. right, top: where the bar ends and begins. */
	public void food(GuiGraphics g, Player p, int right, int top) {
		Flat.g = g;
		this.eater = p;
		this.barX = right;
		this.barY = top;
		g.drawManaged(this.bar);
	}

	private Player eater;
	private int barX, barY;
	private final Runnable bar = () -> this.food(this.eater, this.barX, this.barY);

	private void food(Player p, int right, int top) {
		int have = p.getFoodData().getFoodLevel();
		float sat = p.getFoodData().getSaturationLevel();
		ItemStack f = this.food.on ? held(p) : null;
		if (f != null && have < 20) {
			int then = Math.min(20, have + Game.nutrition(f));
			boolean hunger = p.hasEffect(MobEffects.HUNGER);
			Flat.g.setColor(1.0F, 1.0F, 1.0F, this.flash());
			for (int k = have / 2; k < 10 && k * 2 < then; ++k) Game.food(right - k * 8 - 9, top, k * 2 + 1 == then ? 1 : 2, hunger);
			Flat.g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		}
		if (!this.saturation.on) return;
		gold(sat, right, top, 0xFF);
		if (f != null) {
			float then = Math.min(Math.min(20, have + Game.nutrition(f)), sat + Game.saturation(f));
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
				Flat.fill(x + q, top + r, x + to, top + r + 1, c);
				q = to;
			}
		}
	}

	/** Hearts that come back from this food, in half hearts. */
	private static float heals(Player p, ItemStack f) {
		float h = Game.regeneration(f);
		int food = Math.min(20, p.getFoodData().getFoodLevel() + Game.nutrition(f));
		float sat = Math.min(food, p.getFoodData().getSaturationLevel() + Game.saturation(f));
		if (food >= 18) h += sat / 6.0F + Math.max(0, food - 17) * 4.0F / 6.0F;
		return h;
	}

	/** After the hearts. left, top: the first heart of the lowest row. rows lie step apart. */
	public void health(GuiGraphics g, Player p, int left, int top, int step) {
		if (!this.health.on || p.getHealth() >= p.getMaxHealth() || p.hasEffect(MobEffects.POISON) || p.hasEffect(MobEffects.WITHER)) return;
		ItemStack f = held(p);
		if (f == null) return;
		int have = (int) Math.ceil(p.getHealth()), then = (int) Math.ceil(Math.min(p.getMaxHealth(), p.getHealth() + heals(p, f)));
		if (then <= have) return;
		Flat.g = g;
		g.setColor(1.0F, 1.0F, 1.0F, this.flash());
		for (int k = have / 2; k * 2 < then; ++k) Game.heart(left + k % 10 * 8, top - k / 10 * step, k * 2 + 1 == then);
		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** One more line on an item you can eat. */
	public String line(ItemStack s) {
		if (!this.isOn() || !this.items.on || !Game.eatable(s)) return null;
		float sat = Math.round(Game.saturation(s) * 10.0F) / 10.0F;
		return "\u00a77+" + Game.nutrition(s) + " food  \u00a76+" + (sat == (int) sat ? Integer.toString((int) sat) : Float.toString(sat)) + " saturation";
	}

	@Override
	protected int previewTall() {
		return 44;
	}

	@Override
	protected void preview(int w, int h) {
		int r = w / 2 + 41, y = 11;
		for (int k = 0; k < 10; ++k) Game.food(r - k * 8 - 9, y, 0, false);
		for (int k = 0; k < 6; ++k) Game.food(r - k * 8 - 9, y, 2, false);
		if (this.food.on) {
			Flat.g.setColor(1.0F, 1.0F, 1.0F, this.flash());
			for (int k = 6; k < 8; ++k) Game.food(r - k * 8 - 9, y, 2, false);
			Flat.g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		}
		if (this.saturation.on) gold(9.0F, r, y, 0xFF);
		Flat.middle("+4 food  +9.6 saturation", w / 2, y + 16, 0xA0A5B0);
	}
}
