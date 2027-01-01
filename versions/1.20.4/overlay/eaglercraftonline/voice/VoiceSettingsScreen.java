package eaglercraftonline.voice;

import com.mojang.blaze3d.platform.InputConstants;
import eaglercraftonline.EaglercraftOnlineNet;
import eaglercraftonline.Room;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** My microphone, and how the others sound. The page keeps it, for every server and every version on this site. */
public final class VoiceSettingsScreen extends VoiceUi {
	private static final Map<String, String> now = new HashMap<>();
	private static final List<String[]> inputs = new ArrayList<>(), outputs = new ArrayList<>();
	/** The side that was open the last time. */
	private static boolean sound;
	private int rail, ticks;
	/** Somebody is about to press his new key. */
	private boolean asking;
	private boolean testing, heard;
	private float level;
	private long last;
	private Plain test;

	public VoiceSettingsScreen(Screen back) {
		super("Voice Settings", back);
	}

	/** How everything is set: see __chromiumVoiceSettings in chromium-room.js. */
	private static void look() {
		String r = EaglercraftOnlineNet.call("__chromiumVoiceSettings", "");
		now.clear();
		inputs.clear();
		outputs.clear();
		if (r != null) for (String l : r.split("\n")) {
			String[] p = l.split("\t", -1);
			if (p.length >= 4) (p[0].equals("input") ? inputs : outputs).add(p);
			else if (p.length == 2) now.put(p[0], p[1]);
		}
	}

	static double number(String key, double otherwise) {
		if (now.isEmpty() || !(Minecraft.getInstance().screen instanceof VoiceSettingsScreen)) look();
		try {
			return Double.parseDouble(now.get(key));
		} catch (RuntimeException e) {
			return otherwise;
		}
	}

	private static void set(String key, String value) {
		Room.act("set\t" + key + "\t" + value);
		look();
	}

	@Override
	protected void init() {
		this.panel(300, 184);
		EaglercraftOnlineNet.call("__chromiumVoiceDo", "meter\t1");
		look();
		this.fill();
	}

	@Override
	public void removed() {
		EaglercraftOnlineNet.call("__chromiumVoiceDo", "test\t0");
		EaglercraftOnlineNet.call("__chromiumVoiceDo", "meter\t0");
	}

	private void fill() {
		this.clear();
		this.asking = false;
		this.rail = this.wide >= 290 ? 84 : 74;
		int x = this.left + 6, w = this.rail - 12, y = this.top + 10, end = this.top + this.tall - 26;
		this.addRenderableWidget(new Flat.Push(x, this.top + 30, w, 20, "Microphone", b -> this.side(false))).chosen = !sound;
		this.addRenderableWidget(new Flat.Push(x, this.top + 52, w, 20, "Sound", b -> this.side(true))).chosen = sound;
		this.addRenderableWidget(new Plain(x, end, w, 20, "Done", b -> this.onClose()));
		x = this.left + this.rail + 12;
		w = this.wide - this.rail - 24;
		if (sound) {
			this.addRenderableWidget(new Percent(x, y, w, "Voice volume", "vol", 200));
			this.addRenderableWidget(new Switch(x, y + 29, w, "3D directions", "dir"));
			if (!outputs.isEmpty()) this.addRenderableWidget(new Device(x, y + 46, w, "Speaker", "out", outputs));
			return;
		}
		boolean push = "ptt".equals(now.get("talk"));
		this.addRenderableWidget(new Line(x, y, w, "Push to talk") {
			@Override
			String value() {
				return push ? "1" : "0";
			}

			@Override
			void next(boolean back) {
				set("talk", push ? "va" : "ptt");
				VoiceSettingsScreen.this.fill();
			}
		});
		this.addRenderableWidget(push ? new TalkKey(x, y + 17, w) : new Sense(x, y + 17, w));
		y += push ? 34 : 44;
		this.addRenderableWidget(new Device(x, y, w, "Microphone", "mic", inputs));
		this.addRenderableWidget(new Percent(x, y + 17, w, "Mic volume", "gain", 300));
		this.addRenderableWidget(new Switch(x, y + 45, w, "Noise suppression", "ns"));
		this.addRenderableWidget(new Switch(x, y + 62, w, "Echo cancellation", "ec"));
		this.addRenderableWidget(new Switch(x, y + 79, w, "Automatic volume", "agc"));
		this.test = this.addRenderableWidget(new Plain(x, end, 70, 20, "Test Mic", b -> EaglercraftOnlineNet.call("__chromiumVoiceDo", this.testing ? "test\t0" : "test\t1")));
		this.addRenderableWidget(new Flat.Push(x + w - 44, end, 44, 20, "Reset", b -> {
			Room.act("reset");
			look();
			this.fill();
		}));
	}

	private void side(boolean s) {
		sound = s;
		EaglercraftOnlineNet.call("__chromiumVoiceDo", "test\t0");
		this.fill();
	}

	@Override
	public void tick() {
		if (++this.ticks % 10 == 0) look(); // the browser tells the names of the devices late
	}

	@Override
	void paint(int mouseX, int mouseY) {
		Flat.fill(this.left, this.top, this.left + this.rail, this.top + this.tall, 0x3C000000);
		Flat.text("Settings", this.left + 13, this.top + 12, Flat.WHITE);
		if (sound) {
			Flat.lines("You hear voices up to 20 blocks away, and your group everywhere.", this.left + this.rail + 12, this.top + this.tall - 34, this.wide - this.rail - 24, Flat.FAINT);
			return;
		}
		String[] l = String.valueOf(EaglercraftOnlineNet.call("__chromiumVoiceLevel", "")).split(" ");
		long t = System.nanoTime();
		this.level -= Math.min(1.0F, (t - this.last) / 400_000_000.0F); // up at once, down slowly
		this.last = t;
		if (l.length < 3) return;
		this.level = Math.max(this.level, Integer.parseInt(l[0]) / 100.0F);
		this.heard = l[1].equals("1");
		this.testing = l[2].equals("1");
		this.test.setMessage(Component.literal(this.testing ? "Stop Test" : "Test Mic"));
		this.test.strong = this.testing;
	}

	@Override
	String message() {
		if (this.testing) return "You hear yourself, the way others would.";
		KeyMapping k = this.minecraft.options.keyTalk;
		if (!sound && Room.push && !k.isUnbound()) for (KeyMapping o : this.minecraft.options.keyMappings) if (o != k && o.same(k)) return "Another control uses " + k.getTranslatedKeyMessage().getString() + " too. Choose a different key.";
		return super.message();
	}

	private void put(InputConstants.Key key) {
		this.asking = false;
		this.minecraft.options.setKey(this.minecraft.options.keyTalk, key);
		KeyMapping.resetMapping();
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (!this.asking) return super.keyPressed(key, scan, mods);
		this.put(key == 256 ? InputConstants.UNKNOWN : InputConstants.getKey(key, scan));
		return true;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (!this.asking) return super.mouseClicked(x, y, button);
		this.put(InputConstants.Type.MOUSE.getOrCreate(button)); // the buttons on the side of a mouse are good for it
		return true;
	}

	private static final class Switch extends Line {
		private final String key;

		private Switch(int x, int y, int w, String name, String key) {
			super(x, y, w, name);
			this.key = key;
		}

		@Override
		String value() {
			return "0".equals(now.get(this.key)) ? "0" : "1";
		}

		@Override
		void next(boolean back) {
			set(this.key, this.value().equals("1") ? "0" : "1");
		}
	}

	private static final class Percent extends Slide {
		private final String key;

		private Percent(int x, int y, int w, String name, String key, int max) {
			super(x, y, w, 26, name, 0.0, max, 5.0, Math.round(number(key, 1.0) * 100.0));
			this.key = key;
		}

		@Override
		void put() {
			VoiceSettingsScreen.set(this.key, Double.toString(this.value / 100.0));
		}

		@Override
		String label() {
			return (int) this.value + " %";
		}
	}

	/** One of the microphones or speakers of this computer. */
	private static final class Device extends Line {
		private final String key;
		private final List<String[]> all;

		private Device(int x, int y, int w, String name, String key, List<String[]> all) {
			super(x, y, w, name);
			this.key = key;
			this.all = all;
		}

		private int chosen() {
			for (int i = 0; i < this.all.size(); ++i) if (this.all.get(i)[3].equals("1")) return i;
			return 0;
		}

		@Override
		String value() {
			return this.all.isEmpty() ? "Default" : this.all.get(this.chosen())[2];
		}

		@Override
		void next(boolean back) {
			if (this.all.size() > 1) set(this.key, this.all.get((this.chosen() + (back ? this.all.size() - 1 : 1)) % this.all.size())[1]);
		}
	}

	private final class TalkKey extends Line {
		private TalkKey(int x, int y, int w) {
			super(x, y, w, "Hold to talk");
		}

		@Override
		String value() {
			KeyMapping k = VoiceSettingsScreen.this.minecraft.options.keyTalk;
			return VoiceSettingsScreen.this.asking ? "> ... <" : k.isUnbound() ? "None" : k.getTranslatedKeyMessage().getString();
		}

		@Override
		void next(boolean back) {
			VoiceSettingsScreen.this.asking = true;
		}
	}

	/** How loud I must be for the others to hear me. Its line shows how loud I am right now. */
	private final class Sense extends Slide {
		private Sense(int x, int y, int w) {
			super(x, y, w, 26, "Mic opens at", -70.0, -10.0, 1.0, number("th", -46.0));
		}

		@Override
		void put() {
			VoiceSettingsScreen.set("th", Double.toString(this.value));
		}

		@Override
		String label() {
			return Room.mic != 1 && !VoiceSettingsScreen.this.testing ? "Mic is off" : VoiceSettingsScreen.this.heard ? "Open" : "Closed";
		}

		@Override
		void line(int y, int color) {
			Flat.fill(this.from(), y, this.to(), y + 2, 0x30FFFFFF);
			Flat.fill(this.from(), y, this.from() + Math.round(Math.max(0.0F, VoiceSettingsScreen.this.level) * this.width), y + 2, VoiceSettingsScreen.this.heard ? 0xFF5CE66E : Flat.ON);
			this.knob(y, this.at(this.value));
		}
	}
}
