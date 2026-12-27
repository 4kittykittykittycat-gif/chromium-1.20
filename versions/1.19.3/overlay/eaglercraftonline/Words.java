package eaglercraftonline;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Our own texts. Before 1.19.4 the game has no translation with a fallback, and it has no translations of ours. */
public final class Words {
	private Words() {
	}

	public static MutableComponent or(String key, String text, Object... args) {
		for (Object a : args) {
			int i = text.indexOf("%s");
			if (i >= 0) {
				text = text.substring(0, i) + (a instanceof Component ? ((Component) a).getString() : String.valueOf(a)) + text.substring(i + 2);
			}
		}

		return Component.literal(text);
	}
}
