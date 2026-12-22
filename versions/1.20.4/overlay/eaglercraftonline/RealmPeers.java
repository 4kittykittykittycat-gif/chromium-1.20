package eaglercraftonline;

import io.netty.channel.ChannelPipeline;
import io.netty.handler.timeout.ReadTimeoutHandler;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.lax1dude.eaglercraft.v1_8.minecraft.WebLink;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerHandshakePacketListenerImpl;

/**
 * Realm guests on the server side. The hub sends each guest's ordinary Java protocol bytes, so a guest is a normal
 * connection to the world in this browser. Runs on the server side: it must not touch client classes.
 */
public final class RealmPeers {
	private RealmPeers() {
	}

	/** Where a guest's bytes go. Empty: the server closed that guest's connection. */
	public interface Out {
		void send(int stream, byte[] data);
	}

	private static final class Peer {
		WebLink link;
		final ArrayDeque<byte[]> held = new ArrayDeque<>();
	}

	private static final Map<Integer, Peer> peers = new LinkedHashMap<>();
	private static Out out;
	private static boolean paused;

	public static void setOut(Out o) {
		out = o;
	}

	public static int count() {
		return peers.size();
	}

	public static void open(MinecraftServer server, int stream) {
		close(stream);
		Peer p = new Peer();
		p.link = WebLink.bytes(data -> {
			if (paused) p.held.addLast(data);
			else out.send(stream, data);
		}, () -> {
			if (peers.remove(stream, p)) {
				while (!p.held.isEmpty()) out.send(stream, p.held.pollFirst()); // the reason they were sent away
				out.send(stream, new byte[0]);
			}
		});
		peers.put(stream, p);
		ChannelPipeline pipeline = p.link.pipeline();
		pipeline.addLast("timeout", new ReadTimeoutHandler(30));
		Connection.configureSerialization(pipeline, PacketFlow.SERVERBOUND, null);
		Connection c = new Connection(PacketFlow.SERVERBOUND);
		c.configurePacketHandler(pipeline);
		c.setListenerForServerboundHandshake(new ServerHandshakePacketListenerImpl(server, c));
		server.getConnection().getConnections().add(c);
		p.link.start();
	}

	public static void data(int stream, byte[] data) {
		Peer p = peers.get(stream);
		if (p != null) p.link.arriveBytes(data);
	}

	/** The guest is gone. */
	public static void close(int stream) {
		Peer p = peers.remove(stream);
		if (p != null) p.link.closeWhenRead();
	}

	public static void closeAll() {
		for (Integer stream : peers.keySet().toArray(new Integer[0])) close(stream);
		paused = false;
	}

	/** The upload is behind: hold the server's packets until it catches up. */
	public static void pause(boolean on) {
		paused = on;
		if (on) return;
		for (Map.Entry<Integer, Peer> e : peers.entrySet()) {
			ArrayDeque<byte[]> held = e.getValue().held;
			while (!held.isEmpty()) out.send(e.getKey(), held.pollFirst());
		}
	}
}
