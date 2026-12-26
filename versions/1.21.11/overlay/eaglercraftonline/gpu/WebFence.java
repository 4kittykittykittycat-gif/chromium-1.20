package eaglercraftonline.gpu;

import com.mojang.blaze3d.buffers.GpuFence;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.webgl.WebGLSync;

/** Says when the graphics card is done with a picture. All fences of one picture share one of WebGL's. */
final class WebFence implements GpuFence {
	static final class Picture {
		boolean wanted, done;
		@Nullable
		private WebGLSync sync;

		/** At the end of the picture. */
		void end(GlContext gl) {
			if (this.wanted) {
				this.sync = gl.fenceSync(37143, 0);
			}
		}

		boolean look(GlContext gl) {
			if (!this.done && this.sync != null) {
				int answer = gl.clientWaitSync(this.sync, 0, 0); // never waits
				if (answer != 37147) { // anything but "not yet"
					this.done = true;
					gl.deleteSync(this.sync);
					this.sync = null;
				}
			}
			return this.done;
		}
	}

	private final GlContext gl;
	private final Picture picture;

	WebFence(GlContext gl, Picture picture) {
		this.gl = gl;
		this.picture = picture;
		picture.wanted = true;
	}

	/**
	 * With a time limit, Mojang waits before it writes into a buffer that the card may still be reading. WebGL keeps the order by itself,
	 * and a page must never stand still, so there is nothing to wait for. Without one it's a question: is the answer there yet?
	 */
	@Override
	public boolean awaitCompletion(long timeout) {
		return timeout > 0L || this.picture.look(this.gl);
	}

	@Override
	public void close() {
	}
}
