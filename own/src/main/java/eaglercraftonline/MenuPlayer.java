package eaglercraftonline;

import com.mojang.blaze3d.platform.GlStateManager;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.SkinPreviewRenderer;
import net.lax1dude.eaglercraft.profile.Spin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;

/** You in the main menu, in everything you wear: standing next to the buttons, on the same line, with your name above. Hold the mouse on yourself and drag to turn. */
public final class MenuPlayer {
	private static final Spin spin = new Spin(-24.0F); // a bit towards the buttons. Stays the way it was left when you come back to the menu
	private static final ResourceLocation SHADOW = new ResourceLocation("textures/misc/shadow.png");
	private static final float TALL = 122.0F, GAP = 12.0F;

	static float x, feet, tall, over; // for the tests

	private MenuPlayer() {
	}

	/**
	 * right: where the buttons end, bottom: the line they stand on. Always the same place and size next to the buttons, whatever
	 * the window looks like. Only when there is no room it gets smaller, and in a very narrow window there are only the buttons.
	 */
	public static void render(int right, int bottom, int width) {
		ResourceLocation skin = EaglerProfile.getActiveSkinResourceLocation();
		ResourceLocation worn = ChromiumLook.preview(skin).skin;
		over = worn == null ? 0.0F : Hats.over(worn) / 2.0F;
		FontRenderer font = Minecraft.getInstance().fontRenderer;
		float room = width - right - GAP - 8.0F;
		// with everything on top never higher than the line under the logo
		float t = Math.min(Math.min(TALL, room / 0.6F), (bottom - 100.0F) / (1.0F + over) + 24.0F);
		tall = t < 60.0F ? 0.0F : t;
		if (tall == 0.0F) return;
		String name = ChromiumTag.me();
		int wide = font.getStringWidth(name);
		// the widest of the two decides how far from the buttons, so the name never lies on them
		float half = Math.max(tall * 0.3F, wide / 2.0F + 3.0F);
		x = right + GAP + half;
		if (x + half > width - 4.0F) x = Math.max(right + GAP + tall * 0.3F, width - 4.0F - half);
		feet = bottom;

		GlStateManager.enableBlend();
		GlStateManager.enableTexture();
		GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 0.85F);
		Minecraft.getInstance().getTextureManager().bindTexture(SHADOW);
		int sw = Math.round(tall * 0.62F), sh = Math.round(tall * 0.13F);
		AbstractGui.blit(Math.round(x) - sw / 2, Math.round(feet) - sh / 2, 0.0F, 0.0F, sw, sh, sw, sh);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);

		SkinPreviewRenderer.render(x, feet, tall, spin.yaw(), EaglerProfile.getActiveSkinModel(), skin, ChromiumLook.myCape());

		if (wide + 6 <= width - 4 - right - 4) {
			int nx = Math.round(x - wide / 2.0F), ny = Math.round(feet - tall * (1.0F + over)) - 15;
			GlStateManager.enableBlend();
			AbstractGui.fill(nx - 3, ny - 2, nx + wide + 3, ny + 10, 0x60000000);
			font.drawStringWithShadow(name, nx, ny, 0xFFFFFF);
		}
	}

	public static boolean press(double mx, double my) {
		if (tall == 0.0F || Math.abs(mx - x) > tall * 0.36F || my > feet + 4.0F || my < feet - tall * (1.0F + over) - 4.0F) return false;
		spin.press();
		return true;
	}

	public static boolean drag(double dx) {
		return spin.drag(dx, tall);
	}

	public static boolean release() {
		return spin.release();
	}

	static float yaw() {
		return spin.yaw();
	}
}
