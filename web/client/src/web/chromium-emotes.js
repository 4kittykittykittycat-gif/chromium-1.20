/* Emotes, the page's side. Which ones are yours says the account server (/api/emotes). Nothing of it is kept in this browser, and changing
   this page only changes what you see yourself: the room asks the account server too before it tells anybody else. */
(function () {
	"use strict";
	if (window.__chromiumEmotes) return;
	var T = window.__eoTesting && window.__chromiumEmotesTest || {}; // our own tests say where their server is
	var API = T.api || (location.protocol === "https:" && /(^|\.)(eaglercraft\.online|eaglercraftonline\.com|chromiumclient\.com)$/.test(location.hostname) ? "" : "https://eaglercraft.online");
	var S = { tok: null }, old = false;
	function token() { try { var a = JSON.parse(localStorage.getItem("chromium.account.v1") || "null"); return a && a.token && a.user ? String(a.token) : ""; } catch (e) { return ""; } }
	function ask() {
		var tok = token(), now = Date.now();
		if (tok !== S.tok) S = { tok: tok, out: "", mine: null, at: 0, wait: 0, busy: false }; // somebody else is signed in
		if (S.busy || now - S.at < (old ? Math.min(3000, S.wait) : S.wait)) return;
		var s = S;
		s.busy = true; s.at = now; s.wait = 45000; old = false;
		fetch(API + "/api/emotes", { credentials: "omit", cache: "no-store", headers: tok ? { Authorization: "Bearer " + tok } : {} }).then(function (r) { return r.json(); }).then(function (d) {
			s.busy = false;
			if (!d || !d.ok || !d.emotes) { s.wait = 10000; return; }
			var l = d.emotes.filter(function (e) { return e && /^[a-z0-9_-]{1,32}$/.test(e.id); }), mine = l.filter(function (e) { return e.owned; }).map(function (e) { return e.id; }).sort().join(",");
			s.out = l.map(function (e) { return e.id + "\t" + (e.owned ? 1 : 0) + "\t" + (e.price > 0 ? Math.floor(e.price) : ""); }).join("\n");
			// bought while playing: the room has to hear about it from the account server
			if (s === S && s.mine !== null && s.mine !== mine) try { window.__chromiumRoom.refresh(); } catch (e) { }
			s.mine = mine;
		}).catch(function () { s.busy = false; s.wait = 10000; });
	}
	/* arg "1": somebody is looking at them. A line for every emote: its id, 1 if it's yours, what it costs ("": not for sale). */
	window.__chromiumEmotes = function (arg) { if (arg) ask(); return S.out || ""; };
	/* You do this one now, "": you stopped. */
	window.__chromiumEmotePlay = function (id) { try { window.__chromiumRoom.emote(String(id || "")); } catch (e) { } return ""; };
	// back from the launcher's Shop or from another window: look again soon
	window.addEventListener("focus", function () { old = true; });
	document.addEventListener("visibilitychange", function () { if (!document.hidden) old = true; });
	setTimeout(function () { if (token()) ask(); }, 4000);
})();
