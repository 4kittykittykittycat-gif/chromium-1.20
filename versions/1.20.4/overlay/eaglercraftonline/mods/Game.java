package eaglercraftonline.mods;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** What the mods need from the game and what isn't the same in all versions. The mods themselves know nothing about that. */
public final class Game {
	private static final ResourceLocation[] FOOD = { new ResourceLocation("hud/food_empty"), new ResourceLocation("hud/food_half"), new ResourceLocation("hud/food_full") };
	private static final ResourceLocation[] HUNGER = { new ResourceLocation("hud/food_empty_hunger"), new ResourceLocation("hud/food_half_hunger"), new ResourceLocation("hud/food_full_hunger") };
	private static final ResourceLocation HEART = new ResourceLocation("hud/heart/full"), HALF_HEART = new ResourceLocation("hud/heart/half");

	private Game() {
	}

	// ---- pictures ----

	/** How much of the pictures shows from now on, 0 to 1. */
	public static void see(float much) {
		Flat.g.flush();
		Flat.g.setColor(1.0F, 1.0F, 1.0F, much);
	}

	private static void picture(ResourceLocation p, int x, int y) {
		Flat.g.flush(); // pictures are drawn at once, and everything before has to be there first
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		Flat.g.blitSprite(p, x, y, 9, 9);
	}

	/** One piece of the hunger bar. half: 0 empty, 1 half, 2 whole. */
	public static void food(int x, int y, int half, boolean hunger) {
		picture((hunger ? HUNGER : FOOD)[half], x, y);
	}

	public static void heart(int x, int y, boolean half) {
		picture(half ? HALF_HEART : HEART, x, y);
	}

	public static void effect(MobEffectInstance e, int x, int y) {
		Flat.g.flush();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		Flat.g.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(e.getEffect()));
	}

	/** An item as it looks in the hotbar. */
	public static void item(ItemStack s, int x, int y) {
		Flat.g.flush();
		Flat.g.renderItem(s, x, y);
	}

	// ---- effects ----

	public static String name(MobEffectInstance e) {
		int n = e.getAmplifier();
		return e.getEffect().getDisplayName().getString() + (n > 0 && n < 10 ? " " + I18n.get("enchantment.level." + (n + 1)) : "");
	}

	public static String time(MobEffectInstance e) {
		Minecraft mc = Minecraft.getInstance();
		return MobEffectUtil.formatDuration(e, 1.0F, mc.level == null ? 20.0F : mc.level.tickRateManager().tickrate()).getString();
	}

	public static MobEffectInstance speed() {
		return new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 1);
	}

	public static MobEffectInstance strength() {
		return new MobEffectInstance(MobEffects.DAMAGE_BOOST, 900, 0);
	}

	// ---- food ----

	public static boolean eatable(ItemStack s) {
		return s.isEdible() && s.getItem().getFoodProperties() != null;
	}

	public static boolean eatableWhenFull(ItemStack s) {
		return s.getItem().getFoodProperties().canAlwaysEat();
	}

	public static int nutrition(ItemStack s) {
		return s.getItem().getFoodProperties().getNutrition();
	}

	/** All of it, not the factor. */
	public static float saturation(ItemStack s) {
		FoodProperties f = s.getItem().getFoodProperties();
		return f.getNutrition() * f.getSaturationModifier() * 2.0F;
	}

	/** Half hearts that its regeneration gives back. */
	public static float regeneration(ItemStack s) {
		float h = 0.0F;
		for (Pair<MobEffectInstance, Float> e : s.getItem().getFoodProperties().getEffects())
			if (e.getFirst().getEffect() == MobEffects.REGENERATION) h += e.getFirst().getDuration() / Math.max(1, 50 >> e.getFirst().getAmplifier());
		return h;
	}
}
