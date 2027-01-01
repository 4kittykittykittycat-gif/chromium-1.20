/* 26.x speaks to its Wisp region itself. This stands in between, for two cases only: an address typed with wss:// while the
   switch is on Wisp (the game then asks the region for port 80 or 443), and a plain address while nobody is signed in with
   Microsoft. Both go through server-net.js, which knows the Eaglercraft login. Everything else passes untouched. */
(function () {
	"use strict";
	var Before = window.WebSocket;
	function bytes(d) { return d instanceof ArrayBuffer ? new Uint8Array(d) : ArrayBuffer.isView(d) ? new Uint8Array(d.buffer, d.byteOffset, d.byteLength) : null; }
	function ready() { return !!(window.__eoJavaReady ? window.__eoJavaReady() : window.__eaglercraftOnlineAcctSession && window.__eaglercraftOnlineAcctSession()); }
	function stand(ws) {
		var send = ws.send, ours = {}, held = {}, parts = window.__eoEaglerParts;
		function tell(kind, id, data) {
			var f = new Uint8Array(5 + data.length); f[0] = kind; f.set(id, 1); f.set(data, 5);
			ws.dispatchEvent(new MessageEvent("message", { data: ws.binaryType === "blob" ? new Blob([f]) : f.buffer }));
		}
		function open(id, key, address, early, list) {
			var c = (list ? window.__eoPingOpen : window.__eoTcpOpen)(address, list), o = ours[key] = { c: c, early: early || [], n: 0, over: false };
			var t = setInterval(function () {
				if (c.state === 1 && o.early.length) o.early.splice(0).forEach(function (b) { c.send(b); });
				var b = c.arrived.length ? c.take() : null;
				if (b) for (var at = 0; at < b.length; at += 32768) tell(2, id, b.subarray(at, at + 32768));
				if (c.state === 2 && !c.arrived.length) { clearInterval(t); if (!o.over && ws.readyState === 1) tell(4, id, [2]); delete ours[key]; }
				else if (o.over || ws.readyState > 1) { clearInterval(t); c.close(); delete ours[key]; }
			}, 5);
		}
		ws.send = function (d) {
			try {
				var b = bytes(d);
				if (b && b.length >= 5) {
					var id = b.slice(1, 5), key = id.join();
					if (b[0] === 1 && b[5] === 1 && b.length > 8) {
						var port = b[6] | b[7] << 8, host = new TextDecoder().decode(b.subarray(8)), named = /^(?=.*[a-z])[a-z0-9._-]+$/i.test(host) && host.indexOf(".") > 0;
						if (named && (port === 80 || port === 443)) return open(id, key, window.__eoEaglerAddress("wss://" + host));
						if (named && port !== 53) { // wait for what the game wants there
							held[key] = { all: [b.slice()], data: [], packets: new parts.Packets(), said: [], host: host, port: port, direct: port !== 25565 || ready() };
							return;
						}
					} else if (held[key]) {
						var h = held[key];
						h.all.push(b.slice());
						if (b[0] === 4) delete held[key];
						if (b[0] !== 2) return;
						h.data.push(b.slice(5));
						h.said = h.said.concat(h.packets.add(b.slice(5)));
						if (h.asked || !h.said.length) return;
						var i = parts.readIntent(h.said[0]);
						if (i && i.wants === 1 && window.__eoPingOpen) { // the server list: server-net.js knows the answer already, or asks for it
							delete held[key];
							return open(id, key, h.host + ":" + h.port, h.data, true);
						}
						if (i && i.wants !== 1 && !h.direct && h.said.length < 2) return;
						h.asked = true;
						var go = function (yes) {
							if (held[key] !== h) return;
							delete held[key];
							if (yes) { console.log("[Eaglercraft Online] using the Eaglercraft login of " + h.host); open(id, key, window.__eoEaglerAddress("wss://" + h.host), h.data); }
							else h.all.forEach(function (x) { send.call(ws, x); });
						};
						if (!i || i.wants === 1 || h.direct) go(false);
						else Promise.race([parts.opens("wss://" + h.host + "/", i.proto, parts.readHello(h.said[1])), new Promise(function (ok) { setTimeout(ok, 6000); })]).then(go);
						return;
					} else if (ours[key]) {
						var o = ours[key];
						if (b[0] === 2) {
							var p = b.slice(5);
							if (o.c.state === 1) o.c.send(p); else o.early.push(p);
							if (++o.n % 32 === 0) tell(3, id, [128, 0, 0, 0]);
						} else if (b[0] === 4) o.over = true;
						return;
					}
				}
			} catch (e) { console.warn("[Eaglercraft Online] connection", e); }
			return send.call(ws, d);
		};
		return ws;
	}
	// the game opens its Wisp connection with the browser's own kind of socket, which it finds under this name
	var native = window.__eaglerNativeWebSocket || Before.prototype.constructor;
	window.__eaglerNativeWebSocket = new Proxy(native, { construct: function (T, a) { return stand(Reflect.construct(T, a)); } });
})();
