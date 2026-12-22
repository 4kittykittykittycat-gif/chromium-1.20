package com.mojang.blaze3d.platform;

import java.io.InputStream;
import net.minecraft.server.packs.resources.IoSupplier;

/** Nothing here applies to a browser. */
public class MacosUtil {
	public static void exitNativeFullscreen(long window) {
	}

	public static void clearResizableBit(long window) {
	}

	public static void loadIcon(IoSupplier<InputStream> icon) {
	}
}
