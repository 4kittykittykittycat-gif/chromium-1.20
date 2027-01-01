package eaglercraftonline;

import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.SkinPreviewRenderer;
import net.lax1dude.eaglercraft.profile.Spin;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** You in the main menu, in everything you wear, floating next to the buttons. Hold the mouse on yourself and drag to turn. */
public final class MenuPlayer {
	private static final Spin spin = new Spin(28.0F); // stays the way it was left when you come back to the menu

	static float x, feet, tall, over; // for the tests

	private MenuPlayer() {
	}

	/** left: where the buttons start, top and bottom: of all the buttons together. Everything follows from the size of the window. */
	public static void render(int left, int top, int bottom, int height) {
		ResourceLocation skin = EaglerProfile.getActiveSkinResourceLocation();
		ResourceLocation worn = ChromiumLook.preview(skin).skin;
		over = worn == null ? 0.0F : Hats.over(worn) / 2.0F;
		// as tall as there is room next to the buttons (half as wide as tall), and never more than half of the window
		float t = Math.min(Math.min(left * 1.35F, height * 0.5F), (height - 44.0F) / (1.0F + over));
		tall = t < 44.0F ? 0.0F : t;
		if (tall == 0.0F) return; // a very narrow window only has room for the buttons
		x = left * 0.5F;
		float middle = (top + bottom) / 2.0F;
		feet = Math.min(height - 18.0F, middle + tall * (1.0F + over) / 2.0F);
		feet = Math.max(feet, 12.0F + tall * (1.0F + over));
		float t1 = (Util.milliTime() % 3600000L) / 1000.0F;
		SkinPreviewRenderer.render(x, feet + MathHelper.sin(t1 * 1.4F) * tall * 0.018F, tall, spin.yaw(), EaglerProfile.getActiveSkinModel(), skin, ChromiumLook.myCape());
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
