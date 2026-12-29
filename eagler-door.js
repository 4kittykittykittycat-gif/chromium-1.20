/* A plain address (java://) leads to a Java server, over the player's Wisp region. When nobody is signed in with Microsoft, a
   server that checks accounts could only say "Invalid session". Many of them have an Eaglercraft entrance at the same name, with
   a login of their own. So without an account that entrance is tried first, and the Java way in is used when there is none. */
(function () {
	"use strict";
	var Before = window.WebSocket;
	function door(url) {
		var m = /^java:\/\/([a-z0-9._-]+)(?::25565)?\/?$/i.exec(String(url));
		if (!m || m[1].indexOf(".") < 0 || !/[a-z]/i.test(m[1]) || /\.eaglerhost\.xyz$/i.test(m[1])) return "";
		var ready = window.__eoJavaReady ? window.__eoJavaReady() : window.__eaglercraftOnlineAcctSession && window.__eaglercraftOnlineAcctSession();
		return ready ? "" : "wss://" + m[1].replace(/\.$/, "") + "/";
	}
	class Either extends EventTarget {
		constructor(url, protocols, to) {
			super();
			this.url = String(url); this.extensions = ""; this.protocol = ""; this.kind = "arraybuffer"; this.held = null; this.over = false;
			this.onopen = this.onmessage = this.onclose = this.onerror = null;
			this.to = to;
			this.use(protocols === undefined ? new Before(url) : new Before(url, protocols));
		}
		use(ws) {
			var me = this;
			this.ws = ws;
			ws.binaryType = this.kind;
			["open", "message", "close", "error"].forEach(function (k) {
				ws.addEventListener(k, function (e) { if (me.ws === ws && !(me.held && k !== "message")) me.tell(k, e); });
			});
		}
		tell(k, e) {
			var c = k === "message" ? new MessageEvent(k, { data: e.data }) : k === "close" ? new CloseEvent(k, { code: e.code || 1005, reason: e.reason || "", wasClean: !!e.wasClean }) : new Event(k);
			if (this["on" + k]) this["on" + k](c);
			this.dispatchEvent(c);
		}
		get readyState() { return this.over ? 3 : this.held ? 1 : this.ws.readyState; }
		get bufferedAmount() { return this.ws.bufferedAmount || 0; }
		get binaryType() { return this.kind; }
		set binaryType(k) { this.kind = k; this.ws.binaryType = k; }
		send(d) {
			if (this.held) { this.held.push(d); return; }
			var b = d instanceof ArrayBuffer ? new Uint8Array(d) : ArrayBuffer.isView(d) ? new Uint8Array(d.buffer, d.byteOffset, d.byteLength) : null;
			if (!this.to || !b || b[0] !== 1) { this.to = ""; this.ws.send(d); return; }
			var to = this.to, me = this, first = b.slice().buffer, ws, t;
			this.to = ""; this.held = [first];
			function pass(java) {
				if (!me.held) return;
				clearTimeout(t);
				var h = me.held; me.held = null;
				if (me.over) return;
				if (java) { try { ws.close(); } catch (e) { } if (me.ws.readyState > 1) { me.tell("close", {}); return; } h.forEach(function (x) { me.ws.send(x); }); }
				else h.slice(1).forEach(function (x) { ws.send(x); });
			}
			t = setTimeout(function () { pass(true); }, 5000);
			try { ws = new Before(to); } catch (e) { pass(true); return; }
			ws.binaryType = "arraybuffer";
			ws.addEventListener("open", function () { if (me.held) ws.send(first); });
			ws.addEventListener("error", function () { pass(true); });
			ws.addEventListener("close", function () { pass(true); });
			ws.addEventListener("message", function hear(e) {
				if (!me.held) return;
				var k = e.data instanceof ArrayBuffer ? new Uint8Array(e.data)[0] : -1;
				if (k !== 2 && k !== 255) return pass(true);
				ws.removeEventListener("message", hear);
				console.log("[Eaglercraft Online] using the Eaglercraft login of " + to);
				var java = me.ws;
				me.use(ws);
				try { java.close(); } catch (x) { }
				pass(false);
				me.tell("message", { data: me.kind === "blob" ? new Blob([e.data]) : e.data });
			});
		}
		close(code, why) { this.over = true; this.held = null; if (code === undefined) this.ws.close(); else this.ws.close(code, why); }
	}
	window.WebSocket = new Proxy(Before, { construct: function (T, a) { var to = door(a[0]); return to ? new Either(a[0], a[1], to) : Reflect.construct(T, a); } });
})();
