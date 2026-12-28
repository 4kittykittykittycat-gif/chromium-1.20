package eaglercraftonline;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * One world can be open in one browser tab only. The game does this itself since 1.16; before that a second tab could open the same world, and
 * what one of them saved was gone. The locks are in a folder of their own, so they are never in an exported world.
 */
public final class WorldLock {
	private static FileChannel channel;
	private static FileLock held;

	private WorldLock() {
	}

	private static FileChannel open(Path saves, String level) throws IOException {
		Path dir = saves.resolveSibling("locks");
		net.minecraft.FileUtil.createDirectoriesSafe(dir);
		return FileChannel.open(dir.resolve(level + ".lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
	}

	/** For the thread that runs the world. */
	public static void take(Path saves, String level) throws IOException {
		give();
		channel = open(saves, level);
		held = channel.tryLock();
		if (held == null) {
			give();
			throw new IOException("This world is open in another tab. Close it there first.");
		}
	}

	public static void give() {
		try {
			if (held != null) {
				held.release();
			}
			if (channel != null) {
				channel.close();
			}
		} catch (IOException e) {
			org.slf4j.LoggerFactory.getLogger("World").warn("The lock of the world did not open", e); // the browser opens it when the tab closes
		}
		held = null;
		channel = null;
	}

	/** For the list of worlds. */
	public static boolean isTaken(Path saves, String level) {
		try (FileChannel c = open(saves, level)) {
			FileLock l = c.tryLock();
			if (l == null) {
				return true;
			}
			l.release();
			return false;
		} catch (IOException e) {
			return false;
		}
	}
}
