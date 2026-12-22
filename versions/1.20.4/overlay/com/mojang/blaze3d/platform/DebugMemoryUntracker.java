package com.mojang.blaze3d.platform;

import org.lwjgl.system.Pointer;

/** Only does something with LWJGL's debug allocator, which a browser doesn't have. */
public class DebugMemoryUntracker {
	public static void untrack(long address) {
	}

	public static void untrack(Pointer pointer) {
	}
}
