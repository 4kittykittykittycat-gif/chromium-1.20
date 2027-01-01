package org.lwjgl.opengl;

import java.nio.FloatBuffer;

import net.lax1dude.eaglercraft.v1_8.internal.webgl2.FixedFunction;
import net.lax1dude.eaglercraft.v1_8.internal.webgl2.GLCore;

public class GL11 extends GLCore {

	// Everything below is only called by 1.16.5 and older. See FixedFunction.

	private static FixedFunction old() {
		return FixedFunction.IT;
	}

	public static void glMatrixMode(int mode) {
		old().matrixMode(mode);
	}

	public static void glLoadIdentity() {
		old().loadIdentity();
	}

	public static void glPushMatrix() {
		old().push();
	}

	public static void glPopMatrix() {
		old().pop();
	}

	public static void glMultMatrixf(FloatBuffer m) {
		old().multiply(m);
	}

	public static void glTranslatef(float x, float y, float z) {
		old().translate(x, y, z);
	}

	public static void glTranslated(double x, double y, double z) {
		old().translate((float) x, (float) y, (float) z);
	}

	public static void glScalef(float x, float y, float z) {
		old().scale(x, y, z);
	}

	public static void glScaled(double x, double y, double z) {
		old().scale((float) x, (float) y, (float) z);
	}

	public static void glRotatef(float angle, float x, float y, float z) {
		old().rotate(angle, x, y, z);
	}

	public static void glOrtho(double l, double r, double b, double t, double n, double f) {
		old().ortho(l, r, b, t, n, f);
	}

	public static void glGetFloatv(int name, FloatBuffer out) {
		old().getFloats(name, out);
	}

	public static void glEnableClientState(int name) {
		old().clientState(name, true);
	}

	public static void glDisableClientState(int name) {
		old().clientState(name, false);
	}

	public static void glVertexPointer(int size, int type, int stride, long pointer) {
		old().pointer(32884, size, type, stride, pointer);
	}

	public static void glColorPointer(int size, int type, int stride, long pointer) {
		old().pointer(32886, size, type, stride, pointer);
	}

	public static void glTexCoordPointer(int size, int type, int stride, long pointer) {
		old().pointer(32888, size, type, stride, pointer);
	}

	public static void glNormalPointer(int type, int stride, long pointer) {
		old().pointer(32885, 3, type, stride, pointer);
	}

	public static void glDrawArrays(int mode, int first, int count) {
		if (mode < 0) {
			old().lend(); // no such shape: eaglercraftonline.Terrain draws what follows itself
			return;
		}
		old().draw(mode, first, count);
	}

	public static void glColor4f(float r, float g, float b, float a) {
		old().color(r, g, b, a);
	}

	public static void glNormal3f(float x, float y, float z) {
		old().normal(x, y, z);
	}

	public static void glAlphaFunc(int func, float ref) {
		old().alphaFunc(func, ref);
	}

	/** Flat or smooth: the game only draws surfaces with one color, or wants it smooth. */
	public static void glShadeModel(int mode) {
	}

	public static void glFogf(int name, float value) {
		old().fog(name, value);
	}

	public static void glFogi(int name, int value) {
		old().fog(name, value);
	}

	public static void glFogfv(int name, float[] value) {
		old().fogColor(name, value);
	}

	public static void glLightfv(int light, int name, FloatBuffer value) {
		old().light(light, name, value);
	}

	public static void glLightModelfv(int name, FloatBuffer value) {
		old().lightModel(name, value);
	}

	/** Always the color for both kinds of light, which is what the game sets. */
	public static void glColorMaterial(int face, int mode) {
	}

	public static void glTexEnvi(int target, int name, int value) {
		old().texEnv(target, name, value);
	}

	/** Always "from the eye", which is what the game sets. */
	public static void glTexGeni(int coordinate, int name, int value) {
	}

	public static void glTexGenfv(int coordinate, int name, FloatBuffer value) {
		old().texGenPlane(coordinate, name, value);
	}

	public static void glPushAttrib(int mask) {
		old().pushAttrib(mask);
	}

	public static void glPopAttrib() {
		old().popAttrib();
	}

	/** Changes colors on the way of a picture. Only used to set the usual values. */
	public static void glPixelTransferf(int name, float value) {
	}

	public static void glLineWidth(float width) {
		old().lineWidth(width);
	}
}
