package org.lwjgl.opengl;

import net.lax1dude.eaglercraft.v1_8.internal.webgl2.GLCore;

public final class GL {
	private static GLCapabilities caps;

	private GL() {
	}

	public static GLCapabilities createCapabilities() {
		GLCore.gl();
		return caps = new GLCapabilities();
	}

	public static GLCapabilities getCapabilities() {
		return caps == null ? createCapabilities() : caps;
	}

	public static org.lwjgl.system.FunctionProvider getFunctionProvider() {
		return null;
	}
}
