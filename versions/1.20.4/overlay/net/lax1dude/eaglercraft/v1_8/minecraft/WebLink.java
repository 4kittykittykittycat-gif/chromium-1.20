package net.lax1dude.eaglercraft.v1_8.minecraft;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.net.SocketAddress;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.Connection;

/**
 * One end of a connection in a browser, where there are no sockets. The game's own packet code runs on it unchanged.
 * Used three ways: the world in this browser (packets handed over as they are), a server (bytes, over a websocket) and
 * a guest of a realm (bytes, over the hub).
 */
public final class WebLink extends EmbeddedChannel {

	/** Links that carry bytes from the page. They are read once per frame. */
	private static final List<WebLink> pumped = new ArrayList<>();

	private final boolean memory;
	private final ArrayDeque<Object> arrived = new ArrayDeque<>();
	private boolean reading;
	private boolean closeWhenRead;
	private Consumer<Object> out;
	private Runnable onClose;
	private Supplier<byte[]> source;
	private BooleanSupplier sourceEnded;

	private WebLink(boolean memory) {
		super(false, false);
		this.memory = memory;
	}

	/** The world's half of a connection. Every connect() makes a new player's connection. */
	public abstract static class Local extends SocketAddress {
		/** Adds the server's packet handling to its end. */
		protected abstract void accept(WebLink server);

		public final void connect(Consumer<WebLink> clientSetup) {
			WebLink client = new WebLink(true), server = new WebLink(true);
			client.out = server::arrive;
			server.out = client::arrive;
			client.onClose = server::closeFromOtherSide;
			server.onClose = client::closeFromOtherSide;
			Connection.setInitialProtocolAttributes(client);
			Connection.setInitialProtocolAttributes(server);
			this.accept(server);
			clientSetup.accept(client);
			server.start();
			client.start();
		}

		@Override
		public String toString() {
			return "local";
		}
	}

	/** A connection of bytes. Call start() once the packet handling has been added. */
	public static WebLink bytes(Consumer<byte[]> send, Runnable onClose) {
		WebLink link = new WebLink(false);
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

	private void closeFromOtherSide() {
		this.closeWhenRead = true;
		this.read0();
	}

	private void arrive(Object msg) {
		synchronized (this.arrived) {
			this.arrived.addLast(msg);
		}
		this.read0();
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
			this.close();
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
