package net.lax1dude.eaglercraft.v1_8.gpu;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSMethod;
import org.teavm.jso.webgl.WebGL2RenderingContext;
import org.teavm.jso.webgl.WebGLProgram;

/** The page's WebGL2, with three calls TeaVM's own interface doesn't have. */
public interface Gl2 extends WebGL2RenderingContext {

	/** Into the buffer bound for reading back. */
	@JSMethod("readPixels")
	void readPixels(int x, int y, int width, int height, int format, int type, int offset);

	/** Out of the buffer bound for uploads. */
	@JSMethod("texSubImage2D")
	void texSubImage2D(int target, int level, int x, int y, int width, int height, int format, int type, int offset);

	@JSMethod("getActiveUniformBlockParameter")
	int blockParameter(WebGLProgram program, int block, int name);

	/** The same settings as PlatformRuntime: whoever asks first decides them. */
	@JSBody(script = "try { return document.querySelector('canvas._eaglercraftX_canvas_element').getContext('webgl2', { antialias: false, depth: true, "
			+ "alpha: false, powerPreference: 'high-performance', premultipliedAlpha: false, preserveDrawingBuffer: false, stencil: false }); } catch (e) { return null; }")
	static Gl2 open() {
		return null;
	}
}
