package net.lax1dude.eaglercraft.v1_8.minecraft;

import eaglercraftonline.WorldCrashedScreen;
import io.netty.channel.ChannelPipeline;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import javax.annotation.Nullable;
import net.lax1dude.eaglercraft.v1_8.internal.IPCPacketData;
import net.lax1dude.eaglercraft.v1_8.sp.internal.ClientPlatformSingleplayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.world.level.ChunkPos;

/** The page's side of single player, see WorldHost. */
public final class WorldClient {

	private WorldClient() {
	}

	/** A realm guest's packets from the world. */
	public interface GuestOut {
		void send(int stream, byte[] data);
	}

	private static boolean active;
	private static boolean ready;
	private static boolean stopped;
	private static String level = "";
	private static String lastOptions = "";
	private static StoringChunkProgressListener progress;
	private static WebLink link;
	private static final ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
	public static GuestOut guestOut;

	/** A world is running in this browser. */
	public static boolean active() {
		return active;
	}

	public static boolean ready() {
		return ready;
	}

	@Nullable
	public static StoringChunkProgressListener progress() {
		return progress;
	}

	/** The picture of the world in the list. */
	public static Path icon() {
		return Minecraft.getInstance().getLevelSource().getLevelPath(level).resolve("icon.png");
	}

	/** The world's thread says something at least every 2 seconds, so this long without a word means it is gone. */
	private static final long SILENT_LIMIT = 120000L;
	private static long silent;
	private static int saves;
	private static boolean warm;
	@Nullable
	private static String crash;
	private static long crashedAt;
	private static long lastPump;

	public static void order(String text) {
		if (active) {
			flush();
			ClientPlatformSingleplayer.sendDataBatch("w", text.getBytes(StandardCharsets.UTF_8));
		}
	}

	public static void guestData(int stream, byte[] data) {
		if (active) {
			ClientPlatformSingleplayer.sendDataBatch("g" + stream, data);
		}
	}

	private static void flush() {
		if (out.size() > 0) {
			byte[] all = out.toByteArray();
			out.reset();
			ClientPlatformSingleplayer.sendDataBatch("d", all);
		}
	}

	/** Starts the world's thread while the player still looks at the list of worlds: that is 10 to 20 seconds less to wait. */
	public static void warmUp() {
		if (!active && !warm) {
			ClientPlatformSingleplayer.recieveAllPacket();
			ClientPlatformSingleplayer.startIntegratedServer(false);
			warm = true;
		}
	}

	/** The player does something else, so its memory is better used there. */
	public static void coolDown() {
		if (warm) {
			warm = false;
			ClientPlatformSingleplayer.killWorker();
		}
	}

	public static void start(String levelId) {
		Minecraft mc = Minecraft.getInstance();
		User user = mc.getUser();
		level = levelId;
		silent = 0L;
		saves = 0;
		lastPump = System.currentTimeMillis();
		ready = false;
		crash = null;
		crashedAt = 0L;
		stopped = false;
		progress = null;
		link = null;
		lastOptions = "";
		out.reset();
		if (!warm) {
			ClientPlatformSingleplayer.recieveAllPacket(); // nothing from an earlier world
			ClientPlatformSingleplayer.startIntegratedServer(false);
		}
		warm = false;
		active = true;
		options();
		order("start\t" + mc.getLevelSource().getBaseDir() + "\t" + levelId + "\t" + user.getName() + "\t" + user.getProfileId() + "\t0");
	}

	/** The connection to the world. Real packets, exactly like a server. */
	public static Connection connect() {
		Connection c = new Connection(PacketFlow.CLIENTBOUND);
		order("join");
		link = WebLink.bytes(data -> out.write(data, 0, data.length), () -> order("leave"));
		ChannelPipeline pipeline = link.pipeline();
		Connection.configureSerialization(pipeline, PacketFlow.CLIENTBOUND, null);
		c.configurePacketHandler(pipeline);
		link.start();
		return c;
	}

	private static void options() {
		Minecraft mc = Minecraft.getInstance();
		String now = "options\t" + mc.options.renderDistance().get() + "\t" + mc.options.simulationDistance().get() + "\t"
			+ mc.options.entityDistanceScaling().get().floatValue() + "\t" + (mc.isPaused() ? 1 : 0);
		if (!now.equals(lastOptions)) {
			lastOptions = now;
			order(now);
		}
	}

	/** How often this world has been saved since it was opened. */
	public static int saves() {
		return saves;
	}

	/** The report when the world's thread has crashed. Only given out once. */
	@Nullable
	public static String takeCrash() {
		String report = crash;
		crash = null;
		return report;
	}

	/** Every frame. */
	public static void pump() {
		if (crash != null && ready) { // while a world is still opening, Minecraft.eoLoadWorld looks for this itself
			WorldCrashedScreen screen = new WorldCrashedScreen(takeCrash());
			Minecraft mc = Minecraft.getInstance();
			mc.tell(() -> {
				if (mc.level != null) {
					mc.disconnect(screen);
				} else {
					mc.setScreen(screen);
				}
			});
		}
		if (!active) {
			return;
		}
		options();
		List<IPCPacketData> messages = ClientPlatformSingleplayer.recieveAllPacket();
		long now = System.currentTimeMillis();
		silent += Math.min(Math.max(now - lastPump, 0L), 250L); // only time in which the page itself was awake
		lastPump = now;
		if (messages != null && !messages.isEmpty()) {
			silent = 0L;
			for (IPCPacketData m : messages) {
				if (m.channel.equals("d")) {
					if (link != null) {
						link.arriveBytes(m.contents);
					}
				} else if (m.channel.equals("w")) {
					news(new String(m.contents, StandardCharsets.UTF_8));
				} else if (m.channel.startsWith("g") && guestOut != null) {
					guestOut.send(Integer.parseInt(m.channel.substring(1)), m.contents);
				}
			}
		}
		if (link != null && link.isOpen()) {
			link.pump();
		}
		flush();
		if (silent > SILENT_LIMIT && !stopped) {
			news("crash\tDescription: The world gave no sign of life for " + SILENT_LIMIT / 1000L + " seconds");
			stopped = true;
		}
	}

	/** The tab went to the background or came back. Going away saves the world, since it may never come back. */
	public static void hidden(boolean hidden) {
		order("hidden\t" + (hidden ? 1 : 0));
		if (hidden) {
			order("save");
		}
	}

	private static void news(String text) {
		String[] a = text.split("\t", -1);
		switch (a[0]) {
			case "progress" -> progress = new StoringChunkProgressListener(Integer.parseInt(a[1]));
			case "begin" -> progress.start();
			case "spawn" -> progress.updateSpawnPos(new ChunkPos(Integer.parseInt(a[1]), Integer.parseInt(a[2])));
			case "chunk" -> {
				int status = Integer.parseInt(a[3]);
				progress.onStatusChange(new ChunkPos(Integer.parseInt(a[1]), Integer.parseInt(a[2])), status < 0 ? null : BuiltInRegistries.CHUNK_STATUS.byId(status));
			}
			case "end" -> progress.stop();
			case "ready" -> ready = true;
			case "stopped" -> stopped = true;
			case "kept" -> saves++;
			case "unsaved" -> {
				org.slf4j.LoggerFactory.getLogger("WorldClient").warn("Your world is NOT being saved: the browser has no space left");
				SystemToast.add(Minecraft.getInstance().getToasts(), SystemToast.SystemToastId.WORLD_ACCESS_FAILURE,
				Component.literal("Your world is NOT being saved"), Component.literal("The browser has no space left. Delete old worlds or free up disk space."));
			}
			case "crash" -> {
				if (crash == null) {
					crash = text.substring(6);
				}
				crashedAt = System.currentTimeMillis(); // it still saves what it can and says "stopped" then
			}
			default -> {
			}
		}
	}

	/** The page has crashed. The world's thread is fine and can still save. */
	public static void stopAfterCrash() {
		if (active && !stopped) {
			order("stop");
		}
	}

	/** Stops the world and waits until everything is saved. Keeps drawing meanwhile. */
	public static void finish(Runnable frame) {
		if (!active) {
			return;
		}
		if (link != null && link.isOpen()) {
			link.close();
		}
		order("stop");
		while (!stopped && (crashedAt == 0L || System.currentTimeMillis() - crashedAt < 20000L)) {
			frame.run(); // pumps
		}
		ClientPlatformSingleplayer.killWorker(); // its memory goes with it
		active = false;
		ready = false;
		link = null;
		progress = null;
	}
}
