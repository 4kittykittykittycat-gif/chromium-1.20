package chromium.jdkx.support;

import org.teavm.jso.JSBody;

/** Chromium Client: Unicode normalization through the browser's own String.normalize (used by java.text.Normalizer). */
public final class JsText {
	private JsText() { }

	@JSBody(params = { "s", "f" }, script = "return s.normalize(f);")
	public static native String normalize(String s, String f);

	@JSBody(params = { "s" }, script = "return s.normalize('NFD').replace(/[\\u0300-\\u036f]/g, '');")
	public static native String stripMarks(String s);
}
