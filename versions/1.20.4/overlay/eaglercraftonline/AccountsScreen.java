package eaglercraftonline;

import java.util.List;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Edit Profile > Sign in with Microsoft. Pick how you play: your Eaglercraft Online profile (name and skin from
 * Edit Profile), Java (Microsoft) or Offline. Accounts are shared with the launcher and every version.
 */
public class AccountsScreen extends Screen {
	private final Screen parent;
	private List<String[]> accounts;
	private String note = "";
	private boolean launcherMode;

	public AccountsScreen(Screen parent) {
		super(Component.literal("Accounts"));
		this.parent = parent;
	}

	/** Text at a bigger size, centered, with its top at y. */
	static void bigText(GuiGraphics g, net.minecraft.client.gui.Font font, String text, int cx, int y, float scale) {
		g.pose().pushPose();
		g.pose().translate(cx, y, 0.0F);
		g.pose().scale(scale, scale, 1.0F);
		g.drawString(font, text, -font.width(text) / 2, 0, 0xFFFFFFFF);
		g.pose().popPose();
	}

	static String kindName(String k) {
		if ("java".equals(k)) return "Java";
		if ("offline".equals(k)) return "Offline";
		return "Eaglercraft Online profile";
	}

	private Button button(String text, int x, int y, int w, Runnable r) {
		return this.addRenderableWidget(Button.builder(Component.literal(text), b -> r.run()).bounds(x, y, w, 20).build());
	}

	@Override
	protected void init() {
		this.accounts = EaglercraftOnlineAccounts.list();
		int cx = this.width / 2;
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(cx - 100, this.height - 26, 200, 20).build());
		this.launcherMode = EaglercraftOnlineAccounts.inLauncher();
		if (this.launcherMode) {
			// inside the launcher, the account is picked on its Accounts page and comes to the game from there
			this.button("Open Accounts in the launcher", cx - 100, this.height / 2 + 4, 200, EaglercraftOnlineAccounts::openLauncherAccounts);
			return;
		}
		int y = 46;
		this.button("Use my Eaglercraft Online profile", cx - 100, y, 200, () -> {
			EaglercraftOnlineAccounts.use("default");
			EaglercraftOnlineAccounts.applyName();
			this.done("Using your Eaglercraft Online profile name and skin");
		});
		this.button("Login with Java", cx - 100, y + 24, 200, () -> this.minecraft.setScreen(new SignInScreen(this, "java")));
		this.button("Login with Offline", cx - 100, y + 48, 200, () -> this.minecraft.setScreen(new OfflineScreen(this)));
		int ay = y + 84, shown = 0;
		for (final String[] a : this.accounts) {
			if (ay + 20 > this.height - 30 || shown >= 6) break;
			this.button(("1".equals(a[3]) ? "\u00a7a" : "") + a[2] + " \u00a77(" + kindName(a[1]) + ")", cx - 100, ay, 200, () -> {
				EaglercraftOnlineAccounts.use(a[0]);
				EaglercraftOnlineAccounts.applyName();
				this.done("Playing as " + a[2]);
			});
			ay += 22;
			++shown;
		}
	}

	void done(String msg) {
		this.note = msg;
		this.rebuildWidgets();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int cx = this.width / 2;
		g.drawCenteredString(this.font, this.title, cx, 12, 0xFFFFFFFF);
		String[] a = EaglercraftOnlineAccounts.active();
		String who = EaglercraftOnlineAccounts.isDefault() ? "Playing with your Eaglercraft Online profile" : "Playing as " + a[1] + " (" + kindName(a[0]) + ")";
		if (this.launcherMode) {
			g.drawCenteredString(this.font, who, cx, this.height / 2 - 34, 0xFFB070C0);
			g.drawCenteredString(this.font, "Your account is chosen on the launcher's Accounts page.", cx, this.height / 2 - 18, 0xFFA0A0A0);
			return;
		}
		g.drawCenteredString(this.font, who, cx, 28, 0xFFB070C0);
		if (!this.accounts.isEmpty()) g.drawCenteredString(this.font, "Your accounts", cx, 46 + 72, 0xFFA0A0A0);
		if (!this.note.isEmpty()) g.drawCenteredString(this.font, this.note, cx, this.height - 40, 0xFF55FF55);
	}

	/** microsoft.com/link with a code. */
	public static class SignInScreen extends Screen {
		private final AccountsScreen parent;
		private final String kind;
		private String[] st = new String[] { "busy", "", "", "Getting a code from Microsoft...", "" };
		private boolean started;

		public SignInScreen(AccountsScreen parent, String kind) {
			super(Component.literal("Login with " + kindName(kind)));
			this.parent = parent;
			this.kind = kind;
		}

		@Override
		protected void init() {
			if (!this.started) {
				this.started = true;
				EaglercraftOnlineAccounts.start(this.kind);
			}
			int cx = this.width / 2, cy = this.height / 2;
			this.addRenderableWidget(Button.builder(Component.literal("Open microsoft.com/link"), b -> {
				if ("wait".equals(this.st[0])) net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webOpenLink.accept(this.st[2] + (this.st[2].contains("?") ? "&" : "?") + "otc=" + this.st[1]);
			}).bounds(cx - 100, cy + 18, 200, 20).build());
			this.addRenderableWidget(Button.builder(Component.literal("Copy code"), b -> {
				if ("wait".equals(this.st[0])) EaglercraftOnlineNet.call("__eaglercraftOnlineCopy", this.st[1]);
			}).bounds(cx - 100, cy + 42, 98, 20).build());
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(cx + 2, cy + 42, 98, 20).build());
		}

		@Override
		public void tick() {
			this.st = EaglercraftOnlineAccounts.state();
			if ("done".equals(this.st[0])) {
				String name = this.st[4];
				EaglercraftOnlineAccounts.cancel();
				EaglercraftOnlineAccounts.applyName();
				this.minecraft.setScreen(this.parent);
				this.parent.done("Signed in as " + name + " (" + kindName(this.kind) + ")");
			}
		}

		@Override
		public void onClose() {
			EaglercraftOnlineAccounts.cancel();
			this.minecraft.setScreen(this.parent);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float pt) {
			super.render(g, mx, my, pt);
			int cx = this.width / 2, cy = this.height / 2;
			g.drawCenteredString(this.font, this.title, cx, cy - 66, 0xFFFFFFFF);
			if ("wait".equals(this.st[0])) {
				g.drawCenteredString(this.font, "\u00a77Go to \u00a7fmicrosoft.com/link\u00a77 and enter this code:", cx, cy - 46, 0xFFFFFFFF);
				int w = this.font.width(this.st[1]) * 2 + 24;
				g.fill(cx - w / 2, cy - 32, cx + w / 2, cy + 4, 0xFF7B4DFF);
				g.fill(cx - w / 2 + 1, cy - 31, cx + w / 2 - 1, cy + 3, 0xFF202028);
				bigText(g, this.font, this.st[1], cx, cy - 22, 2.0F);
				g.drawCenteredString(this.font, "This continues by itself once you've signed in", cx, cy + 68, 0xFF7F7F86);
			} else if ("error".equals(this.st[0])) {
				g.drawCenteredString(this.font, this.st[3], cx, cy - 30, 0xFFFF5555);
			} else {
				g.drawCenteredString(this.font, this.st[3].isEmpty() ? "Please wait..." : this.st[3], cx, cy - 30, 0xFFA0A0A0);
			}
		}
	}

	public static class OfflineScreen extends Screen {
		private final AccountsScreen parent;
		private EditBox field;
		private String error = "";

		public OfflineScreen(AccountsScreen parent) {
			super(Component.literal("Login with Offline"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			int cx = this.width / 2, cy = this.height / 2;
			this.field = this.addRenderableWidget(new EditBox(this.font, cx - 100, cy - 20, 200, 20, Component.literal("Username")));
			this.field.setMaxLength(16);
			this.field.setValue(EaglerProfile.getName());
			this.addRenderableWidget(Button.builder(Component.literal("Use"), b -> this.save()).bounds(cx - 100, cy + 10, 98, 20).build());
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(cx + 2, cy + 10, 98, 20).build());
			this.setInitialFocus(this.field);
		}

		private void save() {
			String name = this.field.getValue().trim();
			if (!EaglercraftOnlineAccounts.useOffline(name)) {
				this.error = "3 to 16 letters, numbers or _";
				return;
			}
			EaglercraftOnlineAccounts.applyName();
			this.minecraft.setScreen(this.parent);
			this.parent.done("Playing offline as " + name);
		}

		@Override
		public boolean keyPressed(int key, int scancode, int mods) {
			if (key == 257 || key == 335) {
				this.save();
				return true;
			}
			return super.keyPressed(key, scancode, mods);
		}

		@Override
		public void onClose() {
			this.minecraft.setScreen(this.parent);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float pt) {
			super.render(g, mx, my, pt);
			int cx = this.width / 2, cy = this.height / 2;
			g.drawCenteredString(this.font, this.title, cx, cy - 50, 0xFFFFFFFF);
			g.drawCenteredString(this.font, "Cracked servers only. Premium servers need Java.", cx, cy - 36, 0xFFA0A0A0);
			if (!this.error.isEmpty()) g.drawCenteredString(this.font, this.error, cx, cy + 36, 0xFFFF5555);
		}
	}
}
