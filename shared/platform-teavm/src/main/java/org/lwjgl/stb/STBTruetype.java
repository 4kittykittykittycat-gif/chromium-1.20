package org.lwjgl.stb;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.system.MemoryUtil;

/** Fonts from .ttf files in resource packs. The work is done by TrueTypeFont. Fonts in the other format (.otf) can't be read: the game then uses its normal font. */
public class STBTruetype {
	public static boolean stbtt_InitFont(STBTTFontinfo info, ByteBuffer data) {
		try {
			byte[] all = new byte[data.remaining()];
			data.duplicate().get(all);
			info.font = new TrueTypeFont(all);
			return true;
		} catch (IllegalArgumentException | IndexOutOfBoundsException e) {
			return false;
		}
	}

	public static float stbtt_ScaleForPixelHeight(STBTTFontinfo info, float height) {
		return info.font.scale(height);
	}

	public static float stbtt_ScaleForMappingEmToPixels(STBTTFontinfo info, float pixels) {
		return info.font.scaleOfEm(pixels);
	}

	public static void stbtt_GetFontVMetrics(STBTTFontinfo info, IntBuffer ascent, IntBuffer descent, IntBuffer lineGap) {
		ascent.put(0, info.font.ascent);
		descent.put(0, info.font.descent);
		lineGap.put(0, info.font.lineGap);
	}

	public static int stbtt_FindGlyphIndex(STBTTFontinfo info, int codepoint) {
		return info.font.glyph(codepoint);
	}

	public static void stbtt_GetGlyphHMetrics(STBTTFontinfo info, int glyph, IntBuffer advance, IntBuffer bearing) {
		advance.put(0, info.font.advance(glyph));
		bearing.put(0, info.font.bearing(glyph));
	}

	public static void stbtt_GetGlyphBitmapBoxSubpixel(STBTTFontinfo info, int glyph, float scaleX, float scaleY, float shiftX, float shiftY,
			IntBuffer x0, IntBuffer y0, IntBuffer x1, IntBuffer y1) {
		int[] box = info.font.box(glyph, scaleX, scaleY, shiftX, shiftY);
		x0.put(0, box[0]);
		y0.put(0, box[1]);
		x1.put(0, box[2]);
		y1.put(0, box[3]);
	}

	public static void nstbtt_MakeGlyphBitmapSubpixel(long info, long output, int w, int h, int stride, float scaleX, float scaleY, float shiftX,
			float shiftY, int glyph) {
		byte[] picture = STBTTFontinfo.at(info).font.draw(glyph, w, h, scaleX, scaleY, shiftX, shiftY);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				MemoryUtil.memPutByte(output + (long) y * stride + x, picture[y * w + x]);
			}
		}
	}
}
