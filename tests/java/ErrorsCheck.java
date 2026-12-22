import java.util.function.*;
public class ErrorsCheck {
	static StringBuilder s = new StringBuilder();
	static int get(int[] a, int i) { return a[i]; }
	static void t1(int[] a, int z) { try { System.out.println("got " + get(a, z)); } catch (ArrayIndexOutOfBoundsException e) { System.out.println("t1 ok " + e.getMessage()); } }
	static void t2(int[] a, int z) { try { System.out.println("got " + a[z]); } catch (ArrayIndexOutOfBoundsException e) { System.out.println("t2 ok " + e.getMessage()); } }
	static void t3(int[] a, int z) { Object r; try { r = a[z]; } catch (Throwable e) { r = "t3 ok " + e.getClass().getSimpleName(); } System.out.println(r); }
	static void p(String n, Supplier<Object> f) { Object r; try { r = f.get(); } catch (Throwable t) { r = t.getClass().getSimpleName() + ":" + t.getMessage(); } System.out.println(n + " = " + r); }
	static void run(String n, Runnable r) { try { r.run(); } catch (Throwable t) { System.out.println("ESCAPED " + n + " " + t); } }
	public static void main(String[] q) {
		int[] a = new int[3 + s.length()]; int z = 3 + s.length(); Object str = "x"; Object[] os = new String[2];
		run("t1", () -> t1(a, z)); run("t2", () -> t2(a, z)); run("t3", () -> t3(a, z)); run("p1", () -> p("aioobe", () -> a[z]));
		run("p2", () -> p("neg", () -> a[-z])); run("nase", () -> p("nase", () -> new int[-z].length)); run("cce", () -> p("cce", () -> (Integer) str)); run("npe", () -> p("npe", () -> ((String) (z == 3 ? null : "a")).length()));
		run("store", () -> p("store", () -> { os[0] = 5; return "stored"; })); run("sub", () -> p("sub", () -> "abc".substring(2, 1))); run("char", () -> p("char", () -> "abc".charAt(5)));
		run("copy", () -> p("copy", () -> { System.arraycopy(a, 0, a, 1, 3); return 1; })); run("div", () -> p("div", () -> z / (z - 3)));
	}
}
