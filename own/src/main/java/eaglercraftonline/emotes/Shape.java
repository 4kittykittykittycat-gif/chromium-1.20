package eaglercraftonline.emotes;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/** Shapes without corners sticking out, as even as the screen can show them: every edge fades over one of its pixels. Corners go around clockwise. */
final class Shape {
	private static final float[] X = new float[32], Y = new float[32], OX = new float[32], OY = new float[32];
	private static int n;
	private static float pixel;
	private static BufferBuilder b;

	private Shape() {
	}

	static void begin() {
		pixel = (float) (1.0 / Minecraft.getInstance().mainWindow.getGuiScaleFactor());
		GlStateManager.disableTexture();
		GlStateManager.enableBlend();
		GlStateManager.disableAlphaTest();
		GlStateManager.disableDepthTest(); // a fill before this leaves it on
		GlStateManager.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
		GlStateManager.shadeModel(7425);
		b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		n = 0;
	}

	static void end() {
		Tessellator.getInstance().draw();
		GlStateManager.shadeModel(7424);
		GlStateManager.enableAlphaTest();
		GlStateManager.enableTexture();
		n = 0;
	}

	static void clear() {
		n = 0;
	}

	static void corner(float x, float y) {
		X[n] = x;
		Y[n++] = y;
	}

	/** Once all corners are there: which way each of them goes when the shape grows by one. */
	static void close() {
		for (int i = 0; i < n; ++i) {
			int p = (i + n - 1) % n, q = (i + 1) % n;
			float ax = Y[i] - Y[p], ay = X[p] - X[i], al = (float) Math.sqrt(ax * ax + ay * ay), bx = Y[q] - Y[i], by = X[i] - X[q], bl = (float) Math.sqrt(bx * bx + by * by);
			ax /= al;
			ay /= al;
			bx /= bl;
			by /= bl;
			float m = 1.0F + ax * bx + ay * by;
			OX[i] = (ax + bx) / m;
			OY[i] = (ay + by) / m;
		}
	}

	private static void at(int i, float out, int argb, int a) {
		b.pos(X[i] + OX[i] * out, Y[i] + OY[i] * out, 0.0D).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, a).endVertex();
	}

	/** All around, between two lines. */
	private static void around(float from, float to, int argb, int a, int c) {
		for (int i = 0; i < n; ++i) {
			int q = (i + 1) % n;
			at(i, from, argb, a);
			at(q, from, argb, a);
			at(q, to, argb, c);
			at(i, to, argb, c);
		}
	}

	static void fill(int argb) {
		int a = argb >>> 24;
		float h = pixel * 0.5F;
		for (int i = 1; i < n - 1; i += 2) { // the other way around: that is the front for the game
			at(0, -h, argb, a);
			at(Math.min(i + 2, n - 1), -h, argb, a);
			at(i + 1, -h, argb, a);
			at(i, -h, argb, a);
		}
		around(-h, h, argb, a, 0);
	}

	static void line(float wide, int argb) {
		int a = argb >>> 24;
		float h = wide * 0.5F, s = pixel * 0.5F;
		if (h < s) { // thinner than a pixel: fainter instead
			a = Math.round(a * h / s);
			h = s;
		}
		around(-h - s, -h + s, argb, 0, a);
		around(-h + s, h - s, argb, a, a);
		around(h - s, h + s, argb, a, 0);
	}

	/** A round one, as a shape of its own. */
	static void dot(float x, float y, float r, int argb) {
		clear();
		for (int i = 0; i < 20; ++i) corner(x + r * (float) Math.cos(i * Math.PI / 10.0), y + r * (float) Math.sin(i * Math.PI / 10.0));
		close();
		fill(argb);
	}

	/** Something between two colors. */
	static int mix(int a, int b, float w) {
		int r = 0;
		for (int s = 0; s < 32; s += 8) r |= Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * w) << s;
		return r;
	}

	static int fade(int argb, float w) {
		return argb & 0xFFFFFF | Math.round((argb >>> 24) * w) << 24;
	}
}
