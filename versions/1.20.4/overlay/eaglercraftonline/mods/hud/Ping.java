package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class Ping extends HudMod.Lines {
	public Ping() {
		super("ping", "Ping", "How far the server is", false, 0.0, 0.14);
	}

	@Override
	protected String[] lines(boolean example) {
		if (mc.player == null || mc.player.connection == null) return example ? new String[] { "32 ms" } : new String[0];
		if (mc.hasSingleplayerServer() && !example) return new String[0];
		PlayerInfo i = mc.player.connection.getPlayerInfo(mc.player.getUUID());
		return new String[] { (i == null ? 0 : i.getLatency()) + " ms" };
	}
}
