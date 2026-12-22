package net.lax1dude.eaglercraft.v1_8.minecraft;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** What the browser side gives the game. Set by ClientMain or the server worker before any game class loads. */
public final class EaglerHosted {

	/** The game's assets and data, keyed "assets/minecraft/...", without a leading slash. */
	public static Supplier<Map<String, byte[]>> webAssetMapSupplier;
	/** Shows the crash screen. System.exit does nothing in a browser. */
	public static Consumer<String> webCrashReporter;
	public static Runnable webToggleFullscreen;
	public static BooleanSupplier webIsFullscreen;
	public static Consumer<String> webOpenLink;
	/** Downloads a file, null when the browser refused. */
	public static Function<String, byte[]> webDownloadBytes;
	public static BiConsumer<String, Consumer<byte[]>> webDownloadBytesAsync;

	/** Frames a second the game wants, 0 for no limit. The browser side paces frames with it. */
	public static int fpsLimit = 60;

	private EaglerHosted() {
	}

	/** Replaces Class.getResourceAsStream for the game's own files. */
	public static java.io.InputStream openAsset(String path) {
		byte[] data = webAssetMapSupplier.get().get(path.startsWith("/") ? path.substring(1) : path);
		return data == null ? null : new java.io.ByteArrayInputStream(data);
	}

	public static boolean isActive() {
		return webAssetMapSupplier != null;
	}

	/** Goes up with every world that is opened. Animated textures only move once something in this world has used them. */
	public static int world = 1;

	/** Width of the texture that NativeImage is about to read back. */
	public static int textureWidth;

	/** Joins a server that checks accounts, through our account server. Null while nobody is signed in. */
	public static volatile JoinServer webJoinServer;

	public interface JoinServer {
		void join(java.util.UUID id, String serverId) throws com.mojang.authlib.exceptions.AuthenticationException;
	}

	/** Ends the game's loop after a crash has been shown. Not a new problem, so nothing reports it again. */
	public static final class Stopped extends Error {
		public Stopped() {
			super("The game has stopped");
		}

		/** True if this error only passes on that the game has stopped. Screens wrap errors in their own. */
		public static boolean in(Throwable t) {
			for (int i = 0; t != null && i < 20; i++, t = t.getCause()) {
				if (t instanceof Stopped) {
					return true;
				}
			}
			return false;
		}
	}
}
