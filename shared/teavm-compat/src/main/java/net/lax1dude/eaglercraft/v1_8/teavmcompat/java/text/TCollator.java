package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.text;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.util.Comparator;
import java.util.Locale;

/** Text ordering. PRIMARY ignores case and accents, SECONDARY ignores case, TERTIARY/IDENTICAL compare exactly. */
public class TCollator implements Comparator<Object>, Cloneable {
	public static final int PRIMARY = 0, SECONDARY = 1, TERTIARY = 2, IDENTICAL = 3;
	public static final int NO_DECOMPOSITION = 0, CANONICAL_DECOMPOSITION = 1, FULL_DECOMPOSITION = 2;
	private int strength = TERTIARY;
	private int decomposition = NO_DECOMPOSITION;

	protected TCollator() { }
	public static TCollator getInstance() { return new TCollator(); }
	public static TCollator getInstance(Locale l) { return new TCollator(); }
	public static Locale[] getAvailableLocales() { return new Locale[] { Locale.ROOT }; }
	public int getStrength() { return strength; }
	public void setStrength(int s) { strength = s; }
	public int getDecomposition() { return decomposition; }
	public void setDecomposition(int d) { decomposition = d; }

	public int compare(String a, String b) {
		if (strength >= TERTIARY) return a.compareTo(b);
		String x = strength == PRIMARY ? TNormalizer.stripMarks(a) : a;
		String y = strength == PRIMARY ? TNormalizer.stripMarks(b) : b;
		return x.compareToIgnoreCase(y);
	}

	@Override
	public int compare(Object a, Object b) { return compare((String) a, (String) b); }
	public boolean equals(String a, String b) { return compare(a, b) == 0; }
	@Override
	public Object clone() { TCollator c = new TCollator(); c.strength = strength; c.decomposition = decomposition; return c; }
}
