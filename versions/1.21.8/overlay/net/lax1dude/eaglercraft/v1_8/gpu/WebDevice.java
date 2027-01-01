package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.GpuOutOfMemoryException;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.teavm.jso.typedarrays.ArrayBufferView;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;

/** Minecraft's own renderer (since 1.21.5) on WebGL2. The design is that of our 26.2, the interfaces are those of this version. */
public final class WebDevice implements GpuDevice {

	private static final Logger LOGGER = LoggerFactory.getLogger("Graphics");
	static final int[] CUBE = {34069, 34070, 34071, 34072, 34073, 34074};
	final Gl2 gl;
	final WebVertexArrays vertexArrays;
	final WebEncoder encoder;
	private final BiFunction<ResourceLocation, ShaderType, String> source;
	private final Map<RenderPipeline, WebProgram> pipelines = new IdentityHashMap<>();
	private final Map<ShaderKey, WebGLShader> shaders = new HashMap<>();
	private final String renderer, vendor, version;
	private final int maxTextureSize, uniformAlignment;

	private record ShaderKey(ResourceLocation id, ShaderType type, ShaderDefines defines) {
	}

	public WebDevice(BiFunction<ResourceLocation, ShaderType, String> source) {
		this.gl = Gl2.open();
		if (this.gl == null) {
			throw new IllegalStateException("This browser has no WebGL2");
		}

		this.source = source;
		this.gl.pixelStorei(37441, 0); // no premultiplied alpha
		this.gl.disable(3024); // dither
		this.renderer = text(this.gl.getParameterString(7937));
		this.vendor = text(this.gl.getParameterString(7936));
		this.version = text(this.gl.getParameterString(7938));
		this.maxTextureSize = this.gl.getParameteri(3379);
		this.uniformAlignment = Math.max(16, this.gl.getParameteri(35380));
		this.vertexArrays = new WebVertexArrays(this.gl);
		this.encoder = new WebEncoder(this);
	}

	private static String text(String s) {
		return s == null ? "unknown" : s;
	}

	@Override
	public CommandEncoder createCommandEncoder() {
		return this.encoder;
	}

	@Override
	public GpuTexture createTexture(Supplier<String> label, int usage, TextureFormat format, int width, int height, int layers, int mips) {
		return this.createTexture(label == null ? null : label.get(), usage, format, width, height, layers, mips);
	}

	@Override
	public GpuTexture createTexture(String label, int usage, TextureFormat format, int width, int height, int layers, int mips) {
		boolean cube = (usage & GpuTexture.USAGE_CUBEMAP_COMPATIBLE) != 0;
		if (mips < 1 || layers != (cube ? 6 : 1)) {
			throw new IllegalArgumentException("Not possible: " + layers + " layers, " + mips + " mip levels for " + label);
		}

		WebGLTexture js = this.gl.createTexture();
		WebTexture texture = new WebTexture(this, usage, label == null ? "texture" : label, format, width, height, layers, mips, js);
		this.encoder.bindForUpload(texture);
		this.gl.texParameteri(texture.target, 33085, mips - 1);
		int internal = WebTexture.internalFormat(format), outside = WebTexture.format(format), type = WebTexture.type(format);
		boolean big = (long)width * height >= 1 << 22;
		if (big) { // asking for errors makes the page wait for the card, so only where the memory can really run out
			while (this.gl.getError() != 0 && !this.gl.isContextLost()) {
			}
		}

		for (int target : cube ? CUBE : new int[]{3553}) {
			for (int i = 0; i < mips; i++) {
				this.gl.texImage2D(target, i, internal, Math.max(1, width >> i), Math.max(1, height >> i), 0, outside, type, (ArrayBufferView)null);
			}
		}

		if (big && this.gl.getError() == 1285) {
			texture.close();
			throw new GpuOutOfMemoryException("Could not allocate texture of " + width + "x" + height + " for " + label);
		}

		return texture;
	}

	@Override
	public GpuTextureView createTextureView(GpuTexture texture) {
		return this.createTextureView(texture, 0, texture.getMipLevels());
	}

	@Override
	public GpuTextureView createTextureView(GpuTexture texture, int base, int mips) {
		if (texture.isClosed()) {
			throw new IllegalArgumentException("Can't create texture view with closed texture");
		} else if (base < 0 || base + mips > texture.getMipLevels()) {
			throw new IllegalArgumentException(mips + " mip levels from " + base + " are too many for a texture with " + texture.getMipLevels());
		}

		return new WebTexture.View((WebTexture)texture, base, mips);
	}

	@Override
	public GpuBuffer createBuffer(Supplier<String> label, int usage, int size) {
		if (size <= 0) {
			throw new IllegalArgumentException("Buffer size must be greater than zero");
		}

		return new WebBuffer(this, usage, size, null);
	}

	@Override
	public GpuBuffer createBuffer(Supplier<String> label, int usage, ByteBuffer data) {
		if (!data.hasRemaining()) {
			throw new IllegalArgumentException("Buffer source must not be empty");
		}

		return new WebBuffer(this, usage, data.remaining(), data);
	}

	@Override
	public WebProgram precompilePipeline(RenderPipeline pipeline, BiFunction<ResourceLocation, ShaderType, String> source) {
		WebProgram p = this.pipelines.get(pipeline);
		if (p == null) {
			this.pipelines.put(pipeline, p = this.compile(pipeline, source == null ? this.source : source));
		}

		return p;
	}

	private WebProgram compile(RenderPipeline pipeline, BiFunction<ResourceLocation, ShaderType, String> source) {
		WebProgram p = new WebProgram(pipeline);
		WebGLShader vertex = this.shader(pipeline.getVertexShader(), ShaderType.VERTEX, pipeline.getShaderDefines(), source);
		WebGLShader fragment = this.shader(pipeline.getFragmentShader(), ShaderType.FRAGMENT, pipeline.getShaderDefines(), source);
		if (vertex != null && fragment != null) {
			String problem = p.link(this.gl, vertex, fragment);
			if (problem != null) {
				LOGGER.error("Couldn't link pipeline {}: {}", pipeline.getLocation(), problem);
			}
		} else {
			LOGGER.error("Pipeline {} has no working shaders", pipeline.getLocation());
		}

		return p;
	}

	private WebGLShader shader(ResourceLocation id, ShaderType type, ShaderDefines defines, BiFunction<ResourceLocation, ShaderType, String> source) {
		ShaderKey key = new ShaderKey(id, type, defines);
		if (this.shaders.containsKey(key)) {
			return this.shaders.get(key);
		}

		WebGLShader js = null;
		String text = source.apply(id, type);
		if (text == null) {
			LOGGER.error("Couldn't find source for {} shader ({})", type.getName(), id);
		} else {
			text = WebShaders.translate(GlslPreprocessor.injectDefines(text, defines), type == ShaderType.FRAGMENT);
			js = this.gl.createShader(type == ShaderType.FRAGMENT ? 35632 : 35633);
			this.gl.shaderSource(js, text);
			this.gl.compileShader(js);
			if (!this.gl.getShaderParameterb(js, 35713)) {
				LOGGER.error("Couldn't compile {} shader ({}): {}", type.getName(), id, WebShaders.explain(this.gl.getShaderInfoLog(js), text));
				this.gl.deleteShader(js);
				js = null;
			}
		}

		this.shaders.put(key, js);
		return js;
	}

	@Override
	public void clearPipelineCache() {
		this.encoder.forgetProgram();
		for (WebProgram p : this.pipelines.values()) {
			if (p.js != null) {
				this.gl.deleteProgram(p.js);
			}
		}

		this.pipelines.clear();
		for (WebGLShader s : this.shaders.values()) {
			if (s != null) {
				this.gl.deleteShader(s);
			}
		}

		this.shaders.clear();
	}

	@Override
	public String getImplementationInformation() {
		return this.renderer + " GL version " + this.version + ", " + this.vendor;
	}

	@Override
	public List<String> getLastDebugMessages() {
		return List.of();
	}

	@Override
	public boolean isDebuggingEnabled() {
		return false;
	}

	@Override
	public String getVendor() {
		return this.vendor;
	}

	@Override
	public String getBackendName() {
		return "WebGL2";
	}

	@Override
	public String getVersion() {
		return this.version;
	}

	@Override
	public String getRenderer() {
		return this.renderer;
	}

	@Override
	public int getMaxTextureSize() {
		return this.maxTextureSize;
	}

	@Override
	public int getUniformOffsetAlignment() {
		return this.uniformAlignment;
	}

	@Override
	public List<String> getEnabledExtensions() {
		return List.of();
	}

	@Override
	public void close() {
		this.clearPipelineCache();
	}
}
