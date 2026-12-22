package org.lwjgl.stb;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import org.lwjgl.system.MemoryUtil;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.ArrayBuffer;

import net.lax1dude.eaglercraft.v1_8.internal.teavm.EaglerPngDecoder;
import net.lax1dude.eaglercraft.v1_8.internal.teavm.TeaVMUtils;

/**
 * Eagler 26.2 Phase 3.3b LWJGL stub (web build only; desktop never sees this
 * module). Unlike the pure-linkage stubs this one is REAL: every vanilla texture
 * decodes through NativeImage.read -> stbi_load_from_memory, so it is backed by
 * the pure-Java EaglerPngDecoder (validated against all 3,908 vanilla PNGs) and
 * returns pixels in a tracked fake-heap buffer so memAddress()/free work.
 *
 * Chromium 159: bigger images (resource packs: 64x64 and up) are decoded by the browser's own PNG decoder instead
 * (createImageBitmap: native code, off the main thread), then read back through a small WebGL2 context so the
 * pixels come out exactly as stb gives them (no premultiplied alpha, no color conversion). Small textures, anything
 * the browser can't do, and any failure use the Java decoder as before. Off switch: localStorage
 * "chromium.nativePng" = "0".
 */
public final class STBImage {

	private static String failureReason = null;

	/**
	 * Images with at least this many pixels go to the browser's decoder. Measured in 1.20.4: the Java decoder takes 20 ms
	 * for a 1024x512 picture, while waiting for the browser's takes 200, so only really big ones are worth it.
	 */
	private static final int NATIVE_MIN_PIXELS = 2048 * 2048;
	/** -1 unknown, 0 off (no support, switched off, or it failed in a way that will keep failing), 1 on. */
	private static int nativeState = -1;

	private STBImage() {
	}

	public static ByteBuffer stbi_load_from_memory(final ByteBuffer buffer, final IntBuffer x, final IntBuffer y,
			final IntBuffer channels_in_file, final int desired_channels) {
		try {
			ByteBuffer dup = buffer.duplicate();
			byte[] data = new byte[dup.remaining()];
			dup.get(data);
			int bucket = bucketOf(data);
			boolean useNative = bucket > 0 && pickNative(bucket);
			long t0 = System.nanoTime();
			if (useNative) {
				ByteBuffer fast = tryNative(data, x, y, channels_in_file, desired_channels);
				if (fast != null) {
					record(bucket, true, System.nanoTime() - t0, x.get(0) * (long) y.get(0));
					return fast;
				}
				t0 = System.nanoTime();
			}
			EaglerPngDecoder.Result result = EaglerPngDecoder.decode(data, 0, data.length, desired_channels);
			record(bucket, false, System.nanoTime() - t0, result.width * (long) result.height);
			int comp = desired_channels == 0 ? result.sourceChannels : desired_channels;
			ByteBuffer out = MemoryUtil.memAlloc(result.width * result.height * comp);
			out.put(result.pixels);
			out.flip();
			x.put(0, result.width);
			y.put(0, result.height);
			channels_in_file.put(0, result.sourceChannels);
			return out;
		} catch (Exception e) {
			failureReason = e.getMessage() == null ? e.toString() : e.getMessage();
			return null;
		}
	}

	// ------------------------------------------------------------------ which decoder is faster on this machine

	/** Size classes: 0 = under 64x64 (Java only), 1 = under 256x256, 2 = under 1024x1024, 3 = bigger. */
	private static int bucketOf(byte[] d) {
		if (d.length < 33 || d[12] != 'I' || d[13] != 'H' || d[14] != 'D' || d[15] != 'R') return 0;
		long px = (long) readInt(d, 16) * readInt(d, 20);
		if (px < NATIVE_MIN_PIXELS) return 0;
		return px < 256L * 256 ? 1 : px < 1024L * 1024 ? 2 : 3;
	}

	/** Per size class and decoder: images, nanoseconds, pixels. */
	private static final long[][] STATS = new long[8][3];
	private static int decoded;

	/** Tries each decoder a few times per size class, then keeps the faster one (and checks the other now and then). */
	private static boolean pickNative(int b) {
		if (nativeState == 0) return false;
		long[] j = STATS[b * 2], n = STATS[b * 2 + 1];
		if (n[0] < 3 || j[0] < 3) return n[0] <= j[0];
		boolean nativeFaster = n[1] * (double) j[2] < j[1] * (double) n[2]; // nanoseconds per pixel
		if ((j[0] + n[0]) % 40 == 0) return !nativeFaster; // re-check the other one now and then
		return nativeFaster;
	}

	private static void record(int b, boolean nat, long ns, long px) {
		long[] s = STATS[b * 2 + (nat ? 1 : 0)];
		s[0]++;
		s[1] += Math.max(ns, 0);
		s[2] += Math.max(px, 1);
		if (++decoded % 200 == 0) publishStats();
	}

	private static void publishStats() {
		StringBuilder sb = new StringBuilder("png decode (" + decoded + " images): ");
		String[] names = { "<64", "<256", "<1024", "big" };
		for (int b = 0; b < 4; b++) {
			long[] j = STATS[b * 2], n = STATS[b * 2 + 1];
			if (j[0] + n[0] == 0) continue;
			sb.append(names[b]).append(": java ").append(j[0]).append(" in ").append(j[1] / 1000000).append(" ms, browser ").append(n[0]).append(" in ").append(n[1] / 1000000).append(" ms; ");
		}
		publish(sb.toString());
	}

	@JSBody(params = "s", script = "window.__chromiumPngStats = s; try { console.log('[chromium] ' + s); } catch (e) { }")
	private static native void publish(String s);

	/** The browser decoder for a big PNG; null means "use the Java decoder". */
	private static ByteBuffer tryNative(byte[] data, IntBuffer x, IntBuffer y, IntBuffer channelsInFile, int desired) {
		if (nativeState == 0) return null;
		if (desired < 0 || desired > 4) return null;
		// PNG header: signature, then IHDR (width, height, bit depth, color type)
		if (data.length < 33 || (data[0] & 0xFF) != 0x89 || data[1] != 'P' || data[2] != 'N' || data[3] != 'G') return null;
		if (data[12] != 'I' || data[13] != 'H' || data[14] != 'D' || data[15] != 'R') return null;
		int w = readInt(data, 16), h = readInt(data, 20);
		int colorType = data[25] & 0xFF;
		if (w <= 0 || h <= 0 || (long) w * h < NATIVE_MIN_PIXELS || (long) w * h > 16384L * 16384L) return null;
		if (nativeState < 0) nativeState = nativeSupported() ? 1 : 0;
		if (nativeState == 0) return null;
		int src = sourceChannels(data, colorType);
		if (src == 0) return null;
		byte[] rgba;
		try {
			ArrayBuffer ab = decodeAsync(TeaVMUtils.unwrapArrayBuffer(data));
			if (ab == null) return null;
			rgba = TeaVMUtils.wrapByteArrayBuffer(ab);
		} catch (Throwable t) {
			// e.g. called somewhere the game can't wait for the browser: the Java decoder handles it
			return null;
		}
		if (rgba.length != 8 + w * h * 4 || readIntLE(rgba, 0) != w || readIntLE(rgba, 4) != h) return null;
		int comp = desired == 0 ? src : desired;
		ByteBuffer out = MemoryUtil.memAlloc(w * h * comp);
		if (comp == 4) {
			out.put(rgba, 8, w * h * 4);
		} else {
			byte[] px = new byte[w * h * comp];
			for (int i = 0, s = 8, d = 0; i < w * h; i++, s += 4, d += comp) {
				int r = rgba[s] & 0xFF, g = rgba[s + 1] & 0xFF, b = rgba[s + 2] & 0xFF;
				switch (comp) {
					case 1: px[d] = (byte) luma(r, g, b); break;
					case 2: px[d] = (byte) luma(r, g, b); px[d + 1] = rgba[s + 3]; break;
					default: px[d] = (byte) r; px[d + 1] = (byte) g; px[d + 2] = (byte) b; break;
				}
			}
			out.put(px);
		}
		out.flip();
		x.put(0, w);
		y.put(0, h);
		channelsInFile.put(0, src);
		return out;
	}

	/** stb's grey from RGB (same weights stb_image uses). */
	private static int luma(int r, int g, int b) {
		return (r * 77 + g * 150 + b * 29) >> 8;
	}

	/** The channels stb reports for this PNG (a tRNS chunk adds alpha); 0 = unknown color type. */
	private static int sourceChannels(byte[] d, int colorType) {
		boolean trns = false;
		for (int p = 8; p + 8 <= d.length;) {
			int len = readInt(d, p);
			if (len < 0) break;
			if (d[p + 4] == 't' && d[p + 5] == 'R' && d[p + 6] == 'N' && d[p + 7] == 'S') { trns = true; break; }
			if (d[p + 4] == 'I' && d[p + 5] == 'D' && d[p + 6] == 'A' && d[p + 7] == 'T') break; // tRNS comes before image data
			p += 12 + len;
		}
		switch (colorType) {
			case 0: return trns ? 2 : 1;
			case 2: return trns ? 4 : 3;
			case 3: return trns ? 4 : 3;
			case 4: return 2;
			case 6: return 4;
			default: return 0;
		}
	}

	private static int readInt(byte[] b, int o) {
		return ((b[o] & 0xFF) << 24) | ((b[o + 1] & 0xFF) << 16) | ((b[o + 2] & 0xFF) << 8) | (b[o + 3] & 0xFF);
	}

	private static int readIntLE(byte[] b, int o) {
		return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
	}

	// ------------------------------------------------------------------ the browser's side (plain ES5)

	@JSBody(script = "try { if (localStorage.getItem('chromium.nativePng') === '0') return false; } catch (e) { }"
			+ "if (typeof createImageBitmap !== 'function' || typeof OffscreenCanvas !== 'function') return false;"
			+ "try { var c = new OffscreenCanvas(1, 1); return !!c.getContext('webgl2', { premultipliedAlpha: false }); } catch (e) { return false; }")
	private static native boolean nativeSupported();

	@JSFunctor
	private interface DecodeCallback extends JSObject {
		void call(ArrayBuffer result);
	}

	@Async
	private static native ArrayBuffer decodeAsync(ArrayBuffer png);

	private static void decodeAsync(ArrayBuffer png, AsyncCallback<ArrayBuffer> cb) {
		decode0(png, r -> cb.complete(r));
	}

	/** Result: 8 bytes (width, height little-endian) then RGBA rows top to bottom; null on any failure. */
	@JSBody(params = { "input", "callback" }, script = "try {"
			+ "var D = window.__chromiumPng || (window.__chromiumPng = {});"
			+ "createImageBitmap(new Blob([input], { type: 'image/png' }), { premultiplyAlpha: 'none', colorSpaceConversion: 'none' }).then(function (bmp) {"
			+ " try {"
			+ "  var w = bmp.width, h = bmp.height;"
			+ "  if (!D.gl) { D.cv = new OffscreenCanvas(1, 1); D.gl = D.cv.getContext('webgl2', { premultipliedAlpha: false, antialias: false, depth: false, stencil: false });"
			+ "   D.tex = D.gl.createTexture(); D.fb = D.gl.createFramebuffer(); }"
			+ "  var gl = D.gl;"
			+ "  if (!gl || gl.isContextLost()) { D.gl = null; bmp.close(); callback(null); return; }"
			+ "  gl.bindTexture(gl.TEXTURE_2D, D.tex);"
			+ "  gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false); gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE); gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);"
			+ "  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, bmp);"
			+ "  bmp.close();"
			+ "  gl.bindFramebuffer(gl.FRAMEBUFFER, D.fb);"
			+ "  gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, D.tex, 0);"
			+ "  var out = new ArrayBuffer(8 + w * h * 4); var dv = new DataView(out); dv.setInt32(0, w, true); dv.setInt32(4, h, true);"
			+ "  gl.pixelStorei(gl.PACK_ALIGNMENT, 1);"
			+ "  gl.readPixels(0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array(out, 8));"
			+ "  gl.bindFramebuffer(gl.FRAMEBUFFER, null);"
			+ "  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);"
			+ "  callback(gl.getError() === 0 ? out : null);"
			+ " } catch (e) { callback(null); }"
			+ "}, function (e) { callback(null); });"
			+ "} catch (e) { callback(null); }")
	private static native void decode0(ArrayBuffer input, DecodeCallback callback);

	public static String stbi_failure_reason() {
		return failureReason == null ? "unknown error" : failureReason;
	}

	public static void nstbi_image_free(final long retval_from_stbi_load) {
		MemoryUtil.eaglerFreeAddress(retval_from_stbi_load);
	}
}
