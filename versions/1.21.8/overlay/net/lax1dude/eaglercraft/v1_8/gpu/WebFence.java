package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.buffers.GpuFence;
import org.teavm.jso.webgl.WebGLSync;

final class WebFence implements GpuFence {

	private final Gl2 gl;
	private WebGLSync sync;

	WebFence(Gl2 gl) {
		this.gl = gl;
		this.sync = gl.fenceSync(37143, 0);
	}

	/**
	 * With a timeout, the game wants to write into a buffer again that the card may still read. WebGL keeps that order by itself
	 * (nothing stays mapped), and waiting would stop the page. Without one it asks whether a picture has arrived: a real answer.
	 */
	@Override
	public boolean awaitCompletion(long timeout) {
		if (this.sync == null || timeout > 0L) {
			return true;
		}

		if (this.gl.clientWaitSync(this.sync, 1, 0) == 37147) { // timeout expired
			return false;
		}

		this.close();
		return true;
	}

	@Override
	public void close() {
		if (this.sync != null) {
			this.gl.deleteSync(this.sync);
			this.sync = null;
		}
	}
}
