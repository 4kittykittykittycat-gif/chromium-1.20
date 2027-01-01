/* Chromium terrain: chunks are built in Rust in a thread of their own (terrain/, chromium-1.20) and drawn a whole region at a
   time. The game hands over blocks, light and a list of what is in view. Everything between that and the graphics card is here. */
(function () {
	"use strict";
	if (window.__eoTerrain) return;
	var WASM = "/*WASM*/";
	var LAYERS = 6, STRIDE = 32, QUAD = 128, SEE_THROUGH = 3;
	// a region is 8 x 4 x 8 sections
	var RX = 3, RY = 2, RZ = 3;

	/* ---- the thread ---- */
	function thread() {
		var X, mem, early = [];
		function bytes(buf) { var u = new Uint8Array(buf), p = X.alloc(u.length); new Uint8Array(mem.buffer, p, u.length).set(u); return [p, u.length]; }
		function reply(d, p) {
			var h = new Uint32Array(mem.buffer, p, 17), status = h[0], r = { slot: d.slot, seq: d.seq, status: status, lo: h[1], hi: h[2], again: d.t === "r" };
			if (status === 0) {
				var total = 0, i, at = 0, size = [];
				for (i = 0; i < 6; i++) { size[i] = h[4 + i * 2]; total += size[i]; }
				var out = new Uint8Array(total);
				for (i = 0; i < 6; i++) { if (size[i]) out.set(new Uint8Array(mem.buffer, h[3 + i * 2], size[i]), at); at += size[i]; }
				r.size = size; r.data = out.buffer;
				postMessage(r, [out.buffer]);
				return;
			}
			if (status === 2) r.ask = Array.from(new Uint32Array(mem.buffer, h[15], h[16]));
			postMessage(r);
		}
		function work(d) {
			var b;
			if (d.t === "s") { b = d.b ? bytes(d.b) : [0, 0]; X.section(d.x, d.y, d.z, d.f, b[0]); if (d.b) X.free(b[0], b[1]); }
			else if (d.t === "m") reply(d, X.build(d.x, d.y, d.z, d.rx, d.ry, d.rz, d.cx, d.cy, d.cz));
			else if (d.t === "r") reply(d, X.resort(d.x, d.y, d.z, d.cx, d.cy, d.cz));
			else if (d.t === "t") { b = bytes(d.b); X.tables(b[0], b[1]); X.free(b[0], b[1]); }
			else if (d.t === "f") X.forget(d.x, d.y, d.z);
		}
		onmessage = function (e) {
			if (e.data.t === "wasm") {
				WebAssembly.instantiate(e.data.b, {}).then(function (m) {
					X = m.instance.exports; mem = X.memory;
					var l = early; early = null; l.forEach(work); postMessage({ ready: 1 });
				}).catch(function (x) { postMessage({ broken: String(x) }); });
			} else if (early) early.push(e.data);
			else try { work(e.data); } catch (x) { postMessage({ broken: String(x && x.stack || x) }); }
		};
	}

	var worker = null, broken = "", gl = null, multi = null, mdName = "multiDrawElementsWEBGL";
	var results = [], waiting = 0, stats = { built: 0, uploads: 0, draws: 0, bytes: 0 };
	function send(m, list) { if (worker) worker.postMessage(m, list || []); }

	/* ---- memory on the graphics card: one buffer per region, pieces of it per section ---- */
	var regions = new Map(), slots = [], index = null, indexQuads = 0, order = 0;
	function indexes(quads) {
		if (quads <= indexQuads) return;
		indexQuads = Math.max(65536, indexQuads);
		while (indexQuads < quads) indexQuads *= 2;
		var a = new Uint32Array(indexQuads * 6);
		for (var q = 0, i = 0, v = 0; q < indexQuads; q++, v += 4) { a[i++] = v; a[i++] = v + 1; a[i++] = v + 2; a[i++] = v + 2; a[i++] = v + 3; a[i++] = v; }
		var old = gl.getParameter(gl.VERTEX_ARRAY_BINDING), first = !index;
		if (first) index = gl.createBuffer();
		gl.bindVertexArray(null);
		gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, index);
		gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, a, gl.STATIC_DRAW);
		gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, null);
		gl.bindVertexArray(old);
	}
	function Region(x, y, z) {
		this.x = x; this.y = y; this.z = z; this.buffer = null; this.size = 0; this.holes = []; this.vao = null; this.used = 0; this.n = 0;
		this.lists = null;
	}
	// space is counted in quads
	Region.prototype.take = function (quads) {
		for (var i = 0; i < this.holes.length; i++) {
			var h = this.holes[i];
			if (h[1] >= quads) {
				var at = h[0];
				if (h[1] === quads) this.holes.splice(i, 1); else { h[0] += quads; h[1] -= quads; }
				this.used += quads;
				return at;
			}
		}
		var size = Math.max(2048, this.size);
		while (size - this.size < quads) size = size < 65536 ? size * 2 : size + 32768;
		// the rest at the end grows with it
		var b = gl.createBuffer(), from = this.size;
		gl.bindBuffer(gl.COPY_WRITE_BUFFER, b);
		gl.bufferData(gl.COPY_WRITE_BUFFER, size * QUAD, gl.DYNAMIC_DRAW);
		if (this.buffer) {
			gl.bindBuffer(gl.COPY_READ_BUFFER, this.buffer);
			gl.copyBufferSubData(gl.COPY_READ_BUFFER, gl.COPY_WRITE_BUFFER, 0, 0, from * QUAD);
			gl.bindBuffer(gl.COPY_READ_BUFFER, null);
			gl.deleteBuffer(this.buffer);
		}
		gl.bindBuffer(gl.COPY_WRITE_BUFFER, null);
		stats.bytes += (size - from) * QUAD;
		this.buffer = b; this.size = size;
		if (this.vao) { gl.deleteVertexArray(this.vao); this.vao = null; }
		this.give(from, size - from); this.used += size - from;
		indexes(size);
		return this.take(quads);
	};
	Region.prototype.give = function (at, quads) {
		this.used -= quads;
		var l = this.holes, i = 0;
		while (i < l.length && l[i][0] < at) i++;
		l.splice(i, 0, [at, quads]);
		if (i + 1 < l.length && l[i][0] + l[i][1] === l[i + 1][0]) { l[i][1] += l[i + 1][1]; l.splice(i + 1, 1); }
		if (i > 0 && l[i - 1][0] + l[i - 1][1] === l[i][0]) { l[i - 1][1] += l[i][1]; l.splice(i, 1); }
	};
	Region.prototype.bind = function () {
		if (this.vao) { gl.bindVertexArray(this.vao); return; }
		this.vao = gl.createVertexArray();
		gl.bindVertexArray(this.vao);
		var old = gl.getParameter(gl.ARRAY_BUFFER_BINDING);
		gl.bindBuffer(gl.ARRAY_BUFFER, this.buffer);
		[0, 1, 2].concat(T.fixed ? [4, 5] : [3, 4]).forEach(function (i) { gl.enableVertexAttribArray(i); });
		gl.vertexAttribPointer(0, 3, gl.FLOAT, false, STRIDE, 0);
		gl.vertexAttribPointer(1, 4, gl.UNSIGNED_BYTE, true, STRIDE, 12);
		gl.vertexAttribPointer(2, 2, gl.FLOAT, false, STRIDE, 16);
		if (T.fixed) gl.vertexAttribPointer(4, 2, gl.SHORT, false, STRIDE, 24); else gl.vertexAttribIPointer(3, 2, gl.SHORT, STRIDE, 24);
		gl.vertexAttribPointer(T.fixed ? 5 : 4, 3, gl.BYTE, true, STRIDE, 28);
		gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, index);
		gl.bindBuffer(gl.ARRAY_BUFFER, old);
	};
	Region.prototype.drop = function () {
		if (this.buffer) gl.deleteBuffer(this.buffer);
		if (this.vao) gl.deleteVertexArray(this.vao);
		stats.bytes -= this.size * QUAD;
		regions.delete(this.x + "," + this.y + "," + this.z);
	};
	function regionOf(s) {
		var x = s.x >> RX, y = s.y >> RY, z = s.z >> RZ, k = x + "," + y + "," + z, r = regions.get(k);
		if (!r) regions.set(k, r = new Region(x, y, z));
		return r;
	}
	function empty(s) {
		if (!s.region) return;
		if (s.quads) s.region.give(s.at, s.quads);
		if (--s.region.n === 0) s.region.drop();
		s.region = null; s.quads = 0; s.first = null; order++;
	}
	/* size: bytes per layer, data: all layers one behind the other */
	function fill(s, size, data) {
		var total = 0, i;
		for (i = 0; i < LAYERS; i++) total += size[i];
		var quads = total / QUAD;
		if (s.region && s.quads !== quads) empty(s);
		if (!quads) { empty(s); return; }
		if (!s.region) { s.region = regionOf(s); s.region.n++; s.quads = quads; s.at = s.region.take(quads); }
		gl.bindBuffer(gl.COPY_WRITE_BUFFER, s.region.buffer);
		gl.bufferSubData(gl.COPY_WRITE_BUFFER, s.at * QUAD, new Uint8Array(data, 0, total));
		gl.bindBuffer(gl.COPY_WRITE_BUFFER, null);
		s.first = []; s.count = []; i = s.at;
		for (var l = 0; l < LAYERS; l++) { s.first[l] = i; s.count[l] = size[l] / QUAD; i += size[l] / QUAD; }
		order++; stats.uploads++;
	}

	/* ---- what the game calls ---- */
	var T = window.__eoTerrain = { check: null };
	/* raw: the game has its own buffers and draws itself (1.14.4). It asks for a finished section's layers with T.part. */
	var raw = false, cur = null;
	T.start = function (context, own) {
		gl = context; raw = !!own;
		multi = gl.getExtension("WEBGL_multi_draw");
		try {
			var b = atob(WASM), u = new Uint8Array(b.length);
			for (var i = 0; i < b.length; i++) u[i] = b.charCodeAt(i);
			var url = URL.createObjectURL(new Blob(["(" + thread + ")()"], { type: "text/javascript" }));
			worker = new Worker(url, { name: "Chunks" });
			worker.onmessage = function (e) {
				var d = e.data;
				if (d.broken) { broken = d.broken; console.error("[terrain]", d.broken); }
				else if (!d.ready) { waiting--; results.push(d); }
			};
			worker.onerror = function (e) { broken = String(e.message || e); console.error("[terrain]", broken); };
			worker.postMessage({ t: "wasm", b: u.buffer }, [u.buffer]);
			return true;
		} catch (e) { broken = String(e); console.error("[terrain]", e); return false; }
	};
	T.broken = function () { return broken; };
	T.tables = function (a) { var b = a.slice().buffer; send({ t: "t", b: b }, [b]); };
	T.section = function (x, y, z, flags, a) { var b = a ? a.slice().buffer : null; send({ t: "s", x: x, y: y, z: z, f: flags, b: b }, b ? [b] : []); };
	T.forget = function (x, y, z) { send({ t: "f", x: x, y: y, z: z }); };
	T.waiting = function () { return waiting + results.length; };
	/* Puts one layer of the finished section into the array buffer that is bound. */
	T.part = function (layer) { gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(cur.data, cur.at[layer], cur.size[layer]), gl.STREAM_DRAW); stats.uploads++; };
	T.place = function (slot, x, y, z) {
		var s = slots[slot];
		if (s) empty(s); else s = slots[slot] = { region: null, quads: 0, at: 0, first: null, count: null, seq: 0 };
		s.x = x; s.y = y; s.z = z; s.seq++;
	};
	T.clear = function (slot) { var s = slots[slot]; if (s) { empty(s); s.seq++; } };
	T.clearAll = function () { slots.forEach(function (s) { empty(s); s.seq++; }); results.length = 0; T.look(new Int32Array(0), 0); };
	function job(t, slot, cx, cy, cz) {
		var s = slots[slot], ox = (s.x & 7) << 4, oy = (s.y & 3) << 4, oz = (s.z & 7) << 4;
		waiting++;
		send({ t: t, slot: slot, seq: s.seq, x: s.x, y: s.y, z: s.z, rx: ox, ry: oy, rz: oz, cx: cx - s.x * 16, cy: cy - s.y * 16, cz: cz - s.z * 16 });
	}
	T.build = function (slot, cx, cy, cz) { slots[slot].seq++; job("m", slot, cx, cy, cz); };
	T.resort = function (slot, cx, cy, cz) { var s = slots[slot]; if (raw) { if (s) job("r", slot, cx, cy, cz); return !!s; } if (s && s.count && s.count[SEE_THROUGH]) { job("r", slot, cx, cy, cz); return true; } return false; };
	/* The next finished section, put on the graphics card. into: slot, status, which sides see each other (2 numbers), layers with
	   something in them (bits), questions. Returns false when there is none. */
	var asks = [];
	T.next = function (into) {
		while (results.length) {
			var d = results.shift(), s = slots[d.slot];
			if (!s || s.seq !== d.seq) continue; // it moved or was asked for again meanwhile
			if (raw) {
				if (d.again && d.status) continue;
				into[0] = d.slot; into[1] = d.status; into[2] = d.lo; into[3] = d.hi; into[4] = d.again ? 1 : 0;
				if (d.status === 2) { asks = d.ask; return true; }
				cur = d; d.at = [];
				for (var r = 0, a = 0; r < LAYERS; r++) { d.at[r] = a; into[5 + r] = d.size ? d.size[r] : 0; a += into[5 + r]; }
				if (T.check && d.status === 0 && !d.again) { T.check.rust[d.slot] = d; d.own = []; into[1] = 1; return true; }
				if (d.status === 0) stats.built++;
				return true;
			}
			if (d.again) {
				if (d.status === 0 && s.region && s.count[SEE_THROUGH] * QUAD === d.size[SEE_THROUGH]) {
					gl.bindBuffer(gl.COPY_WRITE_BUFFER, s.region.buffer);
					gl.bufferSubData(gl.COPY_WRITE_BUFFER, s.first[SEE_THROUGH] * QUAD, new Uint8Array(d.data, 0, d.size[SEE_THROUGH]));
					gl.bindBuffer(gl.COPY_WRITE_BUFFER, null);
				}
				continue;
			}
			into[0] = d.slot; into[1] = d.status; into[2] = d.lo; into[3] = d.hi; into[4] = 0; into[5] = 0;
			if (T.check && d.status === 0) { T.check.rust[d.slot] = d; into[1] = 1; return true; } // for the test: the game builds it too
			if (d.status === 0) {
				fill(s, d.size, d.data); stats.built++;
				for (var l = 0; l < LAYERS; l++) if (d.size[l]) into[4] |= 1 << l;
			} else if (d.status === 2) { asks = d.ask; into[5] = asks.length; }
			return true;
		}
		return false;
	};
	T.asks = function () { return Int32Array.from(asks); };
	/* A section that the game built itself (a mod's own models). size: bytes per layer */
	T.own = function (slot, size, a) {
		var s = slots[slot], f = new Float32Array(a.slice().buffer), ox = (s.x & 7) << 4, oy = (s.y & 3) << 4, oz = (s.z & 7) << 4;
		for (var i = 0; i < f.length; i += 8) { f[i] += ox; f[i + 1] += oy; f[i + 2] += oz; }
		if (T.check && T.check.rust[slot]) compare(s, slot, T.check.rust[slot], size, f.buffer);
		s.seq++;
		fill(s, size, f.buffer);
	};

	/* For the test in a game that draws itself: one layer that the game built, and the end of them. */
	T.ownPart = function (slot, layer, a) { var d = T.check && T.check.rust[slot]; if (d) d.own[layer] = a.slice(); };
	T.ownDone = function (slot) {
		var d = T.check && T.check.rust[slot];
		if (!d) return;
		var size = [], n = 0, l, all;
		for (l = 0; l < LAYERS; l++) n += size[l] = d.own[l] ? d.own[l].length : 0;
		all = new Uint8Array(n); n = 0;
		for (l = 0; l < LAYERS; l++) if (size[l]) { all.set(d.own[l], n); n += size[l]; }
		compare(slots[slot], slot, d, size, all.buffer);
	};

	/* Only for the test: is what Rust built the same as what the game builds, quad by quad? */
	function compare(s, slot, d, size, mine) {
		var c = T.check, rust = new DataView(d.data), game = new DataView(mine), ra = 0, ga = 0;
		delete c.rust[slot];
		c.sections++;
		if (raw) { compareSmall(c, s, d, size, rust, game); return; }
		function note(kind, l, q, o) {
			c[kind] = (c[kind] || 0) + 1;
			// by picture and side, a few examples each
			var id = [kind, l, q.pic, q.n].join(" "), e = c.kinds[id] || (c.kinds[id] = { n: 0, ex: [] });
			e.n++;
			if (e.ex.length < 2) e.ex.push([s.x, s.y, s.z, q.pos, q.uv, q.light, q.c.join(), o ? "game: " + o.uv + " " + o.light + " " + o.c.join() : ""].join(" | "));
		}
		function quads(v, at, n) {
			var l = [];
			for (var q = 0; q < n; q += QUAD) {
				var pos = [], uv = [], light = [], col = [], u0 = 9, v0 = 9;
				for (var i = 0; i < 4; i++) {
					var o = at + q + i * STRIDE, u = v.getFloat32(o + 16, true), w = v.getFloat32(o + 20, true);
					pos.push([0, 4, 8].map(function (k) { return Math.round(v.getFloat32(o + k, true) * 512); }).join());
					uv.push(Math.round(u * 16384) + "/" + Math.round(w * 16384)); u0 = Math.min(u0, u); v0 = Math.min(v0, w);
					light.push(v.getUint32(o + 24, true).toString(16));
					col.push(v.getUint8(o + 12), v.getUint8(o + 13), v.getUint8(o + 14), v.getUint8(o + 15));
				}
				l.push({ pos: pos.join(" "), uv: uv.join(" "), light: light.join(" "), c: col, n: v.getInt8(at + q + 28) + "." + v.getInt8(at + q + 29) + "." + v.getInt8(at + q + 30), pic: Math.round(u0 * 128) + "/" + Math.round(v0 * 128) });
			}
			return l;
		}
		for (var l = 0; l < LAYERS; l++) {
			var a = quads(rust, ra, d.size[l]), b = quads(game, ga, size[l]), by = new Map(); ra += d.size[l]; ga += size[l];
			c.quads += b.length;
			a.forEach(function (q) { var k = q.pos + q.n, m = by.get(k); if (m) m.push(q); else by.set(k, [q]); });
			b.forEach(function (q) {
				var m = by.get(q.pos + q.n);
				if (!m || !m.length) { note("missing", l, q); return; }
				var x = m.findIndex(function (o) { return o.uv === q.uv; });
				var o = m.splice(Math.max(0, x), 1)[0];
				if (x < 0) note("picture", l, o, q);
				else if (o.light !== q.light) note("light", l, o, q);
				else if (o.c.some(function (v, n) { return Math.abs(v - q.c[n]) > 1; })) note("color", l, o, q);
				else c.same = (c.same || 0) + 1;
			});
			by.forEach(function (m) { m.forEach(function (q) { note("extra", l, q); }); });
		}
	}

	/* The same for corners of 20 bytes. Places and pictures may be one step off: the game rounds big world numbers. */
	function compareSmall(c, s, d, size, rust, game) {
		var ra = 0, ga = 0;
		function quads(v, at, n) {
			var l = [];
			for (var q = 0; q < n; q += 80) {
				var e = { p: [], t: [], l: [], c: [] };
				for (var i = 0; i < 4; i++) {
					var o = at + q + i * 20;
					e.p.push(v.getUint16(o, true), v.getUint16(o + 2, true), v.getUint16(o + 4, true));
					e.c.push(v.getUint8(o + 8), v.getUint8(o + 9), v.getUint8(o + 10), v.getUint8(o + 11));
					e.t.push(v.getUint16(o + 12, true), v.getUint16(o + 14, true));
					e.l.push(v.getUint16(o + 16, true), v.getUint16(o + 18, true));
				}
				e.pic = Math.floor(Math.min(e.t[0], e.t[2], e.t[4], e.t[6]) / 256) + "/" + Math.floor(Math.min(e.t[1], e.t[3], e.t[5], e.t[7]) / 256);
				l.push(e);
			}
			return l;
		}
		function most(a, b) { var m = 0; for (var i = 0; i < a.length; i++) m = Math.max(m, Math.abs(a[i] - b[i])); return m; }
		function note(kind, l, q, o) {
			c[kind] = (c[kind] || 0) + 1;
			var id = [kind, l, q.pic].join(" "), e = c.kinds[id] || (c.kinds[id] = { n: 0, ex: [] });
			e.n++;
			if (e.ex.length < 3) e.ex.push([s.x + "," + s.y + "," + s.z, q.p, q.t, q.l, q.c].join(" | ") + (o ? " || game " + [o.p, o.t, o.l, o.c].join(" | ") : ""));
		}
		for (var l = 0; l < LAYERS; l++) {
			var a = quads(rust, ra, d.size[l]), b = quads(game, ga, size[l]), by = new Map(), left = []; ra += d.size[l]; ga += size[l];
			c.quads += b.length;
			a.forEach(function (q) { var k = q.p.join(), m = by.get(k); if (m) m.push(q); else by.set(k, [q]); });
			function judge(o, q) {
				if (most(o.t, q.t) > 8) note("picture", l, o, q);
				else if (most(o.l, q.l) > 0) note("light", l, o, q);
				else if (most(o.c, q.c) > 1) { c.far = Math.max(c.far || 0, most(o.c, q.c)); note("color", l, o, q); }
				else c.same = (c.same || 0) + 1;
			}
			function pick(m, q) { var x = m.findIndex(function (o) { return most(o.t, q.t) <= 8; }); return m.splice(Math.max(0, x), 1)[0]; }
			b.forEach(function (q) { var m = by.get(q.p.join()); if (m && m.length) judge(pick(m, q), q); else left.push(q); });
			var rest = []; by.forEach(function (m) { rest.push.apply(rest, m); });
			left.forEach(function (q) {
				var x = rest.findIndex(function (o) { return most(o.p, q.p) <= 1 && most(o.t, q.t) <= 8; });
				if (x < 0) x = rest.findIndex(function (o) { return most(o.p, q.p) <= 1; });
				if (x < 0) note("missing", l, q); else judge(rest.splice(x, 1)[0], q);
			});
			rest.forEach(function (q) { note("extra", l, q); });
		}
	}

	/* ---- drawing ---- */
	var seen = new Int32Array(0), seenN = 0, listed = -1, near = [], far = [];
	/* The sections in view, near ones first. */
	T.look = function (list, n) { seen = list.slice(0, n); seenN = n; listed = -1; };
	function lists() {
		listed = order; near = []; far = [];
		var i, l, s, r, map = new Map();
		for (i = 0; i < seenN; i++) {
			s = slots[seen[i]];
			if (!s || !s.region || !s.first) continue;
			r = map.get(s.region);
			if (!r) { map.set(s.region, r = { region: s.region, l: [] }); near.push(r); for (l = 0; l < LAYERS; l++) r.l.push([]); }
			for (l = 0; l < LAYERS; l++) if (s.count[l] && l !== SEE_THROUGH) {
				var t = r.l[l], e = t.length - 2;
				// neighbors in the buffer are drawn as one
				if (e >= 0 && t[e] + t[e + 1] === s.first[l]) t[e + 1] += s.count[l]; else t.push(s.first[l], s.count[l]);
			}
		}
		near.forEach(function (r) { r.l = r.l.map(pack); });
		// see-through things: strictly from far to near, a new piece whenever the region changes
		var last = null;
		for (i = seenN - 1; i >= 0; i--) {
			s = slots[seen[i]];
			if (!s || !s.region || !s.first || !s.count[SEE_THROUGH]) continue;
			if (!last || last.region !== s.region) far.push(last = { region: s.region, t: [] });
			last.t.push(s.first[SEE_THROUGH], s.count[SEE_THROUGH]);
		}
		far.forEach(function (r) { r.p = pack(r.t); });
	}
	function pack(t) {
		var n = t.length / 2, c = new Int32Array(n), o = new Int32Array(n);
		for (var i = 0; i < n; i++) { o[i] = t[i * 2] * 24; c[i] = t[i * 2 + 1] * 6; }
		return { n: n, c: c, o: o };
	}
	function strokes(p) {
		if (p.n > 1 && multi) { multi[mdName](gl.TRIANGLES, p.c, 0, gl.UNSIGNED_INT, p.o, 0, p.n); stats.draws++; return; }
		for (var i = 0; i < p.n; i++) gl.drawElements(gl.TRIANGLES, p.c[i], gl.UNSIGNED_INT, p.o[i]);
		stats.draws += p.n;
	}
	/* Draws one layer with the shader the game has set up. */
	var offsets = new WeakMap();
	T.draw = function (layer, x, y, z) {
		if (listed !== order) lists();
		var program = gl.getParameter(gl.CURRENT_PROGRAM), where = offsets.get(program);
		if (!program) return false;
		if (where === undefined) {
			offsets.set(program, where = gl.getUniformLocation(program, "ChunkOffset") || gl.getUniformLocation(program, "ModelOffset"));
			["Position", "Color", "UV0", "UV2", "Normal"].forEach(function (n, i) { var at = gl.getAttribLocation(program, n); if (at >= 0 && at !== i) console.error("[terrain] " + n + " is at " + at); });
		}
		var l = layer === SEE_THROUGH ? far : near, any = false;
		for (var i = 0; i < l.length; i++) {
			var p = layer === SEE_THROUGH ? l[i].p : l[i].l[layer], r = l[i].region;
			if (!p.n) continue;
			any = true;
			gl.uniform3f(where, r.x * 128 - x, r.y * 64 - y, r.z * 128 - z);
			r.bind(); strokes(p);
		}
		gl.bindVertexArray(null); // the game unbinds its own index buffer next (1.17), not ours
		return any;
	};
	/* The same for the versions before 1.17: their matrices, fog and textures belong to a shader made for them (FixedFunction), and its vertex
	   places are others. They go through the regions one by one: step() says whether there is one more, stroke() draws it. */
	var nowList = [], nowLayer = 0, nowAt = 0;
	T.from = function (layer) { if (listed !== order) lists(); nowList = layer === SEE_THROUGH ? far : near; nowLayer = layer; nowAt = -1; };
	T.step = function (x, y, z) {
		while (++nowAt < nowList.length) {
			var p = nowLayer === SEE_THROUGH ? nowList[nowAt].p : nowList[nowAt].l[nowLayer], r = nowList[nowAt].region;
			if (p.n) { T.dx = r.x * 128 - x; T.dy = r.y * 64 - y; T.dz = r.z * 128 - z; return true; }
		}
		gl.bindVertexArray(null);
		return false;
	};
	T.stroke = function () { nowList[nowAt].region.bind(); strokes(nowLayer === SEE_THROUGH ? nowList[nowAt].p : nowList[nowAt].l[nowLayer]); };
	T.stats = function () { return "built " + stats.built + ", on the card " + Math.round(stats.bytes / 1048576) + " MB in " + regions.size + " regions, waiting " + (waiting + results.length); };
	T.numbers = stats;
})();
