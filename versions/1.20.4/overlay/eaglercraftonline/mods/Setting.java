package eaglercraftonline.mods;

/** One thing a player can change about a mod. */
public abstract class Setting {
	public final String id, name;

	Setting(String id, String name) {
		this.id = id;
		this.name = name;
	}

	abstract String save();

	abstract void load(String s);

	abstract void reset();

	/** What its button says. */
	abstract String label();

	/** A click on its button. */
	abstract void next(boolean back);

	public static final class Toggle extends Setting {
		public boolean on;
		private final boolean first;

		public Toggle(String id, String name, boolean first) {
			super(id, name);
			this.on = this.first = first;
		}

		@Override
		String save() {
			return this.on ? "1" : "0";
		}

		@Override
		void load(String s) {
			this.on = "1".equals(s);
		}

		@Override
		void reset() {
			this.on = this.first;
		}

		@Override
		String label() {
			return this.name + ": " + (this.on ? "On" : "Off");
		}

		@Override
		void next(boolean back) {
			this.on = !this.on;
		}
	}

	/** A number on a slider. */
	public static final class Amount extends Setting {
		public double value;
		final double min, max, step;
		private final double first;
		private final String unit;

		public Amount(String id, String name, double min, double max, double step, double first, String unit) {
			super(id, name);
			this.min = min;
			this.max = max;
			this.step = step;
			this.value = this.first = first;
			this.unit = unit;
		}

		void put(double v) {
			v = this.min + Math.round((v - this.min) / this.step) * this.step;
			this.value = Math.max(this.min, Math.min(this.max, v));
		}

		@Override
		String save() {
			return Double.toString(this.value);
		}

		@Override
		void load(String s) {
			double v = Double.parseDouble(s);
			if (v == v) this.put(v);
		}

		@Override
		void reset() {
			this.value = this.first;
		}

		@Override
		String label() {
			double v = Math.round(this.value * 100.0) / 100.0;
			return this.name + ": " + (v == Math.rint(v) ? Integer.toString((int) v) : Double.toString(v)) + this.unit;
		}

		@Override
		void next(boolean back) {
			this.put(this.value + (back ? -this.step : this.step));
		}
	}

	/** One of a few. */
	public static final class Choice extends Setting {
		public int value;
		private final int first;
		private final String[] names;

		public Choice(String id, String name, int first, String... names) {
			super(id, name);
			this.value = this.first = first;
			this.names = names;
		}

		@Override
		String save() {
			return Integer.toString(this.value);
		}

		@Override
		void load(String s) {
			int v = Integer.parseInt(s);
			if (v >= 0 && v < this.names.length) this.value = v;
		}

		@Override
		void reset() {
			this.value = this.first;
		}

		@Override
		String label() {
			return this.name + ": " + this.names[this.value];
		}

		@Override
		void next(boolean back) {
			this.value = (this.value + (back ? this.names.length - 1 : 1)) % this.names.length;
		}
	}

	/** A key, the same one that stands in Minecraft's own Controls: it is saved there, and changing it in one place changes it in the other. */
	public static final class Key extends Setting {
		private final java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> which;

		public Key(String id, String name, java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> which) {
			super(id, name);
			this.which = which;
		}

		public net.minecraft.client.KeyMapping key() {
			return this.which.apply(Mod.mc.options);
		}

		void put(com.mojang.blaze3d.platform.InputConstants.Key to) {
			Mod.mc.options.setKey(this.key(), to);
			net.minecraft.client.KeyMapping.resetMapping();
		}

		/** Another key binding uses the same key. */
		boolean clashes() {
			net.minecraft.client.KeyMapping me = this.key();
			if (me.isUnbound()) return false;
			for (net.minecraft.client.KeyMapping k : Mod.mc.options.keyMappings) if (k != me && k.same(me)) return true;
			return false;
		}

		@Override
		String save() {
			return ""; // options.txt has it
		}

		@Override
		void load(String s) {
		}

		@Override
		void reset() {
			this.put(this.key().getDefaultKey());
		}

		@Override
		String label() {
			return this.name + ": " + (this.key().isUnbound() ? "None" : this.key().getTranslatedKeyMessage().getString());
		}

		@Override
		void next(boolean back) {
		}
	}

	/** Opens a screen of its own. */
	public static final class Open extends Setting {
		private final String says;
		private final java.util.function.Function<net.minecraft.client.gui.screens.Screen, net.minecraft.client.gui.screens.Screen> screen;

		public Open(String id, String name, String says, java.util.function.Function<net.minecraft.client.gui.screens.Screen, net.minecraft.client.gui.screens.Screen> screen) {
			super(id, name);
			this.says = says;
			this.screen = screen;
		}

		@Override
		String save() {
			return "";
		}

		@Override
		void load(String s) {
		}

		@Override
		void reset() {
		}

		@Override
		String label() {
			return this.name + ": " + this.says;
		}

		@Override
		void next(boolean back) {
			Mod.mc.setScreen(this.screen.apply(Mod.mc.screen));
		}
	}

	/** Minecraft's own text colors. */
	public static final class Color extends Setting {
		static final int[] RGB = { 0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000, 0xFF5555, 0xAA0000, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00AA00, 0x55FFFF, 0x00AAAA, 0x5555FF, 0x0000AA, 0xFF55FF, 0xAA00AA };
		static final String[] NAMES = { "White", "Gray", "Dark Gray", "Black", "Red", "Dark Red", "Gold", "Yellow", "Green", "Dark Green", "Aqua", "Dark Aqua", "Blue", "Dark Blue", "Pink", "Purple" };
		private int value;
		private final int first;

		public Color(String id, String name, int first) {
			super(id, name);
			this.value = this.first = first;
		}

		public int rgb() {
			return RGB[this.value];
		}

		@Override
		String save() {
			return Integer.toString(this.value);
		}

		@Override
		void load(String s) {
			int v = Integer.parseInt(s);
			if (v >= 0 && v < RGB.length) this.value = v;
		}

		@Override
		void reset() {
			this.value = this.first;
		}

		@Override
		String label() {
			return this.name + ": " + NAMES[this.value];
		}

		@Override
		void next(boolean back) {
			this.value = (this.value + (back ? RGB.length - 1 : 1)) % RGB.length;
		}
	}
}
