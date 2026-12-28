package org.lwjgl.opengl;

import net.lax1dude.eaglercraft.v1_8.internal.webgl2.GLCore;

/** 1.16.5 and older name it, but take the plain way (GLCapabilities.OpenGL30). */
public class ARBFramebufferObject extends GLCore {
	public static int glGetFramebufferAttachmentParameteri(int target, int attachment, int name) {
		return GL30.glGetFramebufferAttachmentParameteri(target, attachment, name);
	}
}
