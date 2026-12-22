package eaglercraftonline;

/** Plain SHA-256 (FIPS 180-4), because the browser build has no MessageDigest for it in the server worker. */
final class Sha256 {
	private static final int[] H0 = {
			0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19 };
	private static final int[] K = {
			0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
			0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
			0xe49b69c1, 0xefbe4786, 0xfc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
			0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x6ca6351, 0x14292967,
			0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
			0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
			0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
			0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2 };

	private Sha256() {
	}

	static byte[] of(byte[] a, byte[] b) {
		int len = a.length + b.length;
		byte[] m = new byte[(len + 72) / 64 * 64];
		System.arraycopy(a, 0, m, 0, a.length);
		System.arraycopy(b, 0, m, a.length, b.length);
		m[len] = (byte) 0x80;
		long bits = (long) len * 8;
		for (int i = 0; i < 8; ++i) m[m.length - 1 - i] = (byte) (bits >>> (8 * i));
		int[] h = H0.clone(), w = new int[64];
		for (int at = 0; at < m.length; at += 64) {
			for (int i = 0; i < 16; ++i) {
				int o = at + i * 4;
				w[i] = (m[o] & 255) << 24 | (m[o + 1] & 255) << 16 | (m[o + 2] & 255) << 8 | m[o + 3] & 255;
			}
			for (int i = 16; i < 64; ++i) {
				int x = w[i - 15], y = w[i - 2];
				w[i] = w[i - 16] + (r(x, 7) ^ r(x, 18) ^ x >>> 3) + w[i - 7] + (r(y, 17) ^ r(y, 19) ^ y >>> 10);
			}
			int A = h[0], B = h[1], C = h[2], D = h[3], E = h[4], F = h[5], G = h[6], H = h[7];
			for (int i = 0; i < 64; ++i) {
				int t1 = H + (r(E, 6) ^ r(E, 11) ^ r(E, 25)) + (E & F ^ ~E & G) + K[i] + w[i];
				int t2 = (r(A, 2) ^ r(A, 13) ^ r(A, 22)) + (A & B ^ A & C ^ B & C);
				H = G;
				G = F;
				F = E;
				E = D + t1;
				D = C;
				C = B;
				B = A;
				A = t1 + t2;
			}
			h[0] += A;
			h[1] += B;
			h[2] += C;
			h[3] += D;
			h[4] += E;
			h[5] += F;
			h[6] += G;
			h[7] += H;
		}
		byte[] out = new byte[32];
		for (int i = 0; i < 32; ++i) out[i] = (byte) (h[i >> 2] >>> (24 - (i & 3) * 8));
		return out;
	}

	private static int r(int x, int n) {
		return x >>> n | x << 32 - n;
	}
}
