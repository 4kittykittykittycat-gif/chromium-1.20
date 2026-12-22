package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public interface TCompletionService<V> {
	Future<V> submit(Callable<V> task);
	Future<V> submit(Runnable task, V result);
	Future<V> take() throws InterruptedException;
	Future<V> poll();
	Future<V> poll(long timeout, TimeUnit unit) throws InterruptedException;
}
