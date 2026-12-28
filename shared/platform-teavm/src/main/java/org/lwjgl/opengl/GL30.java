package org.lwjgl.opengl;

import java.util.HashMap;

import net.lax1dude.eaglercraft.v1_8.internal.webgl2.GLCore;

public class GL30 extends GLCore {
	/** Which depth texture each framebuffer has. 1.16.5 asks for it while drawing "Fabulous!" graphics, and asking WebGL would wait for the graphics card. */
	private static final HashMap<Integer, Integer> DEPTHS = new HashMap<>();
	private static int bound;

	public static void glBindFramebuffer(int target, int name) {
		if (target != 36008) {
			bound = name;
		}
		GLCore.glBindFramebuffer(target, name);
	}

	public static void glFramebufferTexture2D(int target, int attachment, int texTarget, int name, int level) {
		if (attachment == 36096) {
			DEPTHS.put(bound, name);
		}
		GLCore.glFramebufferTexture2D(target, attachment, texTarget, name, level);
	}

	public static int glGetFramebufferAttachmentParameteri(int target, int attachment, int name) {
		int depth = attachment == 36096 ? DEPTHS.getOrDefault(bound, 0) : 0;
		return name == 36048 ? depth == 0 ? 0 : 5890 : depth;
	}
}
