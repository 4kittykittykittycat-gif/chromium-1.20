/* Eaglercraft Online: copy this game's settings saved under the old names (accounts, region, top servers). Old keys are
   left alone, since the launcher on the same site has its own settings under similar names. */
(function () { try { ["accounts", "account.active", "wisp.url", "topServers"].forEach(function (k) { var o = localStorage.getItem("chromium." + k); if (o != null && localStorage.getItem("eaglercraftonline." + k) == null) localStorage.setItem("eaglercraftonline." + k, o); }); } catch (e) { } })();
/* Eaglercraft Online 26.2 (Premade Fabric, Dawn, Lunar, OneClient): Regions, Wisp and Top Servers. Same functions and
   localStorage keys as 1.14.4 (eaglercraftonline.wisp.url, eaglercraftonline.topServers), so the versions share them. */
(function () {
	"use strict";
	if (window.__eaglercraftOnlineNet262) return;
	window.__eaglercraftOnlineNet262 = true;
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function put(k, v) { try { localStorage.setItem(k, v); } catch (e) { } }
	function norm(u) { return String(u || "").toLowerCase().replace(/\/+$/, ""); }

	var REGIONS = window.EAGLERCRAFT_ONLINE_REGIONS = window.EAGLERCRAFT_ONLINE_REGIONS || [
		{ id: "nae", name: "New York (NAE)", url: "wss://140-82-13-220.sslip.io/", country: "us" },
		{ id: "naw", name: "Los Angeles (NAW)", url: "wss://149-28-90-55.sslip.io/", country: "us" }
	];
	var DEFAULT_WISP = REGIONS[0].url;
	// Wispcraft reads wispcraft_wispurl at start: keep it in step with the shared key
	(function () {
		var w = get("eaglercraftonline.wisp.url");
		if (!w && (w = get("chromium.wisp.url"))) put("eaglercraftonline.wisp.url", w);
		if (w) put("wispcraft_wispurl", w);
		else if (!get("wispcraft_wispurl") || norm(get("wispcraft_wispurl")) === norm("wss://anura.pro/")) put("wispcraft_wispurl", DEFAULT_WISP);
	})();

	// "players today" has no server of ours to come from yet, so it shows a dash
	window.__eaglercraftOnlineRegionList = function () {
		return REGIONS.map(function (r) { return [r.id, r.name, r.url, "-"].join("\t"); }).join("\n");
	};
	window.__eaglercraftOnlineTakeWantRegions = function () { var w = window.__eaglercraftOnlineWantRegions; window.__eaglercraftOnlineWantRegions = 0; return w ? "1" : ""; };
	window.__eaglercraftOnlineGetWisp = function () {
		return get("eaglercraftonline.wisp.url") || get("wispcraft_wispurl") || DEFAULT_WISP;
	};
	window.__eaglercraftOnlineSetWisp = function (url) {
		url = String(url || "").trim();
		if (!/^wss?:\/\//i.test(url)) return "bad";
		put("eaglercraftonline.wisp.url", url);
		put("wispcraft_wispurl", url);
		put("chromium.wisp.url", url); // the key older 26.2 builds read
		try { if (typeof window.__wispcraftReconnect === "function") window.__wispcraftReconnect(url); } catch (e) { }
		return "ok";
	};
	// Top Servers: set in Eaglercraft Online Panel. Banned servers are removed by the site; the last copy is kept for offline.
	var KEY = "eaglercraftonline.topServers";
	try { var c = JSON.parse(get(KEY) || "null"); if (c && typeof c.length === "number") window.__eaglercraftOnlineTopServers = c; } catch (e) { }
	var url = (location.protocol === "https:" && /(^|\.)(eaglercraft\.online|eaglercraftonline\.com|chromiumclient\.com)$/.test(location.hostname)) ? "/api/servers" : "https://eaglercraft.online/api/servers";
	try {
		fetch(url, { credentials: "omit", cache: "no-cache" }).then(function (r) { return r.json(); }).then(function (d) {
			if (d && d.servers && typeof d.servers.length === "number") {
				window.__eaglercraftOnlineTopServers = d.servers;
				put(KEY, JSON.stringify(d.servers));
			}
		}).catch(function () { });
	} catch (e) { }
	window.__eaglercraftOnlineTopList = function () {
		try {
			var l = window.__eaglercraftOnlineTopServers; if (!l || typeof l.length !== "number") return "";
			var now = Date.now(), out = [];
			for (var i = 0; i < l.length && out.length < 24; i += 1) {
				var s = l[i];
				if (!s || !s.addr || s.banned || (s.until && s.until < now) || (s.start && s.start > now)) continue;
				out.push(String(s.name || s.addr).replace(/[\n\t]/g, " ").slice(0, 40) + "\n" + String(s.addr).replace(/\s/g, "").slice(0, 200));
			}
			return out.join("\n");
		} catch (e) { return ""; }
	};
})();

/* Eaglercraft Online accounts: Java (Microsoft), Offline, or the Eaglercraft Online profile (default).
   Sign-in is microsoft.com/link with a device code; requests go through the Wisp server, so no proxy is needed.
   Only the Microsoft refresh token is kept, and it is renewed on every start, so the sign-in doesn't run out.
   Shared keys: eaglercraftonline.accounts, eaglercraftonline.account.active (same in the launcher and every version). */
(function () {
	"use strict";
	if (window.__eaglercraftOnlineAcct262) return;
	window.__eaglercraftOnlineAcct262 = true;
	var KEY = "eaglercraftonline.accounts", ACTIVE = "eaglercraftonline.account.active";
	var TITLES = { java: "00000000441cc96b" };
	var SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
	function get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
	function put(k, v) { try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) { } }
	function list() { try { var l = JSON.parse(get(KEY) || "[]"); return l && l.length != null ? l.filter(function (a) { return a && (a.kind === "java" || a.kind === "offline"); }) : []; } catch (e) { return []; } }
	function save(l) { put(KEY, JSON.stringify(l)); }
	function active() { var id = get(ACTIVE), l = list(); for (var i = 0; i < l.length; i++) if (l[i].id === id) return l[i]; return null; }
	function waitFetch() {
		return new Promise(function (res) {
			var n = 0;
			(function t() { if (typeof window.__wispcraftFetch === "function") res(window.__wispcraftFetch); else if (++n > 600) res(window.fetch.bind(window)); else setTimeout(t, 100); })();
		});
	}
	async function req(url, opt) { var f = await waitFetch(); return f(url, opt); }
	function form(o) { return Object.keys(o).map(function (k) { return encodeURIComponent(k) + "=" + encodeURIComponent(o[k]); }).join("&"); }
	async function postForm(url, o) {
		var r = await req(url, { method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" }, body: form(o) });
		return r.json();
	}
	async function postJson(url, o, extra) {
		var h = { "Content-Type": "application/json", Accept: "application/json" };
		if (extra) for (var k in extra) h[k] = extra[k];
		var r = await req(url, { method: "POST", headers: h, body: JSON.stringify(o) });
		var t = await r.text();
		var j = null; try { j = JSON.parse(t); } catch (e) { }
		return { status: r.status, json: j };
	}
	var XERR = { 2148916233: "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com to make one.", 2148916235: "Xbox Live isn't available in this account's country.", 2148916238: "This is a child account: an adult has to add it to a Microsoft family first." };
	async function xbl(msAccess, rp) {
		var u = await postJson("https://user.auth.xboxlive.com/user/authenticate", { Properties: { AuthMethod: "RPS", SiteName: "user.auth.xboxlive.com", RpsTicket: "t=" + msAccess }, RelyingParty: "http://auth.xboxlive.com", TokenType: "JWT" }, { "x-xbl-contract-version": "1" });
		if (!u.json || !u.json.Token) throw new Error("Xbox Live didn't accept the sign-in (" + u.status + ")");
		var x = await postJson("https://xsts.auth.xboxlive.com/xsts/authorize", { Properties: { SandboxId: "RETAIL", UserTokens: [u.json.Token] }, RelyingParty: rp, TokenType: "JWT" }, { "x-xbl-contract-version": "1" });
		if (x.json && x.json.XErr) throw new Error(XERR[x.json.XErr] || ("Xbox error " + x.json.XErr));
		if (!x.json || !x.json.Token) throw new Error("Xbox Live didn't give a token (" + x.status + ")");
		var c = (x.json.DisplayClaims && x.json.DisplayClaims.xui && x.json.DisplayClaims.xui[0]) || {};
		return { token: x.json.Token, uhs: c.uhs, gtg: c.gtg, xid: c.xid };
	}
	async function refreshMs(acct) {
		var t = await postForm("https://login.live.com/oauth20_token.srf", { client_id: TITLES[acct.kind], grant_type: "refresh_token", refresh_token: acct.refresh, scope: SCOPE });
		if (!t.access_token) throw new Error("Microsoft sign-in ended. Sign in again.");
		return t;
	}
	// Java: Microsoft -> Xbox -> Minecraft token and profile
	async function javaFromMs(msAccess) {
		var x = await xbl(msAccess, "rp://api.minecraftservices.com/");
		var m = await postJson("https://api.minecraftservices.com/authentication/login_with_xbox", { identityToken: "XBL3.0 x=" + x.uhs + ";" + x.token });
		if (!m.json || !m.json.access_token) throw new Error("Minecraft didn't accept the Xbox sign-in (" + m.status + ")");
		var pr = await req("https://api.minecraftservices.com/minecraft/profile", { headers: { Authorization: "Bearer " + m.json.access_token } });
		var p = null; try { p = await pr.json(); } catch (e) { }
		if (!p || !p.id || !p.name) throw new Error("This Microsoft account doesn't own Minecraft: Java Edition.");
		return { token: m.json.access_token, expires: Date.now() + (m.json.expires_in || 86400) * 1000, id: p.id, name: p.name };
	}
	var session = { token: "", expires: 0, user: null };
	function applyJava(j) {
		session.token = j.token; session.expires = j.expires; session.user = { id: j.id, name: j.name };
		if (typeof window.__wispcraftSetAuth === "function") window.__wispcraftSetAuth(j.token, session.user);
		else setTimeout(function () { applyJava(j); }, 200);
	}
	function clearJava() {
		session.token = ""; session.user = null;
		if (typeof window.__wispcraftSetAuth === "function") window.__wispcraftSetAuth("", null);
	}
	async function renew(acct) {
		// new access and refresh token each time, so the saved sign-in never gets old
		var t = await refreshMs(acct);
		var l = list();
		for (var i = 0; i < l.length; i++) if (l[i].id === acct.id) { if (t.refresh_token) l[i].refresh = t.refresh_token; l[i].renewed = Date.now(); }
		save(l);
		var j = await javaFromMs(t.access_token); applyJava(j); return j.name;
	}
	var state = { s: "idle", code: "", url: "", msg: "", name: "" };
	var gen = 0;
	window.__eaglercraftOnlineAcctStart = function (kind) {
		kind = "java";
		var my = ++gen;
		state = { s: "busy", code: "", url: "", msg: "Getting a code from Microsoft...", name: "" };
		(async function () {
			try {
				var d = await postForm("https://login.live.com/oauth20_connect.srf", { client_id: TITLES[kind], scope: SCOPE, response_type: "device_code" });
				if (!d.user_code || !d.device_code) throw new Error("Microsoft didn't give a code. Try again.");
				if (my !== gen) return;
				state = { s: "wait", code: d.user_code, url: d.verification_uri || "https://www.microsoft.com/link", msg: "", name: "" };
				var until = Date.now() + (d.expires_in || 900) * 1000, every = Math.max(2, d.interval || 5) * 1000, tok = null;
				while (!tok && Date.now() < until) {
					await new Promise(function (r) { setTimeout(r, every); });
					if (my !== gen) return;
					var t = await postForm("https://login.live.com/oauth20_token.srf", { client_id: TITLES[kind], grant_type: "urn:ietf:params:oauth:grant-type:device_code", device_code: d.device_code });
					if (t.access_token) tok = t;
					else if (t.error && t.error !== "authorization_pending" && t.error !== "slow_down") throw new Error(t.error === "expired_token" ? "The code ran out. Try again." : (t.error_description || t.error));
				}
				if (!tok) throw new Error("The code ran out. Try again.");
				state = { s: "busy", code: "", url: "", msg: "Signing in to Minecraft...", name: "" };
				var info = await javaFromMs(tok.access_token);
				var id = "java:" + info.id;
				var l = list().filter(function (a) { return a.id !== id; });
				l.push({ id: id, kind: kind, name: info.name, uuid: info.id || "", refresh: tok.refresh_token || "", added: Date.now(), renewed: Date.now() });
				save(l); put(ACTIVE, id);
				applyJava(info);
				rev++;
				if (my === gen) state = { s: "done", code: "", url: "", msg: "", name: info.name };
				try { window.dispatchEvent(new CustomEvent("eaglercraftonline-account", { detail: { id: id } })); } catch (e) { }
			} catch (e) {
				if (my === gen) state = { s: "error", code: "", url: "", msg: String(e && e.message || e), name: "" };
			}
		})();
		return "ok";
	};
	window.__eaglercraftOnlineAcctCancel = function () { gen++; state = { s: "idle", code: "", url: "", msg: "", name: "" }; return "ok"; };
	window.__eaglercraftOnlineAcctState = function () { return [state.s, state.code, state.url, state.msg, state.name].join("\t"); };
	window.__eaglercraftOnlineAcctList = function () {
		var a = active();
		return list().map(function (x) { return [x.id, x.kind, x.name, a && a.id === x.id ? "1" : "0"].join("\t"); }).join("\n");
	};
	/* Launcher link: when the game runs inside the Eaglercraft Online launcher (same site, in its game window), the
	   launcher decides the account. It answers "eo:account:get" with the account and, for Java, a short-lived
	   Minecraft session (never the Microsoft refresh token) plus the skin. Messages are only accepted from the
	   parent window on this same origin. */
	var launcher = null, rev = 1, skinB64 = "", skinSlim = false, skinFor = "";
	var inLauncher = false;
	try { inLauncher = window.parent !== window && window.parent.location.origin === location.origin; } catch (e) { inLauncher = false; }
	function askLauncher() { try { window.parent.postMessage({ type: "eo:account:get" }, location.origin); } catch (e) { } }
	if (inLauncher) {
		window.addEventListener("message", function (e) {
			if (e.source !== window.parent || e.origin !== location.origin || !e.data || e.data.type !== "eo:account") return;
			var d = e.data, a = d.account || null;
			window.__eaglercraftOnlineSaid = { cape: d.cape, crown: d.crown, hat: d.hat, hats: d.hats, capes: d.capes, edit: d.edit }; // chromium-look.js comes later in this page, it may have missed it
			launcher = a && a.kind ? { kind: String(a.kind), name: String(a.name || ""), uuid: String(a.uuid || "") } : { kind: "default", name: "", uuid: "" };
			if (launcher.kind === "default" && launcher.name) launcher.kind = "profile"; // the launcher's own profile: its name and Wardrobe skin
			if (launcher.kind === "java" && d.token) applyJava({ token: String(d.token), expires: +d.expires || Date.now() + 3600000, id: launcher.uuid, name: launcher.name });
			else clearJava();
			skinB64 = typeof d.skin === "string" ? d.skin.replace(/^data:image\/png;base64,/, "") : "";
			skinSlim = d.model === "slim"; skinFor = launcher.name;
			rev++;
		});
		(function again(n) { if (launcher) return; askLauncher(); setTimeout(again, Math.min(5000, 400 * n), n + 1); })(1); // until there is an answer
		setInterval(function () { if (launcher && launcher.kind === "java" && session.expires && session.expires - Date.now() < 3600000) askLauncher(); }, 600000);
	}
	window.__eaglercraftOnlineInLauncher = function () { return inLauncher ? "1" : ""; };
	window.__eaglercraftOnlineOpenAccounts = function () { try { window.parent.postMessage({ type: "eo:accounts:open" }, location.origin); return "ok"; } catch (e) { return ""; } };
	window.__eaglercraftOnlineAcctRev = function () { return String(rev); };
	window.__eaglercraftOnlineAcctActive = function () {
		if (inLauncher) return launcher ? launcher.kind + "\t" + launcher.name : "default\t";
		var a = active(); return a ? a.kind + "\t" + a.name : "default\t";
	};
	/* The Java account's own skin ("slim|<base64 png>"); the game wears it and it can't be changed while that account is in use. */
	window.__eaglercraftOnlineAcctSkin = function () {
		var k = inLauncher ? launcher : active();
		if (inLauncher) return k && skinB64 ? (skinSlim ? "slim|" : "classic|") + skinB64 : "";
		if (!k || k.kind !== "java") return "";
		if (skinFor === k.name) return skinB64 ? (skinSlim ? "slim|" : "classic|") + skinB64 : "";
		if (!k.uuid || skinFor === "loading:" + k.name) return "";
		skinFor = "loading:" + k.name;
		(async function () {
			try {
				var f = await waitFetch();
				var pr = await (await f("https://sessionserver.mojang.com/session/minecraft/profile/" + k.uuid.replace(/-/g, ""))).json();
				var tex = JSON.parse(atob(pr.properties[0].value)).textures.SKIN;
				var buf = new Uint8Array(await (await f(tex.url.replace(/^http:/, "https:"))).arrayBuffer());
				var str = ""; for (var i = 0; i < buf.length; i++) str += String.fromCharCode(buf[i]);
				skinB64 = btoa(str); skinSlim = !!(tex.metadata && tex.metadata.model === "slim"); skinFor = k.name; rev++;
			} catch (e) { skinFor = ""; console.warn("[Eaglercraft Online] skin", e); }
		})();
		return "";
	};
	window.__eaglercraftOnlineAcctOffline = function (name) {
		name = String(name || "").replace(/[^A-Za-z0-9_]/g, "").slice(0, 16);
		if (name.length < 3) return "bad";
		var id = "offline:" + name.toLowerCase();
		var l = list().filter(function (a) { return a.id !== id; });
		l.push({ id: id, kind: "offline", name: name, added: Date.now() });
		save(l); put(ACTIVE, id); clearJava(); rev++;
		return "ok";
	};
	window.__eaglercraftOnlineAcctUse = function (id) {
		rev++;
		if (!id || id === "default") { put(ACTIVE, null); clearJava(); return "ok"; }
		var l = list(), a = null;
		for (var i = 0; i < l.length; i++) if (l[i].id === id) a = l[i];
		if (!a) return "missing";
		put(ACTIVE, id);
		if (a.kind === "offline") { clearJava(); return "ok"; }
		clearJava();
		renew(a).catch(function (e) { console.warn("[Eaglercraft Online] account", e); });
		return "ok";
	};
	window.__eaglercraftOnlineGetKV = function (k) { return get("eaglercraftonline.kv." + k) || ""; };
	window.__eaglercraftOnlineSetKV = function (kv) { var i = String(kv).indexOf("\t"); if (i > 0) put("eaglercraftonline.kv." + kv.slice(0, i), kv.slice(i + 1)); return "ok"; };
	window.__eaglercraftOnlineCopy = function (t) { try { navigator.clipboard.writeText(t); return "ok"; } catch (e) { return "no"; } };
	/** The signed-in Java account's id and name, as servers know them. */
	window.__eaglercraftOnlineAcctUser = function () { return session.user && session.user.id ? session.user.id.replace(/-/g, "") + "\t" + session.user.name : ""; };
	window.__eaglercraftOnlineAcctSession = function () { return session.user ? session.user.name : ""; };
	/** Can the player join servers that check Microsoft accounts? */
	window.__eoJavaReady = function () {
		if (!session.user) return false;
		if (!session.expires || session.expires >= Date.now()) return true;
		var a = active();
		return !inLauncher && !!(a && a.refresh);
	};
	/* A server that checks accounts: tells Minecraft's session server "I am joining this one". The token never leaves this
	   file except to Mojang. answer: null while waiting, "" when done, else signin, privileges, banned or unavailable. */
	window.__eoJoinStart = function (serverId) {
		var a = { answer: null };
		(async function () {
			if (!session.user) return "signin";
			if (session.expires && session.expires < Date.now()) {
				var acct = active();
				if (inLauncher || !acct || !acct.refresh) return "signin";
				await renew(acct);
			}
			var r = await postJson("https://sessionserver.mojang.com/session/minecraft/join", { accessToken: session.token, selectedProfile: session.user.id.replace(/-/g, ""), serverId: String(serverId) });
			if (r.status >= 200 && r.status < 300) return "";
			var why = r.json && (r.json.error || r.json.errorMessage) || "";
			if (why === "InsufficientPrivilegesException") return "privileges";
			if (why === "UserBannedException" || why === "ForcedUsernameChangeException") return "banned";
			return r.status === 401 || r.status === 403 ? "signin" : "unavailable";
		})().then(function (x) { a.answer = x; }, function (e) { console.warn("[Eaglercraft Online] session check", String(e && e.message || e)); a.answer = "unavailable"; });
		setTimeout(function () { if (a.answer === null) a.answer = "unavailable"; }, 25000);
		return a;
	};
	// sign back in on every start (no sign-out button, same as EaglerRock)
	var a0 = inLauncher ? null : active();
	if (a0 && a0.kind !== "offline" && a0.refresh) renew(a0).catch(function (e) { console.warn("[Eaglercraft Online] account", e); });
	setInterval(function () { if (inLauncher) return; var a = active(); if (a && a.kind === "java" && a.refresh && session.expires && session.expires - Date.now() < 3600000) renew(a).catch(function () { }); }, 600000);
})();


/* Eaglercraft Online Realms: host a world for players on any version (and real Minecraft Java) through the
   region's Realms hub, and list public realms. Realms never carry a world name, only a code. */
(function () {
	"use strict";
	var HOST_PORT = 25566, JOIN_PORT = 25565;
	var API = (location.protocol === "https:" && /(^|\.)(eaglercraft\.online|eaglercraftonline\.com|chromiumclient\.com)$/.test(location.hostname)) ? "" : "https://eaglercraft.online";
	// One Realms server for every region, so everyone sees the same realms and codes
	var REALMS_DOMAIN = "eaglerhost.xyz", REALMS_HUB = "hub.eaglerhost.xyz";
	function b64(u8) { var s = ""; for (var i = 0; i < u8.length; i += 8192) s += String.fromCharCode.apply(null, u8.subarray(i, i + 8192)); return btoa(s); }
	function unb64(s) { var b = atob(s), u = new Uint8Array(b.length); for (var i = 0; i < b.length; i++) u[i] = b.charCodeAt(i); return u; }
	function frame(type, stream, data) {
		data = data || new Uint8Array(0);
		var f = new Uint8Array(9 + data.length), dv = new DataView(f.buffer);
		f[0] = type; dv.setUint32(1, stream >>> 0); dv.setUint32(5, data.length); f.set(data, 9);
		return f;
	}
	function openDirect() {
		return new Promise(function (resolve) {
			var ws, t;
			try { ws = new WebSocket("wss://" + REALMS_HUB + "/realm"); } catch (e) { return resolve(null); }
			ws.binaryType = "arraybuffer";
			t = setTimeout(function () { try { ws.close(); } catch (e) { } resolve(null); }, 5000);
			ws.onopen = function () { clearTimeout(t); resolve(ws); };
			ws.onerror = function () { clearTimeout(t); resolve(null); };
		});
	}
	var host = null; // { writer, events: [], code }
	window.__eaglercraftOnlineRealmHost = function (arg) {
		if (host) return "busy";
		var p = String(arg).split("|"); // public|proto|version|mode|max|secure
		var h = { writer: null, events: [], code: "", closed: false };
		host = h;
		(async function () {
			try {
				var hello = new TextEncoder().encode(JSON.stringify({ public: p[0] === "1", proto: +p[1], version: p[2], mode: p[3], max: +p[4] || 8, secure: p[5] === "1" }));
				// Direct WebSocket to the Realms server first (lowest ping), the region's Wisp connection as fallback
				var reader = null, ws = await openDirect();
				if (ws) {
					h.ws = ws;
					h.writer = { write: function (f) { if (ws.readyState === 1) ws.send(f); return Promise.resolve(); }, close: function () { try { ws.close(); } catch (e) { } } };
					var q = [], wake = null, ended = false;
					ws.onmessage = function (e) { q.push(new Uint8Array(e.data)); if (wake) { wake(); wake = null; } };
					ws.onclose = ws.onerror = function () { ended = true; if (wake) { wake(); wake = null; } };
					reader = { read: async function () { while (!q.length && !ended) await new Promise(function (r) { wake = r; }); return q.length ? { done: false, value: q.shift() } : { done: true }; } };
				} else {
					var conn = await window.__eoTcp(REALMS_HUB + ":" + HOST_PORT);
					h.hangUp = conn.hangUp;
					h.writer = conn.write.getWriter();
					reader = conn.read.getReader();
				}
				await h.writer.write(frame(1, 0, hello));
				var acc = new Uint8Array(0);
				for (;;) {
					var r = await reader.read();
					if (r.done || h.closed) break;
					var chunk = r.value instanceof Uint8Array ? r.value : new Uint8Array(r.value);
					var n = new Uint8Array(acc.length + chunk.length); n.set(acc); n.set(chunk, acc.length); acc = n;
					while (acc.length >= 9) {
						var dv = new DataView(acc.buffer, acc.byteOffset, acc.length);
						var type = acc[0], stream = dv.getUint32(1), len = dv.getUint32(5);
						if (acc.length < 9 + len) break;
						var data = acc.slice(9, 9 + len); acc = acc.slice(9 + len);
						if (type === 5) { try { h.code = JSON.parse(new TextDecoder().decode(data)).code; h.events.push("code\t" + h.code); } catch (e) { } }
						else if (type === 2) h.events.push("open\t" + stream);
						else if (type === 3) h.events.push("data\t" + stream + "\t" + b64(data));
						else if (type === 4) h.events.push("close\t" + stream);
					}
				}
				if (!h.closed) h.events.push("error\tThe Realms hub closed the connection.");
			} catch (e) {
				h.events.push("error\t" + String(e && e.message || e));
			}
		})();
		return "ok";
	};
	window.__eaglercraftOnlineRealmPoll = function () {
		if (!host) return "";
		// the upload to the hub is behind: hold the server's packets (8 MB) until it has caught up (2 MB)
		var up = host.ws ? host.ws.bufferedAmount : 0;
		if (!host.held && up > 8388608) { host.held = true; host.events.push("pause"); }
		else if (host.held && up < 2097152) { host.held = false; host.events.push("resume"); }
		var out = host.events.splice(0, 64);
		return out.join("\n");
	};
	function send(f) { if (host && host.writer && !host.closed) host.writer.write(f).catch(function () { }); }
	/* Called by the game for each chunk from the integrated server: peer is "realm" + 11 digits, data an ArrayBuffer.
	   Nothing in it means the server closed that player's connection. */
	window.__eaglercraftOnlineRealmOut = function (peer, data) {
		var id = parseInt(String(peer).slice(5), 10);
		if (!host || !(id >= 0)) return;
		var u = new Uint8Array(data);
		if (u.length) send(frame(3, id, u)); else { send(frame(4, id)); host.events.push("gone\t" + id); }
	};
	window.__eaglercraftOnlineRealmSend = function (arg) { var i = arg.indexOf("\t"); send(frame(3, +arg.slice(0, i), unb64(arg.slice(i + 1)))); return ""; };
	window.__eaglercraftOnlineRealmCloseStream = function (id) { send(frame(4, +id)); return ""; };
	window.__eaglercraftOnlineRealmInfo = function (arg) { var p = String(arg).split("|"), info = { players: +p[0] || 0 }; if (p[1]) info.icon = p[1]; send(frame(6, 0, new TextEncoder().encode(JSON.stringify(info)))); return ""; };
	window.__eaglercraftOnlineRealmStop = function () { var h = host; host = null; if (h) { h.closed = true; setTimeout(function () { try { h.hangUp ? h.hangUp() : h.writer && h.writer.close(); } catch (e) { } }, 300); } return ""; };
	window.__eaglercraftOnlineRealmAddr = function (code) {
		code = String(code || "").toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 8);
		return code ? code.toLowerCase() + "." + REALMS_DOMAIN + (JOIN_PORT === 25565 ? "" : ":" + JOIN_PORT) : "";
	};
	/* The realm's picture: the middle of the game, 32x32 RGB in base64. Taken from the page right after a frame is drawn,
	   because reading the picture back inside the game can stop its render loop. Ask until it isn't empty. */
	var shot = { text: "", busy: false };
	window.__eaglercraftOnlineRealmShot = function (arg) {
		if (arg === "reset") { shot.text = ""; return ""; }
		if (shot.text || shot.busy) return shot.text;
		shot.busy = true;
		requestAnimationFrame(function () {
			shot.busy = false;
			try {
				var all = document.querySelectorAll("canvas"), c = null;
				for (var i = 0; i < all.length; i++) if (!c || all[i].width * all[i].height > c.width * c.height) c = all[i];
				if (!c) return;
				var t = document.createElement("canvas"); t.width = t.height = 32;
				var x = t.getContext("2d", { willReadFrequently: true }), side = Math.min(c.width, c.height) * 0.6;
				x.imageSmoothingQuality = "high";
				x.drawImage(c, (c.width - side) / 2, (c.height - side) / 2, side, side, 0, 0, 32, 32);
				var d = x.getImageData(0, 0, 32, 32).data, out = new Uint8Array(3072), lit = 0;
				for (var p = 0, o = 0; p < d.length; p += 4) {
					out[o++] = d[p]; out[o++] = d[p + 1]; out[o++] = d[p + 2];
					if (d[p] + d[p + 1] + d[p + 2] > 12) lit++;
				}
				if (lit > 60) shot.text = b64(out);
			} catch (e) { }
		});
		return "";
	};
	var list = { at: 0, text: "", loading: false };
	window.__eaglercraftOnlineRealmRefresh = function () { list.at = 0; return ""; };
	window.__eaglercraftOnlineRealmList = function () {
		if (!list.loading && Date.now() - list.at > 15000) {
			list.loading = true;
			fetch(API + "/api/realms", { credentials: "omit", cache: "no-store" }).then(function (r) { return r.json(); }).then(function (d) {
				list.text = (d && d.realms || []).map(function (r) { return [r.code, r.version, r.mode, r.players, r.max, r.secure ? 1 : 0, /^[A-Za-z0-9+\/=]{100,4200}$/.test(r.icon || "") ? r.icon : ""].join("\t"); }).join("\n");
				list.at = Date.now(); list.loading = false;
			}, function () { list.at = Date.now(); list.loading = false; });
		}
		return list.text;
	};
})();


/* Chromium tag: the logo next to the names of people who play on Chromium Client, in the tab list, in chat and over
   heads. Same system as 26.2 Premade Fabric (Chromium Social): the account server's /api/inbox answers who else is on
   the server you are on ("here"). Needs a signed-in launcher account; people who hide their status or server are left
   out by the server. A private realm's code is never sent: only a short number made from it, enough to match players. */
(function () {
	"use strict";
	if (window.__eaglercraftOnlineTag) return;
	var API = (location.protocol === "https:" && /(^|\.)(eaglercraft\.online|eaglercraftonline\.com|chromiumclient\.com)$/.test(location.hostname)) ? "" : "https://eaglercraft.online";
	var EVERY = 30000, RETRY = 5000;
	var S = { key: null, out: "", at: 0, wait: 0, busy: false, told: false };
	function token() { try { var a = JSON.parse(localStorage.getItem("chromium.account.v1") || "null"); return a && a.token && a.user ? String(a.token) : ""; } catch (e) { return ""; } }
	/* The player's own logo is always there (this is our client), so its color is kept on this device: the last one the server gave. */
	var MINE = "chromium.tag.v1";
	function user() { try { var u = JSON.parse(localStorage.getItem("chromium.account.v1") || "null").user; return String(u && u.username || u || "").toLowerCase(); } catch (e) { return ""; } }
	function keepMine(here, name) {
		name = String(name || "").toLowerCase();
		for (var i = 0; i < here.length; i++) {
			if (name && here[i].mc === name) { try { localStorage.setItem(MINE, JSON.stringify({ name: name, user: user(), icon: kind(here[i]) })); } catch (e) { } }
		}
	}
	function kind(h) { return h.icon === "owner" || h.icon === "media" ? h.icon : "player"; }
	/* arg: my name in the game. Returns my kind: owner, media or player. */
	window.__eaglercraftOnlineTagMine = function (name) {
		try {
			var m = JSON.parse(localStorage.getItem(MINE) || "null"), u = user();
			if (m && (m.name === String(name).toLowerCase() || u && m.user === u)) return kind(m);
		} catch (e) { }
		return "player";
	};
	function serverKey(addr) {
		var a = String(addr || "").trim().toLowerCase();
		if (!a || /^shared:/.test(a)) return "";
		return a.replace(/^java:\/\//, "").replace(/\/+$/, "").replace(/:25565$/, "").slice(0, 64);
	}
	// any spelling counts (port, dot at the end, ws://...): a private code must never slip through
	function realmCode(key) { var m = /(?:^|[\/@.])([a-z0-9_-]+)\.eaglerhost\.xyz(?![a-z0-9-])/.exec(key); return m ? m[1] : ""; }
	// 5 bits of FNV-1a: there are only 900 word codes, so about 28 of them share each number
	function hidden(code) { var h = 2166136261; for (var i = 0; i < code.length; i++) { h ^= code.charCodeAt(i); h = Math.imul(h, 16777619); } h ^= h >>> 12; h ^= h >>> 24; return "Realm #" + ((h & 31) + 1); }
	function publicName(key) {
		var code = realmCode(key);
		if (!code) return Promise.resolve(key);
		return fetch(API + "/api/realms", { credentials: "omit", cache: "no-store" }).then(function (r) { return r.json(); }).then(function (d) {
			var open = (d && d.realms || []).some(function (r) { return String(r.code || "").toLowerCase() === code; });
			return open ? code + ".eaglerhost.xyz" : hidden(code);
		}, function () { return hidden(code); });
	}
	function post(tok, server, name) {
		var b = { presence: { state: "playing", live: true, server: server || null, instance: null } };
		if (server) b.here = 1;
		if (/^[A-Za-z0-9_]{3,16}$/.test(name)) b.mcName = name;
		return fetch(API + "/api/inbox", { method: "POST", credentials: "omit", cache: "no-store", headers: { "Content-Type": "application/json", Authorization: "Bearer " + tok }, body: JSON.stringify(b) }).then(function (r) { return r.json(); });
	}
	/* Is this player on the same server on Chromium Client? (chromium-look.js) */
	window.__eaglercraftOnlineHere = function (name) { return ("\n" + S.out + "\n" + seen.out).indexOf("\n" + name + ":") >= 0; };
	/* arg: "<server address or empty>\t<name in game>". Returns "name:kind" lines (kind: owner, media, player). */
	window.__eaglercraftOnlineTag = function (arg) {
		var p = String(arg).split("\t"), key = serverKey(p[0]), name = p[1] || "", now = Date.now(), tok = token();
		if (key !== S.key) { S.key = key; S.out = ""; S.at = 0; S.wait = 0; S.in = S.srv = ""; }
		// the voice chat (chromium-room.js) may go in as soon as the account server knows that I am here
		if (window.__chromiumRoom) window.__chromiumRoom.here(key, name, S.srv, tok ? !!key && S.in === key : null);
		if (!tok) { S.out = ""; return ""; }
		if (!key) {
			// left the server: say so once, so the tag doesn't stay behind for others
			if (S.told && !S.busy) { S.told = false; post(tok, "", name).catch(function () { }); }
			return "";
		}
		if (S.busy || now - S.at < S.wait) return S.out;
		S.busy = true; S.at = now; S.wait = EVERY;
		publicName(key).then(function (srv) {
			return post(tok, srv, name).then(function (d) { if (d && d.ok && S.key === key) { S.in = key; S.srv = srv; } return d; });
		}).then(function (d) {
			S.busy = false; S.told = true;
			if (S.key !== key) return;
			if (!d || !d.ok) { S.out = ""; return; }
			var here = (d.here || []).filter(function (h) { return h && /^[a-z0-9_]{3,16}$/.test(h.mc); });
			keepMine(here, name);
			S.out = here.map(function (h) { return h.mc + ":" + kind(h); }).join("\n");
		}, function () { S.busy = false; if (S.key === key) S.wait = RETRY; });
		return S.out;
	};
	/* Premade Fabric draws the tag with Chromium Social, which posts to /api/inbox by itself. Two things it can't know are
	   put right on the way out: a private realm's code is swapped for its hidden number, and a host counts as being on
	   their own realm. The answer is kept so the chat tag can use it too. */
	var seen = { key: null, out: "", addr: "" };
	window.__eaglercraftOnlineTagSeen = function (arg) {
		var p = String(arg).split("\t"), key = serverKey(p[0]);
		seen.addr = p[0];
		if (key !== seen.key) { seen.key = key; seen.out = ""; }
		return key ? seen.out : "";
	};
	var realFetch = window.fetch;
	window.fetch = function (input, init) {
		var self = this, args = arguments;
		try {
			var url = typeof input === "string" ? input : input && input.url || "";
			if (/\/api\/inbox(\?|$)/.test(url) && init && typeof init.body === "string") {
				var body = JSON.parse(init.body), pr = body.presence, key = serverKey(pr && pr.server || seen.addr);
				if (pr && pr.state === "playing" && realmCode(key)) {
					return publicName(key).then(function (srv) {
						pr.server = srv; body.here = 1;
						var copy = {}; for (var k in init) copy[k] = init[k];
						copy.body = JSON.stringify(body);
						return watch(realFetch.call(self, input, copy), key);
					});
				}
				return watch(realFetch.apply(self, args), key);
			}
		} catch (e) { }
		return realFetch.apply(self, args);
	};
	function watch(p, key) {
		return p.then(function (r) {
			try {
				r.clone().json().then(function (d) {
					if (!d || !d.ok || !d.here || seen.key !== key) return;
					seen.out = d.here.filter(function (h) { return h && /^[a-z0-9_]{3,16}$/.test(h.mc); })
						.map(function (h) { return h.mc + ":" + (h.icon === "owner" || h.icon === "media" ? h.icon : "player"); }).join("\n");
				}, function () { });
			} catch (e) { }
			return r;
		});
	}
})();

/* Client mods: what is on, where it is and how it is set, one line per mod. The same place for every version on this site. */
window.__eaglercraftOnlineMods = function (s) {
	try { if (s) localStorage.setItem("eaglercraftOnline.mods.v1", s); else return localStorage.getItem("eaglercraftOnline.mods.v1") || ""; } catch (e) { }
	return "";
};
window.__eaglercraftOnlineClock = function (form) {
	var d = new Date(), h = d.getHours(), m = ("0" + d.getMinutes()).slice(-2);
	return form === "24" ? ("0" + h).slice(-2) + ":" + m : (h % 12 || 12) + ":" + m + (h < 12 ? " AM" : " PM");
};
