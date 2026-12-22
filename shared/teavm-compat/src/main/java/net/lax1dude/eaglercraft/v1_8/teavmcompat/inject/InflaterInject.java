package net.lax1dude.eaglercraft.v1_8.teavmcompat.inject;

import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;

/** Inflater methods for buffers. The game reads every compressed packet from a server with them. */
public abstract class InflaterInject {

	public abstract void setInput(byte[] data, int offset, int length);

	public abstract int inflate(byte[] data, int offset, int length) throws DataFormatException;

	public void setInput(ByteBuffer in) {
		byte[] data = new byte[in.remaining()];
		in.get(data);
		this.setInput(data, 0, data.length);
	}

	public int inflate(ByteBuffer out) throws DataFormatException {
		byte[] data = new byte[out.remaining()];
		int n = this.inflate(data, 0, data.length);
		out.put(data, 0, n);
		return n;
	}
}
