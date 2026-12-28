package org.lwjgl.system;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.internal.teavm.EaglerFakeHeap;

/**
 * Eagler 26.2 Phase 3.3b LWJGL linkage stub (web build only; desktop never sees
 * this module). Backed by {@link EaglerFakeHeap}: "native" addresses are
 * slot-encoded handles onto little-endian heap ByteBuffers, so the vanilla
 * NativeImage / ByteBufferBuilder / vertex-writer address arithmetic works
 * unchanged in the browser.
 *
 * Allocations and their owning typed views are tracked bidirectionally so
 * memAddress() resolves ByteBuffers and every free path (memFree / nmemFree /
 * stbi_image_free) purges the tracking maps.
 */
public final class MemoryUtil {

	public static final long NULL = 0L;

	private static final Map<ByteBuffer, Long> trackedAddresses = new IdentityHashMap<>();
	private static final Map<Long, ByteBuffer> trackedBuffers = new HashMap<>();
	private static final Map<Buffer, ByteBuffer> trackedViewBackings = new IdentityHashMap<>();
	private static final Map<ByteBuffer, Buffer> trackedBackingViews = new IdentityHashMap<>();

	private MemoryUtil() {
	}

	// ==== raw allocation ====

	public static long nmemAlloc(final long size) {
		return EaglerFakeHeap.alloc(size);
	}

	public static long nmemCalloc(final long num, final long size) {
		return EaglerFakeHeap.alloc(num * size); // heap buffers are zero-filled
	}

	public static long nmemRealloc(final long address, final long size) {
		return EaglerFakeHeap.realloc(address, size);
	}

	public static void nmemFree(final long address) {
		untrackAddress(address);
		EaglerFakeHeap.free(address);
	}

	/** Frees a heap address and purges buffer tracking (also used by the STB stub). */
	public static void eaglerFreeAddress(final long address) {
		nmemFree(address);
	}

	private static synchronized void untrackAddress(final long address) {
		ByteBuffer tracked = trackedBuffers.remove(address);
		if (tracked != null) {
			trackedAddresses.remove(tracked);
			untrackViews(tracked);
		}
	}

	private static void untrackViews(final ByteBuffer backing) {
		Buffer view = trackedBackingViews.remove(backing);
		if (view != null) {
			trackedViewBackings.remove(view);
		}
	}

	// ==== tracked ByteBuffer allocation ====

	public static synchronized ByteBuffer memAlloc(final int size) {
		long addr = EaglerFakeHeap.alloc(size);
		if (addr == 0L) {
			throw new OutOfMemoryError("eagler fake heap: cannot allocate " + size + " bytes");
		}
		ByteBuffer buf = EaglerFakeHeap.slice(addr, size);
		trackedAddresses.put(buf, addr);
		trackedBuffers.put(addr, buf);
		return buf;
	}

	public static ByteBuffer memCalloc(final int size) {
		return memAlloc(size);
	}

	public static synchronized ByteBuffer memRealloc(final ByteBuffer old, final int size) {
		ByteBuffer neu = memAlloc(size);
		if (old != null) {
			ByteBuffer src = old.duplicate();
			src.position(0).limit(Math.min(old.capacity(), size));
			ByteBuffer dst = neu.duplicate();
			dst.put(src);
			neu.position(Math.min(old.position(), size));
			memFree(old);
		}
		return neu;
	}

	public static synchronized void memFree(final Buffer buffer) {
		ByteBuffer backing = buffer instanceof ByteBuffer bb ? bb : trackedViewBackings.get(buffer);
		if (backing != null) {
			Long addr = trackedAddresses.remove(backing);
			untrackViews(backing);
			if (addr != null) {
				trackedBuffers.remove(addr);
				EaglerFakeHeap.free(addr);
			}
		}
	}

	// LWJGL exposes typed memFree overloads; game bytecode binds to the exact
	// ByteBuffer/IntBuffer descriptors, so both must exist (delegate to the base).
	public static void memFree(final ByteBuffer buffer) {
		memFree((Buffer) buffer);
	}

	public static void memFree(final IntBuffer buffer) {
		memFree((Buffer) buffer);
	}

	public static synchronized long memAddress(final ByteBuffer buffer) {
		if (buffer == null) {
			return 0L;
		}
		Long addr = trackedAddresses.get(buffer);
		if (addr == null) {
			long view = viewAddress(buffer);
			return view == 0L ? 0L : view + buffer.position();
		}
		return addr.longValue() + buffer.position();
	}

	// ==== Chromium Client: recent memByteBuffer views (Sodium writes through them by address) ====

	private static final int VIEW_RING = 512;
	private static final ByteBuffer[] viewRing = new ByteBuffer[VIEW_RING];
	private static final long[] viewRingAddr = new long[VIEW_RING];
	private static int viewRingPos;

	private static synchronized void rememberView(final ByteBuffer view, final long address) {
		viewRing[viewRingPos] = view;
		viewRingAddr[viewRingPos] = address;
		viewRingPos = (viewRingPos + 1) & (VIEW_RING - 1);
	}

	private static synchronized long viewAddress(final ByteBuffer buffer) {
		for (int i = 0; i < VIEW_RING; ++i) {
			if (viewRing[i] == buffer) {
				return viewRingAddr[i];
			}
		}
		return 0L;
	}

	/** Registers an externally-built buffer at a fresh heap address (stack/STB helper). */
	static synchronized ByteBuffer eaglerTrack(final long address, final ByteBuffer buffer) {
		trackedAddresses.put(buffer, address);
		trackedBuffers.put(address, buffer);
		return buffer;
	}

	// ==== typed views over raw addresses ====

	public static ByteBuffer memByteBuffer(final long address, final int capacity) {
		ByteBuffer view = EaglerFakeHeap.slice(address, capacity);
		rememberView(view, address);
		return view;
	}

	public static ByteBuffer memByteBuffer(final IntBuffer buffer) {
		// linkage-only in practice (UnihexProvider; no unihex fonts ship)
		ByteBuffer out = ByteBuffer.allocate(buffer.remaining() * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		out.asIntBuffer().put(buffer.duplicate());
		return out;
	}

	public static IntBuffer memIntBuffer(final long address, final int capacity) {
		return EaglerFakeHeap.slice(address, capacity * 4).asIntBuffer();
	}

	public static ByteBuffer memSlice(final ByteBuffer buffer, final int offset, final int capacity) {
		ByteBuffer dup = buffer.duplicate();
		dup.position(buffer.position() + offset).limit(buffer.position() + offset + capacity);
		return dup.slice().order(java.nio.ByteOrder.LITTLE_ENDIAN);
	}

	public static synchronized IntBuffer memAllocInt(final int count) {
		ByteBuffer backing = memAlloc(count * 4);
		IntBuffer view = backing.asIntBuffer();
		trackedViewBackings.put(view, backing);
		trackedBackingViews.put(backing, view);
		return view;
	}

	// ==== scalar access ====

	public static int memGetInt(final long address) {
		return EaglerFakeHeap.resolveBase(address).getInt(EaglerFakeHeap.offsetOf(address));
	}

	public static void memPutInt(final long address, final int value) {
		EaglerFakeHeap.resolveBase(address).putInt(EaglerFakeHeap.offsetOf(address), value);
	}

	public static byte memGetByte(final long address) {
		return EaglerFakeHeap.resolveBase(address).get(EaglerFakeHeap.offsetOf(address));
	}

	public static void memPutByte(final long address, final byte value) {
		EaglerFakeHeap.resolveBase(address).put(EaglerFakeHeap.offsetOf(address), value);
	}

	public static short memGetShort(final long address) {
		return EaglerFakeHeap.resolveBase(address).getShort(EaglerFakeHeap.offsetOf(address));
	}

	public static void memPutShort(final long address, final short value) {
		EaglerFakeHeap.resolveBase(address).putShort(EaglerFakeHeap.offsetOf(address), value);
	}

	public static float memGetFloat(final long address) {
		return EaglerFakeHeap.resolveBase(address).getFloat(EaglerFakeHeap.offsetOf(address));
	}

	public static void memPutFloat(final long address, final float value) {
		EaglerFakeHeap.resolveBase(address).putFloat(EaglerFakeHeap.offsetOf(address), value);
	}

	public static long memGetLong(final long address) {
		return EaglerFakeHeap.resolveBase(address).getLong(EaglerFakeHeap.offsetOf(address));
	}

	public static void memPutLong(final long address, final long value) {
		EaglerFakeHeap.resolveBase(address).putLong(EaglerFakeHeap.offsetOf(address), value);
	}

	// ==== bulk ops ====

	public static void memCopy(final long src, final long dst, final long bytes) {
		EaglerFakeHeap.copy(src, dst, bytes);
	}

	public static void memCopy(final ByteBuffer src, final ByteBuffer dst) {
		ByteBuffer s = src.duplicate();
		ByteBuffer d = dst.duplicate();
		d.put(s);
	}

	public static void memSet(final long address, final int value, final long bytes) {
		if (address == 0L) {
			// Blaze3D.youJustLostTheGame() writes to NULL on purpose — crash equivalently
			throw new IllegalStateException("you just lost the game (memSet to NULL)");
		}
		EaglerFakeHeap.set(address, value, bytes);
	}

	// ==== strings ====

	/** For 1.15.1 and older, like the next one. */
	public static int memLengthUTF8(final CharSequence text, final boolean nullTerminated) {
		return text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length + (nullTerminated ? 1 : 0);
	}

	public static int memUTF8(final CharSequence text, final boolean nullTerminated, final ByteBuffer target) {
		byte[] b = text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
		int at = target.position();
		for (byte x : b) {
			target.put(at++, x);
		}
		if (nullTerminated) {
			target.put(at, (byte) 0);
		}
		return b.length + (nullTerminated ? 1 : 0);
	}

	public static String memUTF8(final long address) {
		if (address == 0L) {
			return "";
		}
		ByteBuffer base = EaglerFakeHeap.resolveBase(address);
		int off = EaglerFakeHeap.offsetOf(address);
		StringBuilder sb = new StringBuilder();
		byte b;
		while (off < base.capacity() && (b = base.get(off)) != 0) {
			sb.append((char) (b & 0xFF));
			++off;
		}
		return sb.toString();
	}

	public static String memASCII(final long address, final int length) {
		if (address == 0L) {
			return "";
		}
		ByteBuffer base = EaglerFakeHeap.resolveBase(address);
		int off = EaglerFakeHeap.offsetOf(address);
		StringBuilder sb = new StringBuilder(length);
		for (int i = 0; i < length; ++i) {
			sb.append((char) (base.get(off + i) & 0xFF));
		}
		return sb.toString();
	}

	// ==== allocator (ByteBufferBuilder) ====

	public interface MemoryAllocator {
		long malloc(long size);

		long calloc(long num, long size);

		long realloc(long address, long size);

		void free(long address);
	}

	private static final MemoryAllocator ALLOCATOR_INSTANCE = new MemoryAllocator() {
		@Override
		public long malloc(final long size) {
			return EaglerFakeHeap.alloc(size);
		}

		@Override
		public long calloc(final long num, final long size) {
			return EaglerFakeHeap.alloc(num * size);
		}

		@Override
		public long realloc(final long address, final long size) {
			return EaglerFakeHeap.realloc(address, size);
		}

		@Override
		public void free(final long address) {
			EaglerFakeHeap.free(address);
		}
	};

	public static MemoryAllocator getAllocator(final boolean tracked) {
		return ALLOCATOR_INSTANCE;
	}

	public static MemoryAllocator getAllocator() {
		return ALLOCATOR_INSTANCE;
	}

	// ==== Chromium Client additions (used by Sodium and other Fabric mods) ====

	public static long nmemAlignedAlloc(final long alignment, final long size) {
		return nmemAlloc(size); // fake-heap slots start at offset 0, so every allocation is aligned
	}

	public static void nmemAlignedFree(final long address) {
		nmemFree(address);
	}

	public static ByteBuffer memAlignedAlloc(final int alignment, final int size) {
		return memAlloc(size);
	}

	public static void memAlignedFree(final ByteBuffer buffer) {
		memFree(buffer);
	}

	public static long memAddress(final ByteBuffer buffer, final int position) {
		return memAddress0(buffer) + position;
	}

	public static long memAddress0(final ByteBuffer buffer) {
		long a = memAddress(buffer);
		return a == 0L ? 0L : a - buffer.position();
	}

	public static long memAddressSafe(final ByteBuffer buffer) {
		return buffer == null ? 0L : memAddress(buffer);
	}

	public static void memSet(final ByteBuffer buffer, final int value) {
		for (int i = buffer.position(); i < buffer.limit(); ++i) {
			buffer.put(i, (byte) value);
		}
	}

	public static void memPutAddress(final long address, final long value) {
		memPutLong(address, value);
	}

	public static long memGetAddress(final long address) {
		return memGetLong(address);
	}

	public static void memPutDouble(final long address, final double value) {
		memPutLong(address, Double.doubleToRawLongBits(value));
	}

	public static double memGetDouble(final long address) {
		return Double.longBitsToDouble(memGetLong(address));
	}

	/** Copies {@code capacity} pointers stored at {@code address} into a PointerBuffer. */
	public static org.lwjgl.PointerBuffer memPointerBuffer(final long address, final int capacity) {
		org.lwjgl.PointerBuffer out = new org.lwjgl.PointerBuffer(capacity);
		for (int i = 0; i < capacity; ++i) {
			out.put(i, memGetLong(address + ((long) i << 3)));
		}
		return out;
	}

	public static java.nio.FloatBuffer memFloatBuffer(final long address, final int capacity) {
		return EaglerFakeHeap.slice(address, capacity * 4).asFloatBuffer();
	}

	public static java.nio.ShortBuffer memShortBuffer(final long address, final int capacity) {
		return EaglerFakeHeap.slice(address, capacity * 2).asShortBuffer();
	}

	public static java.nio.LongBuffer memLongBuffer(final long address, final int capacity) {
		return EaglerFakeHeap.slice(address, capacity * 8).asLongBuffer();
	}

	public static String memASCII(final long address) {
		StringBuilder sb = new StringBuilder();
		for (long a = address; ; ++a) {
			byte b = memGetByte(a);
			if (b == 0) {
				return sb.toString();
			}
			sb.append((char) (b & 0xFF));
		}
	}

	public static int memLengthASCII(final CharSequence text, final boolean nullTerminated) {
		return text.length() + (nullTerminated ? 1 : 0);
	}

	public static int memLengthUTF16(final CharSequence text, final boolean nullTerminated) {
		return (text.length() + (nullTerminated ? 1 : 0)) * 2;
	}

	public static int memASCII(final CharSequence text, final boolean nullTerminated, final ByteBuffer target) {
		int p = target.position();
		for (int i = 0; i < text.length(); ++i) {
			target.put(p + i, (byte) text.charAt(i));
		}
		if (nullTerminated) {
			target.put(p + text.length(), (byte) 0);
		}
		return memLengthASCII(text, nullTerminated);
	}

	public static int memUTF16(final CharSequence text, final boolean nullTerminated, final ByteBuffer target) {
		int p = target.position();
		for (int i = 0; i < text.length(); ++i) {
			target.putChar(p + i * 2, text.charAt(i));
		}
		if (nullTerminated) {
			target.putChar(p + text.length() * 2, (char) 0);
		}
		return memLengthUTF16(text, nullTerminated);
	}

	public static String memUTF16(final long address) {
		StringBuilder sb = new StringBuilder();
		for (long a = address; ; a += 2) {
			char c = (char) memGetShort(a);
			if (c == 0) {
				return sb.toString();
			}
			sb.append(c);
		}
	}

	public static String memUTF16(final long address, final int length) {
		StringBuilder sb = new StringBuilder(length);
		for (int i = 0; i < length; ++i) {
			sb.append((char) memGetShort(address + i * 2L));
		}
		return sb.toString();
	}

	public static String memUTF16(final ByteBuffer buffer, final int length) {
		StringBuilder sb = new StringBuilder(length);
		int p = buffer.position();
		for (int i = 0; i < length; ++i) {
			sb.append(buffer.getChar(p + i * 2));
		}
		return sb.toString();
	}

	public static int memLengthNT2(final ByteBuffer buffer) {
		int p = buffer.position();
		int i = 0;
		while (p + i + 1 < buffer.limit() && buffer.getChar(p + i) != 0) {
			i += 2;
		}
		return i;
	}

	public static java.nio.FloatBuffer memAllocFloat(final int count) {
		return memAlloc(count << 2).asFloatBuffer();
	}

	/** Buffers without their own address are plain memory, so there is nothing to free. */
	public static void memFree(final java.nio.FloatBuffer buffer) {
	}

	public static long memAddress0(final Buffer buffer) {
		if (buffer instanceof ByteBuffer b) {
			return memAddress0(b);
		}
		throw new UnsupportedOperationException("memAddress0 on " + buffer);
	}
}
