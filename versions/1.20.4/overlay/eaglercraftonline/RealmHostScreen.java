package eaglercraftonline;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Pause menu > Realms: open this world as a Private (code) or Public (listed) realm. */
public class RealmHostScreen extends Screen {
	private final Screen parent;
	private boolean wasHosting;

	public RealmHostScreen(Screen parent) {
		super(Component.literal("Realms"));
		this.parent = parent;
	}

	static void bigText(GuiGraphics g, Font font, String text, int cx, int y, float scale) {
		g.pose().pushPose();
		g.pose().translate((float) cx, (float) y, 0.0F);
		g.pose().scale(scale, scale, 1.0F);
		g.drawCenteredString(font, text, 0, 0, 0xFFFFFFFF);
		g.pose().popPose();
	}

	private void button(String text, int x, int y, int w, Runnable r) {
		this.addRenderableWidget(Button.builder(Component.literal(text), b -> r.run()).bounds(x, y, w, 20).build());
	}

	@Override
	protected void init() {
		int cx = this.width / 2, cy = this.height / 2;
		this.wasHosting = RealmHost.isHosting();
		if (this.wasHosting) {
			this.button("Copy Code", cx - 100, cy + 24, 98, () -> EaglercraftOnlineNet.call("__eaglercraftOnlineCopy", RealmHost.getCode().toLowerCase() + ".eaglerhost.xyz"));
			this.button("Close Realm", cx + 2, cy + 24, 98, () -> {
				RealmHost.stop();
				this.rebuildWidgets();
			});
			this.button("Players & Bans", cx - 100, cy + 48, 200, () -> this.minecraft.setScreen(new RealmPlayersScreen(this)));
		} else {
			this.addRenderableWidget(Button.builder(Component.literal(secureLabel()), b -> {
				RealmHost.secureChoice = !RealmHost.secureChoice;
				b.setMessage(Component.literal(secureLabel()));
			}).bounds(cx - 100, cy - 30, 200, 20).build());
			this.button("Private", cx - 100, cy + 14, 98, () -> this.open(false));
			this.button("Public", cx + 2, cy + 14, 98, () -> this.open(true));
		}
		int doneY = Math.max(cy + 72, Math.min(this.height / 4 + 144, this.height - 26));
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(cx - 100, doneY, 200, 20).build());
	}

	private void open(boolean makePublic) {
		RealmHost.start(makePublic, RealmHost.secureChoice);
		this.rebuildWidgets();
	}

	private static String secureLabel() {
		return "Secure Mode: " + (RealmHost.secureChoice ? "\u00a7aON" : "\u00a7cOFF");
	}

	@Override
	public void tick() {
		if (RealmHost.isHosting() != this.wasHosting) this.rebuildWidgets();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	/** One centered line, or two when the window is too narrow for it. */
	private void line(GuiGraphics g, String s, int y) {
		int cx = this.width / 2;
		if (this.font.width(s) <= this.width - 6) {
			g.drawCenteredString(this.font, s, cx, y, 0xFFFFFFFF);
			return;
		}
		int cut = s.lastIndexOf(' ', s.length() * 6 / 10);
		String color = s.startsWith("\u00a7") ? s.substring(0, 2) : "";
		g.drawCenteredString(this.font, s.substring(0, cut), cx, y - 5, 0xFFFFFFFF);
		g.drawCenteredString(this.font, color + s.substring(cut + 1), cx, y + 5, 0xFFFFFFFF);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int cx = this.width / 2, cy = this.height / 2;
		g.drawCenteredString(this.font, this.title, cx, 20, 0xFFFFFFFF);
		if (RealmHost.isHosting()) {
			String code = RealmHost.getCode().toLowerCase();
			this.line(g, RealmHost.isSecure() ? "\u00a7aSecure Mode on \u00a77- players must /register or /login" : "\u00a7eSecure Mode off", cy - 66);
			this.line(g, RealmHost.isPublic() ? "\u00a7aPublic realm \u00a77- anyone can find it in Realms" : "\u00a7ePrivate realm \u00a77- only people with the code can join", cy - 52);
			if (code.isEmpty()) g.drawCenteredString(this.font, "\u00a77Opening...", cx, cy - 22, 0xFFFFFFFF);
			else bigText(g, this.font, code, cx, cy - 30, 3.0F);
			this.line(g, "\u00a77Players: \u00a7f" + RealmHost.players() + "\u00a77   Any version can join, Java too: \u00a7f" + (code.isEmpty() ? "..." : code + ".eaglerhost.xyz"), cy + 4);
		} else {
			this.line(g, "Let friends on any version join this world", cy - 70);
			this.line(g, "\u00a77Private: share a code.   Public: listed in everyone's Realms.", cy - 56);
			this.line(g, RealmHost.secureChoice ? "\u00a77Players /register once, then /login each time. Accounts stay with this world."
					: "\u00a7eAnyone can join as any name. Turn Secure Mode on for public realms.", cy - 2);
			if (!RealmHost.getError().isEmpty()) this.line(g, "\u00a7c" + RealmHost.getError(), cy + 42);
		}
	}
}
