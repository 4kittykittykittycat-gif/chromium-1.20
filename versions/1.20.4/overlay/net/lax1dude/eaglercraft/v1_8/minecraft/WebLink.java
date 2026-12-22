package net.lax1dude.eaglercraft.v1_8.minecraft;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.Connection;

/**
 * One end of a connection in a browser, where there are no sockets. The game's own packet code runs on it unchanged.
 * Used three ways: the world in this browser (bytes from and to its thread), a server (over a websocket) and a guest of
 * a realm (over the hub).
 */
public final class WebLink extends EmbeddedChannel {

	/** Links that carry bytes from the page. They are read once per frame. */
	private static final List<WebLink> pumped = new ArrayList<>();

	private boolean memory;
	private final ArrayDeque<Object> arrived = new ArrayDeque<>();
	private boolean reading;
	private boolean closeWhenRead;
	private java.util.function.Consumer<Runnable> closer;
	private Consumer<Object> out;
	private Runnable onClose;
	private Supplier<byte[]> source;
	private BooleanSupplier sourceEnded;

	private WebLink() {
		super(false, false);
	}

	/** A connection of bytes. Call start() once the packet handling has been added. */
	public static WebLink bytes(Consumer<byte[]> send, Runnable onClose) {
		WebLink link = new WebLink();
		link.out = msg -> {
			ByteBuf buf = (ByteBuf) msg;
			try {
				byte[] b = new byte[buf.readableBytes()];
				buf.readBytes(b);
				send.accept(b);
			} finally {
				buf.release();
			}
		};
		link.onClose = onClose;
		Connection.setInitialProtocolAttributes(link);
		synchronized (pumped) {
			pumped.add(link);
		}
		return link;
	}

	public void start() {
		try {
			this.register();
		} catch (Exception e) {
			throw new IllegalStateException("Could not open the connection", e);
		}
	}

	/** The player in this browser: no time limit and no compression, like the original's own connection to its world. */
	public WebLink asMemory() {
		this.memory = true;
		return this;
	}

	public boolean isMemory() {
		return this.memory;
	}

	/** Where the bytes come from, asked once per frame. */
	public void source(Supplier<byte[]> source, BooleanSupplier ended) {
		this.source = source;
		this.sourceEnded = ended;
	}

	/** Bytes from the page. Safe to call from a page event: nothing is handled before the next pump. */
	public void arriveBytes(byte[] data) {
		synchronized (this.arrived) {
			this.arrived.addLast(Unpooled.wrappedBuffer(data));
		}
	}

	/** The other side is gone. What it sent before that is still handled first. */
	public void closeWhenRead() {
		this.closeWhenRead = true;
	}

	/** The same, but closing waits its turn behind everything that is still to be done with what was read. */
	public void closeWhenDone(java.util.function.Consumer<Runnable> queue) {
		this.closer = queue;
		this.closeWhenRead = true;
	}

	public boolean isLeaving() {
		return this.closeWhenRead || this.closer != null;
	}

	/** Hands over what has arrived, in order. A packet sent while another is handled waits its turn. */
	private void read0() {
		synchronized (this.arrived) {
			if (this.reading) {
				return;
			}
			this.reading = true;
		}
		try {
			boolean any = false;
			while (true) {
				Object msg;
				synchronized (this.arrived) {
					msg = this.arrived.pollFirst();
				}
				if (msg == null) {
					break;
				}
				if (this.isOpen()) {
					this.pipeline().fireChannelRead(msg);
					any = true;
				} else {
					ReferenceCountUtil.release(msg);
				}
			}
			if (any && this.isOpen()) {
				this.pipeline().fireChannelReadComplete();
			}
		} finally {
			this.reading = false;
		}
		if (this.closeWhenRead && this.isOpen()) {
			if (this.closer == null) {
				this.close();
			} else {
				this.closeWhenRead = false;
				this.closer.accept(this::close);
			}
		}
	}

	/** Reads and runs timers, for example the 30 seconds without an answer. */
	public void pump() {
		if (this.source != null) {
			boolean ended = this.sourceEnded.getAsBoolean(); // first, so nothing that came before the end is missed
			byte[] data = this.source.get();
			if (data != null) {
				this.arriveBytes(data);
			}
			this.closeWhenRead |= ended;
		}
		this.read0();
		if (this.isOpen()) {
			this.runPendingTasks();
		}
	}

	/** Every frame. */
	public static void pumpAll() {
		if (pumped.isEmpty()) {
			return;
		}
		List<WebLink> now;
		synchronized (pumped) {
			now = new ArrayList<>(pumped);
		}
		for (WebLink link : now) {
			if (link.isRegistered()) {
				link.pump();
			}
			if (!link.isOpen()) {
				synchronized (pumped) {
					pumped.remove(link);
				}
			}
		}
	}

	@Override
	protected void handleOutboundMessage(Object msg) {
		this.out.accept(msg);
	}

	@Override
	protected void doClose() throws Exception {
		boolean first = this.isOpen();
		super.doClose();
		Runnable r = this.onClose;
		if (first && r != null) {
			this.onClose = null;
			r.run();
		}
	}
}
