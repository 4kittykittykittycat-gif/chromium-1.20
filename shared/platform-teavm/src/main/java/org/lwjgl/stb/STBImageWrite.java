package org.lwjgl.stb;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

import org.lwjgl.system.MemoryUtil;

import net.lax1dude.eaglercraft.v1_8.internal.teavm.EaglerFakeHeap;

/** Writes 8 bit PNG files: world pictures, screenshots, packs. */
public final class STBImageWrite {

	private STBImageWrite() {
	}

	public static int nstbi_write_png_to_func(long func, long context, int w, int h, int channels, long data, int stride) {
		STBIWriteCallback callback = STBIWriteCallback.find(func);
		if (callback == null || data == 0L || w <= 0 || h <= 0) {
			return 0;
		}
		byte[] png = encode(w, h, channels, data, stride == 0 ? w * channels : stride);
		long copy = MemoryUtil.nmemAlloc(png.length);
		try {
			ByteBuffer b = EaglerFakeHeap.slice(copy, png.length);
			b.put(png);
			callback.invoke(context, copy, png.length);
		} finally {
			MemoryUtil.nmemFree(copy);
		}
		return 1;
	}

	static byte[] encode(int w, int h, int channels, long data, int stride) {
		int row = w * channels;
		byte[] raw = new byte[(row + 1) * h];
		ByteBuffer in = EaglerFakeHeap.slice(data, stride * (h - 1) + row);
		for (int y = 0; y < h; y++) {
			in.position(y * stride);
			in.get(raw, y * (row + 1) + 1, row); // the byte before each row stays 0: no filter
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length / 4 + 64);
		out.write(new byte[] { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' }, 0, 8);
		byte type = (byte) (channels == 4 ? 6 : channels == 3 ? 2 : channels == 2 ? 4 : 0);
		chunk(out, "IHDR", new byte[] { (byte) (w >> 24), (byte) (w >> 16), (byte) (w >> 8), (byte) w, (byte) (h >> 24), (byte) (h >> 16),
				(byte) (h >> 8), (byte) h, 8, type, 0, 0, 0 });
		Deflater deflater = new Deflater(4);
		deflater.setInput(raw);
		deflater.finish();
		ByteArrayOutputStream z = new ByteArrayOutputStream(raw.length / 4 + 64);
		byte[] tmp = new byte[16384];
		while (!deflater.finished()) {
			z.write(tmp, 0, deflater.deflate(tmp));
		}
		deflater.end();
		chunk(out, "IDAT", z.toByteArray());
		chunk(out, "IEND", new byte[0]);
		return out.toByteArray();
	}

	private static void chunk(ByteArrayOutputStream out, String name, byte[] data) {
		byte[] body = new byte[data.length + 4];
		for (int i = 0; i < 4; i++) {
			body[i] = (byte) name.charAt(i);
		}
		System.arraycopy(data, 0, body, 4, data.length);
		int32(out, data.length);
		out.write(body, 0, body.length);
		CRC32 crc = new CRC32();
		crc.update(body);
		int32(out, (int) crc.getValue());
	}

	private static void int32(ByteArrayOutputStream out, int v) {
		out.write(v >> 24);
		out.write(v >> 16);
		out.write(v >> 8);
		out.write(v);
	}
}
