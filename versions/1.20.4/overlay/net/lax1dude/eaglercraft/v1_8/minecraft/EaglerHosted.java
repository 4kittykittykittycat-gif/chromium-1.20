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
	/** Downloads a file, null when the browser refused. */
	public static Function<String, byte[]> webDownloadBytes;
	public static BiConsumer<String, Consumer<byte[]>> webDownloadBytesAsync;

	private EaglerHosted() {
	}

	public static boolean isActive() {
		return webAssetMapSupplier != null;
	}
}
