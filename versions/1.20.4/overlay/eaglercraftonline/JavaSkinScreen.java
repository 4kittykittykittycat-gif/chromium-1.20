package eaglercraftonline;

import java.util.function.IntConsumer;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.lax1dude.eaglercraft.v1_8.profile.SkinConverter;
import net.lax1dude.eaglercraft.v1_8.profile.SkinModel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Edit Profile > Java Skin: copies the skin of any Java player by name (Premade Fabric only). */
public class JavaSkinScreen extends Screen {
	private final Screen parent;
	private final IntConsumer picked;
	private String name = "";
	private String status = "";
	private int statusColor = 0xFFA0A0A0;
	private boolean loading;
	// filled in from the download's callback, used on the next tick
	private volatile byte[] answer;
	private volatile boolean failed;

	/** picked: gets the new skin's place in the custom skin list. */
	public JavaSkinScreen(Screen parent, IntConsumer picked) {
		super(Component.literal("Java Skin"));
		this.parent = parent;
		this.picked = picked;
	}

	@Override
	protected void init() {
		int x = this.width / 2 - 100, y = this.height / 2 - 30;
		EditBox box = this.addRenderableWidget(new EditBox(this.font, x, y, 200, 20, Component.literal("Java username")));
		box.setMaxLength(16);
		box.setHint(Component.literal("Java username"));
		box.setValue(this.name);
		box.setResponder(s -> this.name = s);
		this.setInitialFocus(box);
		this.addRenderableWidget(Button.builder(Component.literal("Use this skin"), b -> this.load()).bounds(x, y + 40, 98, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(x + 102, y + 40, 98, 20).build());
	}

	private void say(String s, int color) {
		this.status = s;
		this.statusColor = color;
	}

	private void load() {
		if (this.loading) return;
		String n = this.name.trim();
		if (!n.matches("[A-Za-z0-9_]{1,16}")) {
			say("Type a Java username first", 0xFFFF6060);
			return;
		}
		this.loading = true;
		say("Loading " + n + "'s skin...", 0xFFA0A0A0);
		PlatformRuntime.downloadRemoteURIByteArray("https://mc-heads.net/skin/" + n, a -> {
			if (isPng(a)) this.answer = a;
			else PlatformRuntime.downloadRemoteURIByteArray("https://minotar.net/skin/" + n, b -> {
				if (isPng(b)) this.answer = b;
				else this.failed = true;
			});
		});
	}

	private static boolean isPng(byte[] b) {
		return b != null && b.length > 8 && (b[0] & 255) == 137 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
	}

	@Override
	public void tick() {
		super.tick();
		if (this.failed) {
			this.failed = false;
			this.loading = false;
			say("Couldn't find that Java player", 0xFFFF6060);
		}
		byte[] png = this.answer;
		if (png != null) {
			this.answer = null;
			this.loading = false;
			use(png);
		}
	}

	private void use(byte[] png) {
		ImageData img = ImageData.loadImageFile(png, "image/png");
		if (img == null || img.width != 64 || img.height != 64 && img.height != 32) {
			say("That skin couldn't be read", 0xFFFF6060);
			return;
		}
		if (img.height == 32) {
			ImageData full = new ImageData(64, 64, true);
			SkinConverter.convert64x32to64x64(img, full);
			img = full;
		}
		boolean slim = (img.pixels[20 * 64 + 54] >>> 24 & 255) == 0; // the arm's 4th column is empty on slim skins
		byte[] raw = new byte[16384];
		for (int i = 0; i < 4096; i++) {
			int p = img.pixels[i];
			raw[i << 2] = (byte)(p >>> 24);
			raw[(i << 2) + 1] = (byte)(p >>> 16);
			raw[(i << 2) + 2] = (byte)(p >>> 8);
			raw[(i << 2) + 3] = (byte)p;
		}
		for (int y = 20; y < 32; y++) for (int x = 16; x < 40; x++) raw[y << 8 | x << 2] = (byte)255;
		int slot = EaglerProfile.addCustomSkin("Java: " + this.name.trim(), raw);
		if (slot == -1) {
			say("That skin couldn't be saved", 0xFFFF6060);
			return;
		}
		EaglerProfile.customSkins.get(slot).model = slim ? SkinModel.ALEX : SkinModel.STEVE;
		this.picked.accept(slot);
		this.onClose();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float a) {
		super.render(g, mx, my, a);
		int y = this.height / 2 - 30;
		g.drawCenteredString(this.font, this.title, this.width / 2, Math.max(8, y - 40), 0xFFFFFFFF);
		g.drawCenteredString(this.font, "Copy the skin of any Java player.", this.width / 2, y - 16, 0xFFA0A0A0);
		if (!this.status.isEmpty()) g.drawCenteredString(this.font, this.status, this.width / 2, y + 26, this.statusColor);
	}
}
