package net.minecraft.world.level.chunk.storage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.lax1dude.eaglercraft.v1_8.minecraft.WorldHost;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Same name and methods as the game's class, written new for the browser: chunks are written one after the other by a thread of its own,
 * what is still waiting is read from memory, and everything that is open can be put into the browser's storage at once.
 */
public class IOWorker implements AutoCloseable {
	private static final Logger LOGGER = LogManager.getLogger();
	private static final Set<IOWorker> OPEN = new LinkedHashSet<>();

	private final RegionFileStorage storage;
	private final List<Runnable> tasks = new ArrayList<>();
	private final Map<ChunkPos, Waiting> waiting = new LinkedHashMap<>();
	private boolean closing;
	private long lastKept = System.currentTimeMillis();

	private static final class Waiting {
		CompoundTag data;
		final CompletableFuture<Void> done = new CompletableFuture<>();
	}

	/** Writes every open world file that changed to the browser's storage, after what is still waiting. */
	public static void eoKeepAll() {
		List<CompletableFuture<Void>> all = new ArrayList<>();
		for (IOWorker w : List.copyOf(OPEN)) {
			all.add(w.synchronize());
		}
		CompletableFuture.allOf(all.toArray(new CompletableFuture[0])).thenRun(WorldHost::kept);
	}

	IOWorker(RegionFileStorage storage, String name) {
		this.storage = storage;
		OPEN.add(this);
		Thread t = new Thread(this::run, name + " IO worker");
		t.setDaemon(true);
		t.start();
	}

	private <T> CompletableFuture<T> later(Supplier<T> task) {
		CompletableFuture<T> f = new CompletableFuture<>();
		synchronized (this.tasks) {
			this.tasks.add(() -> {
				try {
					f.complete(task.get());
				} catch (Throwable t) {
					f.completeExceptionally(t);
				}
			});
			this.tasks.notifyAll();
		}
		return f;
	}

	public CompletableFuture<Void> store(ChunkPos pos, CompoundTag data) {
		return this.later(() -> {
			Waiting w = this.waiting.computeIfAbsent(pos, p -> new Waiting());
			w.data = data;
			return w.done;
		}).thenCompose(f -> f);
	}

	@Nullable
	public CompoundTag load(ChunkPos pos) throws IOException {
		try {
			return this.<CompoundTag>later(() -> {
				Waiting w = this.waiting.get(pos);
				if (w != null) {
					return w.data;
				}
				try {
					return this.storage.read(pos);
				} catch (Exception e) {
					LOGGER.warn("Failed to read chunk {}", pos, e);
					throw new CompletionException(e);
				}
			}).join();
		} catch (CompletionException e) {
			Throwable t = e;
			while (t instanceof CompletionException && t.getCause() != null) {
				t = t.getCause();
			}
			if (t instanceof IOException io) {
				throw io;
			}
			throw e;
		}
	}

	/** Done when everything that was given to store() before is in the browser's storage. */
	public CompletableFuture<Void> synchronize() {
		return this.later(() -> {
			this.writeAll();
			this.flush();
			return null;
		});
	}

	private void run() {
		while (true) {
			Runnable task = null;
			synchronized (this.tasks) {
				if (!this.tasks.isEmpty()) {
					task = this.tasks.remove(0);
				} else if (this.waiting.isEmpty()) {
					if (this.closing) {
						return;
					}
					try {
						this.tasks.wait(1000L);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					continue;
				}
			}
			// not while the lock is held: these can wait for the browser
			if (task != null) {
				task.run();
			} else {
				this.writeOne();
				if (System.currentTimeMillis() - this.lastKept > 5000L) {
					this.flush(); // a long save reaches the browser's storage piece by piece
				}
			}
			Thread.yield();
		}
	}

	private void writeOne() {
		Iterator<Map.Entry<ChunkPos, Waiting>> all = this.waiting.entrySet().iterator();
		Map.Entry<ChunkPos, Waiting> first = all.next();
		all.remove();
		Waiting w = first.getValue();
		try {
			this.storage.write(first.getKey(), w.data);
			w.done.complete(null);
		} catch (Exception e) {
			LOGGER.error("Failed to store chunk {}", first.getKey(), e);
			WorldHost.notSaved(e);
			w.done.completeExceptionally(e);
		}
	}

	private void writeAll() {
		while (!this.waiting.isEmpty()) {
			this.writeOne();
		}
	}

	private void flush() {
		this.lastKept = System.currentTimeMillis();
		try {
			this.storage.eoFlush();
		} catch (Exception e) {
			LOGGER.warn("Failed to synchronize chunks", e);
			WorldHost.notSaved(e);
		}
	}

	@Override
	public void close() throws IOException {
		if (!OPEN.remove(this)) {
			return;
		}
		this.later(() -> {
			this.writeAll();
			try {
				this.storage.close();
			} catch (Exception e) {
				LOGGER.error("Failed to close storage", e);
				WorldHost.notSaved(e);
			}
			synchronized (this.tasks) {
				this.closing = true;
			}
			return null;
		}).join();
	}
}
