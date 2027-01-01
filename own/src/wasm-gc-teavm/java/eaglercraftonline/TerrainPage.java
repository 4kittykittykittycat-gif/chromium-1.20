package eaglercraftonline;

import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.internal.buffer.IntBuffer;
import net.lax1dude.eaglercraft.internal.buffer.WASMGCBufferAllocator;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.typedarrays.Uint8Array;

/** The page's side of Terrain (chromium-terrain.js). */
final class TerrainPage {
	private TerrainPage() {
	}

	@JSBody(params = {}, script = "if (!window.__eoTerrain || window.__eoNoTerrain) return false; var l = document.getElementsByTagName('canvas'), g = null; for (var i = 0; i < l.length && !g; i++) { try { g = l[i].getContext('webgl2'); } catch (e) { } } return !!(g && __eoTerrain.start(g, true));")
	static native boolean start();

	@JSBody(params = {}, script = "return __eoTerrain.broken() !== '';")
	static native boolean isBroken();

	@JSBody(params = {}, script = "return __eoTerrain.broken();")
	static native String broken();

	@JSBody(params = { "a" }, script = "__eoTerrain.tables(a);")
	private static native void tables(Uint8Array a);

	@JSBody(params = { "x", "y", "z", "flags", "a" }, script = "__eoTerrain.section(x, y, z, flags, a);")
	private static native void section(int x, int y, int z, int flags, Uint8Array a);

	static void tables(ByteBuffer b) {
		tables(WASMGCBufferAllocator.getUnsignedByteBufferView(b));
	}

	static void section(int x, int y, int z, int flags, ByteBuffer b) {
		section(x, y, z, flags, WASMGCBufferAllocator.getUnsignedByteBufferView(b));
	}

	@JSBody(params = {}, script = "__eoTerrain.tables(new Uint8Array([10]));")
	static native void forgetAll();

	@JSBody(params = { "x", "y", "z" }, script = "__eoTerrain.forget(x, y, z);")
	static native void forget(int x, int y, int z);

	@JSBody(params = {}, script = "return __eoTerrain.waiting();")
	static native int waiting();

	@JSBody(params = { "slot", "x", "y", "z" }, script = "__eoTerrain.place(slot, x, y, z);")
	static native void place(int slot, int x, int y, int z);

	@JSBody(params = { "slot" }, script = "__eoTerrain.clear(slot);")
	static native void clear(int slot);

	@JSBody(params = { "slot", "x", "y", "z" }, script = "__eoTerrain.build(slot, x, y, z);")
	static native void build(int slot, double x, double y, double z);

	@JSBody(params = { "slot", "x", "y", "z" }, script = "__eoTerrain.resort(slot, x, y, z);")
	static native void resort(int slot, double x, double y, double z);

	@JSBody(params = { "into" }, script = "return __eoTerrain.next(into);")
	private static native boolean next(Int32Array into);

	/** The next finished section: slot, status, which sides see each other (2), 1 if only sorted again, bytes of each layer (6). */
	static boolean next(IntBuffer into) {
		return next(WASMGCBufferAllocator.getIntBufferView(into));
	}

	@JSBody(params = {}, script = "return __eoTerrain.asks().length;")
	static native int asks();

	@JSBody(params = { "i" }, script = "return __eoTerrain.asks()[i];")
	static native int ask(int i);

	/** One layer of the finished section into the array buffer that is bound. */
	@JSBody(params = { "layer" }, script = "__eoTerrain.part(layer);")
	static native void part(int layer);

	@JSBody(params = {}, script = "return !!__eoTerrain.check;")
	static native boolean checking();

	@JSBody(params = { "slot", "layer", "a" }, script = "__eoTerrain.ownPart(slot, layer, a);")
	private static native void ownPart(int slot, int layer, Uint8Array a);

	static void ownPart(int slot, int layer, ByteBuffer b) {
		ownPart(slot, layer, WASMGCBufferAllocator.getUnsignedByteBufferView(b));
	}

	@JSBody(params = { "slot" }, script = "__eoTerrain.ownDone(slot);")
	static native void ownDone(int slot);

	@JSBody(params = {}, script = "return __eoTerrain.stats();")
	static native String stats();
}
