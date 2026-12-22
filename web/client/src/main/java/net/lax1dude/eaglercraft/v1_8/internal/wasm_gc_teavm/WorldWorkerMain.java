package net.lax1dude.eaglercraft.v1_8.internal.wasm_gc_teavm;

import java.io.PrintStream;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.teavm.EPKFileEntry;
import net.lax1dude.eaglercraft.v1_8.internal.teavm.WorkerFilesystemBridge;
import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted;
import net.lax1dude.eaglercraft.v1_8.minecraft.WorldHost;
import net.lax1dude.eaglercraft.v1_8.sp.server.internal.ServerPlatformSingleplayer;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Starts the world's thread. The page sends one text first, with the addresses of the game's files. */
final class WorldWorkerMain {

	private WorldWorkerMain() {
	}

	@JSFunctor
	private interface Text extends JSObject {
		void accept(String text);
	}

	@JSBody(params = "text", script = "self.onmessage = function (e) { var d = e.data; if (!d || d.eaglerFsReply === true) return;"
		+ " if (typeof d.meta === 'string') text(d.meta); else if (self.__eaglerXOnMessage) self.__eaglerXOnMessage(e); };")
	private static native void listen(Text text);

	@JSBody(params = "text", script = "self.postMessage({ meta: text });")
	private static native void tell(String text);

	private static boolean started;

	static void main() {
		ServerPlatformSingleplayer.register(); // orders may come at once, they wait in its list
		listen(text -> {
			if (text.startsWith("role:server") && !started) {
				started = true;
				new Thread(() -> run(text.substring(text.indexOf('\u0001') + 1)), "World worker").start();
			} else if (text.startsWith("server-worker:health-probe:")) {
				tell("server-worker:health-ok:" + text.substring("server-worker:health-probe:".length()));
			}
		});
	}

	private static void run(String files) {
		try {
			System.setProperty("eagler.hosted", "true");
			System.setProperty("io.netty.allocator.type", "unpooled");
			// these two, because the game puts others in their place that send everything back to the log
			PrintStream out = System.out, err = System.err;
			org.slf4j.LoggerFactory.setEaglerRedirector((line, error) -> (error != null && error ? err : out).println(line));
			WorkerFilesystemBridge.initializeWorker();
			ServerPlatformSingleplayer.initializeContext();
			PlatformRuntime.mountWorkerFilesystem(ServerPlatformSingleplayer.getWorldsDatabase());
			String[] parts = files.split("\u0002");
			EPKFileEntry[] entries = new EPKFileEntry[parts.length];
			for (int i = 0; i < parts.length; i++) {
				String[] p = parts[i].split("\u0003", -1);
				entries[i] = new EPKFileEntry(p[0], p.length > 1 ? p[1] : "");
			}
			PlatformRuntime.populateWorkerAssets(entries);
			PlatformRuntime.getAssetsMapTeaVM().keySet().removeIf(name -> name.startsWith("assets/") && !name.startsWith("assets/minecraft/lang/en_us"));
			EaglerHosted.webAssetMapSupplier = PlatformRuntime::getAssetsMapTeaVM;
			SharedConstants.tryDetectVersion();
			Bootstrap.bootStrap();
			WorldHost.run();
		} catch (Throwable t) {
			t.printStackTrace();
			tell("server-worker:boot-error: " + t);
		}
	}
}
