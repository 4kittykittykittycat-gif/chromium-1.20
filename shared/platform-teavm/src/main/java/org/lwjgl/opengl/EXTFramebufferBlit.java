package org.lwjgl.opengl;

/** 1.16.5 and older name it, but take the plain way (GLCapabilities.OpenGL30). */
public class EXTFramebufferBlit {
	public static void glBlitFramebufferEXT(int a, int b, int c, int d, int e, int f, int g, int h, int mask, int filter) {
		GL30.glBlitFramebuffer(a, b, c, d, e, f, g, h, mask, filter);
	}
}
