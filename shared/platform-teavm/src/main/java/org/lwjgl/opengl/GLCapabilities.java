package org.lwjgl.opengl;

/** Everything optional is off, so the game takes its plain path. */
public final class GLCapabilities {
	public final boolean GL_KHR_debug = false;
	public final boolean GL_ARB_debug_output = false;
	public final boolean GL_ARB_timer_query = false;
	public final boolean OpenGL32 = true;
	public final boolean OpenGL30 = true;
	public final boolean GL_NV_fog_distance = false;
	public final boolean GL_EXT_framebuffer_blit = false;
	public final boolean GL_EXT_framebuffer_object = false;
	public final boolean GL_ARB_framebuffer_object = false;
}
