package com.mojang.blaze3d.font;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;

/**
 * Our own: letters from .ttf files. Since 1.20.5 the game uses FreeType, a native library. This one uses the same
 * reader as 1.20.4 (STBTruetype), but with FreeType's sizes, so texts are as wide as in the original.
 */
public class TrueTypeGlyphProvider implements GlyphProvider {
	/** All letters, signs and emoji. What comes after that is not in fonts for games. */
	private static final int LAST = 0x1FFFF;

	private final STBTTFontinfo font;
	private final float oversample;
	private final float scale;
	private final float shiftX;
	private final float shiftY;
	private final IntSet skip = new IntOpenHashSet();
	private boolean closed;

	public TrueTypeGlyphProvider(ByteBuffer file, float size, float oversample, float shiftX, float shiftY, String skip) throws IOException {
		this.font = STBTTFontinfo.malloc();
		if (!STBTruetype.stbtt_InitFont(this.font, file)) {
			this.font.free();
			throw new IOException("Font is not in TTF format");
		}
		this.oversample = oversample;
		this.scale = STBTruetype.stbtt_ScaleForMappingEmToPixels(this.font, Math.max(1, Math.round(size * oversample)));
		this.shiftX = shiftX * oversample;
		this.shiftY = shiftY * oversample;
		skip.codePoints().forEach(this.skip::add);
	}

	@Nullable
	@Override
	public UnbakedGlyph getGlyph(int letter) {
		if (this.closed) {
			throw new IllegalStateException("Provider already closed");
		}
		int glyph = this.skip.contains(letter) ? 0 : STBTruetype.stbtt_FindGlyphIndex(this.font, letter);
		if (glyph == 0) {
			return null;
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			IntBuffer a = stack.mallocInt(1), b = stack.mallocInt(1), c = stack.mallocInt(1), d = stack.mallocInt(1);
			STBTruetype.stbtt_GetGlyphHMetrics(this.font, glyph, a, b);
			float advance = Math.round(a.get(0) * this.scale) / this.oversample; // FreeType gives whole pixels
			STBTruetype.stbtt_GetGlyphBitmapBoxSubpixel(this.font, glyph, this.scale, this.scale, this.shiftX, this.shiftY, a, b, c, d);
			int width = c.get(0) - a.get(0), height = d.get(0) - b.get(0);
			if (width <= 0 || height <= 0) {
				return new EmptyGlyph(advance);
			}
			return new Letter(glyph, a.get(0), -b.get(0), width, height, advance);
		}
	}

	@Override
	public IntSet getSupportedGlyphs() {
		if (this.closed) {
			return IntSets.EMPTY_SET;
		}
		IntSet all = new IntOpenHashSet();
		for (int c = 1; c <= LAST; c++) {
			if (STBTruetype.stbtt_FindGlyphIndex(this.font, c) != 0) {
				all.add(c);
			}
		}
		all.removeAll(this.skip);
		return all;
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			this.font.free();
		}
	}

	private final class Letter implements UnbakedGlyph, GlyphBitmap {
		private final int glyph, left, top, width, height;
		private final float advance;

		Letter(int glyph, int left, int top, int width, int height, float advance) {
			this.glyph = glyph;
			this.left = left;
			this.top = top;
			this.width = width;
			this.height = height;
			this.advance = advance;
		}

		@Override
		public GlyphInfo info() {
			return GlyphInfo.simple(this.advance);
		}

		@Override
		public BakedGlyph bake(UnbakedGlyph.Stitcher place) {
			return place.stitch(this.info(), this);
		}

		@Override
		public int getPixelWidth() {
			return this.width;
		}

		@Override
		public int getPixelHeight() {
			return this.height;
		}

		@Override
		public float getOversample() {
			return TrueTypeGlyphProvider.this.oversample;
		}

		@Override
		public float getBearingLeft() {
			return this.left / TrueTypeGlyphProvider.this.oversample;
		}

		@Override
		public float getBearingTop() {
			return this.top / TrueTypeGlyphProvider.this.oversample;
		}

		@Override
		public void upload(int x, int y, GpuTexture texture) {
			TrueTypeGlyphProvider p = TrueTypeGlyphProvider.this;
			if (p.closed) {
				throw new IllegalStateException("Provider already closed");
			}
			try (NativeImage picture = new NativeImage(NativeImage.Format.LUMINANCE, this.width, this.height, false)) {
				picture.eoDrawLetter(p.font, this.glyph, p.scale, p.shiftX, p.shiftY);
				RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, picture, 0, 0, x, y, this.width, this.height, 0, 0);
			}
		}

		@Override
		public boolean isColored() {
			return false;
		}
	}
}
