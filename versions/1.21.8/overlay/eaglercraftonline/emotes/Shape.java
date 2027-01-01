package eaglercraftonline.emotes;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import eaglercraftonline.mods.Flat;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;

/**
 * Shapes without corners sticking out, as even as the screen can show them: every edge fades over one of its pixels. Corners go around
 * clockwise. Since 1.21.6 a screen only says what to draw: all shapes after one begin() are one thing for the game.
 */
final class Shape implements GuiElementRenderState {
	private static final float[] X = new float[32], Y = new float[32], OX = new float[32], OY = new float[32];
	private static int n;
	private static float pixel;
	/** They are used again in the next frame. More than these in one frame is never needed. */
	private static final Shape[] ALL = { new Shape(), new Shape(), new Shape(), new Shape() };
	private static double frame;
	private static int next;
	private static Shape now;

	private final Matrix3x2f pose = new Matrix3x2f();
	private ScreenRectangle screen = ScreenRectangle.empty();
	private float[] at = new float[4096];
	private int[] color = new int[2048];
	private int count;

	private Shape() {
	}

	static void begin() {
		if (frame != Emotes.now) next = 0;
		frame = Emotes.now;
		now = ALL[Math.min(next++, ALL.length - 1)];
		now.count = 0;
		now.pose.set(Flat.g.pose());
		int w = Flat.g.guiWidth(), h = Flat.g.guiHeight();
		if (now.screen.width() != w || now.screen.height() != h) now.screen = new ScreenRectangle(0, 0, w, h);
		Flat.g.guiRenderState.submitGuiElement(now);
		pixel = (float) (1.0 / Minecraft.getInstance().getWindow().getGuiScale());
		n = 0;
	}

	@Override
	public void buildVertices(VertexConsumer b, float z) {
		for (int i = 0; i < this.count; ++i) b.addVertexWith2DPose(this.pose, this.at[i * 2], this.at[i * 2 + 1], z).setColor(this.color[i]);
	}

	@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	@Override
	public ScreenRectangle scissorArea() {
		return null;
	}

	/** The whole screen, so everything said later comes on top of it. */
	@Override
	public ScreenRectangle bounds() {
		return this.screen;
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
		if (now.count == now.color.length) {
			now.color = Arrays.copyOf(now.color, now.count * 2);
			now.at = Arrays.copyOf(now.at, now.count * 4);
		}
		now.at[now.count * 2] = X[i] + OX[i] * out;
		now.at[now.count * 2 + 1] = Y[i] + OY[i] * out;
		now.color[now.count++] = a << 24 | argb & 0xFFFFFF;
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
