package org.lwjgl.stb;

import java.util.Arrays;

/** Reads a .ttf file and draws its letters: outlines, letters made of other letters, and the tables that say which letter is where. */
final class TrueTypeFont {
	private final byte[] d;
	private final int glyf, loca, hmtx, cmap, longMetrics, glyphs, unitsPerEm;
	private final boolean longLoca;
	final int ascent, descent, lineGap;
	private float[] cover = new float[0];

	TrueTypeFont(byte[] data) {
		this.d = data;
		int start = u32(0) == 0x74746366 ? u32(12) : 0; // a collection: take the first font
		int kind = u32(start);
		if (kind != 0x00010000 && kind != 0x74727565) {
			throw new IllegalArgumentException("not a TrueType font");
		}
		int head = 0, hhea = 0, maxp = 0, g = 0, l = 0, hm = 0, cm = 0;
		for (int i = 0, n = u16(start + 4); i < n; i++) {
			int e = start + 12 + i * 16, at = u32(e + 8);
			switch (u32(e)) {
				case 0x68656164 -> head = at;
				case 0x68686561 -> hhea = at;
				case 0x6d617870 -> maxp = at;
				case 0x676c7966 -> g = at;
				case 0x6c6f6361 -> l = at;
				case 0x686d7478 -> hm = at;
				case 0x636d6170 -> cm = at;
				default -> {
				}
			}
		}
		if (head == 0 || hhea == 0 || maxp == 0 || g == 0 || l == 0 || hm == 0 || cm == 0) {
			throw new IllegalArgumentException("a table is missing");
		}
		this.glyf = g;
		this.loca = l;
		this.hmtx = hm;
		this.unitsPerEm = u16(head + 18);
		this.longLoca = u16(head + 50) != 0;
		this.ascent = s16(hhea + 4);
		this.descent = s16(hhea + 6);
		this.lineGap = s16(hhea + 8);
		this.longMetrics = Math.max(1, u16(hhea + 34));
		this.glyphs = u16(maxp + 4);
		int best = 0, score = -1;
		for (int i = 0, n = u16(cm + 2); i < n; i++) {
			int platform = u16(cm + 4 + i * 8), encoding = u16(cm + 6 + i * 8), at = cm + u32(cm + 8 + i * 8), format = u16(at);
			boolean unicode = platform == 0 && encoding != 5 || platform == 3 && (encoding == 1 || encoding == 10);
			int s = !unicode ? 0 : format == 12 ? 3 : format == 4 ? 2 : format == 6 || format == 0 ? 1 : -1;
			if (s > score) {
				score = s;
				best = at;
			}
		}
		if (best == 0) {
			throw new IllegalArgumentException("no list of letters");
		}
		this.cmap = best;
	}

	private int u8(int p) {
		return this.d[p] & 255;
	}

	private int u16(int p) {
		return (this.d[p] & 255) << 8 | this.d[p + 1] & 255;
	}

	private int s16(int p) {
		return (short) this.u16(p);
	}

	private int u32(int p) {
		return this.u16(p) << 16 | this.u16(p + 2);
	}

	float scale(float height) {
		return height / (this.ascent - this.descent);
	}

	/** As FreeType measures it: the size is that of the square a letter is designed in. */
	float scaleOfEm(float size) {
		return size / this.unitsPerEm;
	}

	int glyph(int c) {
		int t = this.cmap;
		switch (this.u16(t)) {
			case 0:
				return c < 256 ? this.u8(t + 6 + c) : 0;
			case 6: {
				int i = c - this.u16(t + 6);
				return i >= 0 && i < this.u16(t + 8) ? this.u16(t + 10 + i * 2) : 0;
			}
			case 4: {
				if (c > 0xFFFF) {
					return 0;
				}
				int two = this.u16(t + 6), lo = 0, hi = two / 2 - 1;
				while (lo < hi) { // the first range that ends at c or later
					int mid = lo + hi >>> 1;
					if (this.u16(t + 14 + mid * 2) < c) {
						lo = mid + 1;
					} else {
						hi = mid;
					}
				}
				int end = t + 14 + lo * 2, start = this.u16(end + two + 2);
				if (c < start || c > this.u16(end)) {
					return 0;
				}
				int delta = this.u16(end + 2 * two + 2), at = end + 3 * two + 2, offset = this.u16(at);
				if (offset == 0) {
					return c + delta & 0xFFFF;
				}
				int g = this.u16(at + offset + (c - start) * 2);
				return g == 0 ? 0 : g + delta & 0xFFFF;
			}
			case 12: {
				int lo = 0, hi = this.u32(t + 12) - 1;
				while (lo <= hi) {
					int mid = lo + hi >>> 1, e = t + 16 + mid * 12;
					if (c < this.u32(e)) {
						hi = mid - 1;
					} else if (c > this.u32(e + 4)) {
						lo = mid + 1;
					} else {
						return this.u32(e + 8) + c - this.u32(e);
					}
				}
				return 0;
			}
			default:
				return 0;
		}
	}

	int advance(int g) {
		return this.u16(this.hmtx + Math.min(g, this.longMetrics - 1) * 4);
	}

	int bearing(int g) {
		return g < this.longMetrics ? this.s16(this.hmtx + g * 4 + 2) : this.s16(this.hmtx + this.longMetrics * 4 + (g - this.longMetrics) * 2);
	}

	/** Where the outline starts, or -1 for letters without one, like the space. */
	private int outline(int g) {
		if (g < 0 || g >= this.glyphs) {
			return -1;
		}
		int a = this.longLoca ? this.u32(this.loca + g * 4) : this.u16(this.loca + g * 2) * 2;
		int b = this.longLoca ? this.u32(this.loca + g * 4 + 4) : this.u16(this.loca + g * 2 + 2) * 2;
		return a == b ? -1 : this.glyf + a;
	}

	/** left, top, right, bottom in pixels, y down. All 0 when there is nothing to draw. */
	int[] box(int g, float sx, float sy, float shiftX, float shiftY) {
		int p = this.outline(g);
		if (p < 0) {
			return new int[4];
		}
		return new int[] { floor(this.s16(p + 2) * sx + shiftX), floor(-this.s16(p + 8) * sy + shiftY), ceil(this.s16(p + 6) * sx + shiftX), ceil(-this.s16(p + 4) * sy + shiftY) };
	}

	private static int floor(float v) {
		return (int) Math.floor(v);
	}

	private static int ceil(float v) {
		return (int) Math.ceil(v);
	}

	/** How much of every pixel the letter covers, 0 to 255, row by row. */
	byte[] draw(int g, int w, int h, float sx, float sy, float shiftX, float shiftY) {
		int[] box = this.box(g, sx, sy, shiftX, shiftY);
		int size = (w + 1) * h + 2;
		if (this.cover.length < size) {
			this.cover = new float[size];
		} else {
			Arrays.fill(this.cover, 0, size, 0.0F);
		}
		this.add(g, sx, 0, 0, -sy, shiftX - box[0], shiftY - box[1], w, h, 0);
		byte[] out = new byte[w * h];
		for (int y = 0; y < h; y++) {
			float sum = 0.0F;
			for (int x = 0; x < w; x++) {
				sum += this.cover[y * (w + 1) + x];
				out[y * w + x] = (byte) (int) (Math.min(Math.abs(sum), 1.0F) * 255.0F + 0.5F);
			}
		}
		return out;
	}

	/** Adds a letter, moved and stretched: x' = a x + c y + e, y' = b x + dd y + f. */
	private void add(int g, float a, float b, float c, float dd, float e, float f, int w, int h, int depth) {
		int p = this.outline(g);
		if (p < 0 || depth > 8) {
			return;
		}
		int contours = this.s16(p);
		p += 10;
		if (contours < 0) { // made of other letters
			int flags;
			do {
				flags = this.u16(p);
				int part = this.u16(p + 2);
				p += 4;
				float dx = 0, dy = 0;
				boolean words = (flags & 1) != 0, offsets = (flags & 2) != 0;
				if (offsets) {
					dx = words ? this.s16(p) : this.d[p];
					dy = words ? this.s16(p + 2) : this.d[p + 1];
				}
				p += words ? 4 : 2;
				float m0 = 1, m1 = 0, m2 = 0, m3 = 1;
				if ((flags & 8) != 0) {
					m0 = m3 = this.s16(p) / 16384.0F;
					p += 2;
				} else if ((flags & 0x40) != 0) {
					m0 = this.s16(p) / 16384.0F;
					m3 = this.s16(p + 2) / 16384.0F;
					p += 4;
				} else if ((flags & 0x80) != 0) {
					m0 = this.s16(p) / 16384.0F;
					m1 = this.s16(p + 2) / 16384.0F;
					m2 = this.s16(p + 4) / 16384.0F;
					m3 = this.s16(p + 6) / 16384.0F;
					p += 8;
				}
				this.add(part, a * m0 + c * m1, b * m0 + dd * m1, a * m2 + c * m3, b * m2 + dd * m3, a * dx + c * dy + e, b * dx + dd * dy + f, w, h, depth + 1);
			} while ((flags & 0x20) != 0);
			return;
		}
		if (contours == 0) {
			return;
		}
		int ends = p, n = this.u16(p + contours * 2 - 2) + 1;
		p += contours * 2;
		p += 2 + this.u16(p); // skip the hints
		byte[] flags = new byte[n];
		for (int i = 0; i < n;) {
			byte v = this.d[p++];
			flags[i++] = v;
			if ((v & 8) != 0) {
				for (int k = this.u8(p++); k > 0 && i < n; k--) {
					flags[i++] = v;
				}
			}
		}
		float[] xs = new float[n], ys = new float[n];
		int v = 0;
		for (int i = 0; i < n; i++) {
			if ((flags[i] & 2) != 0) {
				v += (flags[i] & 16) != 0 ? this.u8(p) : -this.u8(p);
				p++;
			} else if ((flags[i] & 16) == 0) {
				v += this.s16(p);
				p += 2;
			}
			xs[i] = v;
		}
		v = 0;
		for (int i = 0; i < n; i++) {
			if ((flags[i] & 4) != 0) {
				v += (flags[i] & 32) != 0 ? this.u8(p) : -this.u8(p);
				p++;
			} else if ((flags[i] & 32) == 0) {
				v += this.s16(p);
				p += 2;
			}
			ys[i] = v;
		}
		for (int i = 0; i < n; i++) {
			float x = a * xs[i] + c * ys[i] + e;
			ys[i] = b * xs[i] + dd * ys[i] + f;
			xs[i] = x;
		}
		for (int k = 0, from = 0; k < contours; k++) {
			int to = this.u16(ends + k * 2), count = to - from + 1;
			if (count >= 2) {
				this.contour(xs, ys, flags, from, count, w, h);
			}
			from = to + 1;
		}
	}

	private void contour(float[] xs, float[] ys, byte[] flags, int from, int n, int w, int h) {
		int first = -1;
		for (int i = 0; i < n && first < 0; i++) {
			if ((flags[from + i] & 1) != 0) {
				first = i;
			}
		}
		float x0, y0;
		if (first >= 0) {
			x0 = xs[from + first];
			y0 = ys[from + first];
		} else { // only bends: start in the middle of two
			first = 0;
			x0 = (xs[from] + xs[from + n - 1]) / 2;
			y0 = (ys[from] + ys[from + n - 1]) / 2;
			first = -1;
		}
		float px = x0, py = y0, cx = 0, cy = 0;
		boolean bend = false;
		for (int i = 1; i <= n; i++) {
			int q = from + (first + i + n) % n;
			boolean on = (flags[q] & 1) != 0;
			float x = xs[q], y = ys[q];
			if (on) {
				if (bend) {
					this.curve(px, py, cx, cy, x, y, w, h);
				} else {
					this.line(px, py, x, y, w, h);
				}
				px = x;
				py = y;
				bend = false;
			} else {
				if (bend) {
					float mx = (cx + x) / 2, my = (cy + y) / 2;
					this.curve(px, py, cx, cy, mx, my, w, h);
					px = mx;
					py = my;
				}
				cx = x;
				cy = y;
				bend = true;
			}
		}
		if (bend) {
			this.curve(px, py, cx, cy, x0, y0, w, h);
		} else {
			this.line(px, py, x0, y0, w, h);
		}
	}

	private void curve(float x0, float y0, float cx, float cy, float x1, float y1, int w, int h) {
		float far = Math.abs(x0 - 2 * cx + x1) + Math.abs(y0 - 2 * cy + y1);
		int steps = Math.min(32, 1 + (int) Math.sqrt(far * 4.0F));
		float px = x0, py = y0;
		for (int i = 1; i <= steps; i++) {
			float t = (float) i / steps, s = 1 - t, x = s * s * x0 + 2 * s * t * cx + t * t * x1, y = s * s * y0 + 2 * s * t * cy + t * t * y1;
			this.line(px, py, x, y, w, h);
			px = x;
			py = y;
		}
	}

	/** Every line changes how much is covered to the right of it. Summing a row up afterwards gives the filled letter. */
	private void line(float x0, float y0, float x1, float y1, int w, int h) {
		if (y0 == y1) {
			return;
		}
		float sign = 1.0F;
		if (y0 > y1) {
			float t = x0;
			x0 = x1;
			x1 = t;
			t = y0;
			y0 = y1;
			y1 = t;
			sign = -1.0F;
		}
		float slope = (x1 - x0) / (y1 - y0), x = x0;
		if (y0 < 0) {
			x -= y0 * slope;
		}
		float[] c = this.cover;
		for (int y = Math.max(0, (int) y0), last = Math.min(h, ceil(y1)); y < last; y++) {
			int row = y * (w + 1);
			float dy = Math.min(y + 1, y1) - Math.max(y, y0), next = x + slope * dy, part = sign * dy;
			float a = Math.min(Math.max(Math.min(x, next), 0), w), b = Math.min(Math.max(Math.max(x, next), 0), w);
			int ia = (int) a, ib = ceil(b);
			if (ib <= ia + 1) {
				float mid = (a + b) / 2 - ia;
				c[row + ia] += part * (1 - mid);
				if (ia + 1 <= w) {
					c[row + ia + 1] += part * mid;
				}
			} else {
				float s = 1 / (b - a), f0 = 1 - (a - ia), a0 = 0.5F * s * f0 * f0, f1 = b - ib + 1, am = 0.5F * s * f1 * f1;
				c[row + ia] += part * a0;
				if (ib == ia + 2) {
					c[row + ia + 1] += part * (1 - a0 - am);
				} else {
					float a1 = s * (1.5F - (a - ia));
					c[row + ia + 1] += part * (a1 - a0);
					for (int i = ia + 2; i < ib - 1; i++) {
						c[row + i] += part * s;
					}
					float a2 = a1 + (ib - ia - 3) * s;
					c[row + ib - 1] += part * (1 - a2 - am);
				}
				c[row + ib] += part * am;
			}
			x = next;
		}
	}
}
