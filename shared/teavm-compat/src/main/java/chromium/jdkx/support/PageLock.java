package chromium.jdkx.support;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * One name can be held by one browser tab (or one of its workers) at a time. The browser lets go of it by itself when
 * the tab or worker ends, so a crash never leaves a world locked.
 */
public final class PageLock {

	private PageLock() {
	}

	@JSFunctor
	private interface Answer extends JSObject {
		void got(boolean held);
	}

	/**
	 * False when another tab has it. Waits a moment first, because a world that was just closed is let go a little
	 * later. True when the browser can't lock at all: then nothing can be known, and playing must still work.
	 */
	@Async
	public static native Boolean take(String name);

	private static void take(String name, AsyncCallback<Boolean> cb) {
		request("chromium-" + GameVersion.ID + name, 1500, held -> cb.complete(held));
	}

	@JSBody(params = { "name", "wait", "answer" }, script = "var g = globalThis, held = g.__eoLocks || (g.__eoLocks = {});"
			+ "var locks = null; try { locks = navigator.locks; } catch (e) {}"
			+ "if (!locks || held[name]) { setTimeout(function() { answer(!held[name]); }, 0); return; }"
			+ "var stop = new AbortController(), said = false;"
			+ "function say(v) { if (!said) { said = true; clearTimeout(timer); answer(v); } }"
			+ "var timer = setTimeout(function() { stop.abort(); }, wait);"
			+ "try { locks.request(name, { signal: stop.signal }, function() {"
			+ " return new Promise(function(done) { held[name] = done; say(true); }); })"
			+ ".catch(function(e) { say(!e || e.name !== 'AbortError'); }); } catch (e) { setTimeout(function() { say(true); }, 0); }")
	private static native void request(String name, int wait, Answer answer);

	@JSBody(params = "name", script = "name = 'chromium-" + GameVersion.ID + "' + name; var held = globalThis.__eoLocks;"
			+ "if (held && held[name]) { var done = held[name]; delete held[name]; done(); }")
	public static native void give(String name);
}
