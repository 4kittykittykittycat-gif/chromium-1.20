package net.lax1dude.eaglercraft.v1_8.minecraft;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.DefaultChannelPromise;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.util.concurrent.ImmediateEventExecutor;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/** Java servers over the player's Wisp region. The page side is server-net.js. */
public final class WispTcp {


	private WispTcp() {
	}

	@JSBody(params = "address", script = "return window.__eoTcpOpen(address);")
	private static native JSObject open(String address);

	@JSBody(params = "address", script = "return window.__eoPingOpen(address);")
	private static native JSObject openPing(String address);

	@JSBody(params = "c", script = "return c.state;")
	private static native int state(JSObject c);

	@JSBody(params = "c", script = "return c.error;")
	private static native String error(JSObject c);

	@JSBody(params = "c", script = "return c.arrived.length > 0;")
	private static native boolean waiting(JSObject c);

	@JSBody(params = "c", script = "var b = c.take(); return new Int8Array(b.buffer, b.byteOffset, b.length);")
	private static native Int8Array take(JSObject c);

	@JSBody(params = { "c", "data" }, script = "c.send(data.slice().buffer);")
	private static native void send(JSObject c, Int8Array data);

	@JSBody(params = "c", script = "c.close();")
	private static native void close(JSObject c);

	@JSBody(params = "host", script = "return window.__eoSrvStart(host);")
	private static native JSObject srvStart(String host);

	@JSBody(params = "url", script = "return window.__eoTextureStart(url);")
	private static native JSObject textureStart(String url);

	@JSBody(params = "url", script = "return window.__eoEaglerAddress(url);")
	private static native String eaglerAddress(String url);

	private static int firstOne; // 0: nobody has connected yet, 1: the first one is on its way, 2: done
	private static long firstSince;

	/** ServerPings makes the first one, to a server that always answers. */
	public static void first() {
		firstOne = 1;
		firstSince = System.currentTimeMillis();
	}

	/**
	 * The very first connection goes alone, for as long as its answer takes. It sets up many of the game's network classes,
	 * and a second thread would find them half finished: then servers in the list stay at "Pinging..." for good.
	 */
	private static void waitForFirst() {
		if (firstOne == 0) {
			firstOne = 1;
			firstSince = System.currentTimeMillis();
			return;
		}
		while (firstOne == 1 && System.currentTimeMillis() - firstSince < 6000L) {
			sleep();
		}
		firstOne = 2;
	}

	/** Only asked for the server list. The page asks all servers at once and remembers their answers, so nothing waits here. */
	private static boolean forList() {
		return Thread.currentThread().getName().startsWith("Server Pinger");
	}

	/** An Eaglercraft server's address starts with wss:// (or ws://). The game's own parser gets a short name for it. */
	public static String address(String typed) {
		String t = typed == null ? "" : typed.replaceAll("[\\s\\u200b\\ufeff]+", "");
		if (t.regionMatches(true, 0, "wss://", 0, 6) || t.regionMatches(true, 0, "ws://", 0, 5)) {
			return eaglerAddress(t);
		}
		int i = t.indexOf("://"); // a link from the browser: only the name in it counts
		if (i >= 0) {
			t = t.substring(i + 3);
		}
		i = t.indexOf('/');
		return i >= 0 ? t.substring(0, i) : t;
	}

	@JSBody(params = "a", script = "return a.done;")
	private static native boolean textureDone(JSObject a);

	@JSBody(params = "a", script = "return a.data;")
	private static native Int8Array textureData(JSObject a);

	/** A player's skin or cape as a PNG, or null. Waits, so never call it on the game's own thread. */
	@Nullable
	public static byte[] texture(String url) {
		JSObject a = textureStart(url);
		while (!textureDone(a)) {
			sleep();
		}
		Int8Array data = textureData(a);
		return data == null ? null : data.copyToJavaArray();
	}

	@JSBody(params = { "url", "most" }, script = "return window.__eoDownloadStart(url, most);")
	private static native JSObject downloadStart(String url, int most);

	/** A server's pack. Waits, so never call it on the game's own thread. */
	public static byte[] download(String url, int most) throws IOException {
		JSObject a = downloadStart(url, most);
		while (!textureDone(a)) {
			sleep();
		}
		Int8Array data = textureData(a);
		if (data == null) {
			throw new IOException("The pack could not be downloaded: " + error(a));
		}
		return data.copyToJavaArray();
	}

	@JSBody(params = "serverId", script = "return window.__eoJoinStart(serverId);")
	private static native JSObject joinStart(String serverId);

	/** Tells Minecraft's session server that the signed-in account joins. "" when that worked, else why not. */
	public static String join(String serverId) throws InterruptedException {
		JSObject a = joinStart(serverId);
		while (srvAnswer(a) == null) {
			Thread.sleep(20L);
		}
		return srvAnswer(a);
	}

	@JSBody(params = "a", script = "return a.answer;")
	private static native String srvAnswer(JSObject a);

	/** Where a server really is. Waits a little, so never call it on the game's own thread. */
	public static Optional<ResolvedServerAddress> resolve(ServerAddress asked) {
		String host = asked.getHost();
		int port = asked.getPort();
		if (port == 25565 && forList()) {
			waitForFirst(); // and the page looks for the record itself
		} else if (port == 25565) {
			waitForFirst();
			JSObject a = srvStart(host);
			String answer;
			while ((answer = srvAnswer(a)) == null) {
				sleep();
			}
			int i = answer.lastIndexOf(':');
			if (i > 0) {
				host = answer.substring(0, i);
				port = Integer.parseInt(answer.substring(i + 1));
			}
		}
		InetSocketAddress address = InetSocketAddress.createUnresolved(host, port);
		return Optional.of(new ResolvedServerAddress() {
			@Override
			public String getHostName() {
				return address.getHostString();
			}

			@Override
			public String getHostIp() {
				return address.getHostString();
			}

			@Override
			public int getPort() {
				return address.getPort();
			}

			@Override
			public InetSocketAddress asInetSocketAddress() {
				return address;
			}
		});
	}

	private static void sleep() {
		try {
			Thread.sleep(10L);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Opens a connection. Returns at once, the answer comes through the future. */
	public static ChannelFuture connect(InetSocketAddress address, Consumer<ChannelPipeline> setup) {
		String to = address.getHostString() + ":" + address.getPort();
		JSObject tcp = forList() && !to.endsWith(".eagler.invalid:443") ? openPing(to) : open(to);
		WebLink link = WebLink.bytes(data -> send(tcp, Int8Array.fromJavaArray(data)), () -> close(tcp));
		link.pipeline().addLast("timeout", new ReadTimeoutHandler(30));
		setup.accept(link.pipeline());
		DefaultChannelPromise promise = new DefaultChannelPromise(link, ImmediateEventExecutor.INSTANCE);
		Thread t = new Thread(() -> {
			while (state(tcp) == 0 && !promise.isCancelled()) {
				sleep();
			}
			if (promise.isCancelled()) {
				close(tcp);
				return;
			}
			if (state(tcp) == 2 && !waiting(tcp)) {
				firstOne = 2;
				String why = error(tcp);
				promise.tryFailure(new IOException(why.isEmpty() ? "The server closed the connection" : why));
				return;
			}
			boolean[] answered = new boolean[1];
			link.source(() -> {
				if (answered[0]) {
					firstOne = 2; // asked again, so the first answer has been handled
				}
				if (!waiting(tcp)) {
					return null;
				}
				answered[0] = true;
				return take(tcp).copyToJavaArray();
			}, () -> {
				if (state(tcp) != 2) {
					return false;
				}
				firstOne = 2;
				String why = error(tcp);
				if (!why.isEmpty() && !waiting(tcp) && link.pipeline().get("packet_handler") instanceof Connection c && c.isConnected()) {
					c.disconnect(Component.literal(why)); // otherwise the player only reads "Disconnected"
				}
				return true;
			});
			link.start();
			if (!promise.trySuccess()) {
				link.close();
			}
		}, "Wisp connection");
		t.setDaemon(true);
		t.start();
		return promise;
	}

}
