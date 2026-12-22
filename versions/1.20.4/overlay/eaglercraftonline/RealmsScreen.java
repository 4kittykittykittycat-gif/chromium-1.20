package eaglercraftonline;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Main menu > Realms: join with a code, or pick a public realm. Realms only show a code, never a world name. */
public class RealmsScreen extends Screen {
	private final Screen parent;
	private RealmList list;
	private Button joinButton;
	private String lastText;
	private int ticks;

	public RealmsScreen(Screen parent) {
		super(Component.literal("Realms"));
		this.parent = parent;
	}

	static String modeName(String m) {
		return m == null || m.isEmpty() ? "Survival" : Character.toUpperCase(m.charAt(0)) + m.substring(1);
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		this.list = this.addRenderableWidget(new RealmList(this.minecraft, this.width, this.height - 64 - 42, 42));
		this.joinButton = this.addRenderableWidget(Button.builder(Component.literal("Join Realm"), b -> this.joinSelected()).bounds(cx - 154, this.height - 52, 150, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Join with Code"), b -> this.minecraft.setScreen(new CodeScreen(this))).bounds(cx + 4, this.height - 52, 150, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("selectServer.refresh"), b -> {
			EaglercraftOnlineNet.call("__eaglercraftOnlineRealmRefresh", "");
			this.lastText = null;
			this.reload();
		}).bounds(cx - 154, this.height - 28, 150, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> this.onClose()).bounds(cx + 4, this.height - 28, 150, 20).build());
		this.lastText = null;
		this.reload();
	}

	private void reload() {
		String t = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmList", "");
		if (t == null) t = "";
		if (!t.equals(this.lastText)) {
			this.lastText = t;
			String sel = this.list.getSelected() != null ? this.list.getSelected().code : null;
			List<Entry> rows = new ArrayList<>();
			Entry again = null;
			for (String line : t.split("\n")) {
				String[] p = line.split("\t", -1);
				if (p.length < 5 || p[0].isEmpty()) continue;
				Entry e = new Entry(p);
				rows.add(e);
				if (p[0].equals(sel)) again = e;
			}
			this.list.show(rows);
			this.list.setSelected(again);
		}
		this.joinButton.active = this.list.getSelected() != null;
	}

	void joinSelected() {
		Entry e = this.list.getSelected();
		if (e != null) join(this, e.code);
	}

	static void join(Screen back, String code) {
		String addr = RealmHost.joinAddress(code);
		if (addr.isEmpty()) return;
		ServerData data = new ServerData("Realm " + code.toLowerCase(), addr, ServerData.Type.OTHER);
		ConnectScreen.startConnecting(back, Minecraft.getInstance(), ServerAddress.parseString(addr), data, false);
	}

	@Override
	public void tick() {
		if (++this.ticks % 20 == 0) this.reload();
		this.joinButton.active = this.list.getSelected() != null;
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int cx = this.width / 2;
		g.drawCenteredString(this.font, this.title, cx, 14, 0xFFFFFFFF);
		String hint = "Public realms from every version. Open your own from a world's pause menu.";
		g.drawCenteredString(this.font, this.font.width(hint) > this.width - 6 ? "Open your own from a world's pause menu." : hint, cx, 28, 0xFFA0A0A0);
		if (this.list.children().isEmpty()) {
			g.drawCenteredString(this.font, "No public realms right now", cx, this.height / 2 - 16, 0xFFFFFFFF);
			g.drawCenteredString(this.font, "Got a code? Use Join with Code.", cx, this.height / 2, 0xFFA0A0A0);
		}
	}

	private static final Map<String, ResourceLocation> ICONS = new HashMap<>();

	/** The realm's picture (32x32 RGB, base64) as a texture, cached per code and picture. Null if there is none. */
	static ResourceLocation iconTexture(String code, String b64) {
		if (b64 == null || b64.isEmpty()) return null;
		String key = Integer.toHexString(code.hashCode()) + "_" + Integer.toHexString(b64.hashCode());
		ResourceLocation cached = ICONS.get(key);
		if (cached != null) return cached;
		try {
			byte[] px = Base64.getDecoder().decode(b64);
			if (px.length != 32 * 32 * 3) return null;
			NativeImage img = new NativeImage(32, 32, false);
			for (int i = 0; i < 1024; i++) {
				int o = i * 3;
				img.setPixelRGBA(i & 31, i >> 5, 0xFF000000 | (px[o + 2] & 0xFF) << 16 | (px[o + 1] & 0xFF) << 8 | px[o] & 0xFF); // stored as ABGR
			}
			ResourceLocation loc = new ResourceLocation("eaglercraftonline", "realm_icon/" + key);
			Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(img));
			ICONS.put(key, loc);
			return loc;
		} catch (Throwable t) {
			return null;
		}
	}

	static void drawLock(GuiGraphics g, int x, int y) {
		g.fill(x + 21, y + 17, x + 30, y + 18, 0xFF404040);
		g.fill(x + 22, y + 13, x + 24, y + 18, 0xFF404040);
		g.fill(x + 27, y + 13, x + 29, y + 18, 0xFF404040);
		g.fill(x + 22, y + 12, x + 29, y + 14, 0xFF404040);
		g.fill(x + 20, y + 18, x + 31, y + 27, 0xFF303030);
		g.fill(x + 21, y + 19, x + 30, y + 26, 0xFFE8B830);
		g.fill(x + 25, y + 21, x + 26, y + 24, 0xFF6A4A10);
	}

	/** A little world picture (sky, sun, grass, dirt), tinted per realm. */
	static void drawIcon(GuiGraphics g, int x, int y, String code) {
		int h = code.hashCode();
		int[] skies = { 0xFF6FA8FF, 0xFF7FB8F0, 0xFFF0A070, 0xFF8890E8, 0xFF60C0D8 };
		int sky = skies[(h & 0x7FFFFFFF) % skies.length];
		g.fill(x, y, x + 32, y + 32, 0xFF000000);
		g.fill(x + 1, y + 1, x + 31, y + 19, sky);
		g.fill(x + 1, y + 1, x + 31, y + 6, (sky & 0x00FFFFFF) | 0xFF000000 ^ 0x00101010);
		int sx = 5 + ((h >>> 3) & 15);
		g.fill(x + sx, y + 4, x + sx + 5, y + 9, 0xFFFFF070);
		g.fill(x + 1, y + 19, x + 31, y + 23, 0xFF5DA832);
		g.fill(x + 1, y + 23, x + 31, y + 31, 0xFF8B5A2B);
		for (int i = 0; i < 6; i++) {
			int px = 2 + (((h >>> (i * 4)) & 0xF) * 27 / 15), py = 24 + ((h >>> (i * 3 + 2)) & 5);
			g.fill(x + px, y + py, x + px + 2, y + py + 1, 0xFF6E4520);
		}
		for (int i = 0; i < 5; i++) {
			int gx = 2 + i * 6 + ((h >>> i) & 2);
			g.fill(x + gx, y + 18, x + gx + 2, y + 19, 0xFF4C8E28);
		}
	}

	class RealmList extends ObjectSelectionList<RealmsScreen.Entry> {
		RealmList(Minecraft mc, int width, int height, int y) {
			super(mc, width, height, y, 36);
		}

		void show(List<RealmsScreen.Entry> rows) {
			this.replaceEntries(rows);
		}

		@Override
		public int getRowWidth() {
			return Math.min(305, this.width - 14);
		}
	}

	class Entry extends ObjectSelectionList.Entry<Entry> {
		final String code, version, mode, players, max, icon;
		final boolean secure;
		private ResourceLocation iconTex;
		private boolean iconTried;
		private long lastClick;

		Entry(String[] p) {
			this.code = p[0];
			this.version = p[1];
			this.mode = p[2];
			this.players = p[3];
			this.max = p[4];
			this.secure = p.length > 5 && "1".equals(p[5]);
			this.icon = p.length > 6 ? p[6] : "";
		}

		@Override
		public Component getNarration() {
			return Component.literal("Realm " + this.code + ", " + this.version + ", " + modeName(this.mode));
		}

		@Override
		public void render(GuiGraphics g, int index, int top, int left, int rowWidth, int rowHeight, int mx, int my, boolean hovered, float pt) {
			Font font = RealmsScreen.this.font;
			int right = left + rowWidth;
			if (!this.iconTried) {
				this.iconTried = true;
				this.iconTex = iconTexture(this.code, this.icon);
			}
			if (this.iconTex != null) g.blit(this.iconTex, left, top, 0.0F, 0.0F, 32, 32, 32, 32);
			else drawIcon(g, left, top, this.code);
			if (this.secure) drawLock(g, left, top);
			String name = this.code.toLowerCase();
			g.drawString(font, "Realm " + name, left + 35, top + 1, 0xFFFFFFFF);
			g.drawString(font, "\u00a77" + this.version + "  \u00b7  " + modeName(this.mode), left + 35, top + 12, 0xFFFFFFFF);
			g.drawString(font, (this.secure ? "\u00a7aSecure" : "\u00a76Not secure") + " \u00a78\u00b7 " + name + ".eaglerhost.xyz", left + 35, top + 23, 0xFFFFFFFF);
			String pl = "\u00a77" + this.players + "\u00a78/\u00a77" + this.max;
			g.drawString(font, pl, right - 15 - font.width(pl), top + 1, 0xFFFFFFFF);
			g.fill(right - 12, top + 3, right - 10, top + 8, 0xFF55FF55);
			g.fill(right - 9, top + 1, right - 7, top + 8, 0xFF55FF55);
			g.fill(right - 6, top - 1, right - 4, top + 8, 0xFF55FF55);
		}

		@Override
		public boolean mouseClicked(double mouseX, double mouseY, int button) {
			RealmsScreen.this.list.setSelected(this);
			long now = Util.getMillis();
			if (now - this.lastClick < 250L) RealmsScreen.this.joinSelected();
			this.lastClick = now;
			return true;
		}
	}

	/** Join with Code */
	public static class CodeScreen extends Screen {
		private final Screen parent;
		private EditBox field;
		private Button join;

		public CodeScreen(Screen parent) {
			super(Component.literal("Join with Code"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			int cx = this.width / 2, cy = this.height / 2;
			this.field = this.addRenderableWidget(new EditBox(this.font, cx - 100, cy - 10, 200, 20, Component.literal("Realm code")));
			this.field.setMaxLength(30);
			this.join = this.addRenderableWidget(Button.builder(Component.literal("Join"), b -> this.go()).bounds(cx - 100, cy + 22, 98, 20).build());
			this.join.active = false;
			this.setInitialFocus(this.field);
			this.field.setResponder(s -> this.join.active = this.code().length() >= 4);
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(cx + 2, cy + 22, 98, 20).build());
		}

		private String code() {
			String t = this.field.getValue().toLowerCase().trim();
			int dot = t.indexOf('.');
			if (dot > 0) t = t.substring(0, dot); // accept a pasted foxmap.eaglerhost.xyz too
			return t.replaceAll("[^a-z0-9]", "");
		}

		private void go() {
			if (this.code().length() >= 4) join(this.parent, this.code());
		}

		@Override
		public boolean keyPressed(int key, int scan, int modifiers) {
			if (key == 257 || key == 335) {
				this.go();
				return true;
			}
			return super.keyPressed(key, scan, modifiers);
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
			g.drawCenteredString(this.font, "Type the code the host shared with you, like foxmap", cx, cy - 34, 0xFFA0A0A0);
		}
	}
}
