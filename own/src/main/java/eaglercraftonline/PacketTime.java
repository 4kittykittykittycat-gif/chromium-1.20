package eaglercraftonline;

import net.minecraft.client.Minecraft;

/**
 * How long a frame may spend on what the server sent. A whole row of chunks comes at once every time you cross into another one;
 * all of it in one frame was a stutter. The rest waits for the next frame, in the same order.
 */
public final class PacketTime {
	private static long began, budget;
	private static boolean all = true;

	private PacketTime() {
	}

	/** Every frame, before anything is handled. */
	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.nanoTime(), last = now - began;
		began = now;
		// no world yet, or a screen that waits for it: then quick matters, not smooth
		all = mc.world == null || mc.player == null || mc.player.ticksExisted < 40;
		// two fifths of a frame: 3 ms with many frames a second, up to 8 ms when there is time anyway
		budget = Math.max(3000000L, Math.min(8000000L, last * 2L / 5L));
	}

	/** Is that enough for this frame? waiting: how many are left. The more wait the longer it may take, so they can never pile up. */
	public static boolean over(int waiting) {
		return !all && System.nanoTime() - began > budget + Math.min(waiting * 8000L, 12000000L);
	}

	/** Nothing may be left over: the connection is closed. */
	public static void rest() {
		all = true;
	}
}
