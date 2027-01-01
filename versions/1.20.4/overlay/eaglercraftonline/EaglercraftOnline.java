package eaglercraftonline;

import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor;
import net.lax1dude.eaglercraft.v1_8.minecraft.WebLink;
import net.lax1dude.eaglercraft.v1_8.minecraft.WorldClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.TestView;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Called from Minecraft: everything the shared Eaglercraft Online code does on its own. */
public final class EaglercraftOnline {
	private EaglercraftOnline() {
	}

	private static boolean warned;
	private static int listTicks;
	private static boolean noted;
	private static int memoryTicks;
	private static long memoryTold;

	/** Set while in a world and taken away when the page goes: still there means the browser ended the page itself. Only this tab knows it. */
	@JSBody(script = "try { var k = 'eaglercraftonline.playing', v = sessionStorage.getItem(k); sessionStorage.removeItem(k); return !!v; } catch (e) { return false; }")
	private static native boolean stoppedLastTime();

	@JSBody(script = "var m = performance.memory; return !!m && m.usedJSHeapSize > (window.__eoMemoryLimit || m.jsHeapSizeLimit * 0.85);")
	private static native boolean memoryFull();

	@JSBody(script = "return window.__eoStorageWarning || '';")
	private static native String storageWarning();

	/** Nothing in a mod may ever stop the game. */
	private static void mods() {
		try {
			eaglercraftonline.emotes.Emotes.tick(); // who dances here
			eaglercraftonline.mods.Mods.tick();
		} catch (RuntimeException e) {
			if (!modsTold) org.slf4j.LoggerFactory.getLogger("Mods").error("The mods have a problem", e);
			modsTold = true;
		}
	}

	private static boolean modsTold;

	/** Every client tick. */
	public static void tick() {
		EaglercraftOnlineAccounts.tick(); // account and skin from the launcher or the account screens
		ChromiumTag.tick(); // logo next to Chromium players' names
		Room.tick(); // voice chat: where everybody is, who speaks
		WorldPicture.tick();
		mods(); // client mods
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof SelectWorldScreen || mc.screen instanceof CreateWorldScreen) {
			WorldClient.warmUp();
		} else if (mc.screen instanceof JoinMultiplayerScreen || mc.screen instanceof ConnectScreen || mc.screen instanceof RealmsScreen) {
			WorldClient.coolDown();
		}
		// not at once: without any world the list goes on to the screen for a new one, and would take the warning away
		listTicks = mc.screen instanceof SelectWorldScreen || mc.screen instanceof CreateWorldScreen ? listTicks + 1 : 0;
		if (!warned && listTicks > 10) {
			Screen list = mc.screen;
			warned = true;
			String warning = storageWarning();
			if (!warning.isEmpty()) {
				mc.setScreen(new AlertScreen(() -> mc.setScreen(list), Component.literal("Your worlds may not be kept"), Component.literal(warning), CommonComponents.GUI_CONTINUE, true));
			}
		}
		if (!noted && mc.screen instanceof TitleScreen title) {
			noted = true;
			if (stoppedLastTime()) {
				mc.setScreen(new AlertScreen(() -> mc.setScreen(title), Component.literal("The browser stopped the game last time"),
					Component.literal("This mostly happens when the computer runs out of memory. Your world is kept as it was at the last save, at most 45 seconds before. Fewer open tabs and a lower render distance help."), CommonComponents.GUI_CONTINUE, true));
			}
		}
		if (mc.level != null && ++memoryTicks % 200 == 0 && memoryFull() && System.currentTimeMillis() - memoryTold > 300000L) {
			memoryTold = System.currentTimeMillis();
			WorldClient.order("save");
			mc.getToasts().addToast(SystemToast.multiline(mc, SystemToast.SystemToastId.WORLD_ACCESS_FAILURE,
				Component.literal("Memory is almost full"), Component.literal("Save and quit, then reload the page. Fewer tabs and a lower render distance help.")));
		}
		if (mc.level == null && mc.screen != null && !(mc.screen instanceof RegionsScreen)
				&& "1".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineTakeWantRegions", ""))) {
			mc.setScreen(new RegionsScreen(mc.screen));
		}
	}

	private static boolean listening;
	private static boolean asks;

	/** Every frame. */
	public static void frame() {
		if (!listening) {
			listening = true;
			listen(WorldClient::hidden, () -> WorldClient.order("save"), () -> PlatformRuntime.showContextLostScreen(""));
		}
		Minecraft mc = Minecraft.getInstance();
		if (asks != (mc.level != null)) {
			asks = !asks;
			askBeforeLeaving(asks);
			if (!asks) {
				net.lax1dude.eaglercraft.v1_8.internal.PlatformInput.leftWorld();
			}
			if (asks && WorldClient.active()) {
				keepStorage();
			}
		}
		mc.noRender = !pageVisible(); // nobody can see it
		GreenExecutor.sliceMillis = mc.level != null && mc.screen == null ? 5 : 12; // smooth while playing, fast while loading
		RealmHost.frame(); // realm guests
		WebLink.pumpAll(); // packets from servers and guests
		if (testAsks()) {
			testAnswer(TestView.json());
		}
	}

	@JSFunctor
	private interface Hidden extends JSObject {
		void now(boolean hidden);
	}

	@JSFunctor
	private interface Leaving extends JSObject {
		void now();
	}

	@JSBody(params = {"hidden", "leaving", "lost"}, script = "window.__eoLeaving = leaving;"
		+ "var c = document.querySelector('canvas._eaglercraftX_canvas_element'); if (c) c.addEventListener('webglcontextlost', function() { if (!window.__stopped) lost(); });"
		+ "document.addEventListener('visibilitychange', function() { hidden(document.visibilityState === 'hidden'); });"
		+ "window.addEventListener('pagehide', function() { try { sessionStorage.removeItem('eaglercraftonline.playing'); } catch (e) {} hidden(true); });"
		+ "window.addEventListener('pageshow', function(e) { if (e.persisted) hidden(false); });"
		+ "window.addEventListener('beforeunload', function(e) { if (window.__eoInWorld) { leaving(); e.preventDefault(); e.returnValue = ''; } });")
	private static native void listen(Hidden hidden, Leaving leaving, Leaving lost);

	/** The browser asks "Leave site?" while in a world or on a server. */
	@JSBody(params = "on", script = "window.__eoInWorld = on; try { if (on) sessionStorage.setItem('eaglercraftonline.playing', '1'); else sessionStorage.removeItem('eaglercraftonline.playing'); } catch (e) {}")
	private static native void askBeforeLeaving(boolean on);

	/** Asks the browser not to throw worlds away when the disk gets full. */
	@JSBody(script = "try { navigator.storage.persist().catch(function() {}); } catch (e) {}")
	private static native void keepStorage();

	/** Is the tab in the background? */
	public static boolean away() {
		return Minecraft.getInstance().noRender;
	}

	@JSBody(script = "return document.visibilityState !== 'hidden';")
	private static native boolean pageVisible();

	@JSBody(script = "return !!window.__eoTest;")
	private static native boolean testAsks();

	@JSBody(params = "s", script = "window.__eoTest = 0; window.__eoState = s;")
	private static native void testAnswer(String s);
}
