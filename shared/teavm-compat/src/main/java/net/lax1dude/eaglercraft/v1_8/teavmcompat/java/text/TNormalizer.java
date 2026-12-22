package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.text;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
/** Unicode normalization through the browser's own String.normalize. */
public final class TNormalizer {
	private TNormalizer() { }

	public static String normalize(CharSequence src, TNormalizer$Form form) {
		return chromium.jdkx.support.JsText.normalize(src.toString(), form.name());
	}

	public static boolean isNormalized(CharSequence src, TNormalizer$Form form) {
		String s = src.toString();
		return s.equals(chromium.jdkx.support.JsText.normalize(s, form.name()));
	}

	/** Letters without accents ("é" -> "e"), used for loose text ordering. */
	static String stripMarks(String s) {
		return chromium.jdkx.support.JsText.stripMarks(s);
	}

}
