/* For tests: stands in for the voice team's chromium-room.js. Has to be in the page before it (page.add_init_script), then theirs stays out.
   __roomStub.said: what you told the others. __roomStub.show(name, emote, ms): somebody else does an emote, "": stops. */
(function () {
	var people = {}, tick = 1, stub = window.__roomStub = {
		said: [], refreshed: 0,
		show: function (name, emote, ms) { if (emote) people[name.toLowerCase()] = { e: emote, at: Date.now() - (ms || 0) }; else delete people[name.toLowerCase()]; tick++; }
	};
	Object.defineProperty(window, "__chromiumRoom", { value: { here: function () {}, emote: function (id) { stub.said.push(id); }, refresh: function () { stub.refreshed++; } } });
	Object.defineProperty(window, "__chromiumRoomTick", { value: function () { return tick; } });
	Object.defineProperty(window, "__chromiumRoomEmotes", { value: function () { var now = Date.now(); return Object.keys(people).map(function (n) { return n + "\t" + people[n].e + "\t" + (now - people[n].at); }).join("\n"); } });
})();
