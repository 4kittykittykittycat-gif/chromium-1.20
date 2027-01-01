/* Connections to servers. Java servers: through the Wisp server the player picked in Regions. Eaglercraft servers: a websocket
   straight to the address the player gave. The game asks for a connection and reads what has arrived once a frame. */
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

	/* Eaglercraft servers, over a websocket of their own (wss://). The game speaks to them as to any Java server. Here its
	   first packets become the Eaglercraft login (versions 3 to 5), and after that every packet is one message, without its
	   length in front. Such a server checks names and passwords itself, in its own way: no Microsoft account is asked for, and
	   nothing of one is ever sent. */
	var named = [], asked = {}; // websocket addresses the game knows by a short name; names that a DNS record sent elsewhere
	window.__eoEaglerAddress = function (url) {
		var m = /^(wss?):\/\/([^\/?#\s]+)([^#\s]*)$/i.exec(String(url).trim());
		if (!m) return "server.invalid";
		var u = m[1].toLowerCase() + "://" + m[2] + (m[3] || "/"), i = named.indexOf(u);
		if (i < 0) i = named.push(u) - 1;
		return "ws" + i + ".eagler.invalid:443";
	};
	function eaglerUrl(address) {
		var m = /^ws(\d+)\.eagler\.invalid:443$/i.exec(address);
		return m ? named[+m[1]] : "";
	}
	var enc = new TextEncoder(), dec = new TextDecoder();
	function varint(n) { var o = []; n >>>= 0; while (n > 127) { o.push(n & 127 | 128); n >>>= 7; } o.push(n); return o; }
	function readVarint(b, at) { // {value, next}, null when more has to arrive
		for (var v = 0, s = 0; s < 35; s += 7) {
			if (at >= b.length) return null;
			var c = b[at++];
			v |= (c & 127) << s;
			if (c < 128) return { value: v, next: at };
		}
		throw new Error("bad packet length");
	}
	function join() {
		var n = 0, i, at = 0;
		for (i = 0; i < arguments.length; i++) n += arguments[i].length;
		var o = new Uint8Array(n);
		for (i = 0; i < arguments.length; i++) { o.set(arguments[i], at); at += arguments[i].length; }
		return o;
	}
	function framed(p) { return join(varint(p.length), p); }
	function text(s) { var b = enc.encode(s); return join(varint(b.length), b); }
	function short8(s) { var b = enc.encode(s).slice(0, 255); return join([b.length], b); }
	/* takes whole packets out of what the game has written */
	function Packets() { this.rest = new Uint8Array(0); }
	Packets.prototype.add = function (b) {
		this.rest = this.rest.length ? join(this.rest, b) : b;
		var out = [], at = 0;
		for (;;) {
			var l = readVarint(this.rest, at);
			if (!l || this.rest.length - l.next < l.value) break;
			out.push(this.rest.slice(l.next, l.next + l.value));
			at = l.next + l.value;
		}
		if (at) this.rest = this.rest.slice(at);
		return out;
	};
	/* the game's first packet: which version, and what it wants: 1 the server list, 2 to join, 3 to join from another server */
	function readIntent(p) {
		var id = readVarint(p, 0), proto = readVarint(p, id.next), n = readVarint(p, proto.next), at = n.next + n.value + 2;
		return id.value === 0 ? { proto: proto.value, wants: readVarint(p, at).value } : null;
	}
	function readHello(p) { var id = readVarint(p, 0), n = readVarint(p, id.next); return dec.decode(p.subarray(n.next, n.next + n.value)); }
	function plainText(m) { // servers send either text or a chat component
		try { var j = JSON.parse(m); if (j && typeof j === "object") return j; } catch (e) { }
		return { text: m };
	}
	function reason(why) { return framed(join([0], text(JSON.stringify(typeof why === "string" ? { text: why } : why)))); }
	function welcome(proto, uuid, name) { // "Login Success" as this version of the game knows it
		var hex = Array.prototype.map.call(uuid, function (x) { return (x + 256).toString(16).slice(1); }).join("");
		return framed(join([2], proto < 735 ? text(hex.replace(/^(.{8})(.{4})(.{4})(.{4})/, "$1-$2-$3-$4-")) : uuid, text(name),
			proto >= 759 ? [0] : [], proto === 766 || proto === 767 ? [0] : []));
	}
	function openSocket(url) {
		return new Promise(function (ok, fail) {
			function no(e) { e.nothing = true; fail(e); }
			var ws, t, q = [], wake = null, s = { ended: false };
			try { ws = new Socket(url); } catch (e) { return no(new Error("This page can't connect to " + url)); }
			ws.binaryType = "arraybuffer";
			t = setTimeout(function () { ws.close(); no(new Error("The server didn't answer.")); }, 12000);
			ws.onopen = function () { clearTimeout(t); ok(s); };
			ws.onmessage = function (e) { q.push(typeof e.data === "string" ? e.data : new Uint8Array(e.data)); if (wake) wake(); };
			ws.onerror = ws.onclose = function () { clearTimeout(t); s.ended = true; if (wake) wake(); no(new Error("Nothing answered at this address. The server may be offline, or the address is wrong.")); };
			s.send = function (d) { if (ws.readyState === 1) ws.send(d); };
			s.close = function () { try { ws.close(); } catch (e) { } };
			s.next = async function (ms) { // null: closed, or nothing within that time
				var end = ms ? Date.now() + ms : 0;
				while (!q.length && !s.ended) {
					var left = end ? end - Date.now() : 0;
					if (end && left <= 0) return null;
					await new Promise(function (r) { wake = r; if (end) setTimeout(r, left); });
					wake = null;
				}
				return q.length ? q.shift() : null;
			};
		});
	}
	function Reader(b) { this.b = b; this.at = 1; }
	Reader.prototype.u8 = function () { return this.b[this.at++]; };
	Reader.prototype.u16 = function () { return this.u8() << 8 | this.u8(); };
	Reader.prototype.bytes = function (n) { this.at += n; return this.b.slice(this.at - n, this.at); };
	Reader.prototype.text = function (n) { return dec.decode(this.bytes(n)); };
	function refused(r, version) { // an error message during the login
		var code = r.u8(), n = version >= 3 ? r.u16() : r.u8();
		var m = r.text(Math.min(n || r.b.length, r.b.length - r.at));
		if (code === 6 || code === 7) return "Too many connections to this server. Try again in a while.";
		if (code === 9) return "This server wants a password before you join (" + m.replace(/^Authentication Required:\s*(\[\d+\]\s*)?/i, "") + "). This version of the game can't ask for one.";
		return code === 8 ? plainText(m) : "The server refused the login (" + code + "). " + m;
	}
	/* {socket, uuid, name}, or throws with the reason in .why */
	async function eaglerLogin(url, proto, name, hops) {
		var s = await openSocket(url);
		function no(why) { s.close(); var e = new Error(typeof why === "string" ? why : JSON.stringify(why)); e.why = why; return e; }
		async function answer(what) {
			var a;
			do a = await s.next(15000); while (typeof a === "string");
			if (!a) throw no("The server stopped answering during the login (" + what + ").");
			return a;
		}
		s.send(join([1, 2, 0, 3, 0, 3, 0, 4, 0, 5, 0, 1, proto >> 8, proto & 255], short8("Eaglercraft Online"), short8("1"), [0], short8(name)));
		var b = await answer("version"), r = new Reader(b);
		if (b[0] === 3) {
			r.at += 0; r.bytes(2 * r.u16()); r.bytes(2 * r.u16());
			throw no(r.text(r.u8()) || "This server doesn't support this version of the game.");
		}
		if (b[0] === 255) throw no(refused(r, 2));
		if (b[0] !== 2) throw no("This isn't an Eaglercraft server that the game knows.");
		var v = r.u16(), game = r.u16();
		if (v < 3 || v > 5) throw no("This server uses another version of the Eaglercraft login (" + v + ").");
		if (game !== proto) throw no("This server doesn't support this version of the game.");
		r.bytes(r.u8()); r.bytes(r.u8());
		var auth = r.u8(); r.bytes(r.u16());
		var nick = v < 5 || r.u8() !== 0;
		if (auth) throw no("This server wants a password before you join. This version of the game can't ask for one.");
		s.send(join([4], nick ? short8(name) : [0], short8("default"), [0], v >= 4 ? [0, 0] : [], v >= 5 ? [0, 0] : []));
		b = await answer("name"); r = new Reader(b);
		if (b[0] === 6) throw no(plainText(r.text(r.u16())));
		if (b[0] === 255) throw no(refused(r, v));
		if (b[0] === 10 && v >= 5) {
			s.close();
			var to = r.text(r.u16());
			if (!/^wss?:\/\//i.test(to) || (hops || 0) >= 3) throw no("The server sent the game to an address it can't open.");
			return eaglerLogin(to, proto, name, (hops || 0) + 1);
		}
		if (b[0] !== 5) throw no("The server gave an unknown answer to the login.");
		var given = r.text(r.u8()), uuid = r.bytes(16);
		var skin = join(short8(v >= 4 ? "skin_v2" : "skin_v1"), [0, 5, 1, 0, 0, 0, 0]), cape = join(short8("cape_v1"), [0, 5, 1, 0, 0, 0, 0]);
		if (v >= 4) s.send(join([7, 2], skin, cape)); else { s.send(join([7], skin)); s.send(join([7], cape)); }
		s.send(new Uint8Array([8]));
		b = await answer("end");
		if (b[0] === 255) throw no(refused(new Reader(b), v));
		if (b[0] !== 9) throw no("The server didn't finish the login.");
		return { socket: s, uuid: uuid, name: given };
	}
	/* the picture comes as 64 x 64 points */
	function icon(b) {
		try {
			var c = document.createElement("canvas"), x = c.getContext("2d");
			c.width = c.height = 64;
			x.putImageData(new ImageData(new Uint8ClampedArray(b.slice(0, 16384)), 64, 64), 0, 0);
			return c.toDataURL("image/png");
		} catch (e) { return ""; }
	}
	async function eaglerStatus(url, proto) {
		var s = await openSocket(url);
		try {
			var began = Date.now(), a;
			s.send("Accept: MOTD");
			do a = await s.next(12000); while (a && typeof a !== "string");
			if (!a) throw new Error("The server didn't answer.");
			var ms = Date.now() - began, j = JSON.parse(a), d = j.data || {};
			if (typeof d !== "object" || !d.motd) throw new Error("The server didn't say anything about itself.");
			var out = { version: { name: String(j.vers || j.brand || "Eaglercraft"), protocol: c.proto }, description: { text: [].concat(d.motd).join("\n") },
				players: { max: +d.max || 0, online: +d.online || 0, sample: [].concat(d.players || []).slice(0, 12).map(function (n) { return { name: String(n), id: "00000000-0000-0000-0000-000000000000" }; }) } };
			if (d.icon) {
				do a = await s.next(3000); while (typeof a === "string");
				var p = a && a.length >= 16384 ? icon(a) : "";
				if (p) out.favicon = p;
			}
			return { json: JSON.stringify(out), ms: ms };
		} finally { s.close(); }
	}
	/* c: what the game holds (below). first: packets it has written before this connection was chosen. dead: called with
	   the packets so far when there is no websocket at this address at all */
	function eagler(c, url, first, dead) {
		var packets = new Packets(), all = [], stage = 0, proto = 0, login = null, mine = null, ping = 0;
		function give(b) { c.arrived.push(b); c.bytes += b.length; }
		function over(e) {
			if (stage === 9) return;
			if (dead && !mine && e && e.nothing) { stage = 9; return dead(all, e); }
			if (login && !mine) give(reason(e && e.why || message(e)));
			stage = 9;
			if (mine) mine.close();
			c.end(login ? "" : message(e));
		}
		async function play() { // from here on the packets are the game's own
			for (;;) {
				var b = await mine.next();
				if (b === null) break;
				if (typeof b === "string" || !b.length || b[0] === 0xEE && b.length > 1 && b[1] !== 0) continue; // 0xEE: extras for other Eaglercraft games
				give(framed(b));
			}
			stage = 9;
			c.end("");
		}
		function packet(p) {
			if (stage < 4) all.push(p);
			if (stage === 0) {
				var i = readIntent(p);
				if (!i) return over(new Error("unknown first packet"));
				proto = i.proto;
				stage = i.wants === 1 ? 1 : 2;
			} else if (stage === 1) {
				if (p[0] === 0) eaglerStatus(url, proto).then(function (a) { ping = a.ms; give(framed(join([0], text(a.json)))); }, over);
				else if (p[0] === 1) setTimeout(function () { give(framed(p)); }, ping); // the time the server took to answer
			} else if (stage === 2) {
				login = readHello(p);
				stage = 3;
				eaglerLogin(url, proto, login).then(function (a) {
					if (stage === 9) return a.socket.close();
					mine = a.socket;
					give(welcome(proto, a.uuid, a.name));
					if (proto < 764) { stage = 5; play(); } else stage = 4;
				}, over);
			} else if (stage === 4) { // "Login Acknowledged": the server knows already
				if (p[0] === 3) { stage = 5; play(); }
			} else if (stage === 5) mine.send(p);
		}
		c.send = function (data) {
			if (c.state !== 1 || stage === 9) return;
			try { packets.add(new Uint8Array(data)).forEach(packet); } catch (e) { over(e); }
		};
		c.hangUp = function () { stage = 9; if (mine) mine.close(); };
		c.state = 1;
		(first || []).forEach(packet);
	}
	/* A plain address leads to a Java server. When that one wants a Microsoft account and nobody is signed in, the join could
	   only fail. Many such servers have an Eaglercraft entrance at the same name, with their own login: then that one is used. */
	async function opens(url, proto, name) {
		var s;
		try {
			s = await openSocket(url);
			s.send(join([1, 2, 0, 3, 0, 3, 0, 4, 0, 5, 0, 1, proto >> 8, proto & 255], short8("Eaglercraft Online"), short8("1"), [0], short8(name)));
			var a = await s.next(5000);
			return !!a && (a[0] === 2 ? (a[3] << 8 | a[4]) === proto : a[0] === 255); // 255: it speaks this language, and its message says why not
		} catch (e) { return false; } finally { if (s) s.close(); }
	}
	function wantsAccount(p, proto) { return p[0] === 1 && !((proto >= 766) && p[p.length - 1] === 0); }

	window.__eoEaglerParts = { Packets: Packets, readIntent: readIntent, readHello: readHello, opens: opens }; // for wisp-door.js of 26.x

	/* state: 0 connecting, 1 open, 2 closed */
	window.__eoTcpOpen = function (address) {
		address = String(address).replace(/[\s\u200b\ufeff]+/g, ""); // a space copied along with the address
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
		c.end = end;
		c.close = function () { end(""); };
		var said = [], sent = new Packets(), door = "", held = null; // what the game said first, while the server hasn't answered
		var nobody = !(window.__eoJavaReady && window.__eoJavaReady());
		if (/:25565$/.test(address) || asked[address.toLowerCase()]) door = (asked[address.toLowerCase()] || address.replace(/:\d+$/, "")).replace(/\.$/, "");
		if (!/[a-z]/i.test(door) || door.indexOf(".") < 0 || door.indexOf(":") >= 0 || window.__eoJavaReady && window.__eoJavaReady()) door = "";
		c.send = function (data) {
			if (c.state !== 1) return;
			var u = new Uint8Array(data);
			if (said) try { said = said.concat(sent.add(u)); } catch (e) { said = null; door = ""; }
			if (held) return void held.push(u);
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
		if (!eaglerUrl(address)) { java(address); return c; }
		var game = c.send;
		eagler(c, eaglerUrl(address), null, function (packets, e) {
			// wss:// was typed, but the server only has the way in for Java: take that one
			var to = new URL(eaglerUrl(address)), host = to.hostname, i = readIntent(packets[0]);
			if (to.port || !/[a-z]/i.test(host) || host.indexOf(".") < 0 || !i) { if (i && i.wants !== 1) c.arrived.push(reason(message(e))); return end(message(e)); }
			held = []; c.send = game; c.hangUp = null; door = "";
			var a = window.__eoSrvStart(host), wait = setInterval(function () {
				if (a.answer === null) return;
				clearInterval(wait);
				if (c.state === 2) return;
				var at = a.answer || host + ":25565", n = at.lastIndexOf(":"), port = +at.slice(n + 1);
				console.log("[Eaglercraft Online] no websocket at " + host + ", trying it as a Java server");
				packets[0] = join([0], varint(i.proto), text(at.slice(0, n)), [port >> 8, port & 255], varint(i.wants));
				said = packets.slice();
				java(at, packets);
			}, 20);
		});
		return c;
		async function java(address, first) {
			var heard = false;
			try {
				var conn = await Promise.race([tcp(address), late(30000, "The Wisp server didn't answer. Try the other region.")]);
				if (c.state === 2) { conn.hangUp(); return; }
				c.hangUp = conn.hangUp;
				c.writer = conn.write.getWriter();
				c.reader = conn.read.getReader();
				c.state = 1;
				if (first) {
					for (var f = 0; f < first.length; f++) await c.writer.write(framed(first[f]));
					var late0 = held; held = null; late0.forEach(function (u) { c.send(u); });
				}
				for (var tries = 0;;) {
					var reading = c.reader.read(), asking = !heard && tries < 1;
					var r = asking ? await Promise.race([reading, late(4000, "").catch(function () { return null; })]) : await reading;
					if (asking && (!r || r.done) && c.state === 1 && said && said.length > 1 && readIntent(said[0]).wants === 1) {
						tries++;
						reading.catch(function () { });
						var gone = c.reader, bye = c.hangUp, again = await Promise.race([tcp(address), late(5000, "")]).catch(function () { return null; });
						if (again) {
							if (c.state === 2) { again.hangUp(); return; }
							c.hangUp = again.hangUp; c.writer = again.write.getWriter(); c.reader = again.read.getReader();
							gone.cancel().catch(function () { }); bye();
							for (var w = 0; w < said.length; w++) await c.writer.write(framed(said[w]));
							continue;
						}
					}
					if (!r) r = await reading;
					if (r.done) break;
					var b = r.value instanceof Uint8Array ? r.value : new Uint8Array(r.value);
					if (b.length && (door || nobody) && said && said.length) {
						var i = readIntent(said[0]);
						if (i.wants === 1 || said.length > 1) {
							var p = new Packets().add(b)[0];
							var asks = i.wants !== 1 && p && wantsAccount(p, i.proto);
							if (asks && door && await opens("wss://" + door + "/", i.proto, readHello(said[1]))) {
								var java = c.hangUp, r0 = c.reader;
								console.log("[Eaglercraft Online] " + door + " wants a Microsoft account, using its Eaglercraft login");
								eagler(c, "wss://" + door + "/", said.slice(0, 2));
								r0.cancel().catch(function () { }); java();
								return;
							}
							door = "";
							if (asks && nobody) { // the game could only say "Invalid session" now
								c.arrived.push(reason("This server checks Microsoft accounts. Sign in with Microsoft in Edit Profile. Or try another player name there: some servers only ask for names that belong to somebody."));
								return end("");
							}
						}
					}
					if (b.length) { c.arrived.push(b); c.bytes += b.length; heard = true; said = null; door = ""; }
				}
				// Wisp doesn't say whether a server was reached at all. One that is there answers something before it hangs up.
				end(heard ? "" : "Nothing answered at this address. The server may be offline, or the address is wrong.");
			} catch (e) { end(message(e)); }
		}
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
	var looked = {}, LOOKED = "eaglercraftonline.srv";
	try { looked = JSON.parse(localStorage.getItem(LOOKED)) || {}; Object.keys(looked).forEach(function (k) { if (looked[k].is) asked[looked[k].is.toLowerCase()] = k; }); } catch (e) { }
	function firstOf(all) { // the first that works
		return new Promise(function (ok, no) { var left = all.length; all.forEach(function (p) { p.then(ok, function (e) { if (!--left) no(e); }); }); });
	}
	async function srv(host, from) {
		var conn = await tcp(from), w = conn.write.getWriter(), r = conn.read.getReader();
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
	window.__eoSrvStart = function (host, quick) { // quick: what it was during the last day is good enough, for the server list
		var a = { answer: null };
		host = String(host).replace(/\.$/, "");
		if (/^[\d.]+$/.test(host) || host.indexOf(":") >= 0 || host.indexOf(".") < 0 || !/^[a-z0-9._-]+$/i.test(host)) { a.answer = ""; return a; }
		var key = host.toLowerCase(), old = looked[key];
		if (old && Date.now() - old.at < 300000) { a.answer = old.is; return a; }
		if (quick && old && Date.now() - old.at < 86400000) a.answer = old.is;
		Promise.race([firstOf([srv(host, "1.1.1.1:53"), srv(host, "8.8.8.8:53")]), late(3000, "no answer")]).then(function (x) { looked[key] = { at: Date.now(), is: x }; try { localStorage.setItem(LOOKED, JSON.stringify(looked)); } catch (e) { } return x; }).then(function (x) { if (x) asked[x.toLowerCase()] = host; if (a.answer === null) a.answer = x; }, function (e) {
			console.warn("no SRV answer: " + message(e));
			if (a.answer === null) a.answer = "";
		});
		return a;
	};

	/* The server list. What a server says about itself is asked here, for all servers at once, and remembered, so that the list is
	   there at once the next time and nothing waits for a server that doesn't answer. The game still believes it asks each of them
	   itself: it gets the same answer, and its "ping" as late as the server's really came. */
	var PINGS = "eaglercraftonline.pings", known = {}, asking = {}, turn = [], busy = 0, proto = 0;
	try { known = JSON.parse(localStorage.getItem(PINGS)) || {}; } catch (e) { }
	function keep() {
		var names = Object.keys(known).sort(function (a, b) { return known[b].at - known[a].at; }), small = {}, size = 0;
		names.slice(0, 60).forEach(function (n) { size += known[n].says.length; if (size < 900000) small[n] = known[n]; });
		try { localStorage.setItem(PINGS, JSON.stringify(small)); } catch (e) { }
	}
	function put64(b) { for (var s = "", i = 0; i < b.length; i += 8192) s += String.fromCharCode.apply(null, b.subarray(i, i + 8192)); return btoa(s); }
	function get64(s) { return Uint8Array.from(atob(s), function (c) { return c.charCodeAt(0); }); }
	function pause(ms) { return new Promise(function (ok) { setTimeout(ok, ms); }); }
	async function whatItSays(address, n, found) { // {says: the packet, ms}
		var at = address;
		if (!found && /:25565$/.test(at)) {
			var s = window.__eoSrvStart(at.slice(0, -6), true);
			while (s.answer === null) await pause(10);
			if (s.answer) at = s.answer;
		}
		var host = address.replace(/:\d+$/, ""), port = +at.replace(/^.*:/, ""), c = window.__eoTcpOpen(at), got = new Packets(), end = Date.now() + 8000, sent = 0, says = null;
		try {
			while (Date.now() < end) {
				if (c.state === 1 && !sent) {
					sent = 1;
					c.send(join(framed(join([0], varint(n), text(host), [port >> 8, port & 255], [1])), framed([0])).buffer);
				}
				var b = c.take(), all = b ? got.add(b) : [];
				for (var i = 0; i < all.length; i++) {
					if (all[i][0] === 0 && !says) { says = all[i]; sent = Date.now(); c.send(framed([1, 0, 0, 0, 0, 0, 0, 0, 1]).buffer); }
					else if (all[i][0] === 1 && says) return { says: says, ms: Date.now() - sent };
				}
				if (c.state === 2 || says && Date.now() - sent > 2500) break; // some never answer the ping
				await pause(c.state === 1 ? 10 : 20);
			}
			if (says) return { says: says, ms: Math.max(1, Date.now() - sent) };
			throw new Error(c.error || "The server didn't answer.");
		} finally { c.close(); }
	}
	function ask(address, n, found) { // one question to a server at a time, and not more than 12 servers
		var key = address.toLowerCase() + "|" + n;
		if (asking[key]) return asking[key];
		var p = asking[key] = (async function () {
			if (busy >= 12) await new Promise(function (ok) { turn.push(ok); }); else busy++;
			try {
				var a = await whatItSays(address, n, found);
				known[key] = { at: Date.now(), ms: a.ms, says: put64(a.says) };
			} catch (e) { delete known[key]; throw e; } finally {
				if (turn.length) turn.shift()(); else busy--;
				delete asking[key];
				clearTimeout(keep.soon); keep.soon = setTimeout(keep, 500);
			}
			return known[key];
		})();
		p.catch(function () { });
		return p;
	}
	/* while the main menu is there: the top servers and those this player has looked at before */
	function askAll() {
		var l = [];
		try { (window.__eaglercraftOnlineTopList && window.__eaglercraftOnlineTopList() || "").split("\n").forEach(function (a, i) { if (i % 2) l.push(/:\d+$/.test(a) ? a : a + ":25565"); }); } catch (e) { }
		Object.keys(known).sort(function (a, b) { return known[b].at - known[a].at; }).forEach(function (k) { if (k.slice(k.lastIndexOf("|") + 1) === String(proto)) l.push(k.slice(0, k.lastIndexOf("|"))); });
		l.filter(function (a, i) { return a && !/^wss?:/i.test(a) && !/\.invalid:/.test(a) && l.indexOf(a) === i; }).slice(0, 40).forEach(function (a) {
			var k = known[a.toLowerCase() + "|" + proto];
			if (!k || Date.now() - k.at > 20000) ask(a, proto);
		});
	}
	/* which version this page is, for the next time: then they are asked while the game still loads */
	var PROTO = "eaglercraftonline.proto." + String(location.pathname || "").replace(/^.*\//, "");
	function version(n) {
		if (n === proto || !(n > 1)) return;
		proto = n;
		try { localStorage.setItem(PROTO, String(n)); } catch (e) { }
		setTimeout(askAll, 50);
	}
	try { proto = +localStorage.getItem(PROTO) || +window.__eoProto || 0; } catch (e) { }
	if (proto) setTimeout(askAll, 2500);
	window.__eoPingOpen = function (address, found) { // found: the game has looked for its DNS record already
		address = String(address).replace(/[\s\u200b\ufeff]+/g, "");
		var c = { state: 1, error: "", arrived: [], bytes: 0, close: function () { c.state = 2; } }, sent = new Packets(), ms = 0;
		c.take = function () { var b = c.arrived.shift() || null; if (b) c.bytes -= b.length; return b; };
		function give(p) { if (c.state === 1) { p = framed(p); c.arrived.push(p); c.bytes += p.length; } }
		function answer(a) { ms = a.ms; give(get64(a.says)); }
		c.send = function (data) {
			if (c.state !== 1) return;
			sent.add(new Uint8Array(data)).forEach(function (p) {
				if (!c.proto) { var i = readIntent(p); c.proto = i ? i.proto : 1; version(c.proto); return; }
				if (p[0] === 1) { setTimeout(function () { give(p); }, ms); return; }
				if (address === "warm-up.invalid:1") { // the game's own first try, see ServerPings.java
					give(join([0], text(JSON.stringify({ version: { name: "-", protocol: c.proto }, players: { max: 1, online: 1, sample: [{ name: "-", id: "00000000-0000-0000-0000-000000000001" }] }, description: { text: "-" } }))));
					setTimeout(askAll, 50);
					return;
				}
				var old = known[address.toLowerCase() + "|" + c.proto], age = old ? Date.now() - old.at : Infinity;
				if (age < 60000) { answer(old); if (age > 15000) ask(address, c.proto, found); return; }
				var news = ask(address, c.proto, found), done = false;
				news.then(function (a) { if (!done) { done = true; answer(a); } }, function (e) { if (!done) { done = true; c.error = message(e); c.state = 2; } });
				if (age < 86400000) setTimeout(function () { if (!done) { done = true; answer(old); } }, 700); // rather what it said before than nothing
			});
		};
		return c;
	};
})();
