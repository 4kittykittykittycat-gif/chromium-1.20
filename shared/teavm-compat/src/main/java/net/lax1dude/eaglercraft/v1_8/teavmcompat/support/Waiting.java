package net.lax1dude.eaglercraft.v1_8.teavmcompat.support;

/**
 * How our stand-ins for Java's waiting classes wait: they give the page's one real thread back and look again. Another
 * cooperative thread or a page event can then finish what is waited for. (They used to refuse, see B-013.)
 */
public final class Waiting {

	private Waiting() {
	}

	/** Lets others run. The first rounds come back as soon as possible, later ones after 1 to 4 ms. */
	public static void pause(int round) throws InterruptedException {
		Thread.sleep(round < 32 ? 0L : round < 200 ? 1L : 4L);
	}

	/** For waits that can't be interrupted. */
	public static void pauseQuietly(int round) {
		try {
			pause(round);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
