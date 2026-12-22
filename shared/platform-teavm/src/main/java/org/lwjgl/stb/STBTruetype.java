package org.lwjgl.stb;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/**
 * Truetype fonts only come from resource packs: the game has none of its own. Loading one fails here, and the
 * game then logs it and uses its normal font.
 */
public class STBTruetype {
	public static boolean stbtt_InitFont(STBTTFontinfo info, ByteBuffer data) {
		return false;
	}

	public static float stbtt_ScaleForPixelHeight(STBTTFontinfo info, float height) {
		return 1.0F;
	}

	public static void stbtt_GetFontVMetrics(STBTTFontinfo info, IntBuffer ascent, IntBuffer descent, IntBuffer lineGap) {
	}

	public static int stbtt_FindGlyphIndex(STBTTFontinfo info, int codepoint) {
		return 0;
	}

	public static void stbtt_GetGlyphHMetrics(STBTTFontinfo info, int glyph, IntBuffer advance, IntBuffer bearing) {
	}

	public static void stbtt_GetGlyphBitmapBoxSubpixel(STBTTFontinfo info, int glyph, float scaleX, float scaleY, float shiftX, float shiftY,
			IntBuffer x0, IntBuffer y0, IntBuffer x1, IntBuffer y1) {
	}

	public static void nstbtt_MakeGlyphBitmapSubpixel(long info, long output, int w, int h, int stride, float scaleX, float scaleY, float shiftX,
			float shiftY, int glyph) {
	}
}
