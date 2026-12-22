package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.text;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.text.CharacterIterator;
import java.text.StringCharacterIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Text boundaries for characters, words, lines and sentences, worked out with simple rules. */
public class TBreakIterator implements Cloneable {
	public static final int DONE = -1;
	private static final int CHAR = 0, WORD = 1, LINE = 2, SENTENCE = 3;
	private final int kind;
	private String text = "";
	private int[] bounds = { 0 };
	private int pos;

	protected TBreakIterator() { this(CHAR); }
	private TBreakIterator(int kind) { this.kind = kind; }

	public static TBreakIterator getCharacterInstance() { return new TBreakIterator(CHAR); }
	public static TBreakIterator getCharacterInstance(Locale l) { return new TBreakIterator(CHAR); }
	public static TBreakIterator getWordInstance() { return new TBreakIterator(WORD); }
	public static TBreakIterator getWordInstance(Locale l) { return new TBreakIterator(WORD); }
	public static TBreakIterator getLineInstance() { return new TBreakIterator(LINE); }
	public static TBreakIterator getLineInstance(Locale l) { return new TBreakIterator(LINE); }
	public static TBreakIterator getSentenceInstance() { return new TBreakIterator(SENTENCE); }
	public static TBreakIterator getSentenceInstance(Locale l) { return new TBreakIterator(SENTENCE); }

	public void setText(String s) {
		text = s == null ? "" : s;
		List<Integer> b = new ArrayList<>();
		b.add(0);
		int n = text.length();
		for (int i = 1; i < n; i++) {
			if (isBoundary(text, i)) b.add(i);
		}
		if (n > 0) b.add(n);
		bounds = new int[b.size()];
		for (int i = 0; i < bounds.length; i++) bounds[i] = b.get(i);
		pos = 0;
	}

	public void setText(CharacterIterator it) {
		StringBuilder sb = new StringBuilder();
		for (char c = it.first(); c != CharacterIterator.DONE; c = it.next()) sb.append(c);
		setText(sb.toString());
	}

	public CharacterIterator getText() { return new StringCharacterIterator(text); }

	private boolean isBoundary(String t, int i) {
		char a = t.charAt(i - 1), c = t.charAt(i);
		if (Character.isHighSurrogate(a) && Character.isLowSurrogate(c)) return false;
		switch (kind) {
			case WORD: return type(a) != type(c) || type(c) == 2;
			case LINE: return Character.isWhitespace(a) && !Character.isWhitespace(c) || a == '-' && !Character.isWhitespace(c);
			case SENTENCE: return (a == '.' || a == '!' || a == '?') && Character.isWhitespace(c)
					|| i > 1 && Character.isWhitespace(a) && (t.charAt(i - 2) == '.' || t.charAt(i - 2) == '!' || t.charAt(i - 2) == '?') && !Character.isWhitespace(c);
			default: return true;
		}
	}

	/** 0 letter/digit, 1 space, 2 punctuation (each punctuation mark is its own word) */
	private static int type(char c) {
		if (Character.isLetterOrDigit(c) || c == '_' || c == '\'') return 0;
		return Character.isWhitespace(c) ? 1 : 2;
	}

	public int first() { pos = 0; return bounds[0]; }
	public int last() { pos = bounds.length - 1; return bounds[pos]; }
	public int current() { return bounds[pos]; }
	public int next() { if (pos >= bounds.length - 1) return DONE; return bounds[++pos]; }
	public int previous() { if (pos <= 0) return DONE; return bounds[--pos]; }

	public int next(int n) {
		int r = current();
		for (; n > 0 && r != DONE; n--) r = next();
		for (; n < 0 && r != DONE; n++) r = previous();
		return r;
	}

	public int following(int offset) {
		for (int i = 0; i < bounds.length; i++) if (bounds[i] > offset) { pos = i; return bounds[i]; }
		pos = bounds.length - 1;
		return DONE;
	}

	public int preceding(int offset) {
		for (int i = bounds.length - 1; i >= 0; i--) if (bounds[i] < offset) { pos = i; return bounds[i]; }
		pos = 0;
		return DONE;
	}

	public boolean isBoundary(int offset) {
		for (int b : bounds) if (b == offset) return true;
		return false;
	}

	@Override
	public Object clone() { TBreakIterator c = new TBreakIterator(kind); c.text = text; c.bounds = bounds; c.pos = pos; return c; }
}
