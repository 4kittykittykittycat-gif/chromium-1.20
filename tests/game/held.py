"""Nothing stays pressed: every held key and button ends with its release, also when the release comes late, out of order or not at all.
And what is really held stays held."""
import random, sys, time

from long import ask

P = sys.modules["__main__"]

MOVES = {"w": "key.forward", "a": "key.left", "s": "key.back", "d": "key.right", "Space": "key.jump", "ShiftLeft": "key.sneak", "ControlLeft": "key.sprint"}
CODE = {"w": "KeyW", "a": "KeyA", "s": "KeyS", "d": "KeyD", "j": "KeyJ"}
BUTTONS = {"left": "key.attack", "right": "key.use", "middle": "key.pickItem"}

# What a page can do to the game's events. "eat" keeps the real event from the game: the browser never told.
HELPERS = """(() => { let eat = new Set();
  for (const n of ['keyup', 'mouseup']) window.addEventListener(n, e => { const k = e.code || 'button' + e.button;
      if (eat.has(k)) { eat.delete(k); e.stopImmediatePropagation(); } }, true);
  const key = (type, code, repeat, name) => window.dispatchEvent(new KeyboardEvent(type, { code, key: name || (code.startsWith('Key') ? code[3].toLowerCase() : code === 'Space' ? ' ' : code.replace(/Left|Right/, '')), repeat: !!repeat, bubbles: true, cancelable: true }));
  const see = v => { Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => v }); Object.defineProperty(document, 'hidden', { configurable: true, get: () => v === 'hidden' }); document.dispatchEvent(new Event('visibilitychange')); };
  window.__held = { eat: k => eat.add(k), key,
    blink: () => { window.dispatchEvent(new Event('blur')); window.dispatchEvent(new Event('focus')); },
    hide: () => { see('hidden'); see('visible'); },
    busy: ms => { const t = performance.now(); while (performance.now() - t < ms); },
    flood: (code, n) => { for (let i = 0; i < n; i++) key('keydown', code, true); } }; })()"""


def down(s):
    # only what is tested here: 1.21.9 has debug actions on the same keys (with F3), and mods have their own on W
    return set(s["down"]) & {*MOVES.values(), *BUTTONS.values()} if "down" in s else None


def t_held(g):
    pg = g.pg
    pg.add_init_script(HELPERS)
    pg.reload()
    g.menu()
    P.new_world(g, "Held keys")
    pg.wait_for_timeout(3000)
    import more
    x, y, z = more.flat(g, 30)
    ask(g, "/difficulty peaceful", "/gamemode survival", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 0")
    import pathlib
    if "Cobblemon" in pathlib.Path("README.md").read_text()[:40]:
        ask(g, "/gamerule doPokemonSpawning false", "/kill @e[type=!player]")  # they push the player
    knows = down(g.state()) is not None
    print("the game tells which keys it holds:", knows, flush=True)
    kb, mouse = pg.keyboard, pg.mouse
    js = lambda what: pg.evaluate("window.__held." + what)

    def name(k):
        return MOVES.get(k) or BUTTONS[k]

    def press(k):
        mouse.down(button=k) if k in BUTTONS else kb.down(k)

    def let_go(k):
        mouse.up(button=k) if k in BUTTONS else kb.up(k)

    def lost(k):
        """Let go, and the browser doesn't tell the game."""
        js("eat('%s')" % ({"left": "button0", "middle": "button1", "right": "button2"}[k] if k in BUTTONS else CODE.get(k, k)))
        let_go(k)

    def holds(want, wait=20):
        """Exactly these are held in the game."""
        if not knows:
            return True, "not told"
        end = time.time() + wait
        while True:
            pg.wait_for_timeout(120)
            now = down(g.state())
            if now == want or time.time() > end:
                return now == want, f"holds {sorted(now)}, wanted {sorted(want)}"

    def still():
        """The player stands on the floor, doesn't jump, walk or crouch."""
        ok, said = holds(set())
        end = time.time() + 15
        while time.time() < end and not g.state()["world"]["onGround"]:  # the last jump ends
            pg.wait_for_timeout(100)
        pg.wait_for_timeout(700)
        a, ys = g.state()["world"], []
        end = time.time() + 1.6
        while time.time() < end:
            b = g.state()["world"]
            ys.append(b["y"])
            pg.wait_for_timeout(40)
        far = abs(a["x"] - b["x"]) + abs(a["z"] - b["z"])
        if knows and b.get("crouching"):
            ok, said = False, said + ", crouches"
        return ok and far < 0.1 and max(ys) - min(ys) < 0.05, f"{said}; moved {far:.2f}, up and down {max(ys) - min(ys):.2f}"

    def walked():
        """How far W carries in a second and a half: a crouching player is three times as slow."""
        a = g.state()["world"]
        kb.down("w"); pg.wait_for_timeout(1500); kb.up("w"); pg.wait_for_timeout(500)
        b = g.state()["world"]
        return abs(a["x"] - b["x"]) + abs(a["z"] - b["z"])

    def fresh():
        """After a case, also a failed one: everything up, back to the middle."""
        for k in [*MOVES, *BUTTONS]:
            press(k); let_go(k)
        s = g.state()
        if s["screen"]:
            g.key("Escape")
            g.screen("", 20)
        ask(g, f"/tp @s {x + 0.5} {y} {z + 0.5} 0 0")  # waits for it: a slow world may bring it in the middle of the next case
        g.until("the middle", lambda s: abs(s["world"]["x"] - x - 0.5) + abs(s["world"]["z"] - z - 0.5) < 0.1 and s["world"]["onGround"], 30)

    def case(what, do, then=still):
        try:
            do()
            ok, said = then()
        except P.Crashed:
            raise
        except Exception as e:
            ok, said = False, f"{type(e).__name__}: {e}"
        P.check("held: " + what, ok, said)
        fresh()

    # 1. every action by itself
    for k in [*MOVES, *BUTTONS]:
        def ordinary():
            press(k)
            pg.wait_for_timeout(500)
            ok, said = holds({name(k)})
            P.check(f"held: {k} is held while it is down", ok, said)
            let_go(k)
        case(f"{k} ends with its release", ordinary)

    # 2. fast, long, together
    def rapid():
        for _ in range(12):
            for k in ("Space", "ShiftLeft", "w", "s"):
                kb.down(k); pg.wait_for_timeout(8); kb.up(k)
    case("fast taps", rapid)

    def long_hold():
        for k in ("w", "ShiftLeft", "Space"):
            press(k)
        end, lost_once = time.time() + 9, []
        while time.time() < end:
            kb.down("Space")  # the same key again: a repeat
            g.move(g.mx + random.choice((-3, 3)), g.my)
            pg.wait_for_timeout(200)
            if knows and not {"key.forward", "key.sneak", "key.jump"} <= down(g.state()):
                lost_once.append(sorted(down(g.state())))
        P.check("held: W, Shift and Space stay held for 9 s with repeats and mouse movement", not lost_once, lost_once[:3])
        for k in ("ShiftLeft", "Space", "w"):
            let_go(k)
    case("a long hold with repeats", long_hold)

    def together():
        for k in ("w", "d", "ControlLeft", "Space", "left"):
            press(k); pg.wait_for_timeout(60)
        pg.wait_for_timeout(300)
        ok, said = holds({"key.forward", "key.right", "key.sprint", "key.jump", "key.attack"})
        P.check("held: five at once", ok, said)
        for k in ("d", "left", "w", "Space", "ControlLeft"):
            let_go(k); pg.wait_for_timeout(60)
    case("a combination, let go in another order", together)

    # 3. a page that is too slow
    for k in ("Space", "ShiftLeft", "w", "left"):
        def lag():
            press(k)
            pg.wait_for_timeout(200)
            pg.evaluate("setTimeout(() => window.__held.busy(2500), 0)")
            let_go(k)
        case(f"{k} let go while the page is stuck", lag)

    def flood(gone, stays):
        def run():
            press(gone); press(stays)
            pg.wait_for_timeout(200)
            js(f"key('keyup', '{gone}')")
            pg.evaluate(f"(() => {{ __held.key('keydown', '{gone}'); __held.key('keyup', '{gone}'); __held.flood('{CODE.get(stays, stays)}', 400); }})()")
            let_go(stays)
            js("eat('%s')" % gone); let_go(gone)
        return run

    def after_flood():
        ok, said = still()
        far = walked()
        if far < 3.4 and far < base * 0.6:
            return False, f"{said}; crouches: W carried only {far:.1f} of {base:.1f} blocks"
        return ok, said
    base = walked()
    fresh()
    case("a release in front of 400 repeats in one slow frame, Shift", flood("ShiftLeft", "w"), after_flood)
    case("a release in front of 400 repeats in one slow frame, Space", flood("Space", "w"))

    # 4. the window is left and is back before the game looks: the release happens elsewhere
    for how, call in (("the focus", "blink()"), ("the tab", "hide()")):
        for k in ("Space", "w", "ShiftLeft", "ControlLeft", "left"):
            def gone():
                press(k)
                pg.wait_for_timeout(300)
                js(call)
                lost(k)
            case(f"{k}, {how} is lost and back within a frame", gone, after_flood if k == "ShiftLeft" else still)

    def again():
        press("w")
        pg.wait_for_timeout(200)
        js("blink()")
        kb.down("w")  # still down: the browser repeats it
        ok, said = holds({"key.forward"})
        P.check("held: a key that is still down after the focus is back goes on", ok, said)
        let_go("w")
    case("a key held over a short loss of the focus", again)

    def away():
        for k in ("w", "Space", "left"):
            press(k)
        pg.wait_for_timeout(300)
        pg.evaluate("window.dispatchEvent(new Event('blur'))")
        pg.wait_for_timeout(1200)
        for k in ("w", "Space", "left"):
            lost(k)
        pg.evaluate("window.dispatchEvent(new Event('focus'))")
        g.until("pause", lambda s: s["screen"] == "PauseScreen", 20)
        g.click("Back to Game")
        g.screen("", 20)
    case("the window is left for longer", away)

    # 5. the mouse lock, and screens that open and close in between
    def lock():
        for k in ("w", "ShiftLeft", "right"):
            press(k)
        pg.wait_for_timeout(300)
        pg.evaluate("document.exitPointerLock()")
        g.until("pause", lambda s: s["screen"] == "PauseScreen", 20)
        for k in ("w", "ShiftLeft", "right"):
            let_go(k)
        g.click("Back to Game")
        g.screen("", 20)
    case("the mouse lock is lost, let go in the pause menu", lock)

    def inventory():
        for k in ("d", "Space", "ShiftLeft"):
            press(k)
        pg.wait_for_timeout(200)
        g.key("e", 40)
        g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
        for k in ("d", "Space", "ShiftLeft"):
            let_go(k)
        g.key("e", 40)
        g.screen("", 20)
    case("let go in the inventory", inventory)

    def lost_in_inventory():
        press("a")
        pg.wait_for_timeout(200)
        g.key("e", 40)
        g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
        js("blink()")
        lost("a")
        g.key("e", 40)
        g.screen("", 20)
    case("let go outside while the inventory is open", lost_in_inventory)

    def through():
        press("w")
        g.key("e", 40)
        g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
        g.key("e", 40)
        g.screen("", 20)
        ok, said = holds({"key.forward"})
        P.check("held: W held through the inventory still walks after it", ok, said)
        let_go("w")
    case("held through the inventory", through)

    # 6. the browser never tells: Shift, Ctrl and buttons are put right by the next event
    for k in ("ShiftLeft", "ControlLeft", "left", "right"):
        def never():
            press(k)
            pg.wait_for_timeout(300)
            lost(k)
            for _ in range(4):
                g.move(g.mx + 4, g.my); pg.wait_for_timeout(60)
        case(f"{k} without a release, then the mouse moves", never, after_flood if k == "ShiftLeft" else still)

    def nameless():
        press("Space")
        pg.wait_for_timeout(200)
        js("key('keyup', 'Space', false, 'Unidentified')")
        lost("Space")
    case("a release without a name", nameless)

    def shifts():
        press("ShiftLeft"); press("ShiftRight")
        pg.wait_for_timeout(200)
        lost("ShiftLeft")
        let_go("ShiftRight")
        g.move(g.mx + 4, g.my); g.move(g.mx - 4, g.my)
    case("both Shift keys, told only about the last", shifts, after_flood)

    # 7. anything in any order: the game always holds what is really held
    if knows:
        dice, bad, steps = random.Random(35), [], []
        real = set()
        for n in range(90):
            k = dice.choice([*MOVES, "left", "right"])
            what = dice.random()
            if what < 0.75:
                (let_go if k in real else press)(k)
                real ^= {k}
                steps.append(("up " if k not in real else "down ") + k)
            elif what < 0.85:
                js(dice.choice(("blink()", "hide()")))
                for r in list(real):
                    lost(r)
                real.clear()
                steps.append("left the window")
            elif what < 0.93:
                pg.evaluate("setTimeout(() => window.__held.busy(400), 0)")
                steps.append("slow")
            else:
                g.move(g.mx + dice.choice((-5, 5)), g.my)
                steps.append("mouse")
            if n % 3 == 2:
                ok, said = holds({name(r) for r in real}, 10)
                if not ok:
                    bad.append(f"{steps[-4:]} {said}")
                    break
        for r in list(real):
            let_go(r)
        case(f"{len(steps)} random presses, releases, lags and losses", lambda: P.check("held: after every one of them the game holds what is held", not bad, bad))

    # 8. what is meant to stay: flying, and a click with Shift
    ask(g, "/gamemode creative")
    for _ in range(4):  # two taps start to fly; a slow computer can miss one
        g.key("Space", 50); g.key("Space", 50)
        kb.down("Space"); pg.wait_for_timeout(900); kb.up("Space")
        pg.wait_for_timeout(300)
        if g.state()["world"]["y"] > y + 1.5:
            break
    pg.wait_for_timeout(700)
    a = g.state()["world"]
    pg.wait_for_timeout(1500)
    b = g.state()["world"]
    P.check("held: creative flight goes on after Space, and the player stays at that height", a["y"] > y + 0.8 and abs(a["y"] - b["y"]) < 0.15 and not b["onGround"], f"{a['y']:.2f} {b['y']:.2f}")
    kb.down("ShiftLeft")
    g.until("the floor", lambda s: s["world"]["onGround"], 40)
    kb.up("ShiftLeft")
    case("down again with Shift", lambda: None)

    # 9. other keys: Jump on J, Sneak on the right Shift, and sneaking that is switched on and off
    def options(*path):
        g.key("Escape"); g.screen("PauseScreen", 20)
        g.click("Options")
        g.until("options", lambda s: s["screen"] == "OptionsScreen", 30)
        for p in path:
            g.click(p); pg.wait_for_timeout(500)

    def out():
        for _ in range(8):
            s = g.state()
            if s["screen"] == "":
                return
            g.key("Escape"); pg.wait_for_timeout(300)

    def bind(row, to):
        """The button beside the name of an action."""
        s = g.state()
        w = next((w for w in s["widgets"] if w["text"] == row), None)
        if w is None:
            raise LookupError(f"no {row!r}: " + ", ".join(w["text"] for w in s["widgets"])[:300])
        g.aim(*g.point(s, w["x"] + w["w"] / 2, w["y"] + w["h"] / 2))
        mouse.down(); pg.wait_for_timeout(60); mouse.up(); pg.wait_for_timeout(300)
        kb.press(to); pg.wait_for_timeout(400)

    old = P.bot.PROTOCOL < 757
    options("Controls", *(() if old else ("Key Binds",)))
    g.shot("keys")
    try:
        bind("Space", "j")
        bind("Left Shift", "ShiftRight")
        g.shot("keys-changed")
        out()
        MOVES.update({"j": "key.jump", "ShiftRight": "key.sneak"})
        for k in ("j", "ShiftRight"):
            def other():
                press(k)
                pg.wait_for_timeout(400)
                ok, said = holds({name(k)})
                P.check(f"held: {k}, a key of the player's own choice, is held while it is down", ok, said)
                js("blink()"); lost(k)
            case(f"{k}, a key of the player's own choice", other)
        kb.down("Space"); pg.wait_for_timeout(300)
        ok, said = holds(set())
        P.check("held: the key that was replaced does nothing", ok, said)
        kb.up("Space")
    finally:
        for k in ("j", "ShiftRight"):
            MOVES.pop(k, None)
        out()


TESTS = {"held": t_held}


def t_toggle(g):
    """Sneaking that is switched on with one press: it stays after the release, also when the window is left and is back at once."""
    pg = g.pg
    pg.add_init_script(HELPERS)
    pg.reload()
    g.menu()
    P.new_world(g, "Toggle")
    pg.wait_for_timeout(3000)
    import more
    more.flat(g, 15)
    g.key("Escape"); g.screen("PauseScreen", 20)
    g.click("Options"); pg.wait_for_timeout(800)
    g.click("Controls" if P.bot.PROTOCOL >= 773 else "Accessibility"); pg.wait_for_timeout(800)  # moved in 1.21.9
    for _ in range(40):
        w = next((w for w in g.state()["widgets"] if w["text"].startswith("Sneak")), None)
        if w and 50 < w["y"] < g.state()["height"] - 60 if "height" in g.state() else w:
            break
        pg.mouse.wheel(0, 60); pg.wait_for_timeout(150)
    s = g.state()
    print([w["text"] for w in s["widgets"]], flush=True)
    g.shot("toggle-options")
    g.click("Sneak"); pg.wait_for_timeout(300)
    g.shot("toggle-set")
    for _ in range(8):
        if g.state()["screen"] == "":
            break
        g.key("Escape"); pg.wait_for_timeout(300)
    on = lambda: "key.sneak" in down(g.state())
    g.key("ShiftLeft", 200); pg.wait_for_timeout(600)
    P.check("toggle: one press starts to sneak, and it stays after the release", on())
    pg.evaluate("window.__held.blink()"); pg.wait_for_timeout(600)
    P.check("toggle: it stays when the window is left for a moment", on())
    g.key("w", 500); pg.wait_for_timeout(300)
    P.check("toggle: other keys don't end it", on() and down(g.state()) == {"key.sneak"}, down(g.state()))
    g.shot("toggle-on")
    g.key("ShiftLeft", 200); pg.wait_for_timeout(600)
    P.check("toggle: the next press ends it", not on())

    # Shift and a click moves a stack; both are let go after it
    import long as L
    ask(g, "/gamemode survival", "/clear @s", "/give @s minecraft:stone 5")
    g.key("e", 60)
    s = g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
    i = next(i for i, q in enumerate(s["slots"]) if q["item"].startswith("stone"))
    L.slot(g, i, shift=True); pg.wait_for_timeout(800)
    now = [j for j, q in enumerate(g.state()["slots"]) if q["item"].startswith("stone")]
    P.check("toggle: Shift and a click moves the stack", len(now) == 1 and now != [i], f"{i} -> {now}")
    g.key("e", 60); g.screen("", 20); pg.wait_for_timeout(500)
    P.check("toggle: nothing is held after it", down(g.state()) == set(), down(g.state()))


TESTS["toggle"] = t_toggle
