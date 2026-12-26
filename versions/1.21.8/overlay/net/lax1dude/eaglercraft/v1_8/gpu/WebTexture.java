package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.util.HashMap;
import java.util.Map;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLTexture;

final class WebTexture extends GpuTexture {

	private static int names;
	final int name = ++names;
	final WebDevice device;
	final WebGLTexture js;
	final int target;
	private boolean closed, dirty = true;
	private int views;
	int baseLevel, maxLevel;
	/** For drawing into this texture: one for each depth texture and mip level it was used with. */
	private final Map<Long, WebGLFramebuffer> framebuffers = new HashMap<>();

	WebTexture(WebDevice device, int usage, String label, TextureFormat format, int width, int height, int layers, int mips, WebGLTexture js) {
		super(usage, label, format, width, height, layers, mips);
		this.device = device;
		this.js = js;
		this.target = (usage & USAGE_CUBEMAP_COMPATIBLE) != 0 ? 34067 : 3553;
		this.maxLevel = mips - 1;
	}

	static int internalFormat(TextureFormat f) {
		return switch (f) {
			case RGBA8 -> 32856;
			case RED8 -> 33321;
			case RED8I -> 33329;
			case DEPTH32 -> 33190; // 24 bits. WebGL has no whole-number depth with 32
		};
	}

	static int format(TextureFormat f) {
		return switch (f) {
			case RGBA8 -> 6408;
			case RED8 -> 6403;
			case RED8I -> 36244;
			case DEPTH32 -> 6402;
		};
	}

	static int type(TextureFormat f) {
		return switch (f) {
			case RGBA8, RED8 -> 5121;
			case RED8I -> 5120;
			case DEPTH32 -> 5125;
		};
	}

	/** This texture with a depth texture (or none) to draw into. A depth texture can also stand alone. */
	WebGLFramebuffer framebuffer(WebTexture depth, int mip) {
		Long key = (depth == null ? 0L : depth.name) << 8 | mip;
		WebGLFramebuffer f = this.framebuffers.get(key);
		if (f == null) {
			Gl2 gl = this.device.gl;
			f = gl.createFramebuffer();
			gl.bindFramebuffer(36160, f);
			if (this.getFormat().hasDepthAspect()) {
				gl.framebufferTexture2D(36160, 36096, 3553, this.js, mip);
				gl.drawBuffers(new int[]{0});
				gl.readBuffer(0);
			} else {
				gl.framebufferTexture2D(36160, 36064, 3553, this.js, mip);
				if (depth != null) {
					gl.framebufferTexture2D(36160, 36096, 3553, depth.js, 0);
				}
			}

			this.framebuffers.put(key, f);
		}

		return f;
	}

	/** Sends changed settings. The texture has to be bound. */
	void settings(int base, int max) {
		Gl2 gl = this.device.gl;
		if (this.baseLevel != base) {
			gl.texParameteri(this.target, 33084, base);
			this.baseLevel = base;
		}

		if (this.maxLevel != max) {
			gl.texParameteri(this.target, 33085, max);
			this.maxLevel = max;
		}

		if (this.dirty) {
			this.dirty = false;
			// A texture without smaller versions must not ask for them: some browsers then draw black (seen in 26.2).
			boolean mips = this.useMipmaps && this.getMipLevels() > 1;
			boolean depth = this.getFormat().hasDepthAspect(); // can't be smoothed in WebGL
			gl.texParameteri(this.target, 10242, this.addressModeU == AddressMode.REPEAT ? 10497 : 33071);
			gl.texParameteri(this.target, 10243, this.addressModeV == AddressMode.REPEAT ? 10497 : 33071);
			gl.texParameteri(this.target, 10241, this.minFilter == FilterMode.LINEAR && !depth ? mips ? 9987 : 9729 : mips ? 9986 : 9728);
			gl.texParameteri(this.target, 10240, this.magFilter == FilterMode.LINEAR && !depth ? 9729 : 9728);
		}
	}

	@Override
	public void setAddressMode(AddressMode u, AddressMode v) {
		this.dirty |= u != this.addressModeU || v != this.addressModeV;
		super.setAddressMode(u, v);
	}

	@Override
	public void setTextureFilter(FilterMode min, FilterMode mag, boolean mips) {
		this.dirty |= min != this.minFilter || mag != this.magFilter;
		super.setTextureFilter(min, mag, mips);
	}

	@Override
	public void setUseMipmaps(boolean mips) {
		this.dirty |= mips != this.useMipmaps;
		super.setUseMipmaps(mips);
	}

	@Override
	public boolean isClosed() {
		return this.closed;
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			if (this.views == 0) {
				this.destroy();
			}
		}
	}

	private void destroy() {
		this.device.encoder.forgetTexture(this.js);
		this.framebuffers.values().forEach(this.device.gl::deleteFramebuffer);
		this.framebuffers.clear();
		this.device.gl.deleteTexture(this.js);
	}

	static final class View extends GpuTextureView {
		private boolean closed;

		View(WebTexture texture, int base, int mips) {
			super(texture, base, mips);
			texture.views++;
		}

		@Override
		public WebTexture texture() {
			return (WebTexture)super.texture();
		}

		@Override
		public boolean isClosed() {
			return this.closed;
		}

		@Override
		public void close() {
			if (!this.closed) {
				this.closed = true;
				WebTexture t = this.texture();
				if (--t.views == 0 && t.closed) {
					t.destroy();
				}
			}
		}
	}
}
