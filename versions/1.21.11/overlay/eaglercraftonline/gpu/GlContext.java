package eaglercraftonline.gpu;

import org.teavm.jso.JSMethod;
import org.teavm.jso.webgl.WebGL2RenderingContext;
import org.teavm.jso.webgl.WebGLProgram;

/** The page's WebGL2 context, with what TeaVM's own list leaves out. */
interface GlContext extends WebGL2RenderingContext {
	/** readPixels into the buffer bound to PIXEL_PACK_BUFFER */
	@JSMethod("readPixels")
	void readPixelsInto(int x, int y, int width, int height, int format, int type, int offset);

	/** texSubImage2D out of the buffer bound to PIXEL_UNPACK_BUFFER */
	@JSMethod("texSubImage2D")
	void texSubImageFrom(int target, int level, int x, int y, int width, int height, int format, int type, int offset);

	@JSMethod("getActiveUniformBlockParameter")
	int blockParameter(WebGLProgram program, int block, int name);
}
