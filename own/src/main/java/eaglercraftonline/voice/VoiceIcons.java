package eaglercraftonline.voice;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.fonts.IGlyphInfo;
import net.minecraft.client.gui.fonts.providers.IGlyphProvider;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.util.ResourceLocation;

/**
 * All pictures of the voice chat, pixel by pixel. They live only here: change a letter and the icon is another one everywhere.
 * The big ones are for the menus and the screen, the small ones are letters of the game's font, so they stand next to names like text.
 */
public final class VoiceIcons {
	// ---- 16 x 16. a: light, b: shade, c: blue ----
	private static final String MIC_BIG = ""
			+ "......aaaa......"
			+ ".....aaaaab....."
			+ ".....abbbab....."
			+ ".....aaaaab....."
			+ ".....abbbab....."
			+ ".....aaaaab....."
			+ "..a..abbbab..a.."
			+ "..a..aaaaab..a.."
			+ "..a..aaaabb..a.."
			+ "..aa..bbbb..aa.."
			+ "...aa......aa..."
			+ "....aaaaaaaa...."
			+ ".......aa......."
			+ ".......aa......."
			+ ".....aaaaaa....."
			+ "................";
	private static final String SPEAKER_BIG = ""
			+ "................"
			+ "......aa........"
			+ ".....aab...c...."
			+ "....aaab....c..."
			+ "aaaaaaab..c..c.."
			+ "aabaaaab...c.c.."
			+ "aabaaaab...c..c."
			+ "aabaaaab...c..c."
			+ "aabaaaab...c..c."
			+ "aabaaaab...c..c."
			+ "aabaaaab...c.c.."
			+ "aaaaaaab..c..c.."
			+ "....aaab....c..."
			+ ".....aab...c...."
			+ "......aa........"
			+ "................";
	private static final String SLIDERS_BIG = ""
			+ "................"
			+ "..aa...aa...aa.."
			+ "..aa...aa...aa.."
			+ "..aa...aa...aa.."
			+ "..aa..cccc..aa.."
			+ "..aa..cccc..aa.."
			+ ".cccc..aa...aa.."
			+ ".cccc..aa...aa.."
			+ "..aa...aa...aa.."
			+ "..aa...aa..cccc."
			+ "..aa...aa..cccc."
			+ "..aa...aa...aa.."
			+ "..aa...aa...aa.."
			+ "..aa...aa...aa.."
			+ "................"
			+ "................";
	private static final int LIGHT = 0xFFE8EAF0, SHADE = 0xFFA8ACB8, BLUE = 0xFF7ABEFF, SLASH = 0xFFFF5656, EDGE = 0xFF280808;

	// ---- 8 x 8, next to names. a: the color, b: darker, r: the white line through it ----
	private static final String MIC_SMALL = ""
			+ "..aaab.."
			+ "..aaab.."
			+ "..aaab.."
			+ "a.aaab.a"
			+ "a..ab..a"
			+ ".aaaaaa."
			+ "...aa..."
			+ "..aaaa..";
	private static final String MUTED_SMALL = ""
			+ "r.aaab.."
			+ ".r.aab.."
			+ "..r.ab.."
			+ "a..r.b.a"
			+ "a..a.r.a"
			+ ".aaaa.r."
			+ "...aa..r"
			+ "..aaaa..";
	private static final String SOUND_OFF_SMALL = ""
			+ "r..a...."
			+ ".r.a..a."
			+ "a.r.a..a"
			+ "aa.r.a.a"
			+ "aaa.r..a"
			+ "..aa.ra."
			+ "...a..r."
			+ ".......r";
	private static final int GREEN = 0xFF5CE66E, GREEN_DARK = 0xFF2EA046, RED = 0xFFFF5656, RED_DARK = 0xFFB0282C, WHITE = 0xFFFFFFFF;

	/** The big ones, for draw(). */
	public static final int MIC = 0, MUTED = 1, SPEAKER = 2, SOUND_OFF = 3, SLIDERS = 4;
	/** The small ones, as letters. ChromiumTag takes them out of what other people write. */
	public static final char MIC_ON_LETTER = '\uEBC3', MUTED_LETTER = '\uEBC4', SOUND_OFF_LETTER = '\uEBC5';

	private static ResourceLocation picture;

	private VoiceIcons() {
	}

	private static NativeImage paint(int width, int height) {
		NativeImage i = new NativeImage(width, height, false);
		for (int y = 0; y < height; ++y) for (int x = 0; x < width; ++x) i.setPixelRGBA(x, y, 0);
		return i;
	}

	/** argb, as everywhere else in the game; its pictures have red and blue the other way round. */
	private static void dot(NativeImage i, int x, int y, int argb) {
		i.setPixelRGBA(x, y, argb & 0xFF00FF00 | argb >> 16 & 255 | (argb & 255) << 16);
	}

	private static void put(NativeImage i, String icon, int size, int left, int a, int b, int c) {
		for (int k = 0; k < icon.length(); ++k) {
			char p = icon.charAt(k);
			if (p != '.') dot(i, left + k % size, k / size, p == 'a' ? a : p == 'b' ? b : c);
		}
	}

	/** The red line through a big one. */
	private static void slash(NativeImage i, int left) {
		for (int k = 2; k < 15; ++k) {
			dot(i, left + k - 1, k, EDGE);
			dot(i, left + k, k, SLASH);
			dot(i, left + k + 1, k, SLASH);
			if (k < 14) dot(i, left + k + 2, k, EDGE);
		}
	}

	/** One of the big ones, 16 by 16. */
	public static void draw(int icon, int x, int y) {
		draw(icon, x, y, 1.0F);
	}

	public static void draw(int icon, int x, int y, float alpha) {
		Minecraft mc = Minecraft.getInstance();
		if (picture == null) {
			NativeImage i = paint(128, 16);
			String[] l = { MIC_BIG, MIC_BIG, SPEAKER_BIG, SPEAKER_BIG, SLIDERS_BIG };
			for (int k = 0; k < l.length; ++k) put(i, l[k], 16, k * 16, LIGHT, SHADE, BLUE);
			slash(i, MUTED * 16);
			slash(i, SOUND_OFF * 16);
			ResourceLocation p = new ResourceLocation("eagler", "voice/icons");
			mc.getTextureManager().loadTexture(p, new DynamicTexture(i));
			picture = p;
		}
		mc.getTextureManager().bindTexture(picture);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, alpha);
		AbstractGui.blit(x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	// ---- the letters ----

	private static Letters letters;

	/** For the game's font, whatever resource pack is on. */
	public static IGlyphProvider letters() {
		if (letters == null) letters = new Letters();
		return letters;
	}

	private static final class Letters implements IGlyphProvider {
		private final Letter[] all = { new Letter(MIC_SMALL, 3, GREEN, GREEN_DARK), new Letter(MUTED_SMALL, 3, RED, RED_DARK), new Letter(SOUND_OFF_SMALL, 1, RED, RED_DARK) };

		@Override
		public IGlyphInfo func_212248_a(char c) {
			return c < MIC_ON_LETTER || c > SOUND_OFF_LETTER ? null : this.all[c - MIC_ON_LETTER];
		}
	}

	private static final class Letter implements IGlyphInfo {
		private final NativeImage picture;
		private final int width;

		/** gap: the room in front of it. */
		private Letter(String icon, int gap, int color, int dark) {
			this.width = gap + 8;
			this.picture = paint(this.width, 8);
			put(this.picture, icon, 8, gap, color, dark, WHITE);
		}

		@Override
		public int getWidth() {
			return this.width;
		}

		@Override
		public int getHeight() {
			return 8;
		}

		@Override
		public void uploadGlyph(int x, int y) {
			this.picture.uploadTextureSub(0, x, y, 0, 0, this.width, 8, false);
		}

		@Override
		public boolean isColored() {
			return true;
		}

		@Override
		public float getOversample() {
			return 1.0F;
		}

		@Override
		public float getAdvance() {
			return this.width + 1;
		}
	}
}
