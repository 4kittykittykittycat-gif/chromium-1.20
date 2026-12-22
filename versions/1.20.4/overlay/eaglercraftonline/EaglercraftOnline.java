package eaglercraftonline;

import net.lax1dude.eaglercraft.v1_8.minecraft.WebLink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.TestView;
import org.teavm.jso.JSBody;

/** Called from Minecraft: everything the shared Eaglercraft Online code does on its own. */
public final class EaglercraftOnline {
	private EaglercraftOnline() {
	}

	/** Every client tick. */
	public static void tick() {
		EaglercraftOnlineAccounts.tick(); // account and skin from the launcher or the account screens
		ChromiumTag.tick(); // logo next to Chromium players' names
		WorldPicture.tick();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null && mc.screen != null && !(mc.screen instanceof RegionsScreen)
				&& "1".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineTakeWantRegions", ""))) {
			mc.setScreen(new RegionsScreen(mc.screen));
		}
	}

	/** Every frame. */
	public static void frame() {
		RealmHost.frame(); // realm guests
		WebLink.pumpAll(); // packets from servers and guests
		if (testAsks()) {
			testAnswer(TestView.json());
		}
	}

	@JSBody(script = "return !!window.__eoTest;")
	private static native boolean testAsks();

	@JSBody(params = "s", script = "window.__eoTest = 0; window.__eoState = s;")
	private static native void testAnswer(String s);
}
