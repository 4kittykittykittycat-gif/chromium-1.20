package eaglercraftonline;

import net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;

/**
 * In the main menu the game asks a server that only exists in the page (server-net.js). That makes its network classes ready, which
 * only one thread may do, so no real server has to go first. And the page learns the version, to ask the real ones right away.
 */
public final class ServerPings {
	private static boolean begun;

	private ServerPings() {
	}

	public static void warmUp() {
		if (begun) return;
		begun = true;
		Thread t = new Thread(() -> {
			try {
				WispTcp.first();
				ping(new ServerStatusPinger(), new ServerData("", "warm-up.invalid:1", ServerData.Type.OTHER));
			} catch (Throwable e) {
				System.out.println("the first try: " + e);
			}
		}, "Server Pinger warm-up");
		t.setDaemon(true);
		t.start();
	}

	private static void ping(ServerStatusPinger p, ServerData d) throws Exception {
		p.pingServer(d, () -> {
		});
	}
}
