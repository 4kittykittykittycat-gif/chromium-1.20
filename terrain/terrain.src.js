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
		for (var i = 0; i < 5; i++) gl.enableVertexAttribArray(i);
		gl.vertexAttribPointer(0, 3, gl.FLOAT, false, STRIDE, 0);
		gl.vertexAttribPointer(1, 4, gl.UNSIGNED_BYTE, true, STRIDE, 12);
		gl.vertexAttribPointer(2, 2, gl.FLOAT, false, STRIDE, 16);
		gl.vertexAttribIPointer(3, 2, gl.SHORT, STRIDE, 24);
		gl.vertexAttribPointer(4, 3, gl.BYTE, true, STRIDE, 28);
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
	T.start = function (context) {
		gl = context;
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
	T.resort = function (slot, cx, cy, cz) { var s = slots[slot]; if (s && s.count && s.count[SEE_THROUGH]) { job("r", slot, cx, cy, cz); return true; } return false; };
	/* The next finished section, put on the graphics card. into: slot, status, which sides see each other (2 numbers), layers with
	   something in them (bits), questions. Returns false when there is none. */
	var asks = [];
	T.next = function (into) {
		while (results.length) {
			var d = results.shift(), s = slots[d.slot];
			if (!s || s.seq !== d.seq) continue; // it moved or was asked for again meanwhile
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
		if (T.check && T.check.rust[slot]) compare(s, T.check.rust[slot], size, f.buffer);
		s.seq++;
		fill(s, size, f.buffer);
	};

	/* Only for the test: is what Rust built the same as what the game builds, quad by quad? */
	function compare(s, d, size, mine) {
		var c = T.check, rust = new DataView(d.data), game = new DataView(mine), ra = 0, ga = 0;
		delete c.rust[s === undefined ? 0 : d.slot];
		c.sections++;
		function quads(v, at, n) {
			var l = [];
			for (var q = 0; q < n; q += QUAD) {
				var t = [], col = [];
				for (var i = 0; i < 4; i++) {
					var o = at + q + i * STRIDE;
					t.push([0, 4, 8].map(function (k) { return Math.round(v.getFloat32(o + k, true) * 512); }).join(), Math.round(v.getFloat32(o + 16, true) * 16384) + "/" + Math.round(v.getFloat32(o + 20, true) * 16384), v.getUint32(o + 24, true).toString(16), v.getUint8(o + 28) + "." + v.getUint8(o + 29) + "." + v.getUint8(o + 30));
					col.push(v.getUint8(o + 12), v.getUint8(o + 13), v.getUint8(o + 14), v.getUint8(o + 15));
				}
				l.push({ k: t.join(" "), c: col });
			}
			return l.sort(function (a, b) { return a.k < b.k ? -1 : a.k > b.k ? 1 : 0; });
		}
		for (var l = 0; l < LAYERS; l++) {
			var a = quads(rust, ra, d.size[l]), b = quads(game, ga, size[l]), i = 0, j = 0; ra += d.size[l]; ga += size[l];
			c.quads += b.length;
			while (i < a.length || j < b.length) {
				var x = a[i], y = b[j];
				if (x && y && x.k === y.k) {
					if (x.c.some(function (v, n) { return Math.abs(v - y.c[n]) > 1; })) { c.colors++; if (c.bad.length < 40) c.bad.push(["color", l, s.x, s.y, s.z, x.k.slice(0, 90), x.c.join(), y.c.join()].join(" | ")); }
					i++; j++;
				} else if (!y || x && x.k < y.k) { c.extra++; if (c.bad.length < 40) c.bad.push(["only rust", l, s.x, s.y, s.z, x.k, x.c.join()].join(" | ")); i++; }
				else { c.missing++; if (c.bad.length < 40) c.bad.push(["only game", l, s.x, s.y, s.z, y.k, y.c.join()].join(" | ")); j++; }
			}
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
			offsets.set(program, where = gl.getUniformLocation(program, "ChunkOffset"));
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
		return any;
	};
	T.stats = function () { return "built " + stats.built + ", on the card " + Math.round(stats.bytes / 1048576) + " MB in " + regions.size + " regions, waiting " + (waiting + results.length); };
	T.numbers = stats;
})();
