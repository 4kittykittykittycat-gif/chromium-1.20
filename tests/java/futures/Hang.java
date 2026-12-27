import java.util.*; import java.util.concurrent.atomic.*;
import net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent.TCompletableFuture;
/** The world's thread in small: tasks in a line, and a step that has to wait for another chunk (managedBlock). */
public class Hang {
	static final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
	static boolean block(TCompletableFuture<?> f) { for (int i = 0; i < 1000 && !f.isDone(); i++) { Runnable r = tasks.poll(); if (r != null) r.run(); } return f.isDone(); }
	public static void main(String[] a) {
		TCompletableFuture<String> chunk = new TCompletableFuture<>();
		boolean[] ok = new boolean[1];
		chunk.thenAccept(c -> {
			TCompletableFuture<String> neighbour = new TCompletableFuture<>();
			TCompletableFuture<String> ready = neighbour.thenApply(n -> n + " ready");
			tasks.add(() -> neighbour.complete("neighbour"));
			ok[0] = block(ready);
		});
		chunk.complete("chunk");
		System.out.println("a step waits for another chunk: " + (ok[0] ? "goes on" : "HANGS"));
	}
}
