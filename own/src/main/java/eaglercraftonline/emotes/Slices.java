package eaglercraftonline.emotes;

import java.util.Arrays;
import net.minecraft.client.GameSettings;
import net.minecraft.client.Minecraft;

/** Which emote is where on the wheel. Kept in the game's options. */
final class Slices {
	static final int PAGES = 2, ALL = PAGES * 8;
	private static final String[] in = new String[ALL];
	private static String read;

	private Slices() {
	}

	private static void read() {
		String s = Minecraft.getInstance().gameSettings.emoteSlices;
		if (s.equals(read)) return;
		read = s;
		String[] w = s.split(",", -1);
		for (int i = 0; i < ALL; ++i) in[i] = i < w.length && Clip.of(w[i]) != null ? w[i] : "";
	}

	/** The emote in slice i, counted over all pages, "" for none. Only what is yours. */
	static String in(int i) {
		read();
		return Emotes.owns(in[i]) ? in[i] : "";
	}

	/** Is it anywhere on the wheel? */
	static boolean has(String id) {
		read();
		return Arrays.asList(in).contains(id);
	}

	/** Puts an emote into a slice, "" empties it. An emote is only in one of them: it moves. */
	static void put(int i, String id) {
		read();
		if (!id.isEmpty()) for (int j = 0; j < ALL; ++j) if (in[j].equals(id)) in[j] = "";
		in[i] = id;
		keep();
	}

	/** Two slices change places. */
	static void swap(int i, int j) {
		read();
		String s = in[i];
		in[i] = in[j];
		in[j] = s;
		keep();
	}

	private static void keep() {
		GameSettings g = Minecraft.getInstance().gameSettings;
		g.emoteSlices = read = String.join(",", in);
		g.saveOptions();
	}

	/** A new emote gets the first free slice, once: when it is taken off the wheel it stays off. */
	static void welcome() {
		read();
		GameSettings g = Minecraft.getInstance().gameSettings;
		for (Clip c : Clip.all()) {
			if (!Emotes.owns(c.id) || Arrays.asList(g.emotesMet.split(",")).contains(c.id)) continue;
			g.emotesMet += (g.emotesMet.isEmpty() ? "" : ",") + c.id;
			for (int i = 0; i < ALL && !Arrays.asList(in).contains(c.id); ++i) if (in[i].isEmpty()) in[i] = c.id;
			keep();
		}
	}
}
