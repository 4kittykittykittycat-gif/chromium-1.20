package eaglercraftonline;

import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfileScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Where our menu buttons go. */
public final class Screens {
	private Screens() {
	}

	public static void profile(Screen parent) {
		Minecraft.getInstance().setScreen(new EaglerProfileScreen(parent));
	}

	public static void realms(Screen parent) {
		Minecraft.getInstance().setScreen(new RealmsScreen(parent));
	}
}
