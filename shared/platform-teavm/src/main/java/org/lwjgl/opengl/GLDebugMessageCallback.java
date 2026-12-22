package org.lwjgl.opengl;

import org.lwjgl.system.Pointer;

public abstract class GLDebugMessageCallback implements GLDebugMessageCallbackI, Pointer {
	public static GLDebugMessageCallback create(GLDebugMessageCallbackI callback) {
		return new GLDebugMessageCallback() {
			@Override
			public void invoke(int a, int b, int c, int d, int e, long f, long g) {
				callback.invoke(a, b, c, d, e, f, g);
			}
		};
	}

	public static String getMessage(int length, long message) {
		return "";
	}

	@Override
	public long address() {
		return 0L;
	}

	public void free() {
	}
}
