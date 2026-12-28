package org.lwjgl.opengl;

import net.lax1dude.eaglercraft.v1_8.internal.webgl2.FixedFunction;
import net.lax1dude.eaglercraft.v1_8.internal.webgl2.GLCore;

public class GL13 extends GLCore {

	// 1.16.5 and older, see FixedFunction

	public static void glClientActiveTexture(int unit) {
		FixedFunction.IT.clientUnit(unit);
	}

	public static void glMultiTexCoord2f(int unit, float u, float v) {
		FixedFunction.IT.coord(unit, u, v);
	}
}
