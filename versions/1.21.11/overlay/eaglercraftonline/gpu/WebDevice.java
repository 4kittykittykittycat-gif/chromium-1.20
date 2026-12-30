package eaglercraftonline.gpu;

import com.mojang.blaze3d.GpuOutOfMemoryException;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.ArrayBufferView;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;

/** Mojang's GpuDevice on WebGL2, made from the renderer of our 26.2. */
public final class WebDevice implements GpuDevice {
	private static final Logger LOGGER = LogUtils.getLogger();

	private record ShaderKey(Identifier id, ShaderType type, ShaderDefines defines) {
	}

	final GlContext gl;
	private final ShaderSource source;
	private final WebEncoder encoder;
	private final Map<RenderPipeline, WebProgram> programs = new IdentityHashMap<>();
	private final Map<ShaderKey, WebGLShader> shaders = new HashMap<>();
	private final List<String> extensions = new ArrayList<>();
	private final int textureSize, alignment, anisotropy;
	private final String renderer, vendor, version;

	public WebDevice(ShaderSource source) {
		this.gl = open();
		if (this.gl == null) {
			throw new IllegalStateException("This browser has no WebGL 2");
		}
		this.source = source;
		this.textureSize = this.gl.getParameteri(3379);
		this.alignment = Math.max(256, this.gl.getParameteri(35380)); // 4 on AMD: the game then packs its blocks tighter than WebGL draws with (B-1305)
		boolean sharp = this.gl.getExtension("EXT_texture_filter_anisotropic") != null;
		this.anisotropy = sharp ? Math.max(1, (int)this.gl.getParameterf(34047)) : 1;
		if (sharp) {
			this.extensions.add("EXT_texture_filter_anisotropic");
		}
		this.renderer = text(this.gl, "UNMASKED_RENDERER_WEBGL", "RENDERER");
		this.vendor = text(this.gl, "UNMASKED_VENDOR_WEBGL", "VENDOR");
		this.version = text(this.gl, "", "VERSION");
		this.encoder = new WebEncoder(this);
	}

	/** The same words as in PlatformRuntime: a canvas has only one context, whoever asks first makes it. */
	@JSBody(script = "try { return document.querySelector('canvas._eaglercraftX_canvas_element').getContext('webgl2', { antialias: false, depth: true, alpha: false,"
		+ " powerPreference: 'high-performance', premultipliedAlpha: false, preserveDrawingBuffer: false, stencil: false }); } catch (e) { return null; }")
	private static native GlContext open();

	@JSBody(params = {"gl", "real", "plain"}, script = "try { var i = real && gl.getExtension('WEBGL_debug_renderer_info'); return '' + (gl.getParameter(i ? i[real] : gl[plain]) || 'unknown'); }"
		+ " catch (e) { return 'unknown'; }")
	private static native String text(GlContext gl, String real, String plain);

	@Override
	public CommandEncoder createCommandEncoder() {
		return this.encoder;
	}

	@Override
	public GpuSampler createSampler(AddressMode u, AddressMode v, FilterMode min, FilterMode mag, int anisotropy, OptionalDouble maxLod) {
		if (anisotropy < 1 || anisotropy > this.anisotropy) {
			throw new IllegalArgumentException("maxAnisotropy out of range; must be >= 1 and <= " + this.anisotropy + ", but was " + anisotropy);
		}
		return new WebSampler(this.gl, u, v, min, mag, anisotropy, maxLod);
	}

	@Override
	public GpuTexture createTexture(@Nullable Supplier<String> label, @GpuTexture.Usage int usage, TextureFormat format, int width, int height, int layers, int levels) {
		return this.createTexture(label == null ? null : label.get(), usage, format, width, height, layers, levels);
	}

	@Override
	public GpuTexture createTexture(@Nullable String label, @GpuTexture.Usage int usage, TextureFormat format, int width, int height, int layers, int levels) {
		if (levels < 1 || layers < 1) {
			throw new IllegalArgumentException("mipLevels and depthOrLayers must be at least 1");
		}
		boolean cube = (usage & GpuTexture.USAGE_CUBEMAP_COMPATIBLE) != 0;
		if (cube ? width != height || layers != 6 : layers != 1) {
			throw new UnsupportedOperationException("Not a shape of texture this version uses: " + width + "x" + height + "x" + layers);
		}
		GlContext gl = this.gl;
		clearErrors(gl); // the check below must only see its own
		WebGLTexture id = gl.createTexture();
		WebTexture texture = new WebTexture(gl, usage, label == null ? "texture" : label, format, width, height, layers, levels, id);
		int target = texture.target();
		this.encoder.bindForUpload(texture);
		gl.texParameteri(target, Gl.TEXTURE_BASE_LEVEL, 0);
		gl.texParameteri(target, Gl.TEXTURE_MAX_LEVEL, levels - 1);
		if (format.hasDepthAspect()) {
			gl.texParameteri(target, Gl.TEXTURE_COMPARE_MODE, 0);
		}
		for (int face = 0; face < (cube ? 6 : 1); face++) {
			for (int i = 0; i < levels; i++) {
				gl.texImage2D(cube ? Gl.CUBE_FACES[face] : target, i, Gl.inside(format), width >> i, height >> i, 0, Gl.outside(format), Gl.type(format), (ArrayBufferView)null);
			}
		}
		int error = gl.getError();
		if (error != 0) {
			texture.close();
			if (error == Gl.OUT_OF_MEMORY) {
				throw new GpuOutOfMemoryException("Could not allocate texture of " + width + "x" + height + " for " + label);
			}
			throw new IllegalStateException("WebGL error " + error + " for texture " + label + " (" + format + " " + width + "x" + height + ", " + levels + " levels)");
		}
		return texture;
	}

	private static void clearErrors(GlContext gl) {
		for (int i = 0; i < 20 && gl.getError() != 0; i++) {
		}
	}

	@Override
	public GpuTextureView createTextureView(GpuTexture texture) {
		return this.createTextureView(texture, 0, texture.getMipLevels());
	}

	@Override
	public GpuTextureView createTextureView(GpuTexture texture, int base, int levels) {
		if (texture.isClosed()) {
			throw new IllegalArgumentException("Can't create texture view with closed texture");
		}
		if (base < 0 || base + levels > texture.getMipLevels()) {
			throw new IllegalArgumentException(levels + " mip levels starting from " + base + " would be out of range for texture with only " + texture.getMipLevels() + " mip levels");
		}
		return new WebTextureView((WebTexture)texture, base, levels);
	}

	@Override
	public GpuBuffer createBuffer(@Nullable Supplier<String> label, @GpuBuffer.Usage int usage, long size) {
		if (size <= 0L) {
			throw new IllegalArgumentException("Buffer size must be greater than zero");
		}
		return new WebBuffer(this.gl, usage, size, null);
	}

	@Override
	public GpuBuffer createBuffer(@Nullable Supplier<String> label, @GpuBuffer.Usage int usage, ByteBuffer data) {
		if (!data.hasRemaining()) {
			throw new IllegalArgumentException("Buffer source must not be empty");
		}
		return new WebBuffer(this.gl, usage, data.remaining(), data);
	}

	@Override
	public CompiledRenderPipeline precompilePipeline(RenderPipeline pipeline, @Nullable ShaderSource source) {
		WebProgram p = this.programs.get(pipeline);
		if (p == null) {
			p = this.compile(pipeline, source == null ? this.source : source);
			this.programs.put(pipeline, p);
		}
		return p;
	}

	WebProgram program(RenderPipeline pipeline) {
		return (WebProgram)this.precompilePipeline(pipeline, null);
	}

	private WebProgram compile(RenderPipeline pipeline, ShaderSource source) {
		GlContext gl = this.gl;
		WebGLShader corner = this.shader(new ShaderKey(pipeline.getVertexShader(), ShaderType.VERTEX, pipeline.getShaderDefines()), source);
		WebGLShader dot = this.shader(new ShaderKey(pipeline.getFragmentShader(), ShaderType.FRAGMENT, pipeline.getShaderDefines()), source);
		if (corner == null || dot == null) {
			LOGGER.error("Couldn't compile pipeline {}", pipeline.getLocation());
			return new WebProgram(gl, pipeline, null);
		}
		WebGLProgram id = gl.createProgram();
		int place = 0;
		for (String name : pipeline.getVertexFormat().getElementAttributeNames()) {
			gl.bindAttribLocation(id, place++, name);
		}
		gl.attachShader(id, corner);
		gl.attachShader(id, dot);
		gl.linkProgram(id);
		if (!gl.getProgramParameterb(id, 35714)) {
			LOGGER.error("Couldn't link pipeline {}: {}", pipeline.getLocation(), gl.getProgramInfoLog(id));
			gl.deleteProgram(id);
			return new WebProgram(gl, pipeline, null);
		}
		return new WebProgram(gl, pipeline, id);
	}

	@Nullable
	private WebGLShader shader(ShaderKey key, ShaderSource source) {
		WebGLShader known = this.shaders.get(key);
		if (known != null || this.shaders.containsKey(key)) {
			return known;
		}
		String text = source.get(key.id, key.type);
		WebGLShader shader = null;
		if (text == null) {
			LOGGER.error("Couldn't find source for {} shader ({})", key.type, key.id);
		} else {
			text = WebShaders.translate(GlslPreprocessor.injectDefines(text, key.defines));
			shader = this.gl.createShader(key.type == ShaderType.VERTEX ? 35633 : 35632);
			this.gl.shaderSource(shader, text);
			this.gl.compileShader(shader);
			if (!this.gl.getShaderParameterb(shader, 35713)) {
				LOGGER.error("Couldn't compile {} shader ({}): {}", key.type.getName(), key.id, WebShaders.explain(this.gl.getShaderInfoLog(shader), text));
				this.gl.deleteShader(shader);
				shader = null;
			}
		}
		this.shaders.put(key, shader);
		return shader;
	}

	@Override
	public void clearPipelineCache() {
		this.programs.values().forEach(p -> p.close(this.gl));
		this.programs.clear();
		for (WebGLShader s : this.shaders.values()) {
			if (s != null) {
				this.gl.deleteShader(s);
			}
		}
		this.shaders.clear();
		this.encoder.forget();
	}

	@Override
	public String getImplementationInformation() {
		return this.renderer + " " + this.version + ", " + this.vendor;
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
		return "WebGL";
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
		return this.textureSize;
	}

	@Override
	public int getUniformOffsetAlignment() {
		return this.alignment;
	}

	@Override
	public List<String> getEnabledExtensions() {
		return new ArrayList<>(this.extensions);
	}

	@Override
	public int getMaxSupportedAnisotropy() {
		return this.anisotropy;
	}

	@Override
	public void close() {
		this.clearPipelineCache();
	}
}
