package org.lwjgl.opengl;

/** 1.16.5 and older name it, but take the plain way (GLCapabilities.OpenGL30). */
public class EXTFramebufferObject {
	public static void glBindFramebufferEXT(int target, int name) {
		GL30.glBindFramebuffer(target, name);
	}

	public static int glCheckFramebufferStatusEXT(int target) {
		return GL30.glCheckFramebufferStatus(target);
	}

	public static void glDeleteFramebuffersEXT(int name) {
		GL30.glDeleteFramebuffers(name);
	}

	public static void glFramebufferTexture2DEXT(int target, int attachment, int texTarget, int name, int level) {
		GL30.glFramebufferTexture2D(target, attachment, texTarget, name, level);
	}

	public static int glGenFramebuffersEXT() {
		return GL30.glGenFramebuffers();
	}

	public static int glGetFramebufferAttachmentParameteriEXT(int target, int attachment, int name) {
		return GL30.glGetFramebufferAttachmentParameteri(target, attachment, name);
	}
}
