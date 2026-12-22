package eaglercraftonline;

import net.minecraft.client.Minecraft;

/**
 * The picture for the public Realms list. Browsers can't save 26.2's own world icon, so the page takes one from the
 * middle of the game (see __eaglercraftOnlineRealmShot) once the host's menus have been closed for a moment.
 */
public final class WorldPicture {
	private WorldPicture() {
	}

	private static String picture = "";
	private static int clear;

	static String get() {
		return picture;
	}

	/** Every client tick. */
	public static void tick() {
		if (!RealmHost.isHosting() || !RealmHost.isPublic()) {
			if (!picture.isEmpty() || clear != 0) EaglercraftOnlineNet.call("__eaglercraftOnlineRealmShot", "reset");
			picture = "";
			clear = 0;
			return;
		}
		if (!picture.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		clear = mc.level != null && mc.screen == null ? clear + 1 : 0;
		if (clear < 30 || clear % 10 != 0) return;
		String s = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmShot", "");
		if (s != null) picture = s;
	}
}
