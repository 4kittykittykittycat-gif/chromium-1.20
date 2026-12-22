import java.util.*; import java.util.function.*; import java.util.stream.*;
/** Hundreds of Java rules. Compiled for the browser, it must print the same as in Java (except texts of exceptions). */
public class SemanticsCheck {
	static StringBuilder s = new StringBuilder();
	static void p(String n, Supplier<Object> f) { Object r; try { r = f.get(); } catch (Throwable t) { r = t.getClass().getSimpleName() + ":" + t.getMessage(); } System.out.println(n + " = " + r); }
	static double two(int e) { return Double.longBitsToDouble((long) (1023 + e) << 52); }
	interface F { double a(double x); }
	static int zero() { return s.length(); }
	public static void main(String[] a) {
		double[] ds = {0, -0.0, 1, -1, 0.5, -0.5, 1.5, 2.5, -2.5, 1e10, -1e10, 3e9, 1e19, -1e19, 1e300, 1e-300, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.MIN_VALUE, Double.MAX_VALUE, 0.49999999999999994, 4503599627370497.5, 123456.789, 1e7, 1e-3, 9.999e-4, 1.0E23, 2.2250738585072014E-308};
		for (double d : ds) {
			p("ieee " + d, () -> Math.IEEEremainder(d, 3) + " " + Math.IEEEremainder(d, -0.7) + " " + (d % 1e-7) + " " + (float) d % 24000f + " " + d % 360.0);
			p("cast " + d, () -> (int) d + " " + (long) d + " " + (float) d + " " + (short) d + " " + (byte) d + " " + (int) (char) d);
			p("round " + d, () -> Math.round(d) + " " + Math.rint(d) + " " + Math.floor(d) + " " + Math.ceil(d) + " " + Math.round((float) d) + " " + Math.signum(d) + " " + Math.abs(d));
			p("bits " + d, () -> Double.doubleToLongBits(d) + " " + Float.floatToIntBits((float) d) + " " + Double.hashCode(d) + " " + Double.compare(d, 0) + " " + Math.min(d, 0.0) + " " + Math.max(d, -0.0) + " " + Math.min(-0.0, d));
			p("fn " + d, () -> Math.sqrt(d) + " " + d % 3 + " " + -d % 0.7 + " " + (float) d % 1.1f + " " + Math.ulp(d) + " " + Math.getExponent(d) + " " + Math.nextUp(d));
			p("str " + d, () -> d + "|" + (float) d + "|" + Double.toString(d / 3) + "|" + Float.toString((float) d / 3));
			p("fmt " + d, () -> String.format(Locale.ROOT, "%.2f|%8.3f|%.0f|%s", d, d, d, d));
			p("trig " + d, () -> { double q = Math.sin(d), r = Math.atan2(d, 2); return Math.round(q * 1e9) + " " + Math.round(r * 1e9) + " " + Math.round(Math.exp(Math.min(d, 5)) * 1e6) + " " + Math.round(Math.log(d) * 1e9) + " " + Math.round(Math.pow(d, 0.25) * 1e6) + " " + Math.pow(d, 0) + " " + Math.pow(1, d) + " " + Math.hypot(d, 1); });
		}
		Random fz = new Random(99);
		for (int k = 0; k < 60; k++) p("fuzz " + k, () -> { long[] h = new long[20]; int bad = 0; double sum = 0; for (int i = 0; i < 400; i++) {
			double x = (fz.nextDouble() - 0.5) * two(fz.nextInt(80) - 20), y = (fz.nextDouble() - 0.5) * two(fz.nextInt(30) - 12); float fx = (float) x, fy = (float) y;
			h[0] = h[0] * 31 + Double.doubleToLongBits(x % y); h[1] = h[1] * 31 + Float.floatToIntBits(fx % fy); h[2] = h[2] * 31 + Math.round(x) + Math.round(fx); h[3] = h[3] * 31 + Double.doubleToLongBits(Math.rint(x)) + Double.doubleToLongBits(Math.IEEEremainder(x, y));
			h[4] = h[4] * 31 + Double.doubleToLongBits(Math.ulp(x)) + Float.floatToIntBits(Math.ulp(fy)); h[5] = h[5] * 31 + (int) x + (long) y + Float.floatToIntBits((float) x) + Double.doubleToLongBits(fx / fy) + Double.doubleToLongBits(Math.sqrt(Math.abs(x)));
			int p = fz.nextInt(), q = fz.nextInt() >> fz.nextInt(31); long u = fz.nextLong(), v = fz.nextLong() >> fz.nextInt(63); if (q != 0) h[6] = h[6] * 31 + p / q + p % q + Math.floorMod(p, q) + Math.floorDiv(p, q); if (v != 0) h[7] = h[7] * 31 + u / v + u % v;
			if (!String.valueOf(fy).equals("" + Float.parseFloat(Float.toString(fy))) || Double.parseDouble(Double.toString(x)) != x) { h[19]++; bad = i; } } return Arrays.toString(h) + bad; });
		int[] is = {0, 1, -1, 7, -7, Integer.MAX_VALUE, Integer.MIN_VALUE, 0x12345678, 31, 32, 33};
		for (int i : is) for (int j : is) {
			p("int " + i + "," + j, () -> (i + j) + " " + (i - j) + " " + i * j + " " + (i << j) + " " + (i >> j) + " " + (i >>> j) + " " + (i & j) + " " + (i ^ j) + " " + Integer.compareUnsigned(i, j) + " " + Integer.rotateLeft(i, j) + " " + Math.floorMod(i, j == 0 ? 5 : j) + " " + Integer.toUnsignedString(i));
			{ p("div " + i + "," + j, () -> i / j + " " + i % j); p("fdiv " + i + "," + j, () -> Math.floorDiv(i, j)); p("ldiv " + i + "," + j, () -> (long) i / (long) j + " " + (long) i % j);
			if (j != 0) p("udiv " + i + "," + j, () -> Integer.divideUnsigned(i, j) + " " + Integer.remainderUnsigned(i, j) + " " + Long.divideUnsigned(i, j) + " " + Long.remainderUnsigned(i, j)); }
			p("exact " + i + "," + j, () -> Math.addExact(i, j)); p("mexact " + i + "," + j, () -> Math.multiplyExact(i, j));
			long x = ((long) i << 33) + j, y = ((long) j << 21) - i;
			p("long " + x + "," + y, () -> x * y + " " + (x << i) + " " + (x >> j) + " " + (x >>> i) + " " + Long.hashCode(x) + " " + Long.numberOfTrailingZeros(x) + " " + Long.numberOfLeadingZeros(y) + " " + Long.bitCount(x) + " " + Long.toHexString(y) + " " + Long.reverse(x) + " " + (int) x + " " + (float) x + " " + (double) y + " " + Long.toString(x, 36) + " " + Long.toUnsignedString(y));
			p("min " + x, () -> Long.MIN_VALUE / (j == 0 ? 3 : j) + " " + Long.MIN_VALUE % (j == 0 ? 3 : j));
		}
		for (int i : is) { p("i " + i, () -> Integer.toHexString(i) + " " + Integer.toBinaryString(i) + " " + Integer.reverse(i) + " " + Integer.reverseBytes(i) + " " + Integer.bitCount(i) + " " + Integer.highestOneBit(i) + " " + (byte) i + " " + (short) i + " " + (int) (char) i + " " + Math.abs(i) + " " + (float) i + " " + String.format("%,d|%08x|%+d|%5d|%-5d|", i, i, i, i % 100, i % 100)); }
		int[] arr = new int[3]; Object[] os = new String[2]; Object str = "x"; int z = zero();
		p("aioobe", () -> arr[3 + z]); p("neg", () -> arr[-1 - z]); p("nase", () -> new int[-1 - z].length); p("cce", () -> (Integer) str); p("npe", () -> ((String) (z == 0 ? null : "a")).length());
		p("store", () -> { os[0] = 5; return "stored"; }); p("sub", () -> "abc".substring(2, 1)); p("char", () -> "abc".charAt(5)); p("copy", () -> { System.arraycopy(arr, 0, arr, 1, 3); return 1; });
		p("nfe", () -> Integer.parseInt("12x")); p("nfe2", () -> Integer.parseInt("99999999999")); p("pd", () -> Double.parseDouble("1e-5") + Double.parseDouble(" 0x1p3 ") + Float.parseFloat("3.4028236e38")); p("iter", () -> { List<Integer> l = new ArrayList<>(List.of(1, 2, 3)); for (Integer q : l) l.remove(q); return l; });
		p("immut", () -> List.of(1).add(2)); p("mapnull", () -> Map.of("a", 1).get(null)); p("opt", () -> Optional.empty().get()); p("deep", () -> deep(0));
		p("hash", () -> "Hello World \u00e9\u4e2d".hashCode() + " " + Arrays.hashCode(new int[] {1, 2, 3}) + " " + List.of("a", "b").hashCode() + " " + Objects.hash(1, "a", 2.5) + " " + Boolean.hashCode(true) + " " + Map.of("k", 1).hashCode());
		Random r = new Random(12345); p("random", () -> r.nextInt() + " " + r.nextInt(100) + " " + r.nextInt(64) + " " + r.nextLong() + " " + r.nextDouble() + " " + r.nextFloat() + " " + r.nextGaussian() + " " + r.nextBoolean());
		p("string", () -> " a\tb ".strip() + "|" + "a,b,,".split(",").length + "|" + "a,b,,".split(",", -1).length + "|" + "x".repeat(3) + "|" + "\u0130".toLowerCase(Locale.ROOT).length() + "|" + "stra\u00dfe".toUpperCase(Locale.ROOT) + "|" + "aXbX".replaceAll("X(b?)", "[$1]") + "|" + String.join("-", "a", "b") + "|" + "abc".compareTo("abd") + "|" + "%d%%".formatted(5) + "|" + new StringBuilder("a\ud83d\ude00b").reverse());
		p("regex", () -> "minecraft:stone[a=b,c=d]".matches("[a-z_]+:[a-z]+(\\[.*])?") + "|" + "2024-01-02".replaceAll("(\\d+)-(\\d+)", "$2/$1") + "|" + Arrays.toString("a1b22c".split("(?<=\\d)(?=[a-z])")) + "|" + java.util.regex.Pattern.compile("(?i)HE(?<x>l+)o").matcher("hello").replaceFirst("${x}"));
		p("sort", () -> { String[] q = {"b", "a10", "a2", "B", "\u00e4", ""}; Arrays.sort(q); return Arrays.toString(q) + Stream.of(3, 1, 2).sorted(Comparator.reverseOrder()).map(String::valueOf).collect(Collectors.joining(",")); });
		p("hashmap", () -> { Map<Object, Integer> m = new HashMap<>(); for (int i = 0; i < 40; i++) m.put("k" + i * 7, i); Set<Object> h = new HashSet<>(List.of(5, "q", 3L, 'c', 2.5)); return m.keySet() + " " + h; });
		p("enummap", () -> { EnumMap<java.time.DayOfWeek, Integer> m = new EnumMap<>(java.time.DayOfWeek.class); m.put(java.time.DayOfWeek.SUNDAY, 1); m.put(java.time.DayOfWeek.MONDAY, 2); return m; });
		p("bits", () -> { BitSet b = new BitSet(); b.set(3, 70); b.clear(10); return b.cardinality() + " " + b.nextClearBit(3) + " " + b.length() + " " + Arrays.toString(b.toLongArray()) + " " + b.previousSetBit(10); });
		p("big", () -> new java.math.BigInteger("123456789012345678901234567890").multiply(java.math.BigInteger.valueOf(-7)).mod(java.math.BigInteger.valueOf(1000007)) + " " + new java.math.BigDecimal("1.2345").setScale(2, java.math.RoundingMode.HALF_UP));
		p("bytes", () -> Arrays.toString("\u00e9\u4e2d\ud83d\ude00".getBytes(java.nio.charset.StandardCharsets.UTF_8)) + new String(new byte[] {(byte) 0xc3, (byte) 0x28, 65}, java.nio.charset.StandardCharsets.UTF_8).length() + " " + Base64.getEncoder().encodeToString(new byte[] {1, 2, 3, 4}));
		p("bb", () -> { java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(32); b.putInt(1).putLong(-2).putDouble(1.5).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(0x01020304).putFloat(2.5f).flip(); return b.remaining() + " " + b.get(23) + " " + b.getLong(4) + " " + Arrays.toString(b.array()); });
		p("sw", () -> { String o = ""; for (String q : new String[] {"Aa", "BB", "C", null}) { if (q == null) o += "n"; else switch (q) { case "Aa" -> o += 1; case "BB" -> o += 2; default -> o += 3; } } return o; });
		p("fin", () -> { try { try { throw new IllegalStateException("a"); } finally { s.append("f"); } } catch (RuntimeException e) { return e.getMessage() + s; } });
		p("strm", () -> IntStream.range(0, 50).boxed().collect(Collectors.groupingBy(i -> i % 3, TreeMap::new, Collectors.summingInt(i -> i))) + " " + DoubleStream.of(1, 2, 4).average().getAsDouble() + " " + Stream.iterate(1, i -> i * 2).limit(10).reduce(0, (q, w) -> q + w));
		p("date", () -> java.time.Instant.ofEpochSecond(1700000000L) + " " + java.time.Duration.ofSeconds(3661).toMinutes() + " " + java.time.LocalDate.of(2024, 2, 28).plusDays(2));
	}
	static int deep(int n) { return n > 2000 ? n : deep(n + 1); }
}
