"""The long test: at least half an hour of real play in a new world, then everything a player does around it."""
import sys, time

P = sys.modules["__main__"]


def world(g):
    return g.state()["world"]


def ask(g, *commands, wait=300):
    """Types commands and waits until the world has done them: on a slow computer it can be seconds behind."""
    for c in commands:
        g.command(c)
        g.pg.wait_for_timeout(wait)
    if commands[-1] == "/kill @s":
        return
    word = f"done{int(time.time() * 1000) % 10000000}"
    g.command(f"/say {word}")
    end = time.time() + 60
    while time.time() < end and not any(word in c for c in g.state()["chat"]):
        g.pg.wait_for_timeout(150)
    g.pg.wait_for_timeout(300)  # and until the page has drawn it


def land(g, wait=180):
    """Waits until there is land around the player, like a person would."""
    began = time.time()
    try:
        g.until("land", lambda s: s.get("world") and s["screen"] == "" and s["world"]["chunks"] > 20 and "void_air" not in s["world"]["hit"], wait)
    except TimeoutError:
        P.check("long: the land comes", False, f"not after {wait} s")
    return time.time() - began


def mob_ahead(g, mob, wait=15):
    """Waits until the player looks at that mob."""
    end = time.time() + wait
    while time.time() < end and world(g)["hit"] != mob:
        g.pg.wait_for_timeout(300)
    return world(g)["hit"]


def look(g, yaw, pitch):
    ask(g, f"/tp @s ~ ~ ~ {yaw} {pitch}")


def slot(g, number, button="left", shift=False):
    """Clicks slot number n of the open container."""
    s = g.state()
    q = s["slots"][number]
    g.aim(*g.point(s, s["left"] + q["x"] + 8, s["top"] + q["y"] + 8))
    if shift:
        g.pg.keyboard.down("Shift")
    P.use_at(g, button)
    if shift:
        g.pg.keyboard.up("Shift")
    g.pg.wait_for_timeout(300)
    return g.state()


def hold(g, item):
    ask(g, f"/item replace entity @s weapon.mainhand with {item}")


def close(g):
    g.key("Escape")
    g.screen("", 20)


def play_world(g, survival=True):
    """One round of everything. Leaves the player in the overworld near where it began."""
    check = P.check
    w = world(g)
    x, y, z = int(w["x"] // 1), int(w["y"] // 1), int(w["z"] // 1)
    # a flat place of our own, high up, so results don't depend on the seed (once it was the bottom of the sea)
    y = max(y, 120)
    ask(g, "/gamemode creative", f"/fill {x - 9} {y - 1} {z - 9} {x + 9} {y - 1} {z + 9} stone", f"/fill {x - 9} {y} {z - 9} {x + 9} {y + 20} {z + 9} air",
        *[f"/fill {p} barrier" for p in (f"{x - 10} {y} {z - 10} {x - 10} {y + 20} {z + 10}", f"{x + 10} {y} {z - 10} {x + 10} {y + 20} {z + 10}", f"{x - 10} {y} {z - 10} {x + 10} {y + 20} {z - 10}", f"{x - 10} {y} {z + 10} {x + 10} {y + 20} {z + 10}")],  # a spring in a mountain next to it carried the player away
        f"/tp @s {x + 0.5} {y} {z + 0.5}", "/time set day", "/weather clear", "/gamerule doMobSpawning false")
    home = f"/tp @s {x + 0.5} {y} {z + 0.5}"

    # dig and build
    ask(g, "/clear", home + " 0 60")  # with a sword in the hand creative players can't break blocks
    before = world(g)["hit"]
    for _ in range(3):  # right after a screen closes, a click can come too early, as in Java
        P.use(g, "left")
        if world(g)["hit"] != before:
            break
    check("long: dig", world(g)["hit"] != before, f"{before} -> {world(g)['hit']}")
    hold(g, "oak_planks 64")
    P.use(g)
    check("long: build", world(g)["hit"].startswith("oak_planks"), world(g)["hit"])
    ask(g, "/gamemode survival", "/clear")

    # craft planks and a table by hand
    ask(g, "/give @s oak_log 4")
    g.key("e")
    s = g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
    n = next(i for i, q in enumerate(s["slots"]) if q["item"].startswith("oak_log"))
    slot(g, n)
    slot(g, 1)
    try:  # the world tells the page what comes out
        g.until("the recipe", lambda s: s["slots"][0]["item"] != "", 15)
    except TimeoutError:
        pass
    s = slot(g, 0)
    check("long: crafting", s["carried"].startswith("oak_planks"), s["carried"])
    for i in (1, 2, 3, 4):
        slot(g, i, "right") if i > 1 else None
    close(g)
    ask(g, "/clear")

    # smelt
    # in slow frames one click is long enough for a second plank on top of the first. The furnace would stand on it and hide the chest
    ask(g, f"/fill {x} {y} {z + 1} {x} {y + 2} {z + 3} air", home + " 0 45")
    hold(g, "furnace")
    P.use(g)
    g.pg.wait_for_timeout(600)
    if g.state()["screen"] != "":  # in slow frames the button is held long enough to place it and to open it, as in Java
        close(g)
    ore = "raw_iron" if P.bot.PROTOCOL >= 755 else "iron_ore"
    ask(g, "/clear", f"/give @s {ore} 1", "/give @s coal 1")
    P.use(g)
    s = g.until("furnace", lambda s: s["screen"] == "FurnaceScreen", 20)
    for name in (ore, "coal"):
        s = g.state()
        slot(g, next(i for i, q in enumerate(s["slots"]) if q["item"].startswith(name)), shift=True)
    g.pg.wait_for_timeout(1000)
    try:
        s = g.until("iron", lambda s: s["slots"][2]["item"].startswith("iron_ingot"), 60)
        slot(g, 2, shift=True)
        check("long: smelting", any(i.startswith("iron_ingot") for i in world(g)["items"]))
    except TimeoutError as e:
        check("long: smelting", False, e)
    g.shot("furnace")
    close(g)

    # chest
    ask(g, f"/setblock {x} {y} {z + 2} chest", home + " 0 30", "/clear", "/give @s diamond 7")
    P.use(g)
    s = g.until("chest", lambda s: s["screen"] == "ContainerScreen", 20)
    slot(g, next(i for i, q in enumerate(s["slots"]) if q["item"].startswith("diamond")), shift=True)
    close(g)
    P.use(g)
    s = g.until("chest", lambda s: s["screen"] == "ContainerScreen", 20)
    g.shot("chest")
    check("long: chest keeps things", s["slots"][0]["item"] == "diamond 7", s["slots"][0]["item"])
    close(g)

    # mobs
    ask(g, f"/setblock {x} {y} {z + 2} air", f"/setblock {x} {y} {z + 1} air", home + " 0 20")
    hold(g, "diamond_sword")
    for mob in ("zombie", "cow", "sniffer" if P.bot.PROTOCOL >= 763 else "goat" if P.bot.PROTOCOL >= 755 else "sheep"):
        ask(g, f"/summon {mob} {x + 0.5} {y} {z + 2.5} {{NoAI:1b}}")
        seen = mob_ahead(g, mob)
        g.shot(mob)
        for _ in range(14):
            P.use(g, "left", 60)
            if not world(g)["hit"].startswith(mob):
                break
        check(f"long: {mob} is there and can be killed", seen == mob and world(g)["hit"] != mob, f"{seen} -> {world(g)['hit']}")
        ask(g, "/kill @e[type=!player]")

    # sleep
    ask(g, "/time set 14000", f"/setblock {x} {y} {z + 2} red_bed[part=foot,facing=south]", f"/setblock {x} {y} {z + 3} red_bed[part=head,facing=south]", home + " 0 35")
    P.use(g)
    slept = g.until("sleeping", lambda s: s["world"]["sleeping"] or s["screen"] == "InBedChatScreen", 20)
    g.shot("bed")
    try:
        g.until("morning", lambda s: s["world"]["time"] % 24000 < 2000 and not s["world"]["sleeping"], 60)
        check("long: sleeping makes it day", True)
    except TimeoutError as e:
        check("long: sleeping makes it day", False, e)
        g.key("Escape")
    ask(g, f"/fill {x} {y} {z + 2} {x} {y} {z + 3} air")

    # die and come back
    ask(g, "/kill @s")
    s = g.until("death screen", lambda s: s["screen"] == "DeathScreen", 20)
    g.pg.wait_for_timeout(2500)
    s = g.state()
    check("long: the death screen stays and the mouse is free", s["screen"] == "DeathScreen" and not s["grabbed"], s["screen"])
    g.shot("death")
    g.click("Respawn")
    s = g.until("alive again", lambda s: s["screen"] == "" and s["world"]["alive"], 60)
    check("long: respawned, mouse locked again", g.until("mouse", lambda s: s["grabbed"], 20) is not None)
    ask(g, "/gamemode creative")

    # the other dimensions and back
    for dim, where in (("the_nether", "0 100 0"), ("the_end", "3 101 3")):
        ask(g, f"/execute in {dim} run tp @s {where}")
        s = g.until(dim, lambda s: s.get("world") and s["world"]["dim"] == dim and s["screen"] == "" and s["world"]["chunks"] > 20, 180)
        g.pg.wait_for_timeout(6000)
        g.shot(dim)
        ask(g, "/fill ~-2 ~-1 ~-2 ~2 ~-1 ~2 obsidian", "/setblock ~ ~ ~2 chest{Items:[{Slot:0b,id:\"minecraft:gold_ingot\",Count:3b}]}")
        check(f"long: {dim}", world(g)["dim"] == dim, f"{world(g)['chunks']} chunks, {g.state()['fps']} fps")
    ask(g, "/execute in overworld run " + home[1:].replace("tp @s", "tp @s") + " 0 30")
    g.until("overworld", lambda s: s.get("world") and s["world"]["dim"] == "overworld" and s["screen"] == "", 180)
    check("long: back in the overworld", world(g)["dim"] == "overworld")


def twenty(g):
    """What is new in 1.20."""
    if P.bot.PROTOCOL < 763:
        return
    check = P.check
    w = world(g)
    x, y, z = int(w["x"] // 1), int(w["y"] // 1), int(w["z"] // 1)
    home = f"/tp @s {x + 0.5} {y} {z + 0.5}"
    ask(g, "/gamemode creative", "/clear", "/fill ~-9 ~ ~-9 ~9 ~8 ~9 air", home + " 0 25")
    # hanging sign
    ask(g, f"/setblock {x} {y + 3} {z + 2} stone", f"/setblock {x} {y + 2} {z + 2} cherry_hanging_sign[rotation=8]", home + " 0 -20", "/item replace entity @s weapon.mainhand with air")
    P.use(g)
    try:
        g.until("sign editor", lambda s: "HangingSign" in s["screen"], 20)
        g.pg.keyboard.type("Hello", delay=30)
        g.shot("hanging-sign-edit")
        g.key("Escape")
        g.screen("", 20)
        for _ in range(6):  # the world puts the text on the sign a moment later
            g.command(f"/data get block {x} {y + 2} {z + 2} front_text.messages")
            g.pg.wait_for_timeout(1500)
            said = g.state()["chat"][0]
            if "Hello" in said:
                break
        check("1.20: hanging sign", "Hello" in said, said)
    except TimeoutError as e:
        check("1.20: hanging sign", False, e)
    g.shot("hanging-sign")
    # chiseled bookshelf
    ask(g, f"/fill {x} {y} {z + 1} {x} {y + 4} {z + 3} air", f"/setblock {x} {y + 1} {z + 2} chiseled_bookshelf[facing=north]", home + " 0 0")
    hold(g, "book")
    ask(g, "/gamemode survival")
    P.use(g)
    try:  # the world answers a moment later
        g.until("the book", lambda s: "_occupied=true" in s["world"]["state"], 15, picture=False)
    except TimeoutError:
        pass
    state = world(g)["state"]
    check("1.20: chiseled bookshelf", "_occupied=true" in state, state)
    g.shot("bookshelf")
    ask(g, "/gamemode creative")
    # archaeology
    ask(g, f"/setblock {x} {y} {z + 2} stone", f"/setblock {x} {y + 1} {z + 2} suspicious_sand{{item:{{id:\"minecraft:emerald\",Count:1b}}}}", home + " 0 0")
    hold(g, "brush")
    P.use(g, "right", 9000)
    g.pg.wait_for_timeout(1500)
    s = g.state()
    check("1.20: brushing", world(g)["hit"].startswith("sand"), world(g)["hit"])
    # armor trim
    ask(g, f"/setblock {x} {y + 1} {z + 2} smithing_table", "/clear", "/give @s iron_chestplate", "/give @s coast_armor_trim_smithing_template", "/give @s gold_ingot", home + " 0 0")
    g.key("9")
    P.use(g)
    try:
        s = g.until("smithing", lambda s: s["screen"] == "SmithingScreen", 20)
        for name in ("coast_armor", "iron_chest", "gold_ingot"):
            s = g.state()
            slot(g, next(i for i, q in enumerate(s["slots"]) if q["item"].startswith(name)), shift=True)
        g.pg.wait_for_timeout(1000)
        s = g.state()
        g.shot("trim")
        check("1.20: armor trim", s["slots"][3]["item"].startswith("iron_chestplate"), s["slots"][:4])
        close(g)
    except TimeoutError as e:
        check("1.20: armor trim", False, e)
    # camel
    ask(g, f"/setblock {x} {y + 1} {z + 2} air", f"/setblock {x} {y} {z + 2} air", f"/summon camel {x + 0.5} {y} {z + 3.5} {{NoAI:1b,Tame:1b,SaddleItem:{{id:\"minecraft:saddle\",Count:1b}}}}", "/clear", home + " 0 15")
    mob_ahead(g, "camel")
    g.shot("camel")
    P.use(g)
    s = g.state()
    check("1.20: riding a camel", s["world"]["riding"] == "camel", s["world"]["riding"] or s["world"]["hit"])
    g.key("Shift", 600)
    ask(g, "/kill @e[type=!player]")
    # cherry
    ask(g, "/place feature minecraft:cherry ~4 ~ ~6", home + " -30 0", "/locate biome cherry_grove", wait=2500)
    g.shot("cherry")
    chat = g.state()["chat"]
    check("1.20: cherry grove exists", any("cherry_grove" in c for c in chat), chat[:2])
    # 1.21's experiment is off unless a player turns it on
    ask(g, "/give @s crafter")
    chat = g.state()["chat"]
    crafter = any(i.startswith("crafter") for i in world(g)["items"])
    new = P.bot.PROTOCOL >= 767  # part of the game since 1.21
    check("1.21: the crafter is there" if new else "1.21 experiment is off", crafter == new, chat[:1])
    ask(g, "/clear", home)


def fly(g):
    """Creative flight, wherever the player stands. High up and looking at the sky, because a double tap needs a few frames, as in Java."""
    ask(g, "/gamemode creative")
    for _ in range(6):
        g.command("/tp @s ~ 310 ~ 0 -90")
        g.pg.wait_for_timeout(700)
        for _ in range(20):  # a slow world teleports later. Whoever is still down there seems to rise afterwards, and that isn't flying (1.16.4)
            if world(g)["y"] > 200:
                break
            g.pg.wait_for_timeout(500)
        g.key(" ", 90)
        g.key(" ", 90)
        high = world(g)["y"]
        g.pg.wait_for_timeout(2500)
        if high > 200 and world(g)["y"] > high - 2:
            return
    P.check("long: a double tap on Space flies", False)


def explore(g, seconds):
    """Flies over new land."""
    check = P.check
    fly(g)
    ask(g, f"/tp @s ~ {270 if P.bot.PROTOCOL >= 757 else 250} ~ 0 25")  # above every mountain, and before 1.18 a world ends at 256: above that it is always "void_air"
    a = world(g)
    frames = []
    end = time.time() + seconds
    g.pg.keyboard.down("Control")
    g.pg.keyboard.down("w")
    try:
        while time.time() < end:
            g.pg.wait_for_timeout(2000)
            s = g.state()
            frames.append(s["fps"])
    finally:
        g.pg.keyboard.up("w")
        g.pg.keyboard.up("Control")
    b = world(g)
    g.pg.wait_for_timeout(3000)
    g.shot("explored")
    print(f"land after the flight: {land(g):.0f} s", flush=True)
    way = ((a["x"] - b["x"]) ** 2 + (a["z"] - b["z"]) ** 2) ** 0.5
    frames.sort()
    check("long: flying over new land", way > seconds, f"{way:.0f} blocks in {seconds} s, fps lowest {frames[0]}, middle {frames[len(frames) // 2]}")
    return way


def realm(g):
    """Hosts a realm, a guest joins and leaves, it closes, the host stays."""
    check = P.check

    def frames(test, wait=60):
        end = time.time() + wait
        while time.time() < end:
            if test():
                return True
            g.pg.wait_for_timeout(200)
        return False

    g.move(P.W // 2, P.H // 2, steps=4)
    g.key("Escape")
    g.screen("PauseScreen", 30)
    g.click("Realms")
    g.screen("RealmHostScreen", 30)
    g.click("Private")
    check("long: the realm opens", frames(lambda: "Close Realm" in [w["text"] for w in g.state()["widgets"]], 30))
    g.pg.wait_for_timeout(2000)
    bot = P.Bot("127.0.0.1", 25570, "LongGuest")
    check("long: a guest joins", frames(lambda: bot.pos is not None or bot.gone) and bot.pos is not None, bot.gone)
    g.pg.wait_for_timeout(5000)
    bot.close()
    g.pg.wait_for_timeout(4000)
    g.click("Close Realm")
    g.pg.wait_for_timeout(2000)
    for _ in range(3):
        if g.state()["screen"] != "":
            g.key("Escape")
            g.pg.wait_for_timeout(700)
    s = g.state()
    check("long: the host stays in the world", "world" in s and s["screen"] == "", s["screen"])


def server(g):
    """Joins a server, leaves, joins again."""
    check = P.check
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Test server", "play.example.com")
    g.pg.wait_for_timeout(4000)
    for turn in range(2):
        g.click("Test server")
        g.click("Join Server")
        P.enter(g, 180)
        g.pg.wait_for_timeout(4000)
        check(f"long: on the server ({turn + 1})", world(g)["chunks"] > 0, f"{world(g)['chunks']} chunks")
        g.move(P.W // 2, P.H // 2, steps=4)
        g.key("Escape")
        g.screen("PauseScreen", 30)
        g.click("Disconnect")
        g.screen("JoinMultiplayerScreen", 60)
        g.pg.wait_for_timeout(1500)
    g.key("Escape")
    g.menu()


def t_long(g):
    check = P.check
    began = time.time()
    g.ctx.add_init_script(P.HUB)  # for the realm at the end
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    P.new_world(g, "Long", creative=True)
    g.pg.wait_for_timeout(5000)
    heap = P.Heap(g)
    memory = [("start", heap.used())]
    rounds = 0
    minutes = float(P.os.environ.get("LONG_MINUTES", "30"))
    while rounds == 0 or time.time() - began < minutes * 60:
        rounds += 1
        play_world(g)
        if rounds == 1:
            twenty(g)
        explore(g, 60)
        ask(g, "/tp @s ~200 200 ~200")
        g.pg.wait_for_timeout(3000)
        print(f"land after going away: {land(g):.0f} s", flush=True)
        ask(g, "/fill ~-12 119 ~-12 ~12 119 ~12 stone", "/tp @s ~ 120 ~ 0 0")
        memory.append((f"{(time.time() - began) / 60:.0f} min", heap.used()))
        if rounds == 1:
            heap.record()  # what is made from now on and never goes away is written to memory.txt
        print("memory", memory[-1], flush=True)
    # standing still: memory that keeps growing now is a leak
    heap.what_stayed(f"after {rounds} rounds, made since the first")
    ask(g, "/kill @e[type=!player]")
    still = []
    for _ in range(4):
        g.pg.wait_for_timeout(45000)
        g.state()
        still.append(heap.used())
    memory.append(("standing still", still))
    check("long: memory stays the same while standing still", all(b < a * 1.1 + 30 for a, b in zip(still[0], still[-1])), still)
    sys.modules["more"].settings_in_world(g)
    check("long: played long enough", time.time() - began >= minutes * 60, f"{(time.time() - began) / 60:.0f} minutes, {rounds} rounds")

    # save, quit, reload, open: five times
    mark = P.put_block(g, "lapis_block")
    for turn in range(5):
        end = world(g)
        P.leave(g)
        g.reload()
        s = P.open_world(g, "Long")
        check(f"long: reopened {turn + 1}", s["hit"] == mark and s["items"] == end["items"] and abs(s["x"] - end["x"]) < 1.5, f"{s['hit']}, {g.memory()} MB")
    realm(g)
    P.leave(g)
    server(g)
    memory.append(("end", P.Heap(g).used()))
    # the first round loads things that stay. After that every round is the same, only somewhere else
    played = [m for name, m in memory if name.endswith(" min")]
    check("long: memory doesn't grow without end (page MB, world MB)", all(b < a * 1.25 + 100 for a, b in zip(played[0], played[-1])), memory)


def t_leak(g):
    """Which kind of play leaves memory behind that is never given back."""
    P.new_world(g, "Leak", creative=True)
    g.pg.wait_for_timeout(5000)
    ask(g, "/gamerule doMobSpawning false", "/gamerule doDaylightCycle false")
    heap = P.Heap(g)

    def trips():
        for _ in range(4):
            for dim, where in (("the_nether", "0 100 0"), ("the_end", "3 101 3"), ("overworld", "0 200 0")):
                ask(g, f"/execute in {dim} run tp @s {where}")
                g.pg.wait_for_timeout(6000)

    far = [0]

    def new_land():
        for _ in range(6):
            far[0] += 600
            ask(g, f"/tp @s {far[0]} 200 0")
            g.pg.wait_for_timeout(3000)
            land(g)
            g.pg.wait_for_timeout(15000)

    def old_land():
        for n in range(6):
            ask(g, f"/tp @s {(n % 2) * 600} 200 0")
            g.pg.wait_for_timeout(15000)

    def deaths():
        for _ in range(5):
            ask(g, "/kill @s")
            g.screen("DeathScreen", 30)
            g.pg.wait_for_timeout(2500)
            g.click("Respawn")
            g.until("alive again", lambda s: s["screen"] == "" and s["world"]["alive"], 60)

    def screens():
        for _ in range(15):
            g.key("e")
            g.pg.wait_for_timeout(700)
            close(g)
            g.key("Escape")
            g.screen("PauseScreen", 20)
            g.click("Back to Game")
            g.screen("", 20)

    def mobs():
        for _ in range(8):
            ask(g, *(f"/summon {m} ~ ~ ~3" for m in ("zombie", "cow", "villager", "sniffer" if P.bot.PROTOCOL >= 763 else "goat" if P.bot.PROTOCOL >= 755 else "sheep", "creeper")))
            ask(g, "/kill @e[type=!player]")

    def blocks():
        for n in range(20):
            ask(g, f"/fill ~-15 ~-20 ~-15 ~15 ~-10 ~15 {('stone', 'glass', 'oak_leaves')[n % 3]}")

    def nothing():
        g.pg.wait_for_timeout(90000)

    parts = {f.__name__: f for f in (trips, new_land, nothing, deaths, old_land, blocks, mobs, screens)}
    fly(g)
    trips()
    new_land()
    before = heap.used()
    print("memory at the start (page, world)", before, flush=True)
    heap.record()
    for name, part in parts.items():
        fly(g)
        part()
        now = heap.used()
        print(f"memory after {name}: {now}, that is {now[0] - before[0]:+} and {now[1] - before[1]:+}", flush=True)
        heap.what_stayed(f"after {name}")
        heap.record()
        before = heap.used()


def rounds_of(g, one, titles):
    """Snapshots of the memory between rounds of the same play: what is new, and what holds on to it?"""
    heap = P.Heap(g)
    names = []
    for n, title in enumerate(titles):
        one(n)
        ask(g, "/kill @e[type=!player]")
        g.pg.wait_for_timeout(5000)
        print(f"memory after {title}:", heap.used(), flush=True)
        names.append(str(P.OUT.parent / f"heap-{n}"))
        heap.snapshot(names[-1])
        if n:
            heap.compare(names[-2], names[-1], f"{titles[n - 1]} -> {title}")
            for x in ("-page", "-world"):
                P.os.remove(names[-2] + x)
    for x in ("-page", "-world"):
        P.os.remove(names[-1] + x)


def away(g):
    ask(g, "/tp @s ~200 200 ~200")
    g.pg.wait_for_timeout(3000)
    land(g)
    ask(g, "/fill ~-12 119 ~-12 ~12 119 ~12 stone", "/tp @s ~ 120 ~ 0 0")


def t_stays(g):
    """Rounds like in the long test."""
    P.new_world(g, "Stays", creative=True)

    def one(n):
        for _ in range(1 if n == 0 else 2):
            play_world(g)
            explore(g, 60)
            away(g)

    rounds_of(g, one, ["one round", "three rounds"])


def t_staysfar(g):
    """Only other dimensions, then only new land."""
    P.new_world(g, "Far", creative=True)
    far = [0]

    def one(n):
        if n != 2:
            for _ in range(1 if n == 0 else 5):
                for dim, where in (("the_nether", "0 100 0"), ("the_end", "3 101 3"), ("overworld", "0 200 0")):
                    ask(g, f"/execute in {dim} run tp @s {where}")
                    g.pg.wait_for_timeout(6000)
        if n != 1:
            for _ in range(2 if n == 0 else 6):
                far[0] += 500
                fly(g)
                ask(g, f"/tp @s {far[0]} 200 0")
                g.pg.wait_for_timeout(3000)
                land(g)
                g.pg.wait_for_timeout(15000)

    rounds_of(g, one, ["the start", "5 times other dimensions", "6 times new land"])


def t_staysserver(g):
    """Joins and leaves a server again and again: what stays in the memory?"""
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Test server", "play.example.com")
    g.pg.wait_for_timeout(4000)
    heap = P.Heap(g)
    names = []
    for turn in range(8):
        g.click("Test server")
        g.click("Join Server")
        P.enter(g, 180)
        g.pg.wait_for_timeout(5000)
        P.leave(g)
        g.screen("JoinMultiplayerScreen", 60)
        g.pg.wait_for_timeout(2000)
        print(f"memory after visit {turn + 1}:", heap.used(), flush=True)
        if turn in (2, 7):
            names.append(str(P.OUT.parent / f"visit-{turn}"))
            heap.snapshot(names[-1])
    heap.compare(names[0], names[1], "third visit -> eighth visit")

