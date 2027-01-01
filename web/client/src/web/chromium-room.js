/* Chromium room: voice chat by distance, groups, the microphone signs next to names, and emotes, for everybody who plays on
   Chromium Client on the same server or realm. The game server needs nothing for it. One WebSocket to our own region server
   (relay/room.mjs) passes everything on: no WebRTC, so it works on school networks and nobody learns anybody's address. The
   account server only gives out the ticket for it.
   Sound never waits for the game: a worker holds the socket and Opus, the browser's audio thread records and plays, and the two
   talk to each other directly. The game only says where the players are, and asks what to show.
   The microphone is off until the player turns it on, and off again on every new server. Off means: the browser lets go of it.
   In here from top to bottom: the audio thread, the worker, the page, what the game calls. */
(function () {
	"use strict";
	if (window.__chromiumRoom) return;
	// This file comes before wispcraft.js, which puts a WebSocket of its own in place
	var RealSocket = window.WebSocket, RealWorker = window.Worker, realFetch = window.fetch.bind(window);
	var API = location.protocol === "https:" && /(^|\.)(eaglercraft\.online|eaglercraftonline\.com|chromiumclient\.com)$/.test(location.hostname) ? location.origin : "https://eaglercraft.online";
	var T = window.__eoTesting && window.__chromiumRoomTest || {}; // our own tests say where their server is
	var SLOTS = 12; // voices at the same time
	/* Voices are as loud as in real life up to 3 blocks, clearly quieter at 15 and silent at 20. Nobody farther away than 22 is sent anything. */
	var CLOSE = 3, HEAR = 20, SEND = 22;
	function loudness(d) { return d <= CLOSE ? 1 : d >= HEAR ? 0 : Math.pow(Math.cos((d - CLOSE) / (HEAR - CLOSE) * Math.PI / 2), 1.3); } // 10: 75 %, 15: 35 %

	/* ---------------------------------- the audio thread ---------------------------------- */
	function thread() {
		var PIECE = 2880, MASK = 65535; // 60 ms at 48 kHz; the store of a voice: 1.4 s
		/* Never louder than "top" and never clipped: it sees every block (3 ms) before it goes out and turns down in time. */
		class Limit {
			constructor(top, channels) {
				this.top = top; this.g = 1; this.peak = 0; this.old = []; this.one = [null];
				for (var c = 0; c < channels; c++) this.old.push(new Float32Array(128));
			}
			mono(y) { this.one[0] = y; this.run(this.one); }
			run(x) {
				var n = x[0].length, peak = 0, c, i, v;
				if (this.old[0].length !== n) this.old = this.old.map(function () { return new Float32Array(n); });
				for (c = 0; c < x.length; c++) for (i = 0; i < n; i++) { v = x[c][i]; if (v < 0) v = -v; if (v > peak) peak = v; }
				var most = Math.max(peak, this.peak), to = Math.min(this.g + (1 - this.g) * n / (sampleRate * 0.15), most > this.top ? this.top / most : 1), step = (to - this.g) / n;
				for (c = 0; c < x.length; c++) {
					var o = this.old[c], y = x[c], g = this.g;
					for (i = 0; i < n; i++) { g += step; v = y[i]; y[i] = o[i] * g; o[i] = v; }
				}
				this.g = to; this.peak = peak;
			}
		}
		/* between samples: a curve through four of them */
		function curve(a, b, c, d, f) { return b + 0.5 * f * (c - a + f * (2 * a - 5 * b + 4 * c - d + f * (3 * (b - c) + d - a))); }

		class Voice {
			constructor() {
				this.b = new Float32Array(MASK + 1); this.r = 0; this.w = 0;
				this.k = -1; this.g = this.to = 1; this.lim = new Limit(0.8, 1); this.tail = 0;
				this.on = false; this.at = 0; this.end = false; this.dry = 0;
				this.want = 1920; this.low = 1e9; this.look = 0; this.calm = 0; this.speed = 1; // want: 40 ms in reserve, more when the line stutters
				this.holes = 0; this.cuts = 0;
			}
			put(s, last) {
				var n = s.length, i, have = this.w - this.r;
				if (!this.on && have < 8) { // it starts (again)
					this.at = currentTime;
					if (this.dry && currentTime - this.dry < 1) { this.holes++; this.want = Math.min(12000, this.want + Math.max(960, (currentTime - this.dry) * 48000)); this.calm = currentTime; }
					this.dry = 0;
				}
				if (have + n > MASK - 8) this.r = this.w + n - 24000;
				for (i = 0; i < n; i++) this.b[(this.w + i) & MASK] = s[i];
				this.w += n; this.end = last;
			}
			read(y, from, n, step) {
				for (var i = 0, b = this.b, p; i < n; i++, from += step) { p = Math.floor(from); y[i] = curve(b[(p - 1) & MASK], b[p & MASK], b[(p + 1) & MASK], b[(p + 2) & MASK], from - p); }
			}
			/* y gets the next block. */
			play(y) {
				var n = y.length, have = this.w - this.r, step = this.speed * 48000 / sampleRate, i, m;
				if (!this.on && have >= 8 && (this.end || have >= PIECE + this.want || currentTime - this.at >= this.want / 48000)) {
					this.on = this.fresh = true; this.low = 1e9; this.speed = 1; this.look = currentTime; this.calm = this.calm || currentTime;
					for (m = have - PIECE - this.want; m > 0 && Math.abs(this.b[this.r & MASK]) < 0.004; m--) this.r++; // the breath before the word isn't worth waiting for
				}
				if (this.on) {
					if (have > this.want + PIECE + 16800) { // 350 ms late: what was missed is missed
						this.cuts++; m = this.w - PIECE - this.want;
						var z = this.z || (this.z = new Float32Array(n));
						this.read(y, this.r, n, step); this.read(z, m, n, step);
						for (i = 0; i < n; i++) y[i] += (z[i] - y[i]) * i / n;
						this.r = m + n * step; have = this.w - this.r; this.low = 1e9;
					} else if (have > n * step + 3) {
						this.read(y, this.r, n, step); this.r += n * step;
						if (this.fresh) { this.fresh = false; for (i = 0; i < n; i++) y[i] *= i / n; }
					} else { // nothing left: the end of what he said, or the line stutters
						m = Math.max(0, Math.floor((have - 3) / step)); this.read(y, this.r, m, step);
						for (i = 0; i < m; i++) y[i] *= 1 - i / m;
						this.r = this.w; this.on = false; this.dry = this.end ? 0 : currentTime;
					}
					have = this.w - this.r;
					if (have < this.low) this.low = have;
					if (currentTime - this.look > 0.5) { // more in reserve than needed: a little faster, nobody hears it
						m = this.low - this.want; this.speed = m > 960 ? 1 + Math.min(0.05, m / 80000) : 1;
						if (currentTime - this.calm > 15 && this.want > 1920) { this.want = Math.max(1920, this.want - 480); this.calm = currentTime; }
						this.look = currentTime; this.low = 1e9;
					}
					this.tail = 2;
				} else if (this.tail > 0) this.tail--; else return;
				if (this.g !== 1 || this.to !== 1) { var g = this.g, d = (this.to - g) / n; for (i = 0; i < n; i++) y[i] *= g += d; this.g = this.to; }
				this.lim.mono(y);
			}
		}

		/* Plays: one output per voice, they go to their places in the room from there. */
		registerProcessor("chromium-out", class extends AudioWorkletProcessor {
			constructor() {
				super();
				var t = this; this.v = new Map();
				this.port.onmessage = function (e) {
					var m = e.data, v;
					if (m.port) { m.port.onmessage = function (e) { var d = e.data; t.of(d.id).put(d.s, d.last); }; return; }
					if (m.ask) { v = t.v.get(m.ask - 1); t.port.postMessage(v ? { want: v.want / 48, have: (v.w - v.r) / 48, holes: v.holes, cuts: v.cuts, speed: v.speed } : {}); return; }
					if (m.gone) { t.v.delete(m.id); return; }
					v = t.of(m.id); v.to = m.g;
					if (m.k !== undefined && v.k !== m.k) { v.k = m.k; v.g = m.g; }
				};
			}
			of(id) { var v = this.v.get(id); if (!v) this.v.set(id, v = new Voice()); return v; }
			process(_, o) {
				for (var v of this.v.values()) if (v.k >= 0) v.play(o[v.k][0]);
				return true;
			}
		});

		/* The whole mix: twenty people shouting at once don't hurt either. */
		registerProcessor("chromium-limit", class extends AudioWorkletProcessor {
			constructor() { super(); this.lim = new Limit(0.89, 2); }
			process(i, o) {
				var x = i[0], y = o[0];
				for (var c = 0; c < y.length; c++) if (x.length) y[c].set(x[c] || x[0]);
				this.lim.run(y);
				return true;
			}
		});

		/* Records: decides when somebody speaks, and gives the worker 60 ms at a time. In silence it gives nothing. */
		registerProcessor("chromium-in", class extends AudioWorkletProcessor {
			constructor() {
				super();
				var t = this; this.c = { on: 0, ptt: 0, key: 0, th: 0.005, gain: 1, meter: 0 }; this.lim = new Limit(0.9, 1);
				this.y = new Float32Array(128); this.x = new Float32Array(131); this.reset();
				this.port.onmessage = function (e) {
					if (e.data.port) { t.to = e.data.port; return; }
					var was = t.c.on; for (var k in e.data) t.c[k] = e.data[k];
					if (was && !t.c.on) { if (t.open) t.port.postMessage({ g: 0 }); t.reset(); }
				};
			}
			reset() {
				this.p = new Float32Array(PIECE); this.n = 0; this.prev = null; this.q = 1; this.h0 = this.h1 = 0; this.x.fill(0);
				this.sum = this.cnt = this.up = this.hold = this.hit = this.peak = this.tick = 0; this.open = this.any = this.sent = false;
			}
			process(inputs) {
				var i = inputs[0], c = this.c;
				if (!c.on || !i || !i.length) return true;
				var n = i[0].length, a = i[0], b = i[1], y = this.y, x = this.x, k, v, p;
				if (y.length !== n) { y = this.y = new Float32Array(n); x = this.x = new Float32Array(n + 3); }
				for (k = 0; k < n; k++) { v = (b ? (a[k] + b[k]) * 0.5 : a[k]) * c.gain; this.h1 = 0.995 * this.h1 + v - this.h0; this.h0 = v; y[k] = this.h1; } // without the hum
				this.lim.mono(y);
				x.copyWithin(0, n); x.set(y, 3);
				for (; this.q < n + 1; this.q += sampleRate / 48000) {
					p = Math.floor(this.q); v = curve(x[p - 1], x[p], x[p + 1], x[p + 2], this.q - p);
					this.sum += v * v; this.p[this.n++] = v;
					if (++this.cnt === 480) this.block();
					if (this.n === PIECE) this.piece();
				}
				this.q -= n;
				return true;
			}
			/* every 10 ms */
			block() {
				var c = this.c, r = Math.sqrt(this.sum / 480), was = this.open, loud;
				this.sum = this.cnt = 0;
				if (c.ptt) loud = c.key; else { this.up = r > (was ? c.th * 0.5 : c.th) ? this.up + 1 : 0; loud = this.up > 2; } // 30 ms: one click of a key is no word
				if (loud) { this.hold = c.ptt ? 15 : 50; if (!was) { this.open = true; this.hit = this.n / 480; } }
				else if (was && --this.hold < 0) this.open = false;
				if (this.open) this.any = true;
				if (this.open !== was) this.port.postMessage({ g: this.open ? 1 : 0 });
				if (r > this.peak) this.peak = r;
				if (++this.tick === 5) { if (c.meter) this.port.postMessage({ v: this.peak }); this.tick = this.peak = 0; }
			}
			piece() {
				var s = this.p, first = this.sent ? 0 : 1;
				this.n = 0;
				if (!this.any) { this.p = this.prev || new Float32Array(PIECE); this.prev = s; this.sent = false; return; }
				if (first && !this.c.ptt && this.hit < 5 && this.prev) { this.to.postMessage({ s: this.prev, f: 1 }, [this.prev.buffer]); first = 0; } // the start of the first word
				this.to.postMessage({ s: s, f: first | (this.open ? 0 : 2) }, [s.buffer]);
				this.p = new Float32Array(PIECE); this.prev = null; this.sent = this.any = this.open;
			}
		});
	}

	/* ---------------------------------- the worker ---------------------------------- */
	/* S: the worker itself, or a stand-in when there are no workers. */
	function line(S) {
		var ws = null, want = null, tries = 0, timer = 0, beat = 0, heard = 0, busy = false, doubt = false, arrived = 0, ack = 0;
		var mic = null, out = null, live = false, test = false, near = [], nearAt = 0, group = false, plain = false, deaf = false, skip = new Set();
		var voices = new Map(), watch = 0, enc = null, flags = [], parts = [], stamp = 0, mark = 0, opus = { enc: null, dec: false }, count = { out: 0, bytes: 0, in: 0, held: 0 };
		var ENC = { codec: "opus", sampleRate: 48000, numberOfChannels: 1, bitrate: 32000, opus: { frameDuration: 60000, application: "voip", signal: "voice" } }, DEC = { codec: "opus", sampleRate: 48000, numberOfChannels: 1 };
		function post(m) { S.postMessage(m); }

		/* ---- the socket ---- */
		async function ticket() { // from the account server: works once, for a minute
			try {
				var r = await S.fetch(want.api + "/api/room/ticket?here=" + encodeURIComponent(want.here) + "&mc=" + want.mc + (want.code ? "&code=" + want.code : "") + (doubt ? "&bad=1" : ""),
					{ headers: { Authorization: "Bearer " + want.token }, credentials: "omit", cache: "no-store", signal: AbortSignal.timeout(10000) }), j = await r.json();
				return j.ok && j.url ? j : { code: j.terminated ? 4004 : j.signedOut ? 4013 : j.why === "where" ? 4008 : j.why === "slow" ? 4007 : r.status === 404 ? 4012 : 0 };
			} catch (e) { return { code: 0 }; }
		}
		async function open() {
			clearTimeout(timer); timer = 0;
			if (!want || ws || busy) return;
			var my = want, w, t, hi = false;
			busy = true; t = await ticket(); busy = false;
			if (want !== my) return open();
			if (ws) return;
			if (!t.ticket) return again(t.code);
			try { w = new S.WebSocket(t.url + "?s=" + want.bits, ["room", t.ticket]); } catch (e) { return again(0); }
			ws = w; w.binaryType = "arraybuffer"; heard = Date.now(); arrived = 0;
			w.onmessage = function (e) {
				if (w !== ws) return;
				heard = Date.now();
				if (typeof e.data !== "string") { arrived++; if (!ack) ack = setTimeout(took, 400); return sound(new Uint8Array(e.data)); }
				if (e.data === "pong") return;
				var m; try { m = JSON.parse(e.data); } catch (x) { return; }
				if (m.t === "hi") { tries = 0; hi = true; doubt = false; }
				if (m.t === "ticket") return fresh();
				post({ a: "msg", m: m });
			};
			w.onclose = function (e) { if (w !== ws) return; if (!hi && e.code < 4000) doubt = true; lost(e.code); };
			clearInterval(beat);
			beat = setInterval(function () { // a line that died without a word (the lid closed, the Wi-Fi changed)
				if (Date.now() - heard > 45000) return lost(0);
				try { if (w.readyState === 1) w.send("ping"); } catch (e) { }
			}, 20000);
		}
		/* the relay stops sending to somebody who can't keep up, so it has to know what arrived */
		function took() { ack = 0; var b = new Uint8Array(5); b[0] = 9; new DataView(b.buffer).setUint32(1, arrived); if (ws && ws.readyState === 1) ws.send(b); }
		/* it wants to see now and then that this account is still fine; a new ticket also brings an emote that was bought just now */
		async function fresh() { var w = ws, t = await ticket(); if (t.ticket && w && w === ws && w.readyState === 1) w.send(JSON.stringify({ t: "ticket", v: t.ticket })); }
		function shut() {
			var w = ws; ws = null; clearInterval(beat); clearTimeout(timer); timer = 0;
			if (w) { w.onclose = w.onmessage = null; try { w.close(); } catch (e) { } }
			hush();
		}
		function lost(code) { shut(); if (want) again(code); }
		function again(code) { // 4001 to 4020: room.mjs and ticket() say why. 1012: it starts again
			var s = { 4001: -1, 4004: -1, 4013: -1, 4002: 30, 4003: 20, 4005: 60, 4007: 60, 4012: 600, 4020: 1, 1012: 2 }[code];
			if (s === undefined) s = Math.min(30, (code === 4008 ? 3 : 1) * Math.pow(2, tries));
			tries++;
			post({ a: "shut", code: code, wait: s });
			if (s >= 0) timer = setTimeout(open, s * 1000 * (0.5 + Math.random()));
		}
		if (S.addEventListener) S.addEventListener("online", function () { if (want && !ws && timer) { tries = 0; open(); } });

		/* ---- my voice ---- */
		function piece(m) { // 60 ms, f: 1 the first one, 2 the last one for now
			if (!live && !test) return;
			if (!test && (!ws || !(near.length && Date.now() - nearAt < 3000) && !group)) { count.held++; return; } // nobody hears it: nothing is sent
			if (opus.enc) {
				try {
					if (!enc || enc.state === "closed") {
						flags = []; parts = [];
						enc = new S.AudioEncoder({ output: packed, error: function () { enc = null; } });
						enc.configure(opus.enc);
					}
					flags.push(m.f); stamp += 60000;
					enc.encode(new S.AudioData({ format: "f32-planar", sampleRate: 48000, numberOfFrames: m.s.length, numberOfChannels: 1, timestamp: stamp, data: m.s }));
				} catch (e) { enc = null; opus.enc = null; }
			}
			if (!opus.enc || plain && !test) send(opus.enc ? 2 | 32 : 2, squeeze(m.s), m.f);
		}
		function packed(c) {
			var b = new Uint8Array(c.byteLength); c.copyTo(b);
			if (opus.enc.opus) return send(1, b, flags.shift());
			parts.push(b); // a browser that only makes 20 ms at a time: three of them become one
			if (parts.length < 3) return;
			var same = parts.every(function (x) { return x[0] === parts[0][0] && !(x[0] & 3); }), f = flags.shift();
			if (same) {
				var l = [parts[0][0] | 3, 0x83], n, k;
				for (k = 0; k < 2; k++) { n = parts[k].length - 1; if (n < 252) l.push(n); else l.push(252 + (n & 3), (n - 252 - (n & 3)) >> 2); }
				b = new Uint8Array(l.length + parts[0].length + parts[1].length + parts[2].length - 3); b.set(l); n = l.length;
				parts.forEach(function (x) { b.set(x.subarray(1), n); n += x.length - 1; });
				send(1, b, f);
			} else parts.forEach(function (x, i) { send(1, x, i === 2 ? f : 0); });
			parts = [];
		}
		function send(kind, b, f) {
			if (!(kind & 32)) { mark = (mark + 1) & 127; count.out++; }
			var q = mark | (f & 2 ? 128 : 0);
			if (test) { var t = new Uint8Array(4 + b.length); t[0] = kind | 16; t[3] = q; t.set(b, 4); return sound(t); } // to myself and nobody else
			if (!live || !ws || ws.readyState !== 1 || ws.bufferedAmount > 6000) return; // old sound is worth nothing
			var ids = Date.now() - nearAt < 3000 ? near : [], n = ids.length, m = new Uint8Array(3 + n * 2 + b.length), i;
			if (!n && !group) return;
			m[0] = kind | (group ? 16 : 0); m[1] = n;
			for (i = 0; i < n; i++) { m[2 + i * 2] = ids[i] >> 8; m[3 + i * 2] = ids[i] & 255; }
			m[2 + n * 2] = q; m.set(b, 3 + n * 2);
			ws.send(m); count.bytes += m.length;
		}

		/* ---- the others: [kind, +16: from my group] [whose, 2 bytes] [counts up, highest bit: his last one for now] [sound] ---- */
		function sound(b) {
			if (b.length < 5 || deaf && !test) return;
			var kind = b[0] & 15, g = b[0] & 16 ? 1 : 0, id = b[1] << 8 | b[2], last = b[3] > 127, v = voices.get(id);
			if (!v) voices.set(id, v = { id: id, dec: null, f: [], ts: 0, talk: false, g: 0, at: 0, up: null });
			count.in++; v.at = Date.now();
			if (!v.talk || v.g !== g) { v.talk = true; v.g = g; post({ a: "talk", id: id, on: 1, g: g }); }
			if (last) v.stop = v.at; else v.stop = 0;
			if (!watch) watch = setInterval(look, 250);
			if (skip.has(id)) return;
			b = b.subarray(4);
			if (kind === 2) return give(v, unsqueeze(v, b), last);
			if (!opus.dec) return;
			if (!v.dec || v.dec.state === "closed") {
				v.f = [];
				v.dec = new S.AudioDecoder({ output: function (d) { var s = new Float32Array(d.numberOfFrames); d.copyTo(s, { planeIndex: 0, format: "f32-planar" }); d.close(); give(v, s, v.f.shift()); }, error: function () { v.dec = null; } });
				v.dec.configure(DEC);
			}
			v.f.push(last);
			v.dec.decode(new S.EncodedAudioChunk({ type: "key", timestamp: v.ts, data: b })); v.ts += 60000;
		}
		function give(v, s, last) { if (out) out.postMessage({ id: v.id, s: s, last: !!last }, [s.buffer]); }
		/* only while somebody speaks, and a little after that */
		function look() {
			var now = Date.now();
			voices.forEach(function (v, id) {
				if (v.talk && (v.stop && now - v.stop > 200 || now - v.at > 700)) { v.talk = false; post({ a: "talk", id: id, on: 0 }); }
				if (now - v.at > 20000) { try { if (v.dec) v.dec.close(); } catch (e) { } voices.delete(id); }
			});
			if (!voices.size) { clearInterval(watch); watch = 0; }
		}
		function hush() { voices.forEach(function (v, id) { if (v.talk) { v.talk = false; post({ a: "talk", id: id, on: 0 }); } }); }

		/* ---- sound for browsers without Opus: 16 kHz, 4 bits for each step up or down ---- */
		var LOW = [], STEPS = [], own = { h: new Float32Array(47), v: 0, i: 0 };
		(function () { var i, x, s = 0; for (i = 0; i < 48; i++) { x = i - 23.5; LOW[i] = Math.sin(Math.PI * 0.3 * x) / x * (0.54 - 0.46 * Math.cos(2 * Math.PI * i / 47)); s += LOW[i]; } for (i = 0; i < 48; i++) LOW[i] /= s; for (i = 0; i < 89; i++) STEPS.push(Math.round(7 * Math.pow(1.1, i))); })();
		function next(c, n) { var st = STEPS[c.i], d = (2 * (n & 7) + 1) * st / 8; c.v = Math.max(-32768, Math.min(32767, c.v + (n & 8 ? -d : d))); c.i = Math.max(0, Math.min(88, c.i + [-1, -1, -1, -1, 2, 4, 6, 8][n & 7])); }
		function squeeze(s) {
			var x = new Float32Array(47 + s.length), n = s.length / 3, b = new Uint8Array(4 + n / 2), c = own, i, k, v, d, q;
			x.set(c.h); x.set(s, 47); c.h = x.slice(s.length);
			c.v = Math.round(c.v); b[0] = c.v >> 8 & 255; b[1] = c.v & 255; b[2] = c.i;
			for (i = 0; i < n; i++) {
				for (v = 0, k = 0; k < 48; k++) v += LOW[k] * x[i * 3 + k];
				d = v * 32767 - c.v; q = Math.min(7, Math.floor(Math.abs(d) * 4 / STEPS[c.i])) | (d < 0 ? 8 : 0);
				next(c, q); b[4 + (i >> 1)] |= i & 1 ? q << 4 : q;
			}
			return b;
		}
		function unsqueeze(v, b) {
			var n = (b.length - 4) * 2, u = v.up || (v.up = new Float32Array(16)), x = new Float32Array(16 + n), s = new Float32Array(n * 3), c = { v: (b[0] << 24 >> 16) | b[1], i: Math.min(88, b[2]) }, i, k, t;
			x.set(u);
			for (i = 0; i < n; i++) { next(c, i & 1 ? b[4 + (i >> 1)] >> 4 : b[4 + (i >> 1)] & 15); x[16 + i] = c.v / 32768; }
			for (i = 0; i < n * 3; i++) { for (t = 0, k = i % 3; k < 48; k += 3) t += LOW[k] * x[16 + (i - k) / 3]; s[i] = t * 3; }
			v.up = x.slice(n);
			return s;
		}

		S.onmessage = function (e) {
			var m = e.data;
			if (m.a === "join") { shut(); want = m; tries = 0; open(); }
			else if (m.a === "leave") { want = null; near = []; group = false; shut(); }
			else if (m.a === "again") { if (want && !ws) { tries = 0; open(); } }
			else if (m.a === "bits") { if (want) want.bits = m.s; }
			else if (m.a === "fresh") { if (ws) fresh(); }
			else if (m.a === "say") { if (ws && ws.readyState === 1) ws.send(JSON.stringify(m.m)); }
			else if (m.a === "near") { near = m.ids; nearAt = Date.now(); group = m.group; plain = m.plain; }
			else if (m.a === "live") { live = m.on; if (!live && !test && enc) { try { enc.close(); } catch (x) { } enc = null; } }
			else if (m.a === "test") { test = m.on; if (!test) { var v = voices.get(0); if (v) v.at = v.stop = 1; } }
			else if (m.a === "deaf") deaf = m.on;
			else if (m.a === "skip") skip = new Set(m.ids);
			else if (m.a === "ports") { mic = m.mic; out = m.out; mic.onmessage = function (e) { piece(e.data); }; }
			else if (m.a === "count") { count.buffered = ws ? ws.bufferedAmount : 0; post({ a: "count", c: count }); }
			else if (m.a === "drop") { if (ws) lost(1006); } // tests: the Wi-Fi is gone
		};
		/* what can this browser do */
		(async function (none) {
			try { opus.dec = !none && !!S.AudioDecoder && (await S.AudioDecoder.isConfigSupported(DEC)).supported === true; } catch (e) { }
			for (var c of none || !S.AudioEncoder || !S.AudioData ? [] : none === 0 ? [{}] : [ENC, {}]) {
				if (!c.opus) c = { codec: "opus", sampleRate: 48000, numberOfChannels: 1, bitrate: 32000 };
				try { if (!opus.enc && (await S.AudioEncoder.isConfigSupported(c)).supported === true) opus.enc = c; } catch (e) { }
			}
			post({ a: "can", dec: opus.dec, enc: !!opus.enc });
		})(S.__plain);
	}

	/* ---------------------------------- the page ---------------------------------- */
	var KEY = "chromium.voice.v1", OFF = "Voice chat works on servers and in realms.";
	var set = { talk: "va", th: -46, gain: 1, vol: 1, ns: 1, ec: 1, agc: 1, dir: 1, near: 1, snd: 1, mic: "", out: "", vols: {}, mutes: {} };
	var first = {}; ["talk", "th", "gain", "vol", "ns", "ec", "agc", "dir"].forEach(function (k) { first[k] = set[k]; });
	try { var o0 = JSON.parse(localStorage.getItem(KEY) || "{}"); for (var k0 in set) if (o0 && typeof o0[k0] === typeof set[k0]) set[k0] = o0[k0]; } catch (e) { }
	function save() { try { localStorage.setItem(KEY, JSON.stringify(set)); } catch (e) { } }

	var S = { key: "", name: "", told: null, status: "none", me: 0, mic: 0, gate: 0, group: 0, used: 0, muted: 0, rev: 1, note: "", notes: 0, people: new Map(), groups: new Map(), talkers: 0, emotes: 0 };
	var W = null, can = null, A = null, stream = null, source = null, tries = 0, failed = 0, test = false, meter = false, level = 0, nearSaid = "", nearAt = 0, skipSaid = "", rest = 0, back = null, devices = [];
	function changed() { S.rev++; }
	function note(t) { S.note = t; S.notes++; changed(); }
	function tell(m, ports) { worker(); W.postMessage(m, ports || []); }
	function say(m) { if (W && S.status === "on") W.postMessage({ a: "say", m: m }); }
	function use() { if (!S.used) { S.used = 1; say({ t: "st", use: 1 }); } } // who hides what he plays is there for the others from now on
	function token() { try { var a = JSON.parse(localStorage.getItem("chromium.account.v1") || "null"); return a && a.token && a.user ? String(a.token) : ""; } catch (e) { return ""; } }
	async function hash(s) { return Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)))).map(function (b) { return ("0" + b.toString(16)).slice(-2); }).join("").slice(0, 32); }

	function worker() {
		if (W) return;
		can = new Promise(function (ok) { worker.can = ok; });
		try {
			var u = URL.createObjectURL(new Blob([(T.plain === undefined ? "" : "self.__plain=" + T.plain + ";") + "(" + line + ")(self)"], { type: "text/javascript" }));
			W = new RealWorker(u); URL.revokeObjectURL(u);
		} catch (e) { // no workers here: the same thing in the page
			var fake = { WebSocket: RealSocket, fetch: realFetch, AudioEncoder: window.AudioEncoder, AudioDecoder: window.AudioDecoder, AudioData: window.AudioData, EncodedAudioChunk: window.EncodedAudioChunk, __plain: T.plain, postMessage: function (m) { setTimeout(function () { W.onmessage({ data: m }); }, 0); } };
			W = { postMessage: function (m) { fake.onmessage({ data: m }); } };
			line(fake);
		}
		W.onmessage = function (e) { got(e.data); };
	}

	/* ---- who is here ---- */
	function bits() { return (S.mic === 1 ? 1 : 0) | (set.snd ? 2 : 0) | (can && can.dec ? 4 : 0) | (S.used ? 8 : 0); }
	/* Once a second from the tag (eaglercraft-online-net.js): the server's address, "" for none, my name there, what the account
	   server was told (a private realm is only a number there), and told: null without an account, false until it was, then true. */
	function here(key, name, srv, told) {
		name = String(name || "").toLowerCase();
		if (!key || !/^[a-z0-9_]{3,16}$/.test(name)) key = name = "";
		if (key !== S.key || name !== S.name) { leave(); S.key = key; S.name = name; S.told = undefined; }
		S.srv = srv;
		if (told === S.told) return;
		S.told = told;
		S.status = !key ? "none" : told === null ? "account" : "wait"; changed();
		if (key && told) join();
		else if (W) { mic(0); empty(); tell({ a: "leave" }); } // signed out
	}
	async function join() {
		var key = S.key, realm = /^([a-z0-9]{1,8})\.eaglerhost\.xyz$/.exec(key), code = "";
		worker();
		try { if (realm) code = await hash("chromium room " + realm[1]); } catch (e) { return; }
		await Promise.resolve(can);
		if (key !== S.key || !S.told) return;
		tell({ a: "deaf", on: !set.snd });
		tell({ a: "join", api: T.api || API, token: token(), here: S.srv || key, mc: S.name, code: code, bits: bits() });
	}
	function leave() {
		var was = S.key;
		mic(0); S.key = S.name = ""; S.told = undefined; S.status = "none"; S.me = 0; S.muted = 0; S.used = 0; back = null; nearSaid = ""; empty();
		if (was && W) tell({ a: "leave" });
		changed();
	}
	function empty() {
		S.people.forEach(function (p) { free(p); }); S.people.clear(); S.groups.clear(); S.group = 0; S.talkers = 0; S.emotes++; skipSaid = "";
	}
	function person(m) {
		var p = S.people.get(m.id);
		if (!p) S.people.set(m.id, p = { id: m.id, mc: m.mc, talk: 0, g: 0, k: -1, x: 0, y: 0, z: 0, d: 1e9, seen: 0, ghost: 0, e: "", ea: 0 });
		p.mic = m.mic; p.snd = m.snd; p.op = m.op; p.grp = m.g;
		if (m.e) { p.e = m.e; p.ea = Date.now() - (m.ago || 0); S.emotes++; }
		if (m.mic && set.snd && !A) { audio().catch(function () { }); quiet(); } // he may speak soon: the first word shouldn't wait for the audio thread
		return p;
	}
	/* a group is there as long as somebody is in it */
	function tidy() {
		S.groups.forEach(function (g, id) { g.n = S.group === id ? 1 : 0; });
		S.people.forEach(function (p) { var g = S.groups.get(p.grp); if (g) g.n++; });
		S.groups.forEach(function (g, id) { if (!g.n && Date.now() - g.at > 2000) S.groups.delete(id); });
	}

	function got(e) {
		if (e.a === "msg") return heard(e.m);
		if (e.a === "talk") return talk(e);
		if (e.a === "can") { can = e; worker.can(); }
		if (e.a === "count" && room.counted) room.counted(e.c);
		if (e.a === "shut") {
			empty(); S.me = 0;
			failed = e.code === 4008 ? 0 : failed + 1; // 4008: the account server doesn't know yet that I am on this server
			S.status = { 4001: "twice", 4002: "full", 4003: "taken", 4004: "banned", 4012: "off", 4013: "account" }[e.code] || (failed > 2 ? "down" : S.status === "on" || S.status === "lost" ? "lost" : "wait");
			if (e.wait < 0) mic(0);
			changed();
		}
	}
	function heard(m) {
		var p = S.people.get(m.id);
		if (m.t === "hi") {
			empty(); S.me = m.me; S.status = "on"; S.muted = m.muted || 0; failed = 0;
			(m.groups || []).forEach(function (g) { S.groups.set(g.id, { id: g.id, name: g.name, lock: g.lock, at: 0, n: 0 }); });
			(m.list || []).forEach(person);
			if (S.mic === 1 && !m.mic && !m.muted || S.mic !== 1 && m.mic || !set.snd === !!m.snd) say({ t: "st", mic: S.mic === 1 ? 1 : 0, snd: set.snd ? 1 : 0 }); // it changed while the line was being made
			if (m.muted) mic(0);
			if (S.used) say({ t: "st", use: 1 }); // also when that began while the line was being made
			if (emote && Date.now() - emoteAt < 8000) say({ t: "emote", e: emote }); // one that began before, or while the line was down
			if (back) { // into the group from before; it may have to be made again
				var g0 = null; pending = { pw: back.pw }; S.groups.forEach(function (g) { if (g.name.toLowerCase() === back.name.toLowerCase()) g0 = g; });
				say(g0 ? { t: "group", id: g0.id, pw: back.pw } : { t: "group", name: back.name, pw: back.pw });
			}
		} else if (m.t === "in") person(m);
		else if (m.t === "st" && m.id === S.me) {
			if (S.group !== m.g) { S.group = m.g; var g1 = S.groups.get(m.g); back = g1 ? { name: g1.name, pw: pending.pw || "" } : null; nearSaid = ""; near(); }
		} else if (m.t === "st") { if (p) person(m); }
		else if (m.t === "out") { if (p) { free(p); if (p.talk) S.talkers--; if (p.e) S.emotes++; S.people.delete(m.id); } }
		else if (m.t === "group") S.groups.set(m.id, { id: m.id, name: m.name, lock: m.lock, at: Date.now(), n: 0 });
		else if (m.t === "muted") { S.muted = m.until; if (m.until) { mic(0); note("The staff muted you until " + new Date(m.until).toLocaleString([], { dateStyle: "medium", timeStyle: "short" }) + "."); } }
		else if (m.t === "emote") { if (p) { p.e = m.e; p.ea = Date.now(); S.emotes++; } return; }
		else if (m.t === "no" && m.what === "emote") { if (emote && emote === m.e) { emote = ""; bought = m.e; tell({ a: "fresh" }); } return; }
		else if (m.t === "fresh") { if (bought) say({ t: "emote", e: bought }); bought = ""; return; }
		else if (m.t === "no" && m.what === "group") note({ pw: "Wrong password.", gone: "That group is gone.", full: "That group is full.", same: "There is a group with that name already.", name: "Give the group a name.", wait: "Too many tries. Wait a minute.", later: "That didn't work. Try again." }[m.why] || "That didn't work.");
		tidy(); changed();
	}

	/* ---- sound ---- */
	/* The audio thread is made when it is needed for the first time, and it rests when nobody speaks. */
	function audio() {
		clearTimeout(rest); rest = 0;
		if (A) { if (A.ctx && A.ctx.state === "suspended") A.ctx.resume().catch(function () { }); return A.ready; }
		var a = A = { slots: [], used: [] };
		a.ready = (async function () {
			var ctx = a.ctx = new (window.AudioContext || window.webkitAudioContext)({ latencyHint: "interactive" });
			if (!ctx.audioWorklet) throw Error("Your browser allows voice chat only on https pages.");
			var u = URL.createObjectURL(new Blob(["(" + thread + ")()"], { type: "text/javascript" })), c1 = new MessageChannel(), c2 = new MessageChannel();
			await ctx.audioWorklet.addModule(u); URL.revokeObjectURL(u);
			a.out = new AudioWorkletNode(ctx, "chromium-out", { numberOfInputs: 0, numberOfOutputs: SLOTS, outputChannelCount: Array(SLOTS).fill(1) });
			a.in = new AudioWorkletNode(ctx, "chromium-in", { numberOfInputs: 1, numberOfOutputs: 1 });
			a.top = new AudioWorkletNode(ctx, "chromium-limit", { numberOfInputs: 1, numberOfOutputs: 1, outputChannelCount: [2] });
			a.bus = ctx.createGain(); a.bus.gain.value = set.snd ? set.vol : 0;
			a.bus.connect(a.top); a.top.connect(ctx.destination); a.in.connect(ctx.destination);
			a.in.port.onmessage = function (e) { if (e.data.v !== undefined) level = e.data.v; else if (S.gate !== e.data.g) { S.gate = e.data.g; changed(); } };
			a.in.port.postMessage({ port: c1.port1 }, [c1.port1]); a.out.port.postMessage({ port: c2.port1 }, [c2.port1]);
			tell({ a: "ports", mic: c1.port2, out: c2.port2 }, [c1.port2, c2.port2]);
			if (set.out && ctx.setSinkId) ctx.setSinkId(set.out).catch(function () { });
			ctx.resume().catch(function () { });
		})();
		a.ready.catch(function () { if (A === a) A = null; });
		return a.ready;
	}
	function quiet() {
		if (rest || !A) return;
		rest = setTimeout(function () { rest = 0; if (A && A.ctx && !S.talkers && !S.mic && !test) A.ctx.suspend().catch(function () { }); }, 15000);
	}
	/* A voice gets a place: one of the panners. The one who has been quiet the longest gives his away. */
	function place(p) {
		var k, best = -1;
		for (k = 0; k < SLOTS; k++) {
			var q = A.used[k];
			if (!q) { best = k; break; }
			if (!q.talk && (best < 0 || q.last < A.used[best].last)) best = k;
		}
		if (best < 0) return false;
		if (A.used[best]) free(A.used[best]);
		if (!A.slots[best]) {
			var n = A.slots[best] = A.ctx.createPanner();
			n.distanceModel = "linear"; n.rolloffFactor = 0; n.far = A.ctx.createGain(); // only the direction; how loud is loudness()
			A.out.connect(n, best); n.connect(n.far); n.far.connect(A.bus);
		}
		A.used[best] = p; p.k = best; p.flat = undefined;
		return true;
	}
	function free(p) {
		if (p.k < 0) return;
		if (A && A.out) { A.out.port.postMessage({ id: p.id, gone: 1 }); A.used[p.k] = null; }
		p.k = -1;
	}
	var STALE = 2500; // ms: the game tells it 20 times a second, but only once while its tab is in the background
	/* where he is, seen from my eyes: the same kind of sound as everything else in the game */
	function put(p, now) {
		var n = A.slots[p.k], flat = p.g || !p.id ? 2 : set.dir ? 0 : 1, t = A.ctx.currentTime, x = p.x, y = p.y, z = p.z;
		if (p.flat !== flat) { p.flat = flat; now = true; n.panningModel = flat ? "equalpower" : "HRTF"; }
		if (flat) { x = y = 0; z = flat === 1 ? -1 : 0; } // 1.4: in both ears, as loud as somebody right in front of me
		[[n.positionX, x], [n.positionY, y], [n.positionZ, z], [n.far.gain, flat === 2 ? 1.4 : p.ghost === 1 ? 0 : loudness(p.d) * (flat ? 1.4 : 1)]].forEach(function (a) { a[0].cancelScheduledValues(t); if (now) a[0].setValueAtTime(a[1], t); else a[0].setTargetAtTime(a[1], t, 0.03); });
	}
	function gain(p) { return !p.id ? 1 : set.mutes[p.mc] ? 0 : set.vols[p.mc] === undefined ? 1 : set.vols[p.mc]; }
	function hears(p) { return !!set.snd && !set.mutes[p.mc] && (p.g || p.d < HEAR && p.ghost !== 1 && Date.now() - p.seen < STALE); }
	/* he speaks and can be heard: give him a place, if he has none yet */
	function start(p) {
		audio().then(function () {
			if (!p.talk || p.k >= 0 || p.id && !hears(p) || !place(p)) return;
			put(p, true); A.out.port.postMessage({ id: p.id, k: p.k, g: gain(p) });
		}, function () { });
	}
	var self = { id: 0, mc: "", k: -1, x: 0, y: 0, z: 0, d: 0, g: 1, talk: 0 };
	function talk(e) {
		var p = e.id ? S.people.get(e.id) : self;
		if (!p) return;
		if (p.talk !== e.on) { p.talk = e.on; S.talkers += e.on ? 1 : -1; changed(); }
		if (!e.on) { p.last = Date.now(); if (!S.talkers) quiet(); return; }
		if (p.g !== e.g) { p.g = e.g; if (p.k >= 0) put(p); }
		if (!p.id || hears(p)) start(p);
	}
	/* whose sound doesn't even have to be unpacked */
	function skips() {
		var l = []; S.people.forEach(function (p) { if (p.talk && !hears(p) && Date.now() - (p.from || (p.from = Date.now())) > 300) l.push(p.id); else if (!p.talk) p.from = 0; });
		var s = l.join(); if (s !== skipSaid) { skipSaid = s; tell({ a: "skip", ids: l }); }
	}
	/* who hears me: the nearest ones first */
	function near() {
		if (S.mic !== 1) return;
		var now = Date.now(), l = [], plain = false;
		S.people.forEach(function (p) {
			var g = S.group && p.grp === S.group, n = (!S.group || set.near) && p.d <= SEND && p.ghost !== 2 && now - p.seen < STALE;
			if (!p.snd || !(g || n)) return;
			if (!p.op) plain = true;
			if (!g) l.push(p);
		});
		if (l.length > 64) { l.sort(function (a, b) { return a.d - b.d; }); l.length = 64; }
		var ids = l.map(function (p) { return p.id; }), s = ids.join() + "|" + S.group + "|" + plain;
		if (s === nearSaid && now - nearAt < 1000) return;
		nearSaid = s; nearAt = now;
		tell({ a: "near", ids: ids, group: !!S.group, plain: plain });
	}
	/* From the game, while somebody speaks or my microphone is on: where I look, and where the others are seen from my eyes.
	   "<yaw> <pitch>;<number> <x> <y> <z>;...", degrees times 10 and blocks times 16. Spectators hear the living, not the other way
	   round: a 1 behind somebody means that he is one, a 2 that I am. Who isn't in it is far away. */
	function feed(s) {
		var l = s.split(";"), a = l[0].split(" "), yaw = a[0] * Math.PI / 1800, pitch = a[1] * Math.PI / 1800, now = Date.now(), i;
		var sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
		for (i = 1; i < l.length; i++) {
			var b = l[i].split(" "), p = S.people.get(+b[0]), x = b[1] / 16, y = b[2] / 16, z = b[3] / 16;
			if (!p) continue;
			p.d = Math.sqrt(x * x + y * y + z * z); p.seen = now; p.ghost = +b[4] || 0;
			p.x = -x * cy - z * sy; // to my right
			p.y = -x * sy * sp + y * cp + z * cy * sp; // over me
			p.z = -(-x * sy * cp - y * sp + z * cy * cp); // behind me
			if (p.talk && p.k < 0 && hears(p)) start(p); else if (p.k >= 0 && !p.g) put(p);
		}
		S.people.forEach(function (p) { if (p.seen !== now && p.d < 1e9) { p.d = 1e9; if (p.k >= 0 && !p.g) put(p); } });
		if (S.talkers) skips();
		near();
	}

	/* ---- my microphone ---- */
	function knobs() { return { on: S.mic === 1 || test ? 1 : 0, ptt: set.talk === "ptt" && !test ? 1 : 0, th: Math.pow(10, set.th / 20), gain: set.gain, meter: meter ? 1 : 0 }; }
	function tune() { if (A && A.in) A.in.port.postMessage(knobs()); }
	async function grab() { // asks the player the first time
		if (stream) return;
		var my = ++tries, c = { echoCancellation: !!set.ec, noiseSuppression: !!set.ns, autoGainControl: !!set.agc, channelCount: 1 }, s;
		if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) throw Error("Your browser allows the microphone only on https pages.");
		if (set.mic) c.deviceId = { exact: set.mic };
		try { s = await navigator.mediaDevices.getUserMedia({ audio: c }); }
		catch (e) { if (!set.mic || e.name === "NotAllowedError") throw e; delete c.deviceId; s = await navigator.mediaDevices.getUserMedia({ audio: c }); } // it isn't plugged in now
		if (my !== tries) { s.getTracks().forEach(function (t) { t.stop(); }); throw 0; } // turned off while the browser was asking
		await audio();
		if (my !== tries) { s.getTracks().forEach(function (t) { t.stop(); }); throw 0; }
		stream = s; source = A.ctx.createMediaStreamSource(s); source.connect(A.in);
		s.getAudioTracks()[0].onended = function () { if (stream === s) { release(); S.mic = 0; test = false; state(); say({ t: "st", mic: 0 }); note("The microphone is gone. Is it still plugged in?"); } };
		list();
	}
	function release() { // the browser's own sign for recording goes off with it
		tries++;
		if (source) { try { source.disconnect(); } catch (e) { } source = null; }
		if (stream) { stream.getTracks().forEach(function (t) { t.onended = null; t.stop(); }); stream = null; }
		if (S.gate) { S.gate = 0; changed(); }
		level = 0; quiet();
	}
	function why(e) {
		if (!e) return "";
		if (e.name === "NotAllowedError") return "The browser blocks the microphone. Allow it next to the address bar, then try again.";
		if (e.name === "NotFoundError") return "No microphone found.";
		if (e.name === "NotReadableError") return "Another program is using the microphone.";
		return String(e.message || e);
	}
	function state() { // after something about my microphone changed: the audio thread, the worker, the others
		tune(); if (W) { tell({ a: "test", on: test }); tell({ a: "live", on: S.mic === 1 && !test }); tell({ a: "bits", s: bits() }); }
		if (S.mic === 1) { nearSaid = ""; near(); }
		changed();
	}
	function mic(on) {
		if (!on) {
			if (!S.mic) return;
			S.mic = 0; state(); if (!test) release();
			say({ t: "st", mic: 0 });
			return;
		}
		if (S.mic) return;
		if (S.status === "none" || S.status === "account" || S.status === "banned") return note(text());
		if (S.muted > Date.now()) return note("The staff muted you.");
		S.mic = 2; S.used = 1; changed();
		grab().then(function () { if (S.mic !== 2) return; S.mic = 1; state(); say({ t: "st", mic: 1, use: 1 }); }, function (e) { if (S.mic === 2) { S.mic = 0; changed(); if (why(e)) note(why(e)); } });
	}
	/* Settings: I hear myself the way the others would. Meanwhile nobody else hears me. */
	function trial(on) {
		if (test === on) return;
		test = on;
		if (on) grab().then(state, function (e) { test = false; state(); if (why(e)) note(why(e)); });
		else { state(); if (!S.mic) release(); }
	}
	function list() { if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) navigator.mediaDevices.enumerateDevices().then(function (l) { devices = l.filter(function (d) { return d.deviceId && d.deviceId !== "default" && d.deviceId !== "communications" && (d.kind === "audioinput" || d.kind === "audiooutput"); }); changed(); }, function () { }); }
	if (navigator.mediaDevices && navigator.mediaDevices.addEventListener) navigator.mediaDevices.addEventListener("devicechange", function () { if (devices.length || stream) list(); });

	/* ---- what the game calls ---- */
	function text() {
		switch (S.status) {
			case "none": return OFF;
			case "account": return "Sign in to your Chromium account in the launcher to use voice chat.";
			case "wait": return "Connecting...";
			case "lost": return "Connection lost. Trying again...";
			case "down": return "The voice server is offline. Trying again...";
			case "full": return "Voice chat is full here.";
			case "taken": return "Somebody else uses voice chat here as " + S.name + ".";
			case "twice": return "You opened this server in another window.";
			case "banned": return "This account can't use voice chat.";
			case "off": return "Voice chat isn't switched on yet.";
		}
		return "";
	}
	/* "<number that changes with what there is to show> <places wanted: 0 no, 1 now and then, 2 every tick> <I am speaking> <how many others>" */
	window.__chromiumVoiceTick = function (arg) {
		if (arg) feed(arg);
		return S.rev + " " + (S.talkers || S.mic === 1 && S.gate ? 2 : S.mic === 1 ? 1 : 0) + " " + (S.mic === 1 && S.gate && !test ? 1 : 0) + " " + S.people.size;
	};
	/* me, the notes, the others and the groups, one per line */
	window.__chromiumVoiceState = function () {
		var l = [["me", S.status, S.mic, set.snd ? 1 : 0, S.group, text(), S.notes, S.note, set.talk, set.near ? 1 : 0].join("\t")];
		S.people.forEach(function (p) { l.push(["p", p.id, p.mc, p.mic ? 1 : 0, p.snd ? 1 : 0, p.grp || 0, Math.round(100 * (set.vols[p.mc] === undefined ? 1 : set.vols[p.mc])), set.mutes[p.mc] ? 1 : 0, p.talk ? 1 : 0].join("\t")); });
		S.groups.forEach(function (g) { if (g.n) l.push(["g", g.id, g.name, g.lock ? 1 : 0, g.n].join("\t")); });
		return l.join("\n");
	};
	window.__chromiumVoiceSettings = function () {
		var l = ["talk", "th", "gain", "vol", "ns", "ec", "agc", "dir", "near"].map(function (k) { return k + "\t" + set[k]; });
		["input", "output"].forEach(function (kind) {
			if (kind === "output" && !(window.AudioContext && AudioContext.prototype.setSinkId)) return;
			var mine = kind === "input" ? set.mic : set.out, d = devices.filter(function (d) { return d.kind === "audio" + kind; }), known = d.some(function (x) { return x.deviceId === mine; });
			l.push([kind, "", "Default", known ? 0 : 1].join("\t"));
			d.forEach(function (x, i) { l.push([kind, x.deviceId, (x.label || "Device " + (i + 1)).replace(/\s*\([0-9a-f]{4}:[0-9a-f]{4}\)/, "").replace(/[\t\n]/g, " "), x.deviceId === mine ? 1 : 0].join("\t")); });
		});
		return l.join("\n");
	};
	/* how loud I am (0 to 100, the same scale as the slider: -70 to -10 dB), whether that is enough, whether the test is on */
	window.__chromiumVoiceLevel = function () { return Math.round(Math.max(0, Math.min(100, (20 * Math.log10(level || 1e-5) + 70) / 0.6))) + " " + S.gate + " " + (test ? 1 : 0); };
	function trim(o) { var k = Object.keys(o); while (k.length > 300) delete o[k.shift()]; }
	window.__chromiumVoiceDo = function (arg) {
		var a = String(arg).split("\t"), p;
		function again() { if (W && /^(lost|down|full|taken|twice)$/.test(S.status)) tell({ a: "again" }); }
		function regrab() { release(); p = S.mic; grab().then(state, function (e) { S.mic = 0; test = false; state(); if (p) say({ t: "st", mic: 0 }); if (why(e)) note(why(e)); }); }
		function sound() { S.people.forEach(function (p) { if (p.k >= 0) A.out.port.postMessage({ id: p.id, k: p.k, g: gain(p) }); }); }
		switch (a[0]) {
			case "mic": if (a[1] === "1") again(); mic(a[1] === "1"); break;
			case "snd":
				set.snd = a[1] === "1" ? 1 : 0; save(); S.used = 1; again();
				if (A && A.bus) A.bus.gain.setTargetAtTime(set.snd ? set.vol : 0, A.ctx.currentTime, 0.01);
				if (W) { tell({ a: "deaf", on: !set.snd }); tell({ a: "bits", s: bits() }); }
				say({ t: "st", snd: set.snd, use: 1 }); break;
			case "key": if (A && A.in) A.in.port.postMessage({ key: a[1] === "1" ? 1 : 0 }); return "";
			case "use": use(); again(); break;
			case "set":
				if (typeof set[a[1]] === "number") { p = +a[2]; if (!isFinite(p)) return ""; set[a[1]] = p; } else if (a[1] === "talk" || a[1] === "mic" || a[1] === "out") set[a[1]] = a[2] || ""; else return "";
				save();
				if (a[1] === "vol" && A && A.bus) A.bus.gain.setTargetAtTime(set.snd ? set.vol : 0, A.ctx.currentTime, 0.02);
				if (a[1] === "out" && A && A.ctx && A.ctx.setSinkId) A.ctx.setSinkId(set.out).catch(function () { });
				if (/^(mic|ns|ec|agc)$/.test(a[1]) && stream) regrab();
				if (/^(dir|near)$/.test(a[1])) { nearSaid = ""; near(); S.people.forEach(function (p) { if (p.k >= 0) put(p); }); }
				tune(); break;
			case "reset": // all but the devices, and how loud somebody is
				p = first.ns !== set.ns || first.ec !== set.ec || first.agc !== set.agc;
				for (var k in first) set[k] = first[k];
				save(); if (A && A.bus) A.bus.gain.setTargetAtTime(set.snd ? set.vol : 0, A.ctx.currentTime, 0.02);
				if (p && stream) regrab();
				S.people.forEach(function (p) { if (p.k >= 0) put(p); }); tune(); break;
			case "vol": p = Math.max(0, Math.min(400, +a[2] || 0)) / 100; if (p === 1) delete set.vols[a[1]]; else set.vols[a[1]] = p; trim(set.vols); save(); sound(); break;
			case "mute": if (a[2] === "1") set.mutes[a[1]] = 1; else delete set.mutes[a[1]]; trim(set.mutes); save(); sound(); skips(); break;
			case "new": case "join":
				S.used = 1; p = a[2] || "";
				(p ? hash("chromium group " + p) : Promise.resolve("")).then(function (h) { pending = { pw: h }; say(a[0] === "new" ? { t: "group", name: a[1], pw: h } : { t: "group", id: +a[1], pw: h }); }); break;
			case "leave": pending = {}; back = null; say({ t: "group", id: 0 }); break;
			case "test": trial(a[1] === "1"); break;
			case "meter": meter = a[1] === "1"; level = 0; tune(); return "";
			case "out": if (S.key) leave(); break; // the world is gone: at once, not at the next look of the tag
		}
		changed();
		return "";
	};
	var emote = "", emoteAt = 0, bought = ""; // the one I do, and one the relay doesn't know yet that it is mine
	var pending = {}; // the password (its hash) of the group I am going into, to get back in after the line was down

	/* ---- emotes: for the emote wheel ---- */
	var room = window.__chromiumRoom = {
		here: here,
		/* "" = stopped. Others see it if the account owns it. */
		emote: function (id) { use(); emote = String(id || ""); emoteAt = Date.now(); bought = ""; say({ t: "emote", e: emote }); },
		/* one was bought while I play: the relay asks the account server again which are mine */
		refresh: function () { if (W && S.status === "on") tell({ a: "fresh" }); }
	};
	window.__chromiumRoomEmote = function (id) { room.emote(id); return ""; };
	/* "<name>\t<emote>\t<ms since it started>" per line; asked for only when this number changed */
	window.__chromiumRoomTick = function () { return S.emotes; };
	window.__chromiumRoomEmotes = function () {
		var l = [], now = Date.now(); S.people.forEach(function (p) { if (p.e) l.push(p.mc + "\t" + p.e + "\t" + Math.max(0, now - p.ea)); });
		return l.join("\n");
	};
	if (window.__eoTesting) { // for our own tests
		room.S = S; room.set = set; room.audio = function () { return A; }; room.tell = tell; room.stream = function () { return stream; };
		room.count = function () { return new Promise(function (ok) { room.counted = ok; tell({ a: "count" }); }); };
	}
})();
