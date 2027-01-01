package net.lax1dude.eaglercraft.v1_8.gpu;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.typedarrays.Uint8Array;

/** Memory for data on its way to the graphics card, used again and again (from 26.2's ShadowPool: new memory for every frame ran out). */
final class GpuMemory {

	private static final int LARGEST = 22; // up to 4 MB are kept
	private static final int KEEP = 4; // of each size
	private static final ArrayDeque<?>[] FREE = new ArrayDeque<?>[LARGEST + 1];

	private GpuMemory() {
	}

	private static int sizeClass(int length) {
		return length <= 256 ? 8 : 32 - Integer.numberOfLeadingZeros(length - 1);
	}

	@SuppressWarnings("unchecked")
	private static ArrayDeque<ByteBuffer> list(int c) {
		if (FREE[c] == null) {
			FREE[c] = new ArrayDeque<ByteBuffer>();
		}

		return (ArrayDeque<ByteBuffer>)FREE[c];
	}

	/** Limit at length, in the byte order of the graphics card. */
	static ByteBuffer take(int length) {
		int c = sizeClass(length);
		ByteBuffer b = c > LARGEST ? null : list(c).pollLast();
		if (b == null) {
			b = ByteBuffer.allocateDirect(c > LARGEST ? length : 1 << c);
		}

		b.clear();
		b.limit(length);
		b.order(ByteOrder.LITTLE_ENDIAN);
		if (length <= 1024) { // gaps between the values of a uniform block
			for (int i = 0; i < length; i++) {
				b.put(i, (byte)0);
			}
		}

		return b;
	}

	static void giveBack(ByteBuffer b) {
		int c = sizeClass(b.capacity());
		if (c <= LARGEST && b.capacity() == 1 << c && list(c).size() < KEEP) {
			list(c).addLast(b);
		}
	}

	static Int8Array signed(ByteBuffer b) {
		return Int8Array.fromJavaBuffer(b.position() == 0 ? b : b.slice());
	}

	/** Pictures have to be sent like this, WebGL refuses the other kind. */
	static Uint8Array unsigned(ByteBuffer b) {
		Int8Array i = signed(b);
		return Uint8Array.create(i.getBuffer(), i.getByteOffset(), i.getLength());
	}
}
