package chromium.jdkx.plugin;

/**
 * Chromium Client: the smaller mod reflection set. Fields and constructors of mod classes, no methods.
 * Used instead of ChromiumModReflection when the full set makes the client's build too big.
 */
public class ChromiumModReflectionLite extends ChromiumModReflection {
	@Override
	protected boolean methods() {
		return false;
	}
}
