package eaglercraftonline.mods.game;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class Glint extends Mod {
	private final Setting.Color color = this.add(new Setting.Color("color", "Color", 15));
	private final Setting.Amount much = this.add(new Setting.Amount("much", "Strength", 0, 100, 10, 50, "%"));
	private final Setting.Toggle armor = this.add(new Setting.Toggle("armor", "On Armor", true));
	private final Setting.Toggle items = this.add(new Setting.Toggle("items", "On Items", true));
	// Minecraft's two pictures without their purple, so that every color can be put on them: for items, for what is worn or held
	private final DynamicTexture[] gray = new DynamicTexture[2];
	private float alpha;
	private boolean busy;

	public Glint() {
		super("glint", "Enchant Glint", "The shine on enchanted things: color, strength or none", false);
		this.group("Visuals");
	}

	/** Nothing to draw at all. */
	public boolean none(boolean worn) {
		return this.isOn() && (this.much.value <= 0 || !(worn ? this.armor : this.items).on);
	}

	/** One part of its color, 0 to 1. The game draws the shine times itself, so the root of it is what one sees as chosen. part: 16 red, 8 green, 0 blue. */
	private float part(int part) {
		return (float) Math.sqrt((this.color.rgb() >> part & 255) / 255.0F * this.much.value / 100.0F);
	}

	/** The game is about to draw a glint, its picture is chosen already. */
	public void begin() {
		if (!this.isOn()) return;
		int i = RenderSystem.getShaderTexture(0) == mc.getTextureManager().getTexture(ItemRenderer.ENCHANTED_GLINT_ENTITY).getId() ? 1 : 0;
		if (this.gray[i] == null) this.gray[i] = gray(i == 1 ? ItemRenderer.ENCHANTED_GLINT_ENTITY : ItemRenderer.ENCHANTED_GLINT_ITEM);
		RenderSystem.setShaderTexture(0, this.gray[i].getId());
		RenderSystem.setShaderColor(this.part(16), this.part(8), this.part(0), 1.0F);
		this.alpha = RenderSystem.getShaderGlintAlpha();
		RenderSystem.setShaderGlintAlpha(1.0F);
		this.busy = true;
	}

	public void end() {
		if (!this.busy) return;
		this.busy = false;
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		RenderSystem.setShaderGlintAlpha(this.alpha);
	}

	private static DynamicTexture gray(ResourceLocation from) {
		NativeImage p = null;
		try (InputStream in = mc.getResourceManager().open(from)) {
			p = NativeImage.read(in);
		} catch (IOException e) {
			p = new NativeImage(1, 1, true);
		}
		int most = 1;
		for (int y = 0; y < p.getHeight(); ++y) for (int x = 0; x < p.getWidth(); ++x) most = Math.max(most, bright(p.getPixelRGBA(x, y)));
		for (int y = 0; y < p.getHeight(); ++y) for (int x = 0; x < p.getWidth(); ++x) {
			int b = bright(p.getPixelRGBA(x, y)) * 255 / most;
			p.setPixelRGBA(x, y, 0xFF000000 | b << 16 | b << 8 | b);
		}
		DynamicTexture t = new DynamicTexture(p);
		t.setFilter(true, false);
		return t;
	}

	private static int bright(int c) {
		return Math.max(c & 255, Math.max(c >> 8 & 255, c >> 16 & 255));
	}
}
