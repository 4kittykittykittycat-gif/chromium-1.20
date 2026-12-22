/* Connections to Java servers, through the Wisp server the player picked in Regions. The game asks for a connection and
   reads what has arrived once a frame. Nothing here goes anywhere else than to that Wisp server. */
(function () {
	"use strict";
	function message(e) { return String(e && e.message || e || "unknown error"); }
	function late(ms, what) { return new Promise(function (_, no) { setTimeout(function () { no(new Error(what)); }, ms); }); }
	/* The Wisp library never tells the Wisp server that a connection is over: its own close() waits forever, and the player
	   stays on the Java server. So note which number every connection gets, and send the "close" message ourselves.
	   Wisp messages: kind (1 byte), number of the connection (4 bytes), then for 1 "connect": tcp/udp, port, name. */
	var Socket = window.WebSocket, wires = [];
	function watch(ws) {
		var send = ws.send;
		ws.send = function (data) {
			try {
				var b = data instanceof ArrayBuffer ? new Uint8Array(data) : ArrayBuffer.isView(data) ? new Uint8Array(data.buffer, data.byteOffset, data.byteLength) : null;
				if (b && b.length > 8 && b[0] === 1 && b[5] === 1) {
					wires.push({ ws: ws, id: b.slice(1, 5), to: new TextDecoder().decode(b.subarray(8)) + ":" + (b[6] | b[7] << 8) });
					if (wires.length > 200) wires.shift();
				}
			} catch (e) { }
			return send.call(ws, data);
		};
		return ws;
	}
	function Watched(url, protocols) { return watch(protocols === undefined ? new Socket(url) : new Socket(url, protocols)); }
	Watched.prototype = Socket.prototype;
	["CONNECTING", "OPEN", "CLOSING", "CLOSED"].forEach(function (k, i) { Watched[k] = i; });
	window.WebSocket = Watched;

	/* {read, write, hangUp()}. hangUp: call it when everything has been written. */
	async function tcp(address) {
		if (typeof window.__wispcraftTcp !== "function") throw new Error("The connection script didn't load. Reload the page.");
		var conn = await window.__wispcraftTcp(address), wire = null;
		for (var i = wires.length - 1; i >= 0 && !wire; i--) if (wires[i].to.toLowerCase() === address.toLowerCase()) wire = wires.splice(i, 1)[0];
		return { read: conn.read, write: conn.write, hangUp: function () {
			if (wire && wire.ws.readyState === 1) wire.ws.send(new Uint8Array([4, wire.id[0], wire.id[1], wire.id[2], wire.id[3], 2]));
			wire = null;
		} };
	}
	window.__eoTcp = tcp;

	/* state: 0 connecting, 1 open, 2 closed */
	window.__eoTcpOpen = function (address) {
		var c = { state: 0, error: "", arrived: [], bytes: 0, writer: null, reader: null, behind: 0 };
		function end(why) {
			if (c.state === 2) return;
			c.state = 2;
			if (why && !c.error) c.error = why;
			try { if (c.reader) c.reader.cancel().catch(function () { }); } catch (e) { }
			var began = Date.now();
			(function last() { // what was sent before still goes out first
				if (c.behind > 0 && Date.now() - began < 3000) setTimeout(last, 20); else if (c.hangUp) c.hangUp();
			})();
		}
		c.close = function () { end(""); };
		c.send = function (data) {
			if (c.state !== 1) return;
			var u = new Uint8Array(data);
			c.behind += u.length;
			c.writer.write(u).then(function () { c.behind -= u.length; }, function (e) { end(message(e)); });
		};
		c.take = function () {
			if (!c.arrived.length) return null;
			if (c.arrived.length === 1) { c.bytes = 0; return c.arrived.pop(); }
			var all = new Uint8Array(c.bytes), at = 0;
			c.arrived.forEach(function (b) { all.set(b, at); at += b.length; });
			c.arrived = []; c.bytes = 0;
			return all;
		};
		(async function () {
			var heard = false;
			try {
				var conn = await Promise.race([tcp(address), late(30000, "The Wisp server didn't answer. Try the other region.")]);
				if (c.state === 2) { conn.hangUp(); return; }
				c.hangUp = conn.hangUp;
				c.writer = conn.write.getWriter();
				c.reader = conn.read.getReader();
				c.state = 1;
				for (;;) {
					var r = await c.reader.read();
					if (r.done) break;
					var b = r.value instanceof Uint8Array ? r.value : new Uint8Array(r.value);
					if (b.length) { c.arrived.push(b); c.bytes += b.length; heard = true; }
				}
				// Wisp doesn't say whether a server was reached at all. One that is there answers something before it hangs up.
				end(heard ? "" : "Nothing answered at this address. The server may be offline, or the address is wrong.");
			} catch (e) { end(message(e)); }
		})();
		return c;
	};

	/* Many servers say with a DNS "SRV" record that they really are at another name or port. Asked over TCP through the
	   same Wisp server. No answer within 3 seconds counts as no record. */
	function question(name) {
		var labels = name.split("."), size = 1;
		labels.forEach(function (l) { size += l.length + 1; });
		var b = new Uint8Array(2 + 12 + size + 4), at = 14;
		b[0] = (b.length - 2) >> 8; b[1] = (b.length - 2) & 255;
		b[2] = Math.random() * 256; b[3] = Math.random() * 256; b[4] = 1; b[7] = 1;
		labels.forEach(function (l) { b[at++] = l.length; for (var i = 0; i < l.length; i++) b[at++] = l.charCodeAt(i); });
		at++; b[at + 1] = 33; b[at + 3] = 1;
		return b;
	}
	function readName(b, at) {
		var out = [], next = -1;
		for (var hops = 0; hops < 100; hops++) {
			var n = b[at];
			if (n === undefined) throw new Error("bad DNS answer");
			if (n === 0) { if (next < 0) next = at + 1; break; }
			if ((n & 0xC0) === 0xC0) { if (next < 0) next = at + 2; at = (n & 63) << 8 | b[at + 1]; continue; }
			out.push(String.fromCharCode.apply(null, b.subarray(at + 1, at + 1 + n)));
			at += n + 1;
		}
		return { name: out.join("."), next: next };
	}
	window.__eoReadSrv = function (b) {
		var v = new DataView(b.buffer, b.byteOffset, b.length), at = 12, best = null;
		for (var q = v.getUint16(4); q > 0; q--) at = readName(b, at).next + 4;
		for (var a = v.getUint16(6); a > 0; a--) {
			at = readName(b, at).next;
			var type = v.getUint16(at), length = v.getUint16(at + 8), data = at + 10;
			if (type === 33) {
				var priority = v.getUint16(data);
				if (!best || priority < best.priority) best = { priority: priority, port: v.getUint16(data + 4), name: readName(b, data + 6).name };
			}
			at = data + length;
		}
		return best && best.name ? best.name + ":" + best.port : "";
	};
	async function srv(host) {
		var conn = await tcp("1.1.1.1:53"), w = conn.write.getWriter(), r = conn.read.getReader();
		try {
			await w.write(question("_minecraft._tcp." + host));
			var all = new Uint8Array(0);
			for (;;) {
				var p = await r.read();
				if (p.done) return "";
				var add = p.value instanceof Uint8Array ? p.value : new Uint8Array(p.value), n = new Uint8Array(all.length + add.length);
				n.set(all); n.set(add, all.length); all = n;
				if (all.length >= 2 && all.length >= 2 + (all[0] << 8 | all[1])) return window.__eoReadSrv(all.slice(2, 2 + (all[0] << 8 | all[1])));
			}
		} finally { r.cancel().catch(function () { }); conn.hangUp(); }
	}
	/* A player's skin or cape picture. The only outside pictures there are, and they too come through the Wisp server.
	   done: false while waiting; data: the PNG, or null when there is none. */
	window.__eoTextureStart = function (url) {
		var a = { done: false, data: null }, m = /^https?:\/\/textures\.minecraft\.net(\/texture\/[0-9a-f]{1,80})$/i.exec(String(url));
		if (!m || typeof window.__wispcraftFetch !== "function") { a.done = true; return a; }
		Promise.race([window.__wispcraftFetch("https://textures.minecraft.net" + m[1]), late(20000, "no answer")]).then(function (r) {
			if (r.status !== 200) throw new Error("status " + r.status);
			return r.arrayBuffer();
		}).then(function (b) { a.data = b.byteLength < 1000000 ? new Int8Array(b) : null; a.done = true; }, function (e) {
			console.warn("a player's skin didn't load: " + message(e));
			a.done = true;
		});
		return a;
	};

	/* A pack that a server asks for. Like everything about a server it goes through the Wisp server. */
	window.__eoDownloadStart = function (url, most) {
		var a = { done: false, data: null, error: "" };
		(async function () {
			if (!/^https?:\/\//i.test(url)) throw new Error("only http and https");
			if (typeof window.__wispcraftFetch !== "function") throw new Error("no connection");
			var r = await window.__wispcraftFetch(url);
			for (var hops = 0; hops < 5 && r.status >= 300 && r.status < 400 && r.headers.get("location"); hops++) {
				url = new URL(r.headers.get("location"), url).href;
				r = await window.__wispcraftFetch(url);
			}
			if (r.status !== 200) throw new Error("status " + r.status);
			var length = +r.headers.get("content-length") || 0;
			if (length > most) throw new Error("too big");
			var b = await r.arrayBuffer();
			if (b.byteLength > most) throw new Error("too big");
			return new Int8Array(b);
		})().then(function (d) { a.data = d; a.done = true; }, function (e) { a.error = message(e); a.done = true; });
		return a;
	};

	/* answer: null while waiting, "" for no record, or "name:port" */
	window.__eoSrvStart = function (host) {
		var a = { answer: null };
		host = String(host).replace(/\.$/, "");
		if (/^[\d.]+$/.test(host) || host.indexOf(":") >= 0 || host.indexOf(".") < 0 || !/^[a-z0-9._-]+$/i.test(host)) { a.answer = ""; return a; }
		Promise.race([srv(host), late(3000, "no answer")]).then(function (x) { a.answer = x; }, function (e) {
			console.warn("no SRV answer: " + message(e));
			a.answer = "";
		});
		return a;
	};
})();
