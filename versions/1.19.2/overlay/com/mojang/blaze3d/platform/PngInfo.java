package com.mojang.blaze3d.platform;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Supplier;

/** Same name and fields as the game's class, written new: the size of a PNG is in its first 24 bytes. */
public class PngInfo {
	public final int width;
	public final int height;

	public PngInfo(String name, InputStream in) throws IOException {
		this(() -> name, in);
	}

	public PngInfo(Supplier<String> name, InputStream in) throws IOException {
		DataInputStream d = new DataInputStream(in);
		if (d.readLong() != 0x89504E470D0A1A0AL) {
			throw new IOException("Could not read info from the PNG file " + name.get() + ": it is not a PNG");
		}

		d.readInt(); // length of the header
		if (d.readInt() != 0x49484452) {
			throw new IOException("Could not read info from the PNG file " + name.get() + ": no header");
		}

		this.width = d.readInt();
		this.height = d.readInt();
	}
}
