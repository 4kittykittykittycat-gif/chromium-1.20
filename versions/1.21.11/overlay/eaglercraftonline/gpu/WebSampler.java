package eaglercraftonline.gpu;

import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import java.util.OptionalDouble;
import org.teavm.jso.webgl.WebGLSampler;

final class WebSampler extends GpuSampler {
	private final GlContext gl;
	final WebGLSampler id;
	private final AddressMode u, v;
	private final FilterMode min, mag;
	private final int anisotropy;
	private final OptionalDouble maxLod;
	private boolean closed;

	WebSampler(GlContext gl, AddressMode u, AddressMode v, FilterMode min, FilterMode mag, int anisotropy, OptionalDouble maxLod) {
		this.gl = gl;
		this.u = u;
		this.v = v;
		this.min = min;
		this.mag = mag;
		this.anisotropy = anisotropy;
		this.maxLod = maxLod;
		this.id = gl.createSampler();
		gl.samplerParameteri(this.id, Gl.TEXTURE_WRAP_S, Gl.of(u));
		gl.samplerParameteri(this.id, Gl.TEXTURE_WRAP_T, Gl.of(v));
		if (anisotropy > 1) {
			gl.samplerParameterf(this.id, Gl.TEXTURE_MAX_ANISOTROPY, anisotropy);
		}
		// Chrome on Windows reads black from smaller copies that aren't there (seen in 26.2: black patches on mobs).
		// A limit of 0 says that there are none.
		boolean single = maxLod.isPresent() && maxLod.getAsDouble() <= 0.0;
		boolean near = min == FilterMode.NEAREST;
		gl.samplerParameteri(this.id, Gl.TEXTURE_MIN_FILTER, single ? near ? Gl.NEAREST : Gl.LINEAR : near ? Gl.NEAREST_MIPMAP_LINEAR : Gl.LINEAR_MIPMAP_LINEAR);
		gl.samplerParameteri(this.id, Gl.TEXTURE_MAG_FILTER, mag == FilterMode.NEAREST ? Gl.NEAREST : Gl.LINEAR);
		if (maxLod.isPresent()) {
			gl.samplerParameterf(this.id, Gl.TEXTURE_MAX_LOD, (float)maxLod.getAsDouble());
		}
	}

	@Override
	public AddressMode getAddressModeU() {
		return this.u;
	}

	@Override
	public AddressMode getAddressModeV() {
		return this.v;
	}

	@Override
	public FilterMode getMinFilter() {
		return this.min;
	}

	@Override
	public FilterMode getMagFilter() {
		return this.mag;
	}

	@Override
	public int getMaxAnisotropy() {
		return this.anisotropy;
	}

	@Override
	public OptionalDouble getMaxLod() {
		return this.maxLod;
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.gl.deleteSampler(this.id);
		}
	}
}
