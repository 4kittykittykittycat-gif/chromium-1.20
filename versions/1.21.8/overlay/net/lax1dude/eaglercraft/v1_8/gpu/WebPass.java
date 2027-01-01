package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Remembers what is set, the drawing itself is in WebEncoder. */
public final class WebPass implements RenderPass {

	private final WebEncoder encoder;
	private boolean closed;
	WebProgram program;
	WebBuffer vertices, indices;
	VertexFormat.IndexType indexType = VertexFormat.IndexType.INT;
	final Map<String, GpuBufferSlice> uniforms = new HashMap<>();
	final Map<String, WebTexture.View> samplers = new HashMap<>();
	final Set<String> dirty = new HashSet<>();
	boolean scissor;
	int x, y, width, height;

	WebPass(WebEncoder encoder) {
		this.encoder = encoder;
	}

	@Override
	public void pushDebugGroup(Supplier<String> label) {
	}

	@Override
	public void popDebugGroup() {
	}

	@Override
	public void setPipeline(RenderPipeline pipeline) {
		if (this.program == null || this.program.info != pipeline) {
			this.dirty.addAll(this.uniforms.keySet());
			this.program = this.encoder.device.precompilePipeline(pipeline, null);
		}
	}

	@Override
	public void bindSampler(String name, GpuTextureView view) {
		if (view == null) {
			this.samplers.remove(name);
		} else {
			this.samplers.put(name, (WebTexture.View)view);
		}
	}

	@Override
	public void setUniform(String name, GpuBuffer buffer) {
		this.setUniform(name, buffer.slice());
	}

	@Override
	public void setUniform(String name, GpuBufferSlice slice) {
		if (slice.offset() % this.encoder.device.getUniformOffsetAlignment() != 0) {
			throw new IllegalArgumentException("Uniform buffer offset must be aligned to " + this.encoder.device.getUniformOffsetAlignment());
		}

		this.uniforms.put(name, slice);
		this.dirty.add(name);
	}

	@Override
	public void enableScissor(int x, int y, int width, int height) {
		this.scissor = true;
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
	}

	@Override
	public void disableScissor() {
		this.scissor = false;
	}

	@Override
	public void setVertexBuffer(int slot, GpuBuffer buffer) {
		if (slot != 0) {
			throw new IllegalArgumentException("Vertex buffer slot is out of range: " + slot);
		}

		this.vertices = (WebBuffer)buffer;
	}

	@Override
	public void setIndexBuffer(GpuBuffer buffer, VertexFormat.IndexType type) {
		this.indices = (WebBuffer)buffer;
		this.indexType = type;
	}

	private void open() {
		if (this.closed) {
			throw new IllegalStateException("Can't use a closed render pass");
		}
	}

	@Override
	public void drawIndexed(int baseVertex, int firstIndex, int count, int instances) {
		this.open();
		if (this.encoder.prepare(this)) {
			this.encoder.draw(this, baseVertex, firstIndex, count, this.indexType, instances);
		}
	}

	@Override
	public void draw(int first, int count) {
		this.open();
		if (this.encoder.prepare(this)) {
			this.encoder.draw(this, first, 0, count, null, 1);
		}
	}

	@Override
	public <T> void drawMultipleIndexed(Collection<Draw<T>> draws, GpuBuffer indices, VertexFormat.IndexType type, Collection<String> dynamic, T argument) {
		this.open();
		if (!this.encoder.prepare(this)) {
			return;
		}

		UniformUploader uploader = (name, slice) -> {
			WebProgram.Block b = this.program.block(name);
			if (b != null) {
				this.encoder.bindBlock(b, slice);
			}
		};
		for (Draw<T> d : draws) {
			VertexFormat.IndexType t = d.indexType() != null ? d.indexType() : type != null ? type : VertexFormat.IndexType.SHORT;
			this.setIndexBuffer(d.indexBuffer() == null ? indices : d.indexBuffer(), t);
			this.setVertexBuffer(d.slot(), d.vertexBuffer());
			if (d.uniformUploaderConsumer() != null) {
				d.uniformUploaderConsumer().accept(argument, uploader);
			}

			this.encoder.draw(this, 0, d.firstIndex(), d.indexCount(), t, 1);
		}
	}

	/** Everything is set up as for a draw call, but the vertices and the call are somebody else's (eaglercraftonline.Terrain). Each call gets the next place. */
	public void lend(String block, GpuBufferSlice[] places, int from, int to, Runnable stroke) {
		this.open();
		if (!this.encoder.prepare(this)) {
			return;
		}

		WebProgram.Block b = this.program.block(block);
		this.encoder.device.vertexArrays.unbind();
		for (int i = from; i < to; i++) {
			if (b != null) {
				this.encoder.bindBlock(b, places[i]);
			}

			stroke.run();
		}

		this.encoder.device.vertexArrays.leave();
		this.dirty.add(block);
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.encoder.passEnded();
		}
	}
}
