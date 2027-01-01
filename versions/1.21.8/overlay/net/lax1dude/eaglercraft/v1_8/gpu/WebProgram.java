package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.textures.TextureFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLUniformLocation;

/** A pipeline with its linked shaders. Without them (js is null) nothing is drawn, as in Minecraft Java. */
final class WebProgram implements CompiledRenderPipeline {

	private static final Set<String> BUILT_IN = Set.of("Projection", "Lighting", "Fog", "Globals");
	final RenderPipeline info;
	WebGLProgram js;
	final List<Block> blocks = new ArrayList<>();
	final List<Sampler> samplers = new ArrayList<>();
	private boolean unitsSet;

	/** need: the whole size of the block. WebGL draws nothing when less than that is bound. */
	record Block(String name, int binding, int need) {
	}

	/** texels: the format, if a buffer is read through it. */
	record Sampler(String name, WebGLUniformLocation location, int unit, TextureFormat texels) {
	}

	WebProgram(RenderPipeline info) {
		this.info = info;
	}

	@Override
	public boolean isValid() {
		return this.js != null;
	}

	/** Returns what went wrong, null if nothing. */
	String link(Gl2 gl, WebGLShader vertex, WebGLShader fragment) {
		WebGLProgram p = gl.createProgram();
		int i = 0;
		for (String name : this.info.getVertexFormat().getElementAttributeNames()) {
			gl.bindAttribLocation(p, i++, name);
		}

		gl.attachShader(p, vertex);
		gl.attachShader(p, fragment);
		gl.linkProgram(p);
		if (!gl.getProgramParameterb(p, 35714)) {
			String log = gl.getProgramInfoLog(p);
			gl.deleteProgram(p);
			return log == null ? "no reason given" : log;
		}

		this.js = p;
		int unit = 0;
		for (RenderPipeline.UniformDescription u : this.info.getUniforms()) {
			if (u.type() == UniformType.TEXEL_BUFFER) {
				WebGLUniformLocation at = gl.getUniformLocation(p, u.name());
				if (at != null) {
					this.samplers.add(new Sampler(u.name(), at, unit++, u.textureFormat()));
				}
			}
		}

		for (String name : this.info.getSamplers()) {
			WebGLUniformLocation at = gl.getUniformLocation(p, name);
			if (at != null) {
				this.samplers.add(new Sampler(name, at, unit++, null));
			}
		}

		int blocks = gl.getProgramParameteri(p, 35382);
		for (int b = 0; b < blocks; b++) {
			String name = gl.getActiveUniformBlockName(p, b);
			if (BUILT_IN.contains(name) || this.info.getUniforms().stream().anyMatch(u -> u.name().equals(name))) {
				gl.uniformBlockBinding(p, b, b);
				this.blocks.add(new Block(name, b, gl.blockParameter(p, b, 35392)));
			} else {
				System.err.println("Unknown uniform block " + name + " in " + this.info.getLocation());
			}
		}

		return null;
	}

	void use(Gl2 gl) {
		gl.useProgram(this.js);
		if (!this.unitsSet) { // they never change
			this.unitsSet = true;
			for (Sampler s : this.samplers) {
				gl.uniform1i(s.location, s.unit);
			}
		}
	}

	Block block(String name) {
		for (Block b : this.blocks) {
			if (b.name.equals(name)) {
				return b;
			}
		}

		return null;
	}
}
