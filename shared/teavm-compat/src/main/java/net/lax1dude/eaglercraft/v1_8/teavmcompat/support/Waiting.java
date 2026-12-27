package net.lax1dude.eaglercraft.v1_8.teavmcompat.support;

/**
 * How our stand-ins for Java's waiting classes wait: they give the page's one real thread back and look again. Another
 * cooperative thread or a page event can then finish what is waited for. (They used to refuse, see B-013.)
 */
public final class Waiting {

	private Waiting() {
	}

	/**
	 * Lets others run. A round costs 10 microseconds, so the first ones come back as soon as everybody else had a turn.
	 * What takes longer than that (a file, a player) is looked at every 1 to 4 ms.
	 */
	public static void pause(int round) throws InterruptedException {
		if (round == 8000) { // about 20 seconds. For the log of a world that stands still
			System.err.println("Waiting for a long time in " + Thread.currentThread().getName());
			new Throwable("it is here").printStackTrace();
		}
		Thread.sleep(round < 3000 ? 0L : round < 3200 ? 1L : 4L);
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
