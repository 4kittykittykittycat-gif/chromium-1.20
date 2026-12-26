package eaglercraftonline.gpu;

import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLTexture;
import org.teavm.jso.webgl.WebGLUniformLocation;

/** A pipeline with its finished program, and where the program wants its values. */
final class WebProgram implements CompiledRenderPipeline {
	private static final Set<String> KNOWN = Set.of("Projection", "Lighting", "Fog", "Globals");

	/** A block of values. */
	record Block(String name, int place, int size) {
	}

	record Picture(String name, WebGLUniformLocation location, int unit) {
	}

	/** A buffer that the shader reads as a list. WebGL2 has no such thing, so its content goes into a texture. */
	static final class Listed {
		final String name;
		final WebGLUniformLocation location;
		final int unit;
		@Nullable
		WebGLTexture texture;
		@Nullable
		WebBuffer from;
		int version, height;

		Listed(String name, WebGLUniformLocation location, int unit) {
			this.name = name;
			this.location = location;
			this.unit = unit;
		}
	}

	final RenderPipeline info;
	@Nullable
	final WebGLProgram id;
	final List<Block> blocks = new ArrayList<>();
	final List<Picture> pictures = new ArrayList<>();
	final List<Listed> lists = new ArrayList<>();
	/** The numbers of the texture units are told once, they never change. */
	boolean told;

	WebProgram(GlContext gl, RenderPipeline info, @Nullable WebGLProgram id) {
		this.info = info;
		this.id = id;
		if (id == null) {
			return;
		}
		int unit = 0;
		for (RenderPipeline.UniformDescription u : info.getUniforms()) {
			if (u.type() == UniformType.UNIFORM_BUFFER) {
				int index = gl.getUniformBlockIndex(id, u.name());
				if (index >= 0) { // "not there" is 4294967295 in WebGL, -1 here
					this.block(gl, u.name(), index);
				}
			} else {
				WebGLUniformLocation at = gl.getUniformLocation(id, u.name());
				if (at != null) {
					this.lists.add(new Listed(u.name(), at, unit++));
				}
			}
		}
		for (String name : info.getSamplers()) {
			WebGLUniformLocation at = gl.getUniformLocation(id, name);
			if (at != null) {
				this.pictures.add(new Picture(name, at, unit++));
			}
		}
		int count = gl.getProgramParameteri(id, 35382);
		for (int i = 0; i < count; i++) {
			String name = gl.getActiveUniformBlockName(id, i);
			if (KNOWN.contains(name) && this.blocks.stream().noneMatch(b -> b.name.equals(name))) {
				this.block(gl, name, i);
			}
		}
	}

	private void block(GlContext gl, String name, int index) {
		int place = this.blocks.size();
		gl.uniformBlockBinding(this.id, index, place);
		this.blocks.add(new Block(name, place, gl.blockParameter(this.id, index, 35392)));
	}

	@Override
	public boolean isValid() {
		return this.id != null;
	}

	void close(GlContext gl) {
		if (this.id != null) {
			gl.deleteProgram(this.id);
		}
		for (Listed l : this.lists) {
			if (l.texture != null) {
				gl.deleteTexture(l.texture);
			}
		}
	}
}
