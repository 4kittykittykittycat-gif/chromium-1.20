package eaglercraftonline.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.ScissorState;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/** What the game has chosen for its next drawing: a program, values, pictures, corners. */
public final class WebPass implements RenderPass {
	record Bound(WebTextureView view, WebSampler sampler) {
	}

	private final WebEncoder encoder;
	private final int alignment;
	@Nullable
	WebProgram program;
	@Nullable
	WebBuffer corners, order;
	VertexFormat.IndexType orderType = VertexFormat.IndexType.INT;
	final ScissorState scissor = new ScissorState();
	final Map<String, GpuBufferSlice> values = new HashMap<>();
	final Map<String, Bound> pictures = new HashMap<>();
	final Set<String> changed = new HashSet<>();
	private boolean closed;

	WebPass(WebEncoder encoder, int alignment) {
		this.encoder = encoder;
		this.alignment = alignment;
	}

	@Override
	public void pushDebugGroup(Supplier<String> name) {
	}

	@Override
	public void popDebugGroup() {
	}

	@Override
	public void setPipeline(RenderPipeline pipeline) {
		if (this.program == null || this.program.info != pipeline) {
			this.changed.addAll(this.values.keySet());
			this.program = this.encoder.device.program(pipeline);
		}
	}

	@Override
	public void bindTexture(String name, @Nullable GpuTextureView view, @Nullable GpuSampler sampler) {
		if (sampler == null || view == null) {
			this.pictures.remove(name);
		} else {
			this.pictures.put(name, new Bound((WebTextureView)view, (WebSampler)sampler));
		}
	}

	@Override
	public void setUniform(String name, GpuBuffer buffer) {
		this.setUniform(name, buffer.slice());
	}

	@Override
	public void setUniform(String name, GpuBufferSlice slice) {
		if (slice.offset() % this.alignment != 0L) {
			throw new IllegalArgumentException("Uniform buffer offset must be aligned to " + this.alignment);
		}
		this.values.put(name, slice);
		this.changed.add(name);
	}

	@Override
	public void enableScissor(int x, int y, int width, int height) {
		this.scissor.enable(x, y, width, height);
	}

	@Override
	public void disableScissor() {
		this.scissor.disable();
	}

	@Override
	public void setVertexBuffer(int slot, GpuBuffer buffer) {
		if (slot != 0) {
			throw new IllegalArgumentException("Vertex buffer slot is out of range: " + slot);
		}
		this.corners = (WebBuffer)buffer;
	}

	@Override
	public void setIndexBuffer(@Nullable GpuBuffer buffer, VertexFormat.IndexType type) {
		this.order = (WebBuffer)buffer;
		this.orderType = type;
	}

	private void checkOpen() {
		if (this.closed) {
			throw new IllegalStateException("Can't use a closed render pass");
		}
	}

	@Override
	public void drawIndexed(int baseVertex, int firstIndex, int count, int instances) {
		this.checkOpen();
		this.encoder.draw(this, baseVertex, firstIndex, count, this.orderType, instances);
	}

	@Override
	public void draw(int first, int count) {
		this.checkOpen();
		this.encoder.draw(this, first, 0, count, null, 1);
	}

	@Override
	public <T> void drawMultipleIndexed(
		Collection<RenderPass.Draw<T>> draws, @Nullable GpuBuffer order, VertexFormat.@Nullable IndexType type, Collection<String> dynamic, T argument
	) {
		this.checkOpen();
		this.encoder.drawAll(this, draws, order, type, argument);
	}

	/** Everything is set up as for a draw call, but the vertices and the call are somebody else's (eaglercraftonline.Terrain). Each call gets the next place. */
	public void lend(String block, GpuBufferSlice[] places, int from, int to, Runnable stroke) {
		this.checkOpen();
		this.encoder.lend(this, block, places, from, to, stroke);
		this.changed.add(block);
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.encoder.endPass();
		}
	}
}
