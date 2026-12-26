package eaglercraftonline.gpu;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import org.teavm.jso.webgl.WebGLTexture;

final class WebTexture extends GpuTexture {
	private final GlContext gl;
	final WebGLTexture id;
	final boolean cube;
	/** What WebGL was told last about the smaller copies, so it isn't told again. */
	int base, max;
	private int views;
	private boolean closed;

	WebTexture(GlContext gl, @GpuTexture.Usage int usage, String label, TextureFormat format, int width, int height, int layers, int levels, WebGLTexture id) {
		super(usage, label, format, width, height, layers, levels);
		this.gl = gl;
		this.id = id;
		this.cube = (usage & USAGE_CUBEMAP_COMPATIBLE) != 0;
		this.max = levels - 1;
	}

	int target() {
		return this.cube ? Gl.TEXTURE_CUBE_MAP : Gl.TEXTURE_2D;
	}

	void view(int change) {
		this.views += change;
		if (this.closed && this.views == 0) {
			this.gl.deleteTexture(this.id);
		}
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.view(0);
		}
	}

	@Override
	public boolean isClosed() {
		return this.closed;
	}
}
