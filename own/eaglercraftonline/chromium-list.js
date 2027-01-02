/* The server list. Asks every Java server on it at once while the game starts, remembers what they said, and so the list is there
   at once the next time. Only for the question "Accept: MOTD": joining a server goes its usual way. Comes after wispcraft.js. */
(function () {
	"use strict";
	if (window.__chromiumList || !window.WebSocket) return;
	window.__chromiumList = true;
	var Real = window.WebSocket, KEY = "eaglercraftonline.motds", known = {}, asking = {}, turn = [], busy = 0, soon = 0;
	try { known = JSON.parse(localStorage.getItem(KEY)) || {}; } catch (e) { }
	function keep() {
		var small = {}, size = 0;
		Object.keys(known).sort(function (a, b) { return known[b].at - known[a].at; }).slice(0, 60).forEach(function (k) { size += known[k].size; if (size < 900000) small[k] = known[k]; });
		try { localStorage.setItem(KEY, JSON.stringify(small)); } catch (e) { }
	}
	function put(d) {
		if (typeof d === "string") return { s: d };
		var b = d instanceof ArrayBuffer ? new Uint8Array(d) : new Uint8Array(d.buffer, d.byteOffset, d.byteLength), s = "", i;
		for (i = 0; i < b.length; i += 8192) s += String.fromCharCode.apply(null, b.subarray(i, i + 8192));
		return { b: btoa(s), v: d instanceof ArrayBuffer ? 0 : 1 };
	}
	function get(p) {
		if (p.s !== undefined) return p.s;
		var b = Uint8Array.from(atob(p.b), function (c) { return c.charCodeAt(0); });
		return p.v ? b : b.buffer;
	}
	function name(url) { return String(url).toLowerCase().replace(/^(?:[a-z]+:\/\/)+/, "").replace(/\/+$/, "").replace(/:25565$/, ""); }
	function really(url) { // { says: [...], ms }
		return new Promise(function (ok, no) {
			var w = new Real(url), at = 0, ms = 0, says = [], icon = false, over = setTimeout(function () { end(new Error("no answer")); }, 9000);
			function end(e) { clearTimeout(over); over = 0; if (says.length) ok({ says: says, ms: ms }); else no(e); try { w.close(); } catch (x) { } }
			w.binaryType = "arraybuffer";
			w.addEventListener("open", function () { at = Date.now(); w.send("Accept: MOTD"); });
			w.addEventListener("message", function (e) {
				if (!over) return;
				if (!says.length) ms = Date.now() - at;
				says.push(put(e.data));
				if (typeof e.data === "string") { try { icon = !!JSON.parse(e.data).data.icon; } catch (x) { } if (icon) { clearTimeout(over); over = setTimeout(end, 1500); } else end(); } else end();
			});
			w.addEventListener("error", function () { if (over) end(new Error("error")); });
			w.addEventListener("close", function () { if (over) end(new Error("closed")); });
		});
	}
	function ask(url) { // one question to a server at a time, and not more than 12 servers
		var k = name(url);
		if (asking[k]) return asking[k];
		var p = asking[k] = (async function () {
			if (busy >= 12) await new Promise(function (ok) { turn.push(ok); }); else busy++;
			try {
				var a = await really(url);
				try { var j = JSON.parse(a.says[0].s); j.eoPing = Math.max(1, a.ms); a.says[0].s = JSON.stringify(j); } catch (e) { } // the game reads its ping from there
				known[k] = { at: Date.now(), ms: a.ms, says: a.says, url: url, size: a.says.reduce(function (n, s) { return n + (s.s || s.b).length; }, 100) };
			} catch (e) { delete known[k]; throw e; } finally {
				if (turn.length) turn.shift()(); else busy--;
				delete asking[k];
				clearTimeout(soon); soon = setTimeout(keep, 500);
			}
			return known[k];
		})();
		p.catch(function () { });
		return p;
	}

	class Line extends EventTarget {
		constructor(url, protocols) {
			super();
			this.url = url; this.protocols = protocols; this.readyState = 0; this.binaryType = "arraybuffer"; this.real = null; this.queue = []; this.born = Date.now();
			setTimeout(() => { if (this.readyState === 0) { this.readyState = 1; this.tell(new Event("open")); } }, 0);
		}
		tell(e) { var f = this["on" + e.type]; if (typeof f === "function") f.call(this, e); this.dispatchEvent(e); }
		gone(error) { if (this.readyState === 3) return; this.readyState = 3; if (error) this.tell(new Event("error")); this.tell(new CloseEvent("close")); }
		send(d) {
			if (this.readyState > 1) return;
			if (!this.real && typeof d === "string" && /^accept: *motd$/i.test(d)) return this.list();
			if (!this.real) { // somebody joins
				var w = this.real = new Real(this.url, this.protocols);
				w.binaryType = this.binaryType;
				w.addEventListener("open", () => { var q = this.queue; this.queue = null; q.forEach(x => w.send(x)); });
				w.addEventListener("message", e => this.tell(new MessageEvent("message", { data: e.data })));
				w.addEventListener("error", () => this.gone(true));
				w.addEventListener("close", () => this.gone(false));
			}
			if (this.queue) this.queue.push(typeof d === "string" ? d : d instanceof ArrayBuffer ? d.slice(0) : new Uint8Array(d.buffer, d.byteOffset, d.byteLength).slice()); else this.real.send(d);
		}
		list() {
			var old = known[name(this.url)], age = old ? Date.now() - old.at : Infinity, done = false;
			var answer = a => {
				if (done) return; done = true;
				if (this.readyState === 1) a.says.forEach(s => this.tell(new MessageEvent("message", { data: get(s) })));
				setTimeout(() => this.gone(false), 1500);
			};
			if (age < 60000) { answer(old); if (age > 15000) ask(this.url); return; }
			ask(this.url).then(answer, () => { if (!done) { done = true; setTimeout(() => this.gone(true), Math.max(0, 2200 - (Date.now() - this.born))); } }); // the game overlooks an answer that is quicker
			if (age < 86400000) setTimeout(function () { answer(old); }, 700); // rather what it said before than nothing
		}
		close(code, why) { if (this.real) { try { this.real.close(code, why); } catch (e) { } } this.gone(false); }
	}
	["CONNECTING", "OPEN", "CLOSING", "CLOSED"].forEach(function (k, i) { Line[k] = Line.prototype[k] = i; });
	window.WebSocket = new Proxy(Real, { construct: function (t, a) { return /^java:\/\//i.test(String(a[0])) ? new Line(String(a[0]), a[1]) : Reflect.construct(t, a); } });

	/* the top servers and those this player has looked at before, as soon as the page is there */
	setTimeout(function () {
		var l = [];
		try { (window.__eaglercraftOnlineTopList && window.__eaglercraftOnlineTopList() || "").split("\n").forEach(function (a, i) { if (i % 2 && a && !/^wss?:/i.test(a)) l.push("java://" + a.replace(/^java:\/\//i, "")); }); } catch (e) { }
		Object.keys(known).sort(function (a, b) { return known[b].at - known[a].at; }).forEach(function (k) { l.push(known[k].url); });
		l.filter(function (a, i) { return l.findIndex(function (b) { return name(a) === name(b); }) === i; }).slice(0, 40).forEach(function (a) { var k = known[name(a)]; if (!k || Date.now() - k.at > 20000) ask(a); });
	}, 1500);
})();
