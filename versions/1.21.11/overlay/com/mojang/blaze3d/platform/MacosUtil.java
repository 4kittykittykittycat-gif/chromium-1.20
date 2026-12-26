package com.mojang.blaze3d.platform;

import java.io.InputStream;
import net.minecraft.server.packs.resources.IoSupplier;

/** Ours: a page has no window of macOS to change. */
public class MacosUtil {
	public static final boolean IS_MACOS = false;

	public static void exitNativeFullscreen(Window window) {
	}

	public static void clearResizableBit(Window window) {
	}

	public static void loadIcon(IoSupplier<InputStream> icon) {
	}
}
