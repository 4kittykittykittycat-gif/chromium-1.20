package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.lax1dude.eaglercraft.v1_8.teavmcompat.support.Waiting;

/**
 * java.util.concurrent.CompletableFuture — synchronous promise for the
 * single-threaded browser runtime. Dependent stages fire immediately when the
 * upstream completes (or immediately on attach if it already has); *Async
 * variants without an executor run inline, with an executor they go through
 * executor.execute() (which is also inline for this module's executors, but
 * respects game-provided executors such as MC's TracingExecutor wrappers).
 *
 * <p>get() and join() wait and let the other cooperative threads run.</p>
 */
public class TCompletableFuture<T> implements TFuture<T>, TCompletionStage<T> {

	/** Something that runs when a future is done. What gets done by it goes to the end of the same line, so long chains don't use up the stack. */
	private interface Action {
		void run(ArrayDeque<Action> line);
	}

	/** How many lines are inside of each other. Far below what a browser's stack can take. */
	private static final int DEEP = 120;
	private static int depth;

	private boolean done;
	private boolean cancelled;
	private T result;
	private Throwable exception;
	private List<Action> dependents;

	public TCompletableFuture() {
	}

	// ------------------------------------------------------------------ static factories

	public static <U> TCompletableFuture<U> completedFuture(U value) {
		TCompletableFuture<U> future = new TCompletableFuture<>();
		future.complete(value);
		return future;
	}

	public static <U> TCompletableFuture<U> failedFuture(Throwable ex) {
		TCompletableFuture<U> future = new TCompletableFuture<>();
		future.completeExceptionally(ex);
		return future;
	}

	public static TCompletableFuture<Void> runAsync(Runnable runnable) {
		TCompletableFuture<Void> future = new TCompletableFuture<>();
		try {
			runnable.run();
			future.complete(null);
		} catch (Throwable t) {
			future.completeExceptionally(t);
		}
		return future;
	}

	public static TCompletableFuture<Void> runAsync(Runnable runnable, Executor executor) {
		TCompletableFuture<Void> future = new TCompletableFuture<>();
		executor.execute(() -> {
			try {
				runnable.run();
				future.complete(null);
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	public static <U> TCompletableFuture<U> supplyAsync(Supplier<U> supplier) {
		TCompletableFuture<U> future = new TCompletableFuture<>();
		try {
			future.complete(supplier.get());
		} catch (Throwable t) {
			future.completeExceptionally(t);
		}
		return future;
	}

	public static <U> TCompletableFuture<U> supplyAsync(Supplier<U> supplier, Executor executor) {
		TCompletableFuture<U> future = new TCompletableFuture<>();
		executor.execute(() -> {
			try {
				future.complete(supplier.get());
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	public static TCompletableFuture<Void> allOf(TCompletableFuture<?>... futures) {
		TCompletableFuture<Void> all = new TCompletableFuture<>();
		int count = futures.length;
		if (count == 0) {
			all.complete(null);
			return all;
		}
		int[] remaining = { count };
		for (TCompletableFuture<?> future : futures) {
			future.whenDone(line -> {
				if (--remaining[0] == 0) {
					Throwable failure = null;
					for (TCompletableFuture<?> f : futures) {
						if (f.exception != null) {
							failure = f.exception;
							break;
						}
					}
					if (failure != null) {
						all.fail(failure, line);
					} else {
						all.complete(null, line);
					}
				}
			});
		}
		return all;
	}

	public static TCompletableFuture<Object> anyOf(TCompletableFuture<?>... futures) {
		TCompletableFuture<Object> any = new TCompletableFuture<>();
		for (TCompletableFuture<?> future : futures) {
			future.whenDone(line -> {
				if (!any.done) {
					if (future.exception != null) {
						any.fail(future.exception, line);
					} else {
						any.complete(future.result, line);
					}
				}
			});
		}
		return any;
	}

	// ------------------------------------------------------------------ completion

	public boolean complete(T value) {
		return complete(value, null);
	}

	public boolean completeExceptionally(Throwable ex) {
		return fail(ex, null);
	}

	/** With the line of the one who calls, or null to run everything that waits for this before coming back, as Java does. */
	private boolean complete(T value, ArrayDeque<Action> line) {
		if (done) {
			return false;
		}
		result = value;
		done = true;
		fire(line);
		return true;
	}

	private boolean fail(Throwable ex, ArrayDeque<Action> line) {
		if (done) {
			return false;
		}
		exception = ex;
		done = true;
		fire(line);
		return true;
	}

	public TCompletableFuture<T> completeAsync(Supplier<? extends T> supplier) {
		try {
			complete(supplier.get());
		} catch (Throwable t) {
			completeExceptionally(t);
		}
		return this;
	}

	public TCompletableFuture<T> completeAsync(Supplier<? extends T> supplier, Executor executor) {
		executor.execute(() -> {
			try {
				complete(supplier.get());
			} catch (Throwable t) {
				completeExceptionally(t);
			}
		});
		return this;
	}

	public void obtrudeValue(T value) {
		result = value;
		exception = null;
		boolean wasDone = done;
		done = true;
		if (!wasDone) {
			fire(null);
		}
	}

	public void obtrudeException(Throwable ex) {
		exception = ex;
		result = null;
		boolean wasDone = done;
		done = true;
		if (!wasDone) {
			fire(null);
		}
	}

	/** Timeouts are meaningless with inline completion; keep the chain intact. */
	public TCompletableFuture<T> orTimeout(long timeout, TimeUnit unit) {
		return this;
	}

	public TCompletableFuture<T> completeOnTimeout(T value, long timeout, TimeUnit unit) {
		return this;
	}

	@Override
	public boolean cancel(boolean mayInterruptIfRunning) {
		if (done) {
			return false;
		}
		cancelled = true;
		return completeExceptionally(new CancellationException());
	}

	// ------------------------------------------------------------------ observation

	@Override
	public boolean isDone() {
		return done;
	}

	@Override
	public boolean isCancelled() {
		return cancelled;
	}

	public boolean isCompletedExceptionally() {
		return done && exception != null;
	}

	public int getNumberOfDependents() {
		return dependents == null ? 0 : dependents.size();
	}

	@Override
	public T get() throws InterruptedException, ExecutionException {
		for (int round = 0; !done; round++) {
			Waiting.pause(round);
		}
		if (exception != null) {
			if (exception instanceof CancellationException) {
				throw (CancellationException) exception;
			}
			throw new ExecutionException(exception);
		}
		return result;
	}

	@Override
	public T get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TTimeoutException {
		long end = System.currentTimeMillis() + unit.toMillis(timeout);
		for (int round = 0; !done; round++) {
			if (System.currentTimeMillis() >= end) {
				throw new TTimeoutException();
			}
			Waiting.pause(round);
		}
		return get();
	}

	public T join() {
		for (int round = 0; !done; round++) {
			Waiting.pauseQuietly(round);
		}
		return finished();
	}

	private T finished() {
		if (exception != null) {
			if (exception instanceof CancellationException) {
				throw (CancellationException) exception;
			}
			if (exception instanceof TCompletionException) {
				throw (TCompletionException) exception;
			}
			throw new TCompletionException(exception);
		}
		return result;
	}

	public T getNow(T valueIfAbsent) {
		if (!done) {
			return valueIfAbsent;
		}
		return finished();
	}

	public T resultNow() {
		if (!done || exception != null) {
			throw new IllegalStateException("Task did not complete with a result");
		}
		return result;
	}

	public Throwable exceptionNow() {
		if (!done || exception == null) {
			throw new IllegalStateException("Task did not complete with an exception");
		}
		return exception;
	}

	// ------------------------------------------------------------------ dependents

	private void whenDone(Action action) {
		whenDone(action, null);
	}

	private void whenDone(Action action, ArrayDeque<Action> line) {
		if (!done) {
			if (dependents == null) {
				dependents = new ArrayList<>();
			}
			dependents.add(action);
		} else if (line != null) {
			line.addLast(action);
		} else {
			ArrayDeque<Action> own = new ArrayDeque<>();
			own.addLast(action);
			drain(own);
		}
	}

	private void fire(ArrayDeque<Action> line) {
		List<Action> actions = dependents;
		if (actions == null) {
			return;
		}
		dependents = null;
		if (line != null) {
			line.addAll(actions);
		} else {
			drain(new ArrayDeque<>(actions));
		}
	}

	/**
	 * Every complete() has its own line and runs it to the end before it comes back. There was one line for everybody once:
	 * an action that waited for another future held up the news it was waiting for, and the world stood still (B-1007).
	 */
	private static void drain(ArrayDeque<Action> line) {
		if (depth >= DEEP) { // a new thread has an empty stack
			Thread t = new Thread(() -> drainNow(line), "completions");
			t.setDaemon(true);
			t.start();
			return;
		}
		drainNow(line);
	}

	private static void drainNow(ArrayDeque<Action> line) {
		Throwable failure = null;
		depth++;
		try {
			Action action;
			while ((action = line.pollFirst()) != null) {
				try {
					action.run(line);
				} catch (Throwable t) { // the others still have to hear that it's done
					if (failure == null) {
						failure = t;
					}
				}
			}
		} finally {
			depth--;
		}
		if (failure instanceof RuntimeException) {
			throw (RuntimeException) failure;
		}
		if (failure instanceof Error) {
			throw (Error) failure;
		}
	}

	/** An executor that refuses is a failed future, as in Java. */
	private static void dispatch(Executor executor, TCompletableFuture<?> downstream, Action action, ArrayDeque<Action> line) {
		if (executor == null) {
			action.run(line);
			return;
		}
		try {
			executor.execute(() -> action.run(null));
		} catch (Throwable t) {
			downstream.fail(t, line);
		}
	}

	private interface Relay<U, T> {
		void run(TCompletableFuture<U> downstream, TCompletableFuture<T> upstream, ArrayDeque<Action> line);
	}

	// ------------------------------------------------------------------ stages

	private <U> TCompletableFuture<U> attach(Executor executor, Relay<U, T> relay) {
		TCompletableFuture<U> downstream = new TCompletableFuture<>();
		whenDone(line -> dispatch(executor, downstream, own -> relay.run(downstream, this, own), line));
		return downstream;
	}

	@Override
	public <U> TCompletableFuture<U> thenApply(Function<? super T, ? extends U> fn) {
		return thenApplyAsync(fn, null);
	}

	@Override
	public <U> TCompletableFuture<U> thenApplyAsync(Function<? super T, ? extends U> fn) {
		return thenApplyAsync(fn, null);
	}

	@Override
	public <U> TCompletableFuture<U> thenApplyAsync(Function<? super T, ? extends U> fn, Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			if (upstream.exception != null) {
				downstream.fail(upstream.exception, line);
				return;
			}
			try {
				downstream.complete(fn.apply(upstream.result), line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	@Override
	public TCompletableFuture<Void> thenAccept(Consumer<? super T> action) {
		return thenAcceptAsync(action, null);
	}

	@Override
	public TCompletableFuture<Void> thenAcceptAsync(Consumer<? super T> action) {
		return thenAcceptAsync(action, null);
	}

	@Override
	public TCompletableFuture<Void> thenAcceptAsync(Consumer<? super T> action, Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			if (upstream.exception != null) {
				downstream.fail(upstream.exception, line);
				return;
			}
			try {
				action.accept(upstream.result);
				downstream.complete(null, line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	@Override
	public TCompletableFuture<Void> thenRun(Runnable action) {
		return thenRunAsync(action, null);
	}

	@Override
	public TCompletableFuture<Void> thenRunAsync(Runnable action) {
		return thenRunAsync(action, null);
	}

	@Override
	public TCompletableFuture<Void> thenRunAsync(Runnable action, Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			if (upstream.exception != null) {
				downstream.fail(upstream.exception, line);
				return;
			}
			try {
				action.run();
				downstream.complete(null, line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	@Override
	public <U, V> TCompletableFuture<V> thenCombine(TCompletionStage<? extends U> other,
			BiFunction<? super T, ? super U, ? extends V> fn) {
		return thenCombineAsync(other, fn, null);
	}

	@Override
	public <U, V> TCompletableFuture<V> thenCombineAsync(TCompletionStage<? extends U> other,
			BiFunction<? super T, ? super U, ? extends V> fn) {
		return thenCombineAsync(other, fn, null);
	}

	@Override
	public <U, V> TCompletableFuture<V> thenCombineAsync(TCompletionStage<? extends U> other,
			BiFunction<? super T, ? super U, ? extends V> fn, Executor executor) {
		TCompletableFuture<V> downstream = new TCompletableFuture<>();
		TCompletableFuture<? extends U> otherFuture = other.toCompletableFuture();
		boolean[] fired = { false };
		Action tryFire = line0 -> {
			if (fired[0] || !done || !otherFuture.done || downstream.done) {
				return;
			}
			fired[0] = true; // when both were done already, the function ran twice
			dispatch(executor, downstream, line -> {
				if (exception != null) {
					downstream.fail(exception, line);
					return;
				}
				if (otherFuture.exception != null) {
					downstream.fail(otherFuture.exception, line);
					return;
				}
				try {
					downstream.complete(fn.apply(result, otherFuture.result), line);
				} catch (Throwable t) {
					downstream.fail(t, line);
				}
			}, line0);
		};
		whenDone(tryFire);
		otherFuture.whenDone(tryFire);
		return downstream;
	}

	@Override
	public <U> TCompletableFuture<U> thenCompose(Function<? super T, ? extends TCompletionStage<U>> fn) {
		return thenComposeAsync(fn, null);
	}

	@Override
	public <U> TCompletableFuture<U> thenComposeAsync(Function<? super T, ? extends TCompletionStage<U>> fn) {
		return thenComposeAsync(fn, null);
	}

	@Override
	public <U> TCompletableFuture<U> thenComposeAsync(Function<? super T, ? extends TCompletionStage<U>> fn,
			Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			if (upstream.exception != null) {
				downstream.fail(upstream.exception, line);
				return;
			}
			try {
				TCompletableFuture<U> inner = fn.apply(upstream.result).toCompletableFuture();
				inner.whenDone(own -> {
					if (inner.exception != null) {
						downstream.fail(inner.exception, own);
					} else {
						downstream.complete(inner.result, own);
					}
				}, line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	@Override
	public <U> TCompletableFuture<U> handle(BiFunction<? super T, Throwable, ? extends U> fn) {
		return handleAsync(fn, null);
	}

	@Override
	public <U> TCompletableFuture<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> fn) {
		return handleAsync(fn, null);
	}

	@Override
	public <U> TCompletableFuture<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> fn,
			Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			try {
				downstream.complete(fn.apply(upstream.result, upstream.exception), line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	@Override
	public TCompletableFuture<T> whenComplete(BiConsumer<? super T, ? super Throwable> action) {
		return whenCompleteAsync(action, null);
	}

	@Override
	public TCompletableFuture<T> whenCompleteAsync(BiConsumer<? super T, ? super Throwable> action) {
		return whenCompleteAsync(action, null);
	}

	@Override
	public TCompletableFuture<T> whenCompleteAsync(BiConsumer<? super T, ? super Throwable> action,
			Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			Throwable actionFailure = null;
			try {
				action.accept(upstream.result, upstream.exception);
			} catch (Throwable t) {
				actionFailure = t;
			}
			if (upstream.exception != null) {
				downstream.fail(upstream.exception, line);
			} else if (actionFailure != null) {
				downstream.fail(actionFailure, line);
			} else {
				downstream.complete(upstream.result, line);
			}
		});
	}

	@Override
	public TCompletableFuture<T> exceptionally(Function<Throwable, ? extends T> fn) {
		return attach(null, (downstream, upstream, line) -> {
			if (upstream.exception == null) {
				downstream.complete(upstream.result, line);
				return;
			}
			try {
				downstream.complete(fn.apply(upstream.exception), line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	// ------------------------------------------------------------------ either

	public <U> TCompletableFuture<U> applyToEither(TCompletionStage<? extends T> other, Function<? super T, U> fn) {
		return applyToEitherAsync(other, fn, null);
	}

	public <U> TCompletableFuture<U> applyToEitherAsync(TCompletionStage<? extends T> other, Function<? super T, U> fn) {
		return applyToEitherAsync(other, fn, null);
	}

	public <U> TCompletableFuture<U> applyToEitherAsync(TCompletionStage<? extends T> other, Function<? super T, U> fn,
			Executor executor) {
		TCompletableFuture<U> downstream = new TCompletableFuture<>();
		TCompletableFuture<? extends T> otherFuture = other.toCompletableFuture();
		// Either-semantics: the FIRST of the two sources to complete (normally or
		// exceptionally) determines the result; the second firing is a no-op.
		boolean[] fired = { false };
		Action tryFire = line0 -> {
			if (fired[0] || downstream.done) {
				return;
			}
			final Throwable ex;
			final T value;
			if (done) {
				ex = exception;
				value = result;
			} else if (otherFuture.isDone()) {
				ex = otherFuture.exception;
				value = otherFuture.result;
			} else {
				return;
			}
			fired[0] = true;
			dispatch(executor, downstream, line -> {
				if (downstream.done) {
					return;
				}
				if (ex != null) {
					downstream.fail(ex, line);
					return;
				}
				try {
					downstream.complete(fn.apply(value), line);
				} catch (Throwable t) {
					downstream.fail(t, line);
				}
			}, line0);
		};
		whenDone(tryFire);
		otherFuture.whenDone(tryFire);
		return downstream;
	}

	// ------------------------------------------------------------------ exceptionally (async, JDK 12)

	public TCompletableFuture<T> exceptionallyAsync(Function<Throwable, ? extends T> fn) {
		return exceptionallyAsync(fn, null);
	}

	public TCompletableFuture<T> exceptionallyAsync(Function<Throwable, ? extends T> fn, Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			if (upstream.exception == null) {
				downstream.complete(upstream.result, line);
				return;
			}
			try {
				downstream.complete(fn.apply(upstream.exception), line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	public TCompletableFuture<T> exceptionallyCompose(Function<Throwable, ? extends TCompletionStage<T>> fn) {
		return exceptionallyComposeAsync(fn, null);
	}

	public TCompletableFuture<T> exceptionallyComposeAsync(Function<Throwable, ? extends TCompletionStage<T>> fn) {
		return exceptionallyComposeAsync(fn, null);
	}

	public TCompletableFuture<T> exceptionallyComposeAsync(Function<Throwable, ? extends TCompletionStage<T>> fn,
			Executor executor) {
		return attach(executor, (downstream, upstream, line) -> {
			if (upstream.exception == null) {
				downstream.complete(upstream.result, line);
				return;
			}
			try {
				TCompletableFuture<T> inner = fn.apply(upstream.exception).toCompletableFuture();
				inner.whenDone(own -> {
					if (inner.exception != null) {
						downstream.fail(inner.exception, own);
					} else {
						downstream.complete(inner.result, own);
					}
				}, line);
			} catch (Throwable t) {
				downstream.fail(t, line);
			}
		});
	}

	@Override
	public TCompletableFuture<T> toCompletableFuture() {
		return this;
	}

	public TCompletableFuture<T> copy() {
		return thenApply(v -> v);
	}

	public <U> TCompletableFuture<U> newIncompleteFuture() {
		return new TCompletableFuture<>();
	}

}
