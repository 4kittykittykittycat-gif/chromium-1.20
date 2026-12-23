package eaglercraftonline;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Realms > Players & Bans: kick, ban, unban, and reset a guest's Secure Mode login. */
public class RealmPlayersScreen extends Screen {
	private static final int ROWS = 5, BAN_ROWS = 4;
	private final Screen parent;
	private List<String> lastGuests = new ArrayList<>(), lastBans = new ArrayList<>();
	private int ticks;

	public RealmPlayersScreen(Screen parent) {
		super(Component.literal("Players & Bans"));
		this.parent = parent;
	}

	private List<String> guests() {
		List<String> out = new ArrayList<>();
		if (this.minecraft.getConnection() == null || this.minecraft.player == null) return out;
		String me = this.minecraft.player.getGameProfile().getName();
		for (PlayerInfo i : this.minecraft.getConnection().getOnlinePlayers()) {
			String n = i.getProfile().getName();
			if (n != null && !n.equalsIgnoreCase(me)) out.add(n);
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	private int rows() {
		return Math.min(ROWS, this.lastGuests.size());
	}

	private int banY() {
		return 52 + Math.max(1, this.rows()) * 22 + 26;
	}

	/** Banned rows that fit above Done. */
	private int banRows() {
		return Math.max(0, Math.min(Math.min(BAN_ROWS, this.lastBans.size()), (this.height - 30 - this.banY()) / 22));
	}

	private void button(String text, int x, int y, int w, Runnable r) {
		this.addRenderableWidget(Button.builder(Component.literal(text), b -> r.run()).bounds(x, y, w, 20).build());
	}

	@Override
	protected void init() {
		this.lastGuests = this.guests();
		this.lastBans = new ArrayList<>(RealmHost.bans);
		int cx = this.width / 2, y = 52;
		for (int k = 0; k < this.rows(); k++) {
			final String n = this.lastGuests.get(k);
			this.button("Kick", cx + 2, y + k * 22, 44, () -> RealmHost.hostCommand("kick " + n));
			this.button("\u00a7cBan", cx + 48, y + k * 22, 44, () -> {
				RealmHost.hostCommand("ban " + n);
				RealmHost.hostCommand("bans");
			});
			this.button("Reset login", cx + 94, y + k * 22, 64, () -> RealmHost.hostCommand("reset " + n));
		}
		for (int k = 0; k < this.banRows(); k++) {
			final String n = this.lastBans.get(k);
			this.button("Unban", cx + 48, this.banY() + k * 22, 110, () -> {
				RealmHost.hostCommand("unban " + n);
				RealmHost.hostCommand("bans");
			});
		}
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(cx - 100, this.height - 28, 200, 20).build());
	}

	@Override
	public void tick() {
		if (this.ticks++ == 0 || this.ticks % 100 == 0) RealmHost.hostCommand("bans");
		if (!this.guests().equals(this.lastGuests) || !RealmHost.bans.equals(this.lastBans)) this.rebuildWidgets();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int cx = this.width / 2, x = cx - 158, y = 52, by = this.banY(), shown = this.banRows();
		g.drawCenteredString(this.font, this.title, cx, 12, 0xFFFFFFFF);
		String hint = "Reset login lets a guest who forgot their password /register again.";
		g.drawCenteredString(this.font, this.font.width(hint) > this.width - 6 ? "Reset login: a guest can /register again." : hint, cx, 25, 0xFFA0A0A0);
		g.drawString(this.font, "\u00a7lIn your realm", x, y - 12, 0xFFFFFFFF);
		if (this.lastGuests.isEmpty()) g.drawString(this.font, "Nobody has joined yet.", x, y + 6, 0xFFA0A0A0);
		for (int k = 0; k < this.rows(); k++) g.drawString(this.font, this.lastGuests.get(k), x, y + k * 22 + 6, 0xFFFFFFFF);
		if (this.lastGuests.size() > ROWS) g.drawString(this.font, "+" + (this.lastGuests.size() - ROWS) + " more: /realm kick|ban|reset <name>", x, y + ROWS * 22 + 2, 0xFF7F7F86);
		g.drawString(this.font, "\u00a7lBanned", x, by - 12, 0xFFFFFFFF);
		if (this.lastBans.isEmpty()) g.drawString(this.font, "Nobody is banned.", x, by + 6, 0xFFA0A0A0);
		for (int k = 0; k < shown; k++) g.drawString(this.font, this.lastBans.get(k), x, by + k * 22 + 6, 0xFFFF5555);
		if (this.lastBans.size() > shown) g.drawString(this.font, "+" + (this.lastBans.size() - shown) + " more: /realm unban <name>", x + 60, by - 12, 0xFF7F7F86);
	}
}
