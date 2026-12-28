package net.lax1dude.eaglercraft.v1_8.minecraft;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.serialization.Dynamic;
import io.netty.channel.ChannelPipeline;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import eaglercraftonline.RealmGuard;
import eaglercraftonline.RealmPeers;
import net.lax1dude.eaglercraft.v1_8.internal.IPCPacketData;
import net.lax1dude.eaglercraft.v1_8.sp.server.internal.ServerPlatformSingleplayer;
import net.minecraft.CrashReport;
import net.minecraft.Util;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.server.network.MemoryServerHandshakePacketListenerImpl;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelDataAndDimensions;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The world's side of single player. It runs in a worker, a thread of its own in the browser, so making new land never
 * holds up the picture. The page's side is WorldClient. Three kinds of messages go between them: "w" orders and news as
 * text, "d" the player's ordinary Java packets, "g" and a number the packets of a realm guest.
 */
public final class WorldHost {

	private static final Logger LOGGER = LoggerFactory.getLogger("WorldHost");

	private WorldHost() {
	}

	private static volatile int renderDistance = 8;
	private static volatile int simulationDistance = 8;
	private static volatile float entityScale = 1.0F;
	private static volatile boolean paused;
	private static boolean stopping;
	/** The tab is in the background. Alone in the world, that is a pause; with guests the world goes on. */
	private static volatile boolean hidden;
	private static long lastAlive;
	private static GameProfile owner = new GameProfile(new UUID(0L, 0L), "Player");

	private static IntegratedServer server;
	private static WebLink player;
	private static boolean saidReady;
	private static boolean saidStopped;
	private static final ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);

	// ---- what the server asks

	public static GameProfile owner() {
		return owner;
	}

	public static int renderDistance() {
		return RealmGuard.isOpen() ? Math.min(renderDistance, 6) : renderDistance; // guests get chunks too
	}

	public static int simulationDistance() {
		return simulationDistance;
	}

	public static float entityScale() {
		return entityScale;
	}

	public static boolean isPaused() {
		return paused || hidden && !RealmGuard.isOpen();
	}

	public static File directory() {
		return new File(".");
	}

	/** An empty file in worlds that were made with this version. They have no chunks from before 1.18. */
	private static final String MADE_HERE = "made_in_1.20.4";
	private static boolean madeHere;

	public static boolean madeHere() {
		return madeHere;
	}

	public static void markNew(Path world) {
		try {
			Files.write(world.resolve(MADE_HERE), new byte[0]);
		} catch (IOException e) {
			LOGGER.warn("This world will open slower: {}", e.toString());
		}
	}

	/** Everything up to the last save is in the browser's storage now. */
	public static void kept() {
		if (busyFinished + busyUnfinished > 0) {
			LOGGER.info("Saved {} chunks with work going on around them, {} are not finished yet", busyFinished, busyUnfinished);
			busyFinished = busyUnfinished = 0;
		}
		say("kept");
		if (askedToSave) {
			askedToSave = false;
			say("safe"); // the page may be closed now (index.html waits for this)
		}
	}

	private static volatile boolean askedToSave;

	private static int busyFinished, busyUnfinished;

	/** An automatic save met a chunk that Minecraft would have skipped. */
	public static void busyChunk(boolean finished) {
		if (finished) {
			busyFinished++;
		} else {
			busyUnfinished++;
		}
	}

	private static long saidUnsaved;

	/** Part of the world could not be written, nearly always because the browser's storage is full. The player must know. */
	public static void notSaved(Throwable why) {
		long now = System.currentTimeMillis();
		if (now - saidUnsaved > 60000L) {
			saidUnsaved = now;
			say("unsaved");
		}
	}

	public static void crashed(CrashReport report) {
		say("crash\t" + report.getFriendlyReport());
	}

	// ---- messages

	private static void say(String news) {
		flush();
		ServerPlatformSingleplayer.sendDataBatch("w", news.getBytes(StandardCharsets.UTF_8));
	}

	/** One message for everything since the last time: a packet each would cost more than the packets. */
	private static void flush() {
		if (out.size() > 0) {
			byte[] all = out.toByteArray();
			out.reset();
			ServerPlatformSingleplayer.sendDataBatch("d", all);
		}
	}

	private static void send(byte[] data) {
		out.write(data, 0, data.length);
		if (out.size() > 1 << 18) {
			flush();
		}
	}

	/** The worker's main thread. Never returns. */
	public static void run() throws InterruptedException {
		// before the server's thread exists: it could still be busy making this class when the first packet comes in here,
		// and TeaVM shows a half made class to other threads. The world stopped while it opened (B-1214)
		io.netty.buffer.Unpooled.buffer(1);
		RealmPeers.setOut((stream, data) -> ServerPlatformSingleplayer.sendDataBatch("g" + stream, data));
		say("booted");
		while (true) {
			List<IPCPacketData> messages = ServerPlatformSingleplayer.recieveAllPacket();
			if (messages != null) {
				for (IPCPacketData m : messages) {
					if (m.channel.equals("d")) {
						if (player != null) {
							player.arriveBytes(m.contents);
						}
					} else if (m.channel.equals("w")) {
						String order = new String(m.contents, StandardCharsets.UTF_8);
						try {
							order(order.split("\t", -1));
						} catch (Throwable t) {
							LOGGER.error("Could not do \"{}\"", order.split("\t")[0], t);
							crashed(CrashReport.forThrowable(t, "Starting the world"));
							say("stopped");
						}
					} else if (m.channel.startsWith("g")) {
						RealmPeers.data(Integer.parseInt(m.channel.substring(1)), m.contents);
					}
				}
			}
			WebLink.pumpAll();
			if (stopping && server != null && (player == null || !player.isOpen() || !player.isLeaving())) {
				stopping = false;
				server.halt(false);
			}
			if (server != null) {
				if (!saidReady && server.isReady()) {
					saidReady = true;
					say("ready");
				}
				if (!saidStopped && server.isShutdown()) {
					saidStopped = true;
					say("stopped");
				}
			}
			long now = System.currentTimeMillis();
			if (now - lastAlive > 2000L || now < lastAlive) {
				lastAlive = now;
				say("alive");
			}
			flush();
			Thread.sleep(1L);
		}
	}

	private static void order(String[] a) throws Exception {
		switch (a[0]) {
			case "start" -> {
				owner = new GameProfile(UUID.fromString(a[4]), a[3]);
				start(Path.of(a[1]), a[2], "1".equals(a[5]));
			}
			case "options" -> {
				renderDistance = Integer.parseInt(a[1]);
				simulationDistance = Integer.parseInt(a[2]);
				entityScale = Float.parseFloat(a[3]);
				paused = "1".equals(a[4]);
			}
			case "join" -> join();
			case "leave" -> {
				if (player != null) {
					player.closeWhenDone(server::execute); // a slow world may still have to place the last block
				}
			}
			case "stop" -> {
				stopping = true;
			}
			case "save" -> {
				if (server != null) {
					server.execute(() -> {
						askedToSave = true;
						server.saveEverything(true, false, false);
					});
				}
			}
			case "hidden" -> hidden = "1".equals(a[1]);
			case "realm" -> {
				RealmGuard.setOpen("1".equals(a[1]), "1".equals(a[2]));
				if ("0".equals(a[1])) {
					RealmPeers.closeAll();
				}
			}
			case "open" -> RealmPeers.open(server, Integer.parseInt(a[1]));
			case "close" -> RealmPeers.close(Integer.parseInt(a[1]));
			case "hold" -> RealmPeers.pause("1".equals(a[1]));
			default -> LOGGER.warn("Unknown order {}", a[0]);
		}
	}

	private static void start(Path saves, String level, boolean safeMode) throws Exception {
		madeHere = Files.exists(saves.resolve(level).resolve(MADE_HERE));
		LevelStorageSource source = new LevelStorageSource(saves, saves.resolveSibling("backups"),
			LevelStorageSource.parseValidator(Path.of("allowed_symlinks.txt")), DataFixers.getDataFixer());
		LevelStorageSource.LevelStorageAccess access = source.createAccess(level);
		Dynamic<?> data = access.getDataTag();
		PackRepository packs = ServerPacksSource.createPackRepository(access);
		WorldLoader.InitConfig config = new WorldLoader.InitConfig(LevelStorageSource.getPackConfig(data, packs, safeMode), Commands.CommandSelection.INTEGRATED, 2);
		WorldStem stem = Util.<WorldStem>blockUntilDone(main -> WorldLoader.load(config, context -> {
			Registry<LevelStem> dimensions = context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM);
			LevelDataAndDimensions d = LevelStorageSource.getLevelDataAndDimensions(data, context.dataConfiguration(), dimensions, context.datapackWorldgen());
			return new WorldLoader.DataLoadOutput<>(d.worldData(), d.dimensions().dimensionsRegistryAccess());
		}, WorldStem::new, Util.backgroundExecutor(), main)).get();
		Services services = Services.create(new YggdrasilAuthenticationService(Proxy.NO_PROXY), directory());
		GameProfileCache.setUsesAuthentication(false);
		server = MinecraftServer.spin(thread -> {
			IntegratedServer s = new IntegratedServer(thread, null, access, packs, stem, services, Progress::new);
			services.profileCache().setExecutor(s);
			SkullBlockEntity.setup(services, s);
			return s;
		});
	}

	private static void join() {
		player = WebLink.bytes(WorldHost::send, () -> {
		}).asMemory();
		ChannelPipeline pipeline = player.pipeline();
		Connection.configureSerialization(pipeline, PacketFlow.SERVERBOUND, null);
		Connection c = new Connection(PacketFlow.SERVERBOUND);
		c.configurePacketHandler(pipeline);
		c.setListenerForServerboundHandshake(new MemoryServerHandshakePacketListenerImpl(server, c));
		server.getConnection().getConnections().add(c);
		player.start();
	}

	/** Tells the page how far the first chunks are, for the loading screen. */
	private static final class Progress implements ChunkProgressListener {
		Progress(int radius) {
			say("progress\t" + radius);
		}

		@Override
		public void updateSpawnPos(ChunkPos p) {
			say("spawn\t" + p.x + "\t" + p.z);
		}

		@Override
		public void onStatusChange(ChunkPos p, @Nullable ChunkStatus status) {
			if (!saidReady) {
				say("chunk\t" + p.x + "\t" + p.z + "\t" + (status == null ? -1 : BuiltInRegistries.CHUNK_STATUS.getId(status)));
			}
		}

		@Override
		public void start() {
			say("begin");
		}

		@Override
		public void stop() {
			say("end");
		}
	}
}
