import java.util.*; import java.util.concurrent.*; import java.util.function.*;
import net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent.TCompletableFuture;
/** The same random program with Java's class and with ours: results, failures, and how often each function ran. */
public class Same {
	interface F { F apply(int k, Executor e, int[] n); F combine(F o, int k, Executor e, int[] n); F compose(F o, int k, int[] n); F handle(Executor e, int[] n); F exc(int[] n); F when(Executor e,int[] n); F all(F o); F either(F o, int[] n); F run(Executor e, int[] n); void done(int v); void fail(); String s(); }
	static String text(Throwable t) { while (t != null && t.getCause() != null && t.getClass().getSimpleName().contains("CompletionException")) t = t.getCause(); return t == null ? "-" : t.getMessage(); }
	static int f(int v, int k, int[] n) { n[k]++; if ((v * 31 + k) % 11 == 0) throw new IllegalStateException("f" + k); return v * 7 + k; }
	record J(CompletableFuture<Integer> c) implements F {
		public F apply(int k, Executor e, int[] n) { Function<Integer,Integer> g = v -> f(v, k, n); return new J(e == null ? c.thenApply(g) : c.thenApplyAsync(g, e)); }
		public F combine(F o, int k, Executor e, int[] n) { BiFunction<Integer,Integer,Integer> g = (a, b) -> f(a ^ b, k, n); return new J(e == null ? c.thenCombine(((J) o).c, g) : c.thenCombineAsync(((J) o).c, g, e)); }
		public F compose(F o, int k, int[] n) { return new J(c.thenCompose(v -> { f(v, k, n); return ((J) o).c; })); }
		public F handle(Executor e, int[] n) { BiFunction<Integer,Throwable,Integer> g = (v, t) -> { n[0]++; return t != null ? 5 : v + 1; }; return new J(e == null ? c.handle(g) : c.handleAsync(g, e)); }
		public F exc(int[] n) { return new J(c.exceptionally(t -> { n[1]++; return 9; })); }
		public F when(Executor e, int[] n) { BiConsumer<Integer,Throwable> g = (v, t) -> n[2]++; return new J(e == null ? c.whenComplete(g) : c.whenCompleteAsync(g, e)); }
		public F all(F o) { return new J(CompletableFuture.allOf(c, ((J) o).c).thenApply(v -> 3)); }
		public F either(F o, int[] n) { return new J(c.applyToEither(((J) o).c, v -> { n[3]++; return 1; })); }
		public F run(Executor e, int[] n) { return new J((e == null ? c.thenRun(() -> n[4]++) : c.thenRunAsync(() -> n[4]++, e)).thenApply(v -> 4)); }
		public void done(int v) { c.complete(v); } public void fail() { c.completeExceptionally(new RuntimeException("x")); }
		public String s() { if (!c.isDone()) return "open"; try { return "" + c.join(); } catch (Throwable t) { return "!" + text(t); } } }
	record T(TCompletableFuture<Integer> c) implements F {
		public F apply(int k, Executor e, int[] n) { Function<Integer,Integer> g = v -> f(v, k, n); return new T(e == null ? c.thenApply(g) : c.thenApplyAsync(g, e)); }
		public F combine(F o, int k, Executor e, int[] n) { BiFunction<Integer,Integer,Integer> g = (a, b) -> f(a ^ b, k, n); return new T(e == null ? c.thenCombine(((T) o).c, g) : c.thenCombineAsync(((T) o).c, g, e)); }
		public F compose(F o, int k, int[] n) { return new T(c.thenCompose(v -> { f(v, k, n); return ((T) o).c; })); }
		public F handle(Executor e, int[] n) { BiFunction<Integer,Throwable,Integer> g = (v, t) -> { n[0]++; return t != null ? 5 : v + 1; }; return new T(e == null ? c.handle(g) : c.handleAsync(g, e)); }
		public F exc(int[] n) { return new T(c.exceptionally(t -> { n[1]++; return 9; })); }
		public F when(Executor e, int[] n) { BiConsumer<Integer,Throwable> g = (v, t) -> n[2]++; return new T(e == null ? c.whenComplete(g) : c.whenCompleteAsync(g, e)); }
		public F all(F o) { return new T(TCompletableFuture.allOf(c, ((T) o).c).thenApply(v -> 3)); }
		public F either(F o, int[] n) { return new T(c.applyToEither(((T) o).c, v -> { n[3]++; return 1; })); }
		public F run(Executor e, int[] n) { return new T((e == null ? c.thenRun(() -> n[4]++) : c.thenRunAsync(() -> n[4]++, e)).thenApply(v -> 4)); }
		public void done(int v) { c.complete(v); } public void fail() { c.completeExceptionally(new RuntimeException("x")); }
		public String s() { if (!c.isDone()) return "open"; try { return "" + c.join(); } catch (Throwable t) { return "!" + text(t); } } }
	static String play(long seed, Supplier<F> make) {
		Random r = new Random(seed); int[] n = new int[40]; ArrayDeque<Runnable> q = new ArrayDeque<>(); Executor e = q::add; List<F> l = new ArrayList<>(), roots = new ArrayList<>();
		for (int i = 0; i < 3; i++) { F x = make.get(); l.add(x); roots.add(x); }
		for (int i = 5; i < 30; i++) { F x = l.get(r.nextInt(l.size())), y = l.get(r.nextInt(l.size())); Executor ex = r.nextInt(3) == 0 ? e : null;
			switch (r.nextInt(12)) { case 0, 1, 2 -> l.add(x.apply(i, ex, n)); case 3 -> l.add(x.combine(y, i, ex, n)); case 4 -> l.add(x.compose(y, i, n)); case 5 -> l.add(x.handle(ex, n)); case 6 -> l.add(x.exc(n)); case 7 -> l.add(x.when(ex, n)); case 8 -> l.add(x.all(y)); case 9 -> l.add(x.run(ex, n));
				case 10 -> { F z = roots.get(r.nextInt(3)); if (r.nextInt(4) == 0) z.fail(); else z.done(r.nextInt(100)); } default -> { Runnable t = q.poll(); if (t != null) t.run(); } } }
		for (F z : roots) z.done(8); Runnable t; while ((t = q.poll()) != null) t.run();
		StringBuilder b = new StringBuilder(Arrays.toString(n)); for (F x : l) b.append(' ').append(x.s()); return b.toString(); }
	public static void main(String[] a) {
		int bad = 0, N = 200000;
		for (long s = 0; s < N; s++) { String x = play(s, () -> new J(new CompletableFuture<>())), y = play(s, () -> new T(new TCompletableFuture<>())); if (!x.equals(y) && bad++ < 2) System.out.println(s + "\n" + x + "\n" + y); }
		System.out.println(N + " programs, " + bad + " different");
		TCompletableFuture<Integer> c = new TCompletableFuture<>(), d = c; for (int i = 0; i < 300000; i++) d = d.thenApply(v -> v + 1); c.complete(0); System.out.println("a chain of " + d.join());
		// each step completes the next one itself, as chunks do
		int M = 20000; TCompletableFuture<Integer>[] f = new TCompletableFuture[M + 1]; for (int i = 0; i <= M; i++) f[i] = new TCompletableFuture<>(); for (int i = 0; i < M; i++) { int k = i; f[i].thenAccept(v -> f[k + 1].complete(v + 1)); } f[0].complete(0); System.out.println("one inside of the other: " + f[M].join());
	}
}
