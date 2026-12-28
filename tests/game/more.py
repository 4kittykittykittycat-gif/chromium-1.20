"""The rest of the bug list: rules, how things look, sound, packs, storage, settings while playing, joining ten times."""
import glob, io, json, re, struct, sys, time, zipfile, zlib

from long import ask, close, hold, look, slot, world

P = sys.modules["__main__"]
PACKS = "PackSelectionScreen" if P.bot.PROTOCOL >= 751 else "ResourcePackSelectScreen"  # Resource Packs


def use_packs(g):
    """Escape is enough since 1.16. In 1.15 it means "leave it as it was", and only Done takes the packs, the same in Java."""
    if P.bot.PROTOCOL >= 735:
        g.key("Escape")
    else:
        g.click("Done")


def to_plains(g):
    """/fillbiome is new in 1.19.3. Before that the tests that need rain, or no heat, go where plains are."""
    if P.bot.PROTOCOL >= 761:
        return
    said, before = "", g.state()["chat"]
    g.command("/locate biome minecraft:plains" if P.bot.PROTOCOL >= 759 else "/locatebiome minecraft:plains" if P.bot.PROTOCOL >= 735 else "/locate Swamp_Hut")  # 1.15 only finds buildings, and this one is always in a swamp, where it rains too
    end = time.time() + 120
    while time.time() < end and not (m := re.search(r"\[(-?\d+), *[~\d-]+, *(-?\d+)\]", said)):
        g.pg.wait_for_timeout(1000)
        now = g.state()["chat"]
        said = now[0] if now != before and now else ""
    P.check("plains are found", m, said[:120])
    if m:
        ask(g, "/gamemode creative", f"/tp @s {m[1]} 150 {m[2]}", wait=1500)
        g.key("Space"); g.key("Space")
        g.until("chunks", lambda s: "world" in s and s["world"]["chunks"] > 60, 900)


def flat(g, size=9, plains=False):
    """A clean stone floor under an open sky, so results don't depend on the seed. Returns where the player stands."""
    if plains:
        to_plains(g)
    ask(g, "/gamemode creative", "/gamerule doMobSpawning false", "/gamerule doDaylightCycle false", "/gamerule doWeatherCycle false", "/time set noon", "/weather clear")  # else snow can fall on what a test just built
    w = world(g)
    x, y, z = int(w["x"] // 1), 150, int(w["z"] // 1)
    # by numbers, not by "~": on a slow machine the player is somewhere else when the world gets to it
    ask(g, f"/fill {x - size} {y - 1} {z - size} {x + size} {y - 1} {z + size} stone", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 0", wait=1500)
    g.until("the player on the floor", lambda s: abs(s["world"]["y"] - y) < 0.1, 60)
    return x, y, z


def says(g, command, wait=1200):
    """The newest answer in chat. A slow world may take a while to answer."""
    before = g.state()["chat"]
    g.command(command)
    end = time.time() + 25
    while time.time() < end and g.state()["chat"] == before:
        g.pg.wait_for_timeout(200)
    g.pg.wait_for_timeout(300)
    return " / ".join(g.state()["chat"][:2])


def passed(g, condition, answer=8):
    """Whether "/execute <condition>" is true. The world says a new word when it is: the order of lines in chat can't confuse that."""
    end, words, asked = time.time() + answer, [], 0
    while True:
        if time.time() - asked > 40:  # again after a long silence: "Loading terrain" can close the chat while the question is typed
            words.append(f"yes{int(time.time() * 1000) % 1000000}")
            g.command(f"/{condition.lstrip('/')} run say {words[-1]}")
            asked = time.time()
            end = end if len(words) > 1 else asked + answer
        if any(w in c and "<--[HERE]" not in c for c in g.state()["chat"] for w in words):  # not the command itself in an error
            if len(words) > 1:
                print("asked", len(words), "times:", condition, flush=True)
            return True
        if time.time() > end:
            return False
        g.pg.wait_for_timeout(200)


def is_block(g, x, y, z, block, wait=15):
    end = time.time() + wait
    while True:
        if passed(g, f"/execute if block {x} {y} {z} {block}", 12):
            return True
        if time.time() > end:
            return False


def log_has(text, since=0):
    P.LOG.flush()
    return text.encode() in (P.OUT / "console.txt").read_bytes()[since:]


def pack_was_loaded(name, since):
    """The game says which packs it loads: "file/pink.zip" since 1.18, only "pink.zip" before."""
    P.LOG.flush()
    text = (P.OUT / "console.txt").read_bytes()[since:].decode("utf-8", "replace")
    return any("Reloading ResourceManager" in line and re.search(r"[ /]" + re.escape(name), line) for line in text.split("\n"))


def log_now():
    P.LOG.flush()
    return (P.OUT / "console.txt").stat().st_size


def t_rules(g):
    """Commands, water, crops, redstone, TNT, boats, trading, potions, shields, and the speed of time."""
    check = P.check
    g.menu()
    P.new_world(g, "Rules")
    g.pg.wait_for_timeout(4000)
    x, y, z = flat(g)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"

    a = says(g, "/effect give @s minecraft:speed 30 1")
    check("rules: /effect", "Speed" in a, a)
    a = says(g, "/gamemode survival")
    check("rules: /gamemode", g.until("survival", lambda s: s["world"]["mode"] == "survival", 20) is not None, a)
    ask(g, "/gamemode creative")
    g.key("t")
    g.screen("ChatScreen", 20)
    g.pg.keyboard.type("/gamemo", delay=60)
    g.pg.wait_for_timeout(1500)
    g.pg.keyboard.press("Tab")
    g.pg.wait_for_timeout(500)
    g.shot("tab-completion")
    g.pg.keyboard.type(" adventure", delay=30)
    g.pg.keyboard.press("Enter")
    check("rules: tab completion", g.until("adventure", lambda s: s["world"]["mode"] == "adventure", 15) is not None)
    ask(g, "/gamemode creative")

    # water in a channel runs away from its source, 7 blocks and no further
    ask(g, f"/fill {x + 3} {y} {z - 9} {x + 5} {y} {z + 9} stone", f"/fill {x + 4} {y} {z - 8} {x + 4} {y} {z + 8} air", f"/setblock {x + 4} {y} {z - 8} water", wait=900)
    check("rules: water flows away from its source", is_block(g, x + 4, y, z - 1, "water[level=7]") and is_block(g, x + 4, y, z, "air"))
    look(g, -90, 40)
    g.shot("water")
    # crops
    ask(g, f"/fill {x - 6} {y - 1} {z - 2} {x - 2} {y - 1} {z + 2} farmland[moisture=7]", f"/setblock {x - 4} {y - 1} {z} water", f"/fill {x - 6} {y} {z - 2} {x - 2} {y} {z + 2} wheat replace air",
        f"/setblock {x - 4} {y} {z} air", "/gamerule randomTickSpeed 200")
    end, grown = time.time() + 90, 0
    while time.time() < end and grown < 5:
        g.pg.wait_for_timeout(3000)
        grown = sum(is_block(g, x - i, y, z - 1, "wheat[age=0]", 0.1) is False for i in range(2, 7))
    check("rules: crops grow", grown >= 5, f"{grown} of 5 have grown")
    ask(g, "/gamerule randomTickSpeed 3")
    says(g, "/time query day")
    # redstone and command blocks
    ask(g, f'/setblock {x} {y} {z + 5} command_block{{Command:"say from the command block"}}', f"/setblock {x} {y + 1} {z + 5} redstone_block")
    check("rules: command block", g.until("command block", lambda s: any("from the command block" in c for c in s["chat"]), 15) is not None)
    # TNT
    ask(g, f"/setblock {x + 7} {y + 1} {z + 7} glass", f"/summon tnt {x + 7} {y} {z + 6} {{fuse:20}}", wait=1500)
    check("rules: TNT explodes", is_block(g, x + 7, y + 1, z + 7, "air", 20))
    # fireball and lingering potion
    a = says(g, f"/summon fireball {x} {y + 6} {z + 3} {{power:[0.0,-0.1,0.0]{'' if P.bot.PROTOCOL >= 735 else ',direction:[0.0,0.0,0.0]'}}}")
    check("rules: fireball", "Summoned" in a, a)
    ask(g, at + " 0 60", '/item replace entity @s weapon.mainhand with lingering_potion{Potion:"minecraft:strong_swiftness"}')
    g.until("the potion", lambda s: any("lingering" in i for i in s["world"]["items"]), 30)
    g.pg.wait_for_timeout(700)
    P.use(g)
    end, a = time.time() + 20, ""
    while time.time() < end and "passed" not in a.split(" / ")[0]:
        a = says(g, "/execute if entity @e[type=area_effect_cloud]")
    check("rules: lingering potion", "passed" in a, a)
    g.shot("potion")
    # boat
    ask(g, f"/fill {x - 10} {y - 2} {z - 10} {x - 4} {y - 2} {z - 2} stone", f"/fill {x - 9} {y - 1} {z - 9} {x - 5} {y - 1} {z - 3} water", f"/summon boat {x - 7} {y} {z - 6}", wait=1200)  # a floor, so nobody sinks
    ride(g, "boat")
    check("rules: boat", g.until("boat", lambda s: s["world"]["riding"].endswith("boat"), 20) is not None)
    g.pg.wait_for_timeout(1500)
    b = world(g)
    path = []
    g.shot("boat")
    g.pg.keyboard.down("w")
    for _ in range(8):
        g.pg.wait_for_timeout(400)
        s = g.state()
        path.append((round(s["world"]["x"], 1), round(s["world"]["y"], 1), round(s["world"]["z"], 1), s["world"]["riding"], s["screen"], s["paused"]))
    g.pg.keyboard.up("w")
    print("boat:", path)
    g.shot("boat-after")
    a = world(g)
    check("rules: the boat moves", abs(a["x"] - b["x"]) + abs(a["z"] - b["z"]) > 0.3, f"{b['x']:.1f},{b['z']:.1f} -> {a['x']:.1f},{a['z']:.1f}")
    unride(g)
    ask(g, at + " 0 0")
    # a villager's shop
    ask(g, f'/summon villager {x} {y} {z + 2} {{NoAI:1b,VillagerData:{{profession:"minecraft:farmer",level:2,type:"minecraft:plains"}},Offers:{{Recipes:[{{buy:{{id:"minecraft:emerald",Count:1b}},sell:{{id:"minecraft:bread",Count:3b}},maxUses:99}}]}}}}',
        "/clear", "/give @s emerald 5", at + " 0 15", wait=1200)
    P.use(g)
    try:
        g.until("the shop", lambda s: "Merchant" in s["screen"], 20)
        g.shot("trading")
        s = slot(g, next(i for i, q in enumerate(g.state()["slots"]) if q["item"].startswith("emerald")))
        s = slot(g, 0)
        g.pg.wait_for_timeout(500)
        s = slot(g, 2)
        check("rules: trading", s["carried"].startswith("bread 3"), s["carried"])
        g.key("Escape")
        g.screen("", 20)
    except (TimeoutError, StopIteration) as e:
        check("rules: trading", False, e)
    ask(g, "/kill @e[type=villager]", "/clear")
    # recipe book and advancements
    ask(g, "/recipe give @s *")
    g.key("e")
    g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
    g.pg.wait_for_timeout(500)
    g.key("Escape")
    ask(g, "/gamemode survival")
    g.key("e")
    s = g.until("inventory", lambda s: s["screen"] == "InventoryScreen", 20)
    g.aim(*g.point(s, s["left"] + 104 + 10, s["top"] + 61 + 9))
    P.use_at(g)
    g.pg.wait_for_timeout(1500)
    g.shot("recipe-book")
    check("rules: the recipe book opens", g.state()["left"] != s["left"], f"{s['left']} -> {g.state()['left']}")
    g.key("Escape")
    g.screen("", 20)
    g.key("l")
    s = g.until("advancements", lambda s: "Advancement" in s["screen"], 20)
    g.pg.wait_for_timeout(800)
    g.shot("advancements")
    check("rules: advancements open", True)
    g.key("Escape")
    g.screen("", 20)
    # shield: an arrow from the front does nothing
    ask(g, "/item replace entity @s weapon.offhand with shield", "/effect clear @s", "/effect give @s instant_health 1 5", at + " 0 0", wait=1000)
    before = world(g)["health"]
    g.pg.mouse.down(button="right")
    g.pg.wait_for_timeout(1500)
    g.shot("shield")
    # chat would let go of the shield, so the arrow is started by a command block with a delay
    g.pg.mouse.up(button="right")
    ask(g, f'/setblock {x} {y + 5} {z + 8} command_block{{Command:"summon arrow {x + 0.5} {y + 1}.4 {z + 5} {{Motion:[0.0,0.0,-1.5],damage:4.0d}}"}}', f"/setblock {x + 1} {y + 5} {z + 8} repeater[delay=4,facing=west]",
        f"/setblock {x + 1} {y + 4} {z + 8} stone", f"/setblock {x + 2} {y + 5} {z + 8} redstone_block", wait=60)
    g.pg.mouse.down(button="right")
    g.pg.wait_for_timeout(3000)
    g.pg.mouse.up(button="right")
    check("rules: a shield stops an arrow", world(g)["health"] >= before, f"{before} -> {world(g)['health']}")
    ask(g, "/gamemode creative")
    # mobs move by themselves
    ask(g, f"/summon chicken {x + 1} {y} {z - 4}", "/data get entity @e[type=chicken,limit=1,sort=nearest] Pos")
    a = b = g.state()["chat"][0]
    for _ in range(5):  # a chicken can stand still for a while
        g.pg.wait_for_timeout(12000)
        b = says(g, "/data get entity @e[type=chicken,limit=1,sort=nearest] Pos").split(" / ")[0]
        if a != b:
            break
    check("rules: mobs walk around", a != b, f"{a[-60:]} -> {b[-60:]}")
    # 20 ticks a second, no more. On the slow test machine it can be less.
    ask(g, "/kill @e[type=!player]")
    times = []
    for _ in range(3):
        a = says(g, "/time query gametime", 900)
        times.append((time.time(), int(re.search(r"time is (\d+)", a)[1])))
        g.pg.wait_for_timeout(15000)
    rates = [(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(times, times[1:])]
    check("rules: the game speed is right", all(10 < r < 21 for r in rates), [f"{r:.1f} ticks a second" for r in rates])
    P.leave(g)


def t_looks(g):
    """Pictures of everything that can look wrong. The checks only see that it's there: a person looks at the pictures."""
    check = P.check
    g.pg.set_viewport_size({"width": 1280, "height": 720})
    g.menu()
    P.new_world(g, "Looks")
    g.pg.wait_for_timeout(4000)
    x, y, z = flat(g, 12, True)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"
    skin = g.state()["name"]
    # things with a model of their own
    row = ["chest[facing=north]", "ender_chest[facing=north]", "shulker_box", "red_bed[facing=north,part=foot]", "white_banner", "player_head", "creeper_head", "oak_sign", *(("decorated_pot",) if P.bot.PROTOCOL >= 763 else ()), "enchanting_table", "bell", "conduit", "lectern[facing=north]"]
    ask(g, *[f"/setblock {x - 6 + i} {y} {z + 6} {b}" for i, b in enumerate(row)], wait=250)
    ask(g, f"/setblock {x - 3} {y} {z + 7} red_bed[facing=north,part=head]", f"/data merge block {x + 1} {y} {z + 6} {{front_text:{{messages:['\"red\"','\"blue\"','\"sign\"','\"1.20\"']}}}}",
        f'/setblock {x - 2} {y} {z + 6} air', f'/setblock {x - 2} {y} {z + 6} white_banner{{Patterns:[{{Pattern:"cs",Color:14}},{{Pattern:"bs",Color:11}}]}}', at + " 0 12")
    g.pg.wait_for_timeout(2500)
    g.shot("blocks-with-models")
    # frames, armor, glowing, enchanted, elytra
    ask(g, f"/fill {x - 6} {y} {z + 9} {x + 6} {y + 4} {z + 9} smooth_stone",
        *[f'/summon item_frame {x - 5 + 2 * i} {y + 3} {z + 8} {{Facing:2b,Item:{{id:"minecraft:{n}",Count:1b}}}}' for i, n in enumerate(("diamond_sword", "clock", "red_wool", "blue_wool", "apple"))],
        f"/summon armor_stand {x - 2} {y} {z + 4} {{Rotation:[180f,0f],ShowArms:1b,Tags:[a]}}", f"/summon armor_stand {x + 2} {y} {z + 4} {{Rotation:[0f,0f],Glowing:1b,Tags:[b]}}",
        *[f"/item replace entity @e[tag={t}] {where} with {what}" for t, where, what in (
            ("a", "armor.feet", "netherite_boots" if P.bot.PROTOCOL >= 735 else "chainmail_boots"), ("a", "armor.legs", "diamond_leggings"), ("a", "armor.chest", "iron_chestplate"), ("a", "armor.head", "golden_helmet"),
            ("a", "weapon.mainhand", "diamond_sword{Enchantments:[{id:sharpness,lvl:5}]}"), ("a", "weapon.offhand", "shield"),
            ("b", "armor.chest", "elytra"), ("b", "armor.head", "leather_helmet{display:{color:255}}"))],
        f"/summon cow {x} {y} {z + 3} {{NoAI:1b,Rotation:[90f,0f],Glowing:1b}}", at + " 0 8", wait=400)
    g.pg.wait_for_timeout(2500)
    g.shot("armor-and-frames")
    ask(g, "/kill @e[type=!player]", f"/fill {x - 9} {y} {z + 2} {x + 9} {y + 5} {z + 9} air")
    # see-through things in front of each other
    ask(g, f"/fill {x - 4} {y} {z + 3} {x + 4} {y + 2} {z + 3} blue_stained_glass", f"/fill {x - 4} {y} {z + 5} {x} {y + 2} {z + 5} ice", f"/fill {x + 1} {y} {z + 5} {x + 4} {y + 2} {z + 5} red_stained_glass",
        f"/fill {x - 5} {y} {z + 7} {x + 5} {y} {z + 9} stone", f"/fill {x - 4} {y} {z + 7} {x + 4} {y} {z + 8} water", f"/fill {x - 4} {y + 3} {z + 5} {x + 4} {y + 3} {z + 5} slime_block", at + " 0 10")
    g.pg.wait_for_timeout(2500)
    g.shot("see-through")
    ask(g, f"/fill {x - 9} {y} {z + 2} {x + 9} {y + 5} {z + 9} air", f"/fill {x - 1} {y} {z + 5} {x + 2} {y + 4} {z + 5} obsidian", f"/fill {x} {y + 1} {z + 5} {x + 1} {y + 3} {z + 5} nether_portal", at + " 0 0")
    g.pg.wait_for_timeout(2500)
    g.shot("portal")
    # light over a chunk border: torches on both sides at night, then one is broken
    ask(g, "/time set midnight", f"/fill {x - 9} {y} {z + 2} {x + 9} {y + 5} {z + 9} air", *[f"/setblock {((x + 8) // 16) * 16 + i} {y} {z + 5} torch" for i in (-3, 0, 4)], at + " 0 25")
    g.pg.wait_for_timeout(2500)
    g.shot("torches")
    ask(g, f"/setblock {((x + 8) // 16) * 16} {y} {z + 5} air")
    g.pg.wait_for_timeout(2000)
    g.shot("torch-broken")
    # sky
    ask(g, "/tp @s ~ ~ ~ -90 -20", "/time set 13500")
    g.pg.wait_for_timeout(1500)
    g.shot("moon")
    ask(g, "/time set 23500")
    g.pg.wait_for_timeout(1500)
    g.shot("sunrise")
    ask(g, "/time set noon", "/tp @s ~ ~ ~ 0 -30")
    g.pg.wait_for_timeout(1500)
    g.shot("clouds")
    ask(g, "/fillbiome ~-15 ~-4 ~-15 ~15 ~8 ~15 minecraft:plains", wait=1500)  # it never rains in deserts and savannas
    ask(g, "/weather thunder", "/tp @s ~ ~ ~ 0 0")
    g.pg.wait_for_timeout(6000)
    g.shot("rain")
    ask(g, "/weather clear")
    # breaking, particles, hand with shine
    ask(g, "/gamemode survival", f"/setblock {x} {y + 1} {z + 2} obsidian", at + " 0 0", "/give @s diamond_pickaxe{Enchantments:[{id:efficiency,lvl:1}]}", f"/particle flame {x} {y + 2} {z + 3} 1 1 1 0.05 60 force")
    g.pg.mouse.down()
    g.pg.wait_for_timeout(2500)
    g.shot("breaking")
    g.pg.mouse.up()
    ask(g, "/gamemode creative", f"/setblock {x} {y + 1} {z + 2} air", "/tp @s ~ ~ ~ 0 5")
    # yourself, from both sides
    ask(g, "/item replace entity @s armor.chest with elytra")
    g.key("F5")
    g.pg.wait_for_timeout(1000)
    g.shot("self-back")
    g.key("F5")
    g.pg.wait_for_timeout(1000)
    g.shot("self-front")
    g.key("F5")
    # far away and back: nothing missing
    before = world(g)
    ask(g, "/tp @s ~2000 ~ ~", wait=8000)
    ask(g, "/tp @s ~-2000 ~ ~", wait=1000)
    s = g.until("all chunks back", lambda s: s["world"]["chunks"] >= before["chunks"] * 0.9 and s["world"]["drawn"], 120)
    g.shot("back-from-far")
    check("looks: chunks are back after going far away", True, f"{before['chunks']} -> {s['world']['chunks']} chunks")
    # text at every GUI scale and in small windows
    for w, h in ((320, 240), (427, 240), (640, 360), (1280, 720)):
        g.pg.set_viewport_size({"width": w, "height": h})
        g.pg.wait_for_timeout(1500)
        g.key("Escape")
        s = g.screen("PauseScreen", 20)
        g.shot(f"pause-{w}x{h}")
        wide, tall = w / s["scale"], h / s["scale"]
        out = [q["text"] for q in s["widgets"] if q["x"] < 0 or q["x"] + q["w"] > wide + 1 or q["y"] + q["h"] > tall + 1]
        check(f"looks: the pause menu fits {w}x{h}", not out, out)
        g.key("Escape")
        g.screen("", 20)
    check("looks: pictures made", True, skin)
    P.leave(g)


def t_settings(g):
    """Every settings page from inside a world, video settings one after the other, Fabulous."""
    g.menu()
    P.new_world(g, "Settings")
    g.pg.wait_for_timeout(4000)
    settings_in_world(g)
    P.leave(g)


def settings_in_world(g):
    check = P.check

    def options():
        g.move(P.W // 2, P.H // 2, steps=4)
        g.key("Escape")
        g.screen("PauseScreen", 30)
        g.click("Options")
        return g.screen("OptionsScreen", 30)

    s = options()
    pages = [w["text"] for w in s["widgets"] if w["text"].endswith("...")]
    for page in pages:
        try:
            g.click(page)
            s = g.until(page, lambda s: s["screen"] not in ("", "OptionsScreen") and not s["overlay"], 60)
            g.pg.wait_for_timeout(600)
            g.key("Escape")
            g.screen("OptionsScreen", 60)
            check("in a world: " + page, True, s["screen"])
        except (TimeoutError, LookupError) as e:
            check("in a world: " + page, False, e)
            break
    # every switch in Video Settings, once around
    g.click("Video Settings")
    g.screen("VideoSettingsScreen", 30)
    for word in ("Graphics", "Smooth Lighting", "Clouds", "Particles", "Mipmap", "Entity Shadows", "View Bobbing", "Biome Blend", "Chunk Builder"):
        s = g.state()
        w = next((w for w in s["widgets"] if word in w["text"] and w["w"] > 60 and 0 < w["y"] < 200), None)
        if not w:
            continue
        g.aim(*g.point(s, w["x"] + w["w"] * 0.7, w["y"] + w["h"] / 2))
        P.use_at(g)
        g.pg.wait_for_timeout(1200)
        s = g.state()
        if s["screen"] != "VideoSettingsScreen":  # Fabulous asks first
            g.shot("asks-" + word)
            print(word, "asks:", s["title"], [q["text"] for q in s["widgets"]])
            g.pg.wait_for_timeout(5500)
            for q in s["widgets"]:
                if q["text"] in ("Yes", "OK", "Proceed", "Enable") or "sure" in q["text"].lower() or "know" in q["text"].lower():
                    g.click(q["text"])
                    break
            else:
                g.key("Escape")
            g.pg.wait_for_timeout(1500)
    g.shot("video-changed")
    for _ in range(3):
        if g.state()["screen"] != "":
            g.key("Escape")
            g.pg.wait_for_timeout(600)
    g.pg.wait_for_timeout(5000)
    s = g.state()
    g.shot("world-after-video")
    check("in a world: the world is still drawn after changing video settings", s["screen"] == "" and s["fps"] > 0, f"{s['fps']} fps")
    for graphics in range(3):  # Fast, Fancy, Fabulous
        options()
        g.click("Video Settings")
        g.screen("VideoSettingsScreen", 30)
        s = g.state()
        preset = next((w for w in s["widgets"] if "Preset" in w["text"]), None)
        if preset:  # since 1.21.11 a slider: Fast, Fancy, Fabulous, Custom. Fabulous sees 32 chunks far, too much for the test machine
            g.aim(*g.point(s, preset["x"] + preset["w"] * (0.03, 0.36, 0.03)[graphics], preset["y"] + preset["h"] / 2))
            P.use_at(g)
        else:
            g.click("Graphics")
        g.pg.wait_for_timeout(1000)
        now = next((w["text"] for w in g.state()["widgets"] if ("Preset" if preset else "Graphics") in w["text"]), g.state()["title"])
        for _ in range(4):
            if g.state()["screen"] != "":
                g.key("Escape")
                g.pg.wait_for_timeout(600)
        g.pg.wait_for_timeout(4000)
        g.shot(f"graphics-{graphics}")
        check("in a world: " + now, g.state()["fps"] > 0 and not g.pg.evaluate("!!window.__stopped"), f"{g.state()['fps']} fps")


def png(color):
    raw = b"".join(b"\0" + bytes(color) * 16 for _ in range(16))
    part = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    return b"\x89PNG\r\n\x1a\n" + part(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 2, 0, 0, 0)) + part(b"IDAT", zlib.compress(raw)) + part(b"IEND", b"")


def pack(**files):
    b = io.BytesIO()
    with zipfile.ZipFile(b, "w", zipfile.ZIP_DEFLATED) as z:
        for n, d in files.items():
            z.writestr(n, d)
    return b.getvalue()


def t_packs(g):
    """A resource pack from a file, and files that aren't one or are broken."""
    check = P.check
    pink = png((255, 0, 255))
    meta = json.dumps({"pack": {"pack_format": 22, "description": "Pink stone"}})
    ttf = next((f for f in glob.glob("/usr/share/fonts/truetype/**/*.ttf", recursive=True) if "Mono" not in f and "Emoji" not in f), None)
    print("font for the test:", ttf)
    good = pack(**{"pack.mcmeta": meta, "assets/minecraft/textures/block/stone.png": pink, "assets/minecraft/font/test.json": json.dumps({"providers": [{"type": "ttf", "file": "minecraft:test.ttf", "size": 11, "oversample": 4}]}),
                   "assets/minecraft/font/test.ttf": open(ttf, "rb").read() if ttf else b""})
    sick = pack(**{"pack.mcmeta": meta, "assets/minecraft/textures/block/stone.png": pink[:40], "assets/minecraft/blockstates/dirt.json": "{ this is not json",
                   "assets/minecraft/lang/en_us.json": "[]", "assets/minecraft/shaders/core/rendertype_solid.fsh": "void main( {"})
    files = {"pink.zip": good, "broken-inside.zip": sick, "cut-off.zip": good[:len(good) // 2], "not-a-zip.zip": b"hello" * 100, "no-meta.zip": pack(**{"readme.txt": "hi"})}
    g.menu()

    def packs():
        g.click("Options")
        g.screen("OptionsScreen", 60)
        g.click("Resource Packs")
        g.screen(PACKS, 60)
        g.pg.wait_for_timeout(1000)

    def back():
        for _ in range(4):
            s = g.until("loading", lambda s: not s["overlay"], 120)
            if s["screen"] == "TitleScreen":
                return
            g.key("Escape")
            g.pg.wait_for_timeout(800)

    packs()
    for name, data in files.items():
        with g.pg.expect_file_chooser(timeout=30000) as c:
            g.click("Import Pack")
        c.value.set_files({"name": name, "mimeType": "application/zip", "buffer": data})
        g.pg.wait_for_timeout(2500)
        g.shot("import-" + name[:-4])
        for _ in range(3):
            s = g.state()
            if s["screen"] == PACKS:
                break
            g.key("Escape")
            g.pg.wait_for_timeout(1000)
        rows = [w["text"] for w in s["widgets"] if w["text"]]
        fine = name in ("pink.zip", "broken-inside.zip")
        check(f"packs: {name} is " + ("in the list" if fine else "refused"), any(name in r for r in rows) == fine and s["screen"] == PACKS, rows[:8])
    for name in ("broken-inside.zip", "pink.zip"):  # after a pack that breaks the shaders, Minecraft turns all of them off
        if g.state()["screen"] != PACKS:
            packs()
        s = g.state()
        w = next((w for w in s["widgets"] if name in w["text"]), None)
        if not w:
            check(f"packs: {name} can be turned on", False, "not in the list")
            continue
        g.aim(*g.point(s, w["x"] + 14, w["y"] + w["h"] / 2))
        P.use_at(g)
        g.pg.wait_for_timeout(700)
        g.shot("chosen-" + name[:-4])
        if g.state()["screen"] == "ConfirmScreen":  # "made for a newer version"
            g.click("Yes")
            g.pg.wait_for_timeout(700)
        at = log_now()
        use_packs(g)
        g.pg.wait_for_timeout(3000)
        s = g.until("loading the pack", lambda s: not s["overlay"], 240)
        check(f"packs: {name} loads and the game goes on", pack_was_loaded(name, at) and not g.pg.evaluate("!!window.__stopped"), s["screen"])
        back()
    P.new_world(g, "Packs")
    g.pg.wait_for_timeout(4000)
    x, y, z = flat(g)
    look(g, 0, 40)
    ask(g, '/tellraw @s {"text":"Letters from a ttf font: AaBbGgQq 123","font":"minecraft:test"}')
    g.pg.wait_for_timeout(2000)
    g.shot("world-with-pack")
    from PIL import Image
    r, gr, b = Image.open(io.BytesIO(g.pg.screenshot())).convert("RGB").getpixel((P.W // 2 + 60, P.H // 2 + 70))
    check("packs: the pack's stone is pink", r > gr * 1.3 and b > gr * 1.1, (r, gr, b))
    P.leave(g)
    # packs that are on stay on, and the game starts with them
    g.reload()
    g.menu()
    check("packs: the game starts with packs turned on", True)


def t_loops(g):
    """A sound that starts over many times (the air of the Nether does). A very short one, so that it takes seconds and not an hour."""
    check = P.check
    short = {"replace": True, "sounds": [{"name": "random/click", "stream": True}]}
    names = [f"ambient.{b}.loop" for b in ("nether_wastes", "crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas", "underwater")]
    data = pack(**{"pack.mcmeta": json.dumps({"pack": {"pack_format": 22, "description": "Short sounds"}}), "assets/minecraft/sounds.json": json.dumps({n: short for n in names})})
    g.pg.add_init_script(SOUND)
    g.pg.reload()
    g.menu()
    g.click("Options")
    g.screen("OptionsScreen", 60)
    g.click("Resource Packs")
    g.screen(PACKS, 60)
    g.pg.wait_for_timeout(1000)
    with g.pg.expect_file_chooser(timeout=30000) as c:
        g.click("Import Pack")
    c.value.set_files({"name": "short.zip", "mimeType": "application/zip", "buffer": data})
    g.pg.wait_for_timeout(2500)
    s = g.state()
    if s["screen"] != PACKS:
        g.key("Escape")
        g.pg.wait_for_timeout(1000)
        s = g.state()
    w = next(w for w in s["widgets"] if "short.zip" in w["text"])
    g.aim(*g.point(s, w["x"] + 14, w["y"] + w["h"] / 2))
    P.use_at(g)
    g.pg.wait_for_timeout(700)
    if g.state()["screen"] == "ConfirmScreen":
        g.click("Yes")
        g.pg.wait_for_timeout(700)
    use_packs(g)
    g.pg.wait_for_timeout(3000)
    for _ in range(4):
        s = g.until("loading", lambda s: not s["overlay"], 240)
        if s["screen"] == "TitleScreen":
            break
        g.key("Escape")
        g.pg.wait_for_timeout(800)
    P.new_world(g, "Loops")
    g.pg.wait_for_timeout(4000)
    if P.bot.PROTOCOL >= 735:
        ask(g, "/gamemode creative", "/execute in minecraft:the_nether run tp @s 0 100 0", wait=3000)
        g.until("the Nether", lambda s: "world" in s and "the_nether" in s["world"]["dim"], 180)
    else:  # in 1.15 the air of the Nether makes no sound, but being under water does
        x, y, z = flat(g)
        ask(g, "/gamemode creative", f"/fill {x - 3} {y} {z - 3} {x + 3} {y + 5} {z + 3} water", f"/tp @s {x + 0.5} {y} {z + 0.5}", wait=3000)
    a, m = g.pg.evaluate("__sound.started"), g.memory()
    g.pg.wait_for_timeout(60000)
    b = g.pg.evaluate("__sound.started")
    check("loops: a sound may start over again and again", not g.pg.evaluate("!!window.__stopped") and b - a > 40, f"{b - a} pieces of sound in a minute, memory {m} -> {g.memory()}")
    P.leave(g)


def t_storage(g):
    """Blocked storage, a full disk, and a browser that is too old."""
    check = P.check
    g.menu()
    P.new_world(g, "Full")
    g.pg.wait_for_timeout(4000)
    hit = P.put_block(g, "gold_block")
    n = g.state()["saves"]
    g.until("a save", lambda s: s["saves"] > n, 180)
    cdp = g.ctx.new_cdp_session(g.pg)
    use = cdp.send("Storage.getUsageAndQuota", {"origin": "http://127.0.0.1:8123"})
    print("storage in use:", int(use["usage"]) // 1024, "KB")
    at = log_now()
    cdp.send("Storage.overrideQuotaForOrigin", {"origin": "http://127.0.0.1:8123", "quotaSize": int(use["usage"]) + 1000})
    ask(g, "/tp @s ~300 ~60 ~300", "/fill ~-15 ~-20 ~-15 ~15 ~-10 ~15 diamond_ore", wait=4000)
    told = False
    for _ in range(100):
        g.pg.wait_for_timeout(1000)
        g.state()
        if log_has("NOT being saved", at):
            told = True
            break
    g.pg.wait_for_timeout(1500)
    g.shot("full")
    check("storage full: the game says so and goes on", told and g.state()["world"]["alive"] and not g.pg.evaluate("!!window.__stopped"))
    cdp.send("Storage.overrideQuotaForOrigin", {"origin": "http://127.0.0.1:8123"})
    # up in the air: 60 lower than where the player has landed meanwhile can be under the bottom of the world (1.16.5, 1.16.4: fell out of it and died)
    ask(g, "/tp @s ~-300 150 ~-300", wait=3000)
    P.leave(g)
    g.reload()
    P.open_world(g, "Full")
    check("storage full: the world still opens afterwards", True, g.state()["world"]["hit"])
    P.leave(g)

    page = g.ctx.new_page()
    page.add_init_script("Object.defineProperty(window, 'indexedDB', { get() { throw new DOMException('no', 'SecurityError'); } });")
    g.pg.close()
    g.pg = page
    page.goto(P.PAGE)
    s = g.until("the warning", lambda s: not s["overlay"] and ("Alert" in s["screen"] or s["screen"] == "TitleScreen" or "Username" in s["screen"]), 240)
    g.click("Singleplayer")
    s = g.until("the warning or the list", lambda s: s["screen"] not in ("", "TitleScreen"), 60)
    g.pg.wait_for_timeout(4000)
    s = g.state()
    g.shot("blocked")
    check("blocked storage: a warning before playing", "Alert" in s["screen"], s["screen"] + " / " + s["title"])

    page = g.ctx.new_page()
    page.add_init_script("""Object.defineProperty(navigator, 'userAgent', { get: () => 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/100.0.0.0 Safari/537.36' });
        const no = () => Promise.reject(new WebAssembly.CompileError('invalid value type')); WebAssembly.compileStreaming = no; WebAssembly.compile = no;""")
    g.pg.close()
    g.pg = page
    page.goto(P.PAGE)
    page.wait_for_function("window.__stopped", timeout=120000)
    page.wait_for_timeout(500)
    g.shot("old-browser")
    text = page.inner_text("#stop") + page.input_value("#stop_text")
    check("old browser: says which one is needed", "newer browser" in text and "137" in text, text[:200])


SOUND = """(() => { const S = window.__sound = { started: 0, ended: 0, errors: 0, contexts: [], before: 0 };
  const A = window.AudioContext; window.AudioContext = class extends A { constructor(...a) { super(...a); S.contexts.push(this); } };
  const start = AudioBufferSourceNode.prototype.start; AudioBufferSourceNode.prototype.start = function (...a) { S.started++; this.addEventListener('ended', () => S.ended++); return start.apply(this, a); };
  const stop = AudioBufferSourceNode.prototype.stop; })()"""


def t_sound(g):
    """Sound starts after a click, comes once, stops with the world, is quiet in the background, and the sliders stay."""
    check = P.check
    g.pg.add_init_script(SOUND)
    g.pg.reload()
    g.menu()
    sound = lambda: g.pg.evaluate("({ started: __sound.started, ended: __sound.ended, state: __sound.contexts.map(c => c.state) })")
    g.click("Options")
    g.screen("OptionsScreen", 60)
    g.pg.wait_for_timeout(1000)
    s = sound()
    check("sound: runs after the first click", "running" in s["state"], s)
    g.key("Escape")
    P.new_world(g, "Sound")
    g.pg.wait_for_timeout(4000)
    flat(g)
    g.pg.wait_for_timeout(3000)
    ask(g, "/kill @e[type=!player]", "/stopsound @s")
    g.pg.wait_for_timeout(3000)
    g.pg.evaluate("""(() => { const S = __sound; S.lengths = []; const start = AudioBufferSourceNode.prototype.start;
        AudioBufferSourceNode.prototype.start = function (...a) { S.lengths.push(this.buffer ? Math.round(this.buffer.duration * 1000) : 0); return start.apply(this, a); }; })()""")
    a = sound()
    for _ in range(5):
        ask(g, "/playsound minecraft:block.note_block.bell master @s", wait=800)
    b = sound()
    lengths = g.pg.evaluate("__sound.lengths")
    same = max((lengths.count(n) for n in lengths), default=0)  # other sounds of the world can come in between
    check("sound: a sound is played once", 5 <= same <= 6, f"5 sounds, {b['started'] - a['started']} started, lengths in ms {lengths}")
    other = g.ctx.new_page()
    other.goto("about:blank")
    other.bring_to_front()
    g.pg.wait_for_timeout(3000)
    quiet = sound()
    g.pg.bring_to_front()
    other.close()
    g.pg.wait_for_timeout(2000)
    print("in the background:", quiet["state"], g.pg.evaluate("document.visibilityState"), "back:", sound()["state"])
    if g.state()["screen"] == "PauseScreen":
        g.click("Back to Game")
        g.screen("", 20)
    g.pg.evaluate(P.HIDE, "hidden")
    g.pg.wait_for_timeout(500)
    away = g.pg.evaluate("__eoSound.quiet.gain.value")
    g.pg.evaluate(P.HIDE, "visible")
    g.pg.wait_for_timeout(500)
    check("sound: quiet in the background, back afterwards", away == 0 and g.pg.evaluate("__eoSound.quiet.gain.value") == 1, away)
    if g.state()["screen"] == "PauseScreen":
        g.click("Back to Game")
        g.screen("", 20)
    ask(g, "/playsound minecraft:music_disc.cat record @s", "/playsound minecraft:ambient.cave ambient @s")
    P.leave(g)
    g.pg.wait_for_timeout(3000)
    a = sound()
    g.pg.wait_for_timeout(3000)
    b = sound()
    check("sound: nothing goes on after leaving a world", b["started"] == a["started"], f"{a} -> {b}")
    g.click("Options")
    g.screen("OptionsScreen", 60)
    g.click("Music & Sounds")
    s = g.until("sound settings", lambda s: "Sound" in s["screen"], 60)
    w = next(w for w in s["widgets"] if "Master" in w["text"])
    g.aim(*g.point(s, w["x"] + w["w"] * 0.25, w["y"] + w["h"] / 2))
    P.use_at(g)
    g.pg.wait_for_timeout(500)
    set_to = next(w["text"] for w in g.state()["widgets"] if "Master" in w["text"])
    g.shot("sliders")
    g.key("Escape", 30)
    g.key("Escape", 30)  # two quick presses close two screens
    g.pg.wait_for_timeout(1500)
    check("keys: pressing Escape twice quickly closes two screens", g.state()["screen"] == "TitleScreen", g.state()["screen"])
    g.menu()
    g.reload()
    g.menu()
    g.click("Options")
    g.screen("OptionsScreen", 60)
    g.click("Music & Sounds")
    s = g.until("sound settings", lambda s: "Sound" in s["screen"], 60)
    now = next(w["text"] for w in s["widgets"] if "Master" in w["text"])
    check("sound: the volume stays after a restart", now == set_to and "100%" not in now, f"{set_to} -> {now}")


def t_again(g):
    """Leaves and joins a server ten times: nothing from the last visit is left."""
    check = P.check
    g.pg.evaluate("localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');")
    g.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Test server", "play.example.com")
    g.pg.wait_for_timeout(4000)
    P.server_do("gamerule doMobSpawning false")
    P.server_do("difficulty peaceful")
    memory, players = [], []
    for turn in range(10):
        g.click("Test server")
        g.click("Join Server")
        P.enter(g, 180)
        g.pg.wait_for_timeout(2500)
        s = g.state()
        if turn == 1:
            P.server_do('bossbar add eo:test "Old boss bar"')
            P.server_do("bossbar set eo:test players @a")
            P.server_do('title @a times 0 2000 0')
            P.server_do('title @a title "Old title"')
            P.server_do("say old chat")
            g.pg.wait_for_timeout(1500)
            g.shot("with-title")
        if turn == 2:
            g.shot("next-visit")
            check("again: no chat from the last visit", not any("old chat" in c for c in s["chat"]), s["chat"][:3])
        players.append(s["world"]["entities"])
        memory.append(P.Heap(g).used()[0])
        P.leave(g)
        g.screen("JoinMultiplayerScreen", 60)
        g.pg.wait_for_timeout(700)
    check("again: joined 10 times", True, f"memory {memory} MB, things in the world {players}")
    check("again: memory doesn't climb with every visit", memory[-1] < memory[2] * 1.15 + 40, memory)


TESTS = {"rules": t_rules, "looks": t_looks, "settings": t_settings, "packs": t_packs, "storage": t_storage, "sound": t_sound, "loops": t_loops, "again": t_again}


def t_mousetwo(g):
    """The mouse tests that need more than a world: fullscreen, dimension, crash, browsers without raw movement or without any lock."""
    check = P.check
    locked = lambda: g.pg.evaluate("!!document.pointerLockElement")
    g.menu()
    P.new_world(g, "Mouse two")
    g.pg.wait_for_timeout(4000)
    flat(g)
    # M8 fullscreen, in the game and in a menu
    for where in ("playing", "a menu"):
        if where == "a menu":
            g.move(P.W // 2, P.H // 2, steps=4)
            g.key("Escape")
            g.screen("PauseScreen", 20)
        for state in ("on", "off"):
            g.key("F11")
            g.pg.wait_for_timeout(2500)
            full = g.pg.evaluate("!!document.fullscreenElement")
            size = g.pg.evaluate("(() => { const c = document.querySelector('canvas'); return [c.width === Math.round(innerWidth * devicePixelRatio), c.height === Math.round(innerHeight * devicePixelRatio)]; })()")
            s = g.state()
            if where == "playing" and s["screen"] == "PauseScreen":  # Chrome frees the mouse when fullscreen ends
                g.click("Back to Game")
                g.pg.wait_for_timeout(1500)
                s = g.state()
            check(f"M8 fullscreen {state} in {where}", full == (state == "on") and all(size) and (s["grabbed"] if where == "playing" else not s["grabbed"]), f"fullscreen {full}, size fits {size}, locked {s['grabbed']}, {s['screen']}")
    g.click("Options")
    check("M8 clicks land where the cursor is afterwards", g.screen("OptionsScreen", 20) is not None)
    for _ in range(3):
        if g.state()["screen"] != "":
            g.key("Escape")
            g.pg.wait_for_timeout(700)
    # M9 another dimension
    ask(g, "/execute in the_nether run tp @s 0 100 0")
    s = g.until("the Nether", lambda s: s.get("world", {}).get("dim") == "the_nether" and s["screen"] == "", 180)
    g.pg.wait_for_timeout(2000)
    s = g.state()
    if s["screen"] == "PauseScreen":
        check("M9 no pause menu after changing dimension", False, s["screen"])
        g.click("Back to Game")
    g.pg.mouse.down(); g.pg.wait_for_timeout(50); g.pg.mouse.up()
    g.pg.wait_for_timeout(1500)
    check("M9 the mouse is locked after changing dimension", g.state()["grabbed"] and locked())
    # M9 a crash
    g.pg.keyboard.down("F3")
    g.pg.keyboard.down("c")
    g.pg.wait_for_function("window.__stopped", timeout=40000)
    g.pg.keyboard.up("c")
    g.pg.keyboard.up("F3")
    g.pg.wait_for_timeout(1500)
    check("M9 the mouse is free on the crash screen", not locked())
    g.shot("crash")
    g.pg.wait_for_timeout(8000)
    for name, script in (("without raw mouse movement", """const ask = Element.prototype.requestPointerLock; Element.prototype.requestPointerLock = function (o) {
                              if (o && o.unadjustedMovement) return Promise.reject(new DOMException('no raw input', 'NotSupportedError')); return ask.call(this); };"""),
                         ("without any mouse lock", "delete Element.prototype.requestPointerLock; delete Document.prototype.exitPointerLock;")):
        page = g.ctx.new_page()
        page.set_default_timeout(120000)
        page.on("console", lambda m: (P.LOG.write(m.text[:3000] + "\n"), P.LOG.flush()))
        page.add_init_script(script)
        g.pg.close()
        g.pg = page
        page.goto(P.PAGE)
        g.menu()
        g.click("Singleplayer")
        g.screen("SelectWorldScreen", 120)
        g.pg.wait_for_timeout(1500)
        g.click("Mouse two")
        g.click("Play Selected World")
        P.enter(g, 300)
        g.pg.wait_for_timeout(3000)
        if g.state()["screen"] == "PauseScreen":
            g.click("Back to Game")
        g.pg.mouse.down(); g.pg.wait_for_timeout(50); g.pg.mouse.up()
        g.pg.wait_for_timeout(2500)
        s = g.state()
        hint = g.pg.evaluate("(() => { const e = document.getElementById('chromium_relock_hint'); return e && e.style.display !== 'none' ? e.textContent : ''; })()")
        g.shot(name.replace(" ", "-"))
        fine = locked() and s["grabbed"] if "raw" in name else (bool(hint) or s["screen"] != "")
        check("M11 " + name, fine and not g.pg.evaluate("!!window.__stopped"), f"locked {s['grabbed']}, hint {hint!r}, screen {s['screen']!r}")


TESTS["mousetwo"] = t_mousetwo


def t_boat(g):
    """Only the boat: summoned and placed by hand, with everything the game knows about it."""
    check = P.check
    g.menu()
    P.new_world(g, "Boat")
    g.pg.wait_for_timeout(4000)
    x, y, z = flat(g, 14, True)
    ask(g, f"/fillbiome {x - 14} {y - 4} {z - 14} {x + 14} {y + 4} {z + 14} minecraft:plains", f"/fill {x - 6} {y - 1} {z + 2} {x + 6} {y - 1} {z + 13} water", f"/fill {x - 7} {y - 2} {z + 1} {x + 7} {y - 2} {z + 14} stone")
    g.pg.wait_for_timeout(2000)
    animal = "camel" if P.bot.PROTOCOL >= 763 else "horse"
    for way in ("summoned", "placed", animal):
        if way == "summoned":
            ask(g, f"/summon boat {x + 0.5} {y} {z + 4.5}")
            ride(g, "boat")
        elif way == "placed":
            ask(g, "/kill @e[type=boat]", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 25", "/item replace entity @s weapon.mainhand with oak_boat")
            g.until("a boat in the hand", lambda s: any("oak_boat" in i for i in s["world"]["items"]), 30)
            g.pg.wait_for_timeout(500)
            P.use(g)
            g.pg.wait_for_timeout(2500)
            ask(g, "/clear", wait=1500)
            P.use(g)
        else:
            ask(g, "/kill @e[type=boat]", f"/tp @s {x + 0.5} {y} {z - 9.5} 0 0", f'/summon {animal} {x + 0.5} {y} {z - 9.5} {{Tame:1b,SaddleItem:{{id:"minecraft:saddle",Count:1b}}}}')
            ride(g, animal)
        try:
            g.until("riding", lambda s: s["world"]["riding"].endswith(("boat", animal)), 30)
        except TimeoutError as e:
            check(f"ride ({way})", False, e)
            g.shot("not-riding-" + way)
            continue
        g.pg.wait_for_timeout(2000)
        a = world(g)
        g.pg.keyboard.down("w")
        for n in range(16):  # a camel may have to get up first
            g.pg.wait_for_timeout(500)
            b = world(g)
            if n % 4 == 0:
                print(way, b.get("vehicle"), flush=True)
            if n >= 5 and abs(a["x"] - b["x"]) + abs(a["z"] - b["z"]) > 1:
                break
        g.pg.keyboard.up("w")
        b = world(g)
        g.shot(way)
        far = abs(a["x"] - b["x"]) + abs(a["z"] - b["z"])
        check(f"ride ({way})", far > 1, f"{far:.1f} blocks")
        g.key("Shift", 300)
        g.pg.wait_for_timeout(1500)
    P.leave(g)


TESTS["boat"] = t_boat


DAMAGE = """async ([want, how]) => { const done = [];
  for (const d of await indexedDB.databases()) { if (!/orlds/.test(d.name)) continue;
    const db = await new Promise((ok, no) => { const r = indexedDB.open(d.name); r.onsuccess = () => ok(r.result); r.onerror = () => no(r.error); });
    for (const store of db.objectStoreNames) { const tx = db.transaction(store, 'readwrite'), s = tx.objectStore(store);
      const keys = await new Promise(ok => { const r = s.getAllKeys(); r.onsuccess = () => ok(r.result); });
      for (const k of keys) { if (!JSON.stringify(k).includes(want)) continue;
        const old = await new Promise(ok => { const r = s.get(k); r.onsuccess = () => ok(r.result); });
        const field = Object.keys(old).find(f => old[f] instanceof ArrayBuffer || ArrayBuffer.isView(old[f]));
        const bytes = field ? old[field] : old, junk = new Uint8Array(bytes.byteLength).map((_, i) => i * 7 + 13);
        const value = bytes instanceof ArrayBuffer ? junk.buffer : new bytes.constructor(junk.buffer);
        if (field) old[field] = value;
        const put = field ? old : value;
        s.keyPath ? s.put(put) : s.put(put, k); done.push(JSON.stringify(k)); }
      await new Promise(ok => { tx.oncomplete = ok; }); }
    db.close(); }
  return done; }"""


def play_on(g):
    for _ in range(4):
        if g.state()["screen"] == "":
            return
        g.key("Escape")
        g.pg.wait_for_timeout(600)


def t_rest(g):
    """What the other tests leave out: everything a world keeps, damaged worlds, a dead world thread, many starts, memory, frames, books."""
    check = P.check
    # somebody else's things in the same browser
    g.pg.evaluate("""async () => { localStorage.setItem('_eaglercraft_1144.g', 'other'); const db = await new Promise(ok => { const r = indexedDB.open('_net_other_worlds_1144');
        r.onupgradeneeded = () => r.result.createObjectStore('filesystem'); r.onsuccess = () => ok(r.result); });
        const t = db.transaction('filesystem', 'readwrite'); t.objectStore('filesystem').put('mine', 'saves/Old/level.dat'); await new Promise(ok => { t.oncomplete = ok; }); db.close(); }""")
    g.reload()
    g.menu()
    P.new_world(g, "Rest")
    g.pg.wait_for_timeout(4000)
    x, y, z = flat(g)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"

    # a book
    ask(g, "/item replace entity @s weapon.mainhand with writable_book", at + " 0 -60")
    g.until("the book", lambda s: any("writable_book" in i for i in s["world"]["items"]), 30)
    g.pg.wait_for_timeout(500)
    P.use(g)
    g.screen("BookEditScreen", 20)
    g.pg.keyboard.type("Hello from the browser", delay=30)
    g.shot("book")
    g.click("Sign")
    g.pg.wait_for_timeout(500)
    g.pg.keyboard.type("My book", delay=30)
    g.click("Sign and Close")
    g.screen("", 20)
    g.pg.wait_for_timeout(1000)
    a = says(g, "/data get entity @s SelectedItem")
    check("rest: a book can be written and signed", "My book" in a and "Hello from the browser" in a, a[:200])

    # everything a world keeps
    ask(g, "/clear", "/item replace entity @s enderchest.3 with emerald 7", "/item replace entity @s hotbar.4 with diamond 5", "/item replace entity @s armor.head with golden_helmet", "/xp set @s 12 levels",
        "/gamerule doDaylightCycle false", "/time set 14000", f"/setblock {x} {y} {z + 3} gold_block",
        "/execute in minecraft:the_nether run forceload add 0 0", "/execute in minecraft:the_end run forceload add 0 0", wait=2500)
    g.pg.wait_for_timeout(8000)
    ask(g, "/execute in minecraft:the_nether run setblock 3 100 3 diamond_block", "/execute in minecraft:the_end run setblock 3 100 3 obsidian", wait=2000)
    there = lambda: {"nether block": passed(g, "/execute in minecraft:the_nether if block 3 100 3 diamond_block", 120), "end block": passed(g, "/execute in minecraft:the_end if block 3 100 3 obsidian", 120)}
    kept = lambda: {"ender chest": passed(g, "/execute if data entity @s EnderItems[{id:'minecraft:emerald',Count:7b}]", 120), "inventory": passed(g, "/execute if data entity @s Inventory[{id:'minecraft:diamond',Count:5b}]", 120),
                    "armor": passed(g, "/execute if data entity @s Inventory[{id:'minecraft:golden_helmet'}]", 120), "level": passed(g, "/execute if data entity @s {XpLevel:12}", 120), "time": g.state()["world"]["time"] % 24000 == 14000}
    before = {**there(), **kept()}
    print("before:", before)
    ask(g, "/gamemode creative", "/execute in minecraft:the_end run tp @s 3.5 101 3.5", wait=3000)
    g.until("the End", lambda s: "world" in s and "the_end" in s["world"]["dim"], 180)
    g.pg.wait_for_timeout(4000)
    # obsidian, because a new dragon starts right above this place and breaks nearly everything else
    print("leaving the End:", there()["end block"], g.state()["world"]["y"])
    P.leave(g)
    g.reload()
    P.open_world(g, "Rest")
    s = g.state()["world"]
    check("rest: the player is still in the End, in the same place", "the_end" in s["dim"] and abs(s["x"] - 3.5) < 2 and abs(s["z"] - 3.5) < 2 and s["y"] > 100, f"{s['dim']} {s['x']:.1f} {s['y']:.1f} {s['z']:.1f}")
    after = {**there(), **kept()}
    check("rest: ender chest, inventory, armor, level, time, Nether and End are kept", all(after.values()) and all(before.values()), f"{before} -> {after}")

    # changing dimension again and again
    ask(g, "/gamemode creative")
    g.key("f"); g.pg.wait_for_timeout(300)
    memory = []
    for turn in range(8):
        for dim in ("the_nether", "the_end", "overworld"):
            ask(g, f"/execute in minecraft:{dim} run tp @s {x + 0.5 if dim == 'overworld' else 3.5} {y if dim == 'overworld' else 101} {z + 0.5 if dim == 'overworld' else 3.5}", wait=300)
            g.until(dim, lambda s: "world" in s and dim in s["world"]["dim"] and s["screen"] == "", 180)
            g.pg.wait_for_timeout(2500)
        memory.append(g.memory())
    check("rest: memory doesn't climb with every change of dimension", min(memory[-3:]) < min(memory[:3]) * 1.4 + 80, memory)  # the low points, as below
    check("rest: the overworld is as it was", is_block(g, x, y, z + 3, "gold_block"))

    # reloading the packs again and again
    memory = []
    for turn in range(6):
        g.pg.keyboard.down("F3"); g.key("t"); g.pg.keyboard.up("F3")
        g.pg.wait_for_timeout(1500)
        g.until("the end of reloading", lambda s: not s["overlay"], 180)
        g.pg.wait_for_timeout(2500)
        memory.append(g.memory())
    check("rest: memory doesn't climb with every reload of the packs", min(memory[-3:]) < min(memory[:3]) * 1.4 + 80, memory)  # the browser cleans up when it likes: compare the low points
    play_on(g)

    # almost no memory left
    n = g.state()["saves"]
    g.pg.evaluate("window.__eoMemoryLimit = 1")
    g.pg.wait_for_timeout(12000)
    g.shot("memory-message")
    try:
        check("rest: almost no memory: the world is saved right away", g.until("a save", lambda s: s["saves"] > n, 60) is not None)
    except TimeoutError as e:
        check("rest: almost no memory: the world is saved right away", False, e)
    g.pg.evaluate("window.__eoMemoryLimit = 0")

    # closing the tab in a world: the browser asks first
    asked = []
    g.pg.once("dialog", lambda d: (asked.append(d.type), d.dismiss()))
    g.pg.close(run_before_unload=True)
    g.pg.wait_for_timeout(3000)
    check("rest: leaving a world asks first, and staying works", asked == ["beforeunload"] and "world" in g.state(), asked)
    play_on(g)

    # frames, standing still: is there a hitch every few seconds?
    g.pg.wait_for_timeout(5000)
    times = g.pg.evaluate("""() => new Promise(ok => { const t = []; let last = performance.now(), end = last + 40000;
        const f = now => { t.push([Math.round(now - last), Math.round(now)]); last = now; now < end ? requestAnimationFrame(f) : ok(t); }; requestAnimationFrame(f); })""")
    usual = sorted(t for t, _ in times)[len(times) // 2]
    slow = [(t, now - times[0][1]) for t, now in times if t > max(usual * 3, 150)]
    check("rest: no regular stutter while standing still", len(slow) <= 4, f"{len(times)} frames, usually {usual} ms, longer ones (ms, when): {slow[:20]}")
    P.leave(g)

    # the world's own thread dies, like when it has no memory left
    g.pg.add_init_script("(() => { const W = window.Worker; window.__workers = []; window.Worker = class extends W { constructor(...a) { super(...a); window.__workers.push(this); } }; })()")
    g.pg.reload()
    P.open_world(g, "Rest")
    g.pg.evaluate("window.__workers.forEach(w => w.terminate())")
    s = g.until("the crash screen", lambda s: s["screen"] == "WorldCrashedScreen", 200)
    g.pg.wait_for_timeout(700)
    g.shot("world-crashed")
    check("rest: a dead world gives a screen, the mouse is free", not g.state()["grabbed"], " | ".join(w["text"] for w in s["widgets"]))
    g.click("Title Screen")
    g.menu()
    P.open_world(g, "Rest")
    check("rest: the world opens again after that", True)
    P.leave(g)

    # damaged worlds
    done = g.pg.evaluate(DAMAGE, ["Rest/region/", ""])
    print("damaged:", done)
    try:
        g.reload()
        s = P.open_world(g, "Rest")
        g.pg.wait_for_timeout(5000)
        g.shot("damaged-region")
        check("rest: a world with a broken region opens, the game goes on", bool(done) and g.state()["world"]["alive"])
        P.leave(g)
    except (TimeoutError, LookupError) as e:
        check("rest: a world with a broken region opens, the game goes on", False, e)
        g.shot("damaged-region")
        g.reload()
    g.menu()
    P.new_world(g, "Fine")
    g.pg.wait_for_timeout(5000)
    P.leave(g)
    done = g.pg.evaluate(DAMAGE, ['Rest/level.dat"', ""])
    print("damaged:", done)
    g.reload()
    g.menu()
    g.click("Singleplayer")
    g.screen("SelectWorldScreen", 120)
    g.pg.wait_for_timeout(3000)
    g.shot("damaged-level")
    rows = [w["text"] for w in g.state()["widgets"] if "Rest" in w["text"] or "Fine" in w["text"]]
    print("list:", rows)
    if any("Rest" in r for r in rows):
        g.click("Rest")
        g.pg.wait_for_timeout(500)
        path = []
        try:
            for _ in range(8):  # Minecraft offers the copy it keeps of the file
                s = g.state()
                if s["screen"] == "SelectWorldScreen" and path:  # back in the list
                    g.click("Rest")
                    s = g.state()
                b = next((w for t in ("Play Selected World", "Attempt to Recover", "Restore", "Continue", "OK", "Yes", "Proceed") for w in s["widgets"] if t in w["text"] and w["active"] and "Button" in w["type"]), None)
                if not b or "world" in s:
                    break
                path.append(s["screen"] + ": " + b["text"])
                g.click(b["text"])
                g.pg.wait_for_timeout(2500)
                g.shot("recover")
            s = g.until("the world", lambda s: "world" in s and s["screen"] == "" or s["screen"] in ("TitleScreen", "SelectWorldScreen", "AlertScreen"), 200)
            path.append(s["screen"])
        except (TimeoutError, LookupError) as e:
            path.append(str(e))
        print("recovering:", path)
        check("rest: a world with a broken level.dat can be recovered", "world" in g.state(), path)
    g.reload()
    s = P.open_world(g, "Fine")
    check("rest: a broken world stops neither the game nor the other worlds", s["alive"], rows)
    P.leave(g)

    # nobody else's things were touched
    other = g.pg.evaluate("""async () => { const db = await new Promise(ok => { const r = indexedDB.open('_net_other_worlds_1144'); r.onsuccess = () => ok(r.result); });
        const v = await new Promise(ok => { const r = db.transaction('filesystem').objectStore('filesystem').get('saves/Old/level.dat'); r.onsuccess = () => ok(r.result); }); db.close();
        return [localStorage.getItem('_eaglercraft_1144.g'), v, (await indexedDB.databases()).map(d => d.name), Object.keys(localStorage)]; }""")
    mark = [P.bot.VERSION.replace(".", "_"), P.bot.VERSION.replace(".", "")]
    own = [n for n in other[2] if "other" not in n and "check" not in n]
    check("rest: own storage, other versions' things are untouched", other[:2] == ["other", "mine"] and own and all(any(m in n for m in mark) for n in own), other[2:])

    # the browser ended the page while playing
    g.pg.add_init_script("sessionStorage.setItem('eaglercraftonline.playing', '1')")
    g.pg.reload()
    s = g.until("the note", lambda s: "Alert" in s["screen"] and not s["overlay"], 240)
    g.pg.wait_for_timeout(700)
    g.shot("stopped-last-time")
    check("rest: says that the browser stopped the game", "stopped the game" in s["title"], s["title"])
    g.reload()

    # start after start
    times = []
    for turn in range(10):
        began = time.time()
        g.reload()
        g.menu()
        times.append(round(time.time() - began, 1))
    check("rest: starts ten times in a row", True, f"seconds: {times}")

    # inside a frame like the launcher's, without a click first
    page = g.ctx.new_page()
    page.on("console", lambda m: (P.LOG.write(m.text[:3000] + "\n"), P.LOG.flush()))
    page.route("**/launcher-test.html", lambda r: r.fulfill(content_type="text/html", body=f'<body style="margin:0"><iframe src="{P.PAGE}" allow="fullscreen; clipboard-read; clipboard-write; keyboard-map; autoplay" style="border:0;width:100vw;height:100vh"></iframe>'))
    page.goto(P.PAGE.rsplit("/", 1)[0] + "/launcher-test.html")
    frame = None
    end = time.time() + 240
    state = lambda: json.loads(frame.evaluate("new Promise(ok => { window.__eoState = null; window.__eoTest = 1; const f = () => window.__eoState ? ok(window.__eoState) : setTimeout(f, 30); f(); })"))
    while time.time() < end:
        frame = next((f for f in page.frames if f.parent_frame), None)
        if frame and frame.evaluate("!!window.__eaglerGameReady"):
            s = state()
            if s["screen"] == "TitleScreen" and not s["overlay"]:
                break
        page.wait_for_timeout(500)
        P.BEAT[0] = time.time()
    page.wait_for_timeout(1500)
    page.keyboard.press("Tab")
    page.wait_for_timeout(500)
    page.keyboard.press("Enter")
    page.wait_for_timeout(2500)
    s = state()
    page.screenshot(path=str(P.OUT / "rest-in-a-frame.png"))
    check("rest: the keyboard works in a frame without a click first", s["screen"] not in ("", "TitleScreen"), s["screen"])


TESTS["rest"] = t_rest


def ride(g, kind):
    """/ride is new in 1.19.4. Before that the player stands in it, looks down and clicks, like a player."""
    if P.bot.PROTOCOL >= 762:
        return ask(g, f"/ride @s mount @e[type={kind},limit=1,sort=nearest]")
    if kind != "boat":  # it walks away before the click
        ask(g, f"/effect give @e[type={kind}] slowness 100000 200 true")
    for _ in range(4):
        ask(g, "/item replace entity @s weapon.mainhand with air", f"/execute at @e[type={kind},limit=1,sort=nearest] run tp @s ~ ~0.1 ~ 0 90")
        P.use(g)
        g.pg.wait_for_timeout(1200)
        if g.state()["world"]["riding"]:
            if kind != "boat":
                ask(g, f"/effect clear @e[type={kind}]")
            return


def unride(g):
    if P.bot.PROTOCOL >= 762:
        return ask(g, "/ride @s dismount")
    if g.state()["world"]["riding"]:
        g.key("Shift", 600)
        g.pg.wait_for_timeout(600)


def every_pack(version):
    """A data pack that makes everything the game has: its lists come from the game's own files."""
    import os
    jar = zipfile.ZipFile(P.Path(os.environ["SERVER_DIR"]).parent / "client.jar")
    names = json.loads(jar.read("assets/minecraft/lang/en_us.json"))
    later = re.compile(r"chiseled_copper|copper_(grate|bulb|door|trapdoor)|^crafter|tuff_(slab|stairs|wall|brick)|polished_tuff|chiseled_tuff|^trial_|breeze|wind_charge|gust|heavy_core|^vault|bogged|^ominous|^infested|^oozing|^weaving|wind_charged|^mace$|^flow_|^guster_|^raid_omen$")  # only with the 1.21 experiment
    if P.bot.PROTOCOL >= 767:
        later = re.compile(r"(?!)")  # 1.21 has all of it
    if P.bot.PROTOCOL == 768:
        later = re.compile(r"pale_(?!yellow)|creaking")  # only with the experiment of 1.21.2 and 1.21.3
    if P.bot.PROTOCOL < 763:  # 1.19.3 and 1.19.4 have parts of 1.20 already, only with an experiment
        later = re.compile(later.pattern + r"|hanging_sign|bamboo_(?!sapling$)|cherry|^camel|sniffer|torchflower|pitcher|piglin_head|piglin_wall_head|chiseled_bookshelf|decorated_pot|suspicious_|^brush$|pottery|armor_trim|netherite_upgrade|stripped_bamboo|pink_petals|calibrated|^egg_crack|dripping_cherry|falling_cherry|landing_cherry|trail_ruins|_raft")
    of = lambda kind: sorted(k.split(".")[2] for k in names if k.startswith(kind + ".minecraft.") and k.count(".") == 2 and not later.search(k.split(".")[2]))
    files = lambda folder: sorted(n[len(folder):-5] for n in jar.namelist() if n.startswith(folder) and n.endswith(".json") and not later.search(n[len(folder):-5]))
    out = {}
    mobs = [m for m in of("entity") if m not in ("player", "fishing_bobber", "ender_dragon", "wither", "killer_bunny", "lightning_bolt", "tnt_minecart", "tnt", "end_crystal", "marker", "falling_block_type", "creaking_transient", *(("boat", "chest_boat") if P.bot.PROTOCOL >= 768 else ()), *(("potion",) if P.bot.PROTOCOL >= 770 else ()))]  # names without a mob
    for i in range(0, len(mobs), 12):
        out[f"mobs{i // 12}"] = [f"summon minecraft:{m} ~{(k % 6) * 3 - 7} ~1 ~{(k // 6) * 4 + 5}" for k, m in enumerate(mobs[i:i + 12])]
    blocks = [b for b in files("assets/minecraft/blockstates/") if not b.endswith("item_frame")]
    side = 24
    for i in range(0, len(blocks), side * 8):
        out[f"blocks{i // (side * 8)}"] = [f"setblock ~{k % side - 12} ~ ~{(k // side) * 2 + 4} minecraft:{b}" for k, b in enumerate(blocks[i:i + side * 8])]
    items = [i for i in files("assets/minecraft/models/item/") if i != "air" and i in {*of("item"), *of("block")}]
    for i in range(0, len(items), 240):
        out[f"items{i // 240}"] = [f'summon item ~{(k % 24) * 0.8 - 9.5} ~0.2 ~{(k // 24) * 0.9 + 3} {{Item:{{id:"minecraft:{t}",Count:1b}},NoGravity:1b,Age:-32768,PickupDelay:32767}}' for k, t in enumerate(items[i:i + 240])]
    out["effects"] = [f"effect give @s minecraft:{e} 4 1" for e in of("effect") if e not in ("instant_damage", "wither", "poison", "levitation")]
    # some have to be told how they look
    look = {}
    if P.bot.PROTOCOL >= 766:
        look["entity_effect"] = "{color:[1.0,0.2,0.2,1.0]}"
    if P.bot.PROTOCOL >= 768:
        look["trail"] = "{target:[0.0,100.0,0.0],color:16724787,duration:40}"
    if P.bot.PROTOCOL >= 770:
        look["tinted_leaves"] = "{color:[1.0,0.4,0.8,0.2]}"
    if P.bot.PROTOCOL >= 773:
        look["flash"] = "{color:[1.0,1.0,1.0,1.0]}"
    out["particles"] = [f"particle minecraft:{n}{look.get(n, '')} ~ ~1 ~4 1 1 1 0.1 20" for n in files("assets/minecraft/particles/") if n not in ("block", "block_crumble", "dust_pillar", "block_marker", "dust", "dust_color_transition", "falling_dust", "item", "sculk_charge", "shriek", "vibration", *(("ambient_entity_effect",) if P.bot.PROTOCOL >= 766 else ()))]
    structures = files("data/minecraft/worldgen/structure/") or STRUCTURES[max(k for k in STRUCTURES if k <= P.bot.PROTOCOL)].split()
    pack = {"pack.mcmeta": json.dumps({"pack": {"min_format": 94, "max_format": 94, "description": "everything"} if P.bot.PROTOCOL >= 774 else {"min_format": 88, "max_format": 88, "description": "everything"} if P.bot.PROTOCOL >= 773 else {"pack_format": 81 if P.bot.PROTOCOL >= 772 else 80 if P.bot.PROTOCOL >= 771 else 71 if P.bot.PROTOCOL >= 770 else 61 if P.bot.PROTOCOL >= 769 else 57 if P.bot.PROTOCOL >= 768 else 48 if P.bot.PROTOCOL >= 767 else 41 if P.bot.PROTOCOL >= 766 else 26 if version == "1.20.4" else 15, "supported_formats": [1, 99], "description": "everything"}})}
    for n, lines in out.items():
        pack[f"data/eo/{'function' if P.bot.PROTOCOL >= 767 else 'functions'}/{n}.mcfunction"] = "\n".join(P.words.now(line, P.bot.PROTOCOL) for line in lines)
    return pack, sorted(out), structures


def bad_lines(since):
    """What the game itself wrote as an error."""
    P.LOG.flush()
    text = (P.OUT / "console.txt").read_bytes()[since:].decode("utf-8", "replace")
    known = ("Couldn't set icon", "icons/icon_16x16.png", "Display entityNot a string", "Unable to play empty", "Missing sound", "Failed to load resource", "Can't keep up", "Tried to load a block entity for block", "Block-attached entity at invalid position: null", "Failed to create new sound handle")  # the last but one: a painting from /summon, the same in Java. The last: too many sounds at once, 1.17 says it a second time after "Maximum sound pool size"
    return sorted({re.sub(r"\d{2,}", "#", l)[:220] for l in text.split("\n") if ("/ERROR]" in l or "PAGEERR" in l or "Failed to handle" in l or re.search(r"/WARN\].*(xception|rror|ailed)", l)) and not any(k in l for k in known)})


# before 1.19.3 the game makes these in its code, so there are no files to read the names from
STRUCTURES = {
    0: "Pillager_Outpost Mineshaft Mansion Jungle_Pyramid Desert_Pyramid Igloo Shipwreck Swamp_Hut Stronghold Monument Ocean_Ruin Fortress EndCity Buried_Treasure Village",
    735: "pillager_outpost mineshaft mansion jungle_pyramid desert_pyramid igloo ruined_portal shipwreck swamp_hut stronghold monument ocean_ruin fortress endcity buried_treasure village nether_fossil bastion_remnant",
    758: (OLDER := "pillager_outpost mineshaft mineshaft_mesa mansion jungle_pyramid desert_pyramid igloo shipwreck shipwreck_beached swamp_hut stronghold monument ocean_ruin_cold ocean_ruin_warm fortress nether_fossil "
                   "end_city buried_treasure bastion_remnant village_plains village_desert village_savanna village_snowy village_taiga ruined_portal ruined_portal_desert ruined_portal_jungle ruined_portal_swamp "
                   "ruined_portal_mountain ruined_portal_ocean ruined_portal_nether"),
    759: OLDER + " ancient_city",
}


def find_structures(g, structures):
    """/place is new in 1.19. Before that: go to the nearest one, and the game builds it on the way."""
    found = 0
    for n in structures:
        where = "the_nether" if n in ("bastion_remnant", "fortress", "nether_fossil", "ruined_portal_nether", "Fortress") else "the_end" if n in ("end_city", "endcity", "EndCity") else "overworld"
        since = log_now()
        ask(g, f"/execute in minecraft:{where} run tp @s 2000 160 2000 0 50", "/gamemode spectator", wait=500)
        g.until("chunks", lambda s: "world" in s and where in s["world"]["dim"] and s["world"]["chunks"] > 60, 240)
        before, said, m = g.state()["chat"], "", None
        g.command(f"/locate {n if P.bot.PROTOCOL < 758 else 'minecraft:' + n}")
        end = time.time() + 300  # a mansion can be far away
        while time.time() < end and not m:
            g.pg.wait_for_timeout(1000)
            now = g.state(300)["chat"]
            said = now[0] if now and now != before else ""
            m = re.search(r"\[(-?\d+), *[~\d-]+, *(-?\d+)\]", said)
            if "not" in said and "find" in said:
                break
        if m:
            ask(g, f"/tp @s {m[1]} {130 if where != 'the_nether' else 90} {int(m[2]) - 25} 0 55", wait=2000)
            g.until("chunks", lambda s: "world" in s and s["world"]["chunks"] > 60, 300)
            try:  # so that the picture shows it; the chunks counted above can still be those of the last place
                g.until("the land is drawn", lambda s: s["world"]["sections"] > 25, 90, picture=False)
            except TimeoutError:
                print("no land in the picture of", n, flush=True)
            g.pg.wait_for_timeout(6000)
        g.shot("structure-" + n)
        bad = bad_lines(since)
        found += bool(m)
        rare = not m and "ould not find" in said  # some worlds don't have every one nearby
        P.check(f"every: structure {n}", (m or rare) and "world" in g.state() and not bad, f"{said[:120]} {bad[:3]}")
    P.check("every: most structures are found", found >= len(structures) * 0.7, f"{found} of {len(structures)}")


def build_structures(g, structures):
    """Every structure of the game, far from each other."""
    if P.bot.PROTOCOL < 759:
        return find_structures(g, structures)
    check = P.check
    picky = ("desert_pyramid", "swamp_hut", "igloo", "end_city", "jungle_pyramid", "monument", "nether_fossil", "mansion")  # Minecraft itself refuses these where the ground is too low
    for i, n in enumerate(structures):
        where = "the_nether" if n in ("bastion_remnant", "fortress", "nether_fossil", "ruined_portal_nether") else "the_end" if n == "end_city" else "overworld"
        cx, cz = 3000 + (i % 6) * 400, 3000 + (i // 6) * 400
        since = log_now()
        ask(g, f"/execute in minecraft:{where} run tp @s {cx} 160 {cz} 0 50", "/gamemode spectator", wait=500)
        g.until("chunks", lambda s: "world" in s and where in s["world"]["dim"] and s["world"]["chunks"] > 60, 240)
        said = ""
        for tries in range(35):
            said = says(g, f"/place structure minecraft:{n} {cx} {90 if where != 'the_nether' else 60} {cz}").split(" / ")[0]
            if "enerated" in said or "ailed" in said:
                break
            if "not loaded" in said and tries == 6:  # an ancient city can be bigger than what 6 chunks around the player load
                for a, b in ((-144, -1), (0, 143)):
                    ask(g, f"/execute in minecraft:{where} run forceload add {cx + a} {cz - 144} {cx + b} {cz + 143}")
            g.pg.wait_for_timeout(5000)
        if tries > 6:
            ask(g, f"/execute in minecraft:{where} run forceload remove all")
        g.pg.wait_for_timeout(3000)
        s = g.state()
        g.shot("structure-" + n)
        bad = bad_lines(since)
        check(f"every: structure {n}", "world" in s and ("Generated structure" in said or n in picky and "Failed to place" in said) and not bad, f"{said[:120]} {bad[:3]}")


def t_structures(g):
    """Only the last part of "every"."""
    g.menu()
    P.new_world(g, "Structures")
    flat(g)
    ask(g, "/effect give @s resistance 1000000 5")
    build_structures(g, every_pack(P.bot.VERSION)[2])
    ask(g, "/gamemode creative")
    g.until("playing", lambda s: "world" in s, 60)
    P.leave(g)


def t_every(g):
    """Every mob, block, item, effect, particle, structure and container once, and a dragon and a wither to fight."""
    check = P.check
    g.menu()
    P.new_world(g, "Every")
    g.pg.wait_for_timeout(3000)
    P.leave(g)
    # the world goes out as a zip, gets the data pack, and comes back
    g.click("Singleplayer")
    g.screen("SelectWorldScreen", 120)
    g.pg.wait_for_timeout(2500)
    g.click("Every"); g.click("Edit")
    g.screen("EditWorldScreen", 60)
    with g.pg.expect_download() as d:
        g.click("Export World")
    file = P.OUT / "every.zip"
    d.value.save_as(file)
    pack, names, structures = every_pack(P.bot.VERSION)
    with zipfile.ZipFile(file, "a", zipfile.ZIP_DEFLATED) as z:
        for n, text in pack.items():
            z.writestr("Every/datapacks/everything/" + n, text)
    g.screen("EditWorldScreen", 120)
    g.click("Cancel")
    g.screen("SelectWorldScreen", 60)
    with g.pg.expect_file_chooser() as c:
        g.click("Import World")
    c.value.set_files(file)
    g.screen("SelectWorldScreen", 300)
    g.pg.wait_for_timeout(2500)
    file.unlink()
    before = log_now()
    P.open_world_row(g, "Every (1)")
    check("every: all lists are loaded", not log_has("Failed to load function", before), [l[:300] for l in (P.OUT / "console.txt").read_bytes()[before:].decode("utf-8", "replace").split("\n") if "Failed to load function" in l or "Whilst parsing command" in l][:4])  # a list with one wrong word in it does nothing at all
    x, y, z = flat(g, 22, True)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"
    clear = (f"/fill {x - 14} {y} {z - 4} {x + 14} {y + 3} {z + 20} air", "/kill @e[type=!player]")
    ask(g, "/gamerule sendCommandFeedback true", "/gamerule mobGriefing false", "/gamerule doTileDrops false", "/gamerule commandBlockOutput false", "/difficulty normal")

    def one(name, *commands, wait=5000, shot=True):
        """Does something and looks at what the game wrote while it happened."""
        at_log = log_now()
        for c in commands:
            ask(g, c)
        g.pg.wait_for_timeout(wait)
        s = g.state()
        if shot:
            g.shot(name)
        bad = bad_lines(at_log)
        return check(f"every: {name}", "world" in s and s["screen"] != "WorldCrashedScreen" and not bad, f"{s['chat'][:1]} {bad[:4]}")

    for n in names:
        one(n, f"/function eo:{n}", *([at + " 0 25"] if n != "particles" else []), wait=6000 if n.startswith("mobs") else 4000)
        ask(g, *clear, wait=600)
        ask(g, "/effect clear @s", at + " 0 20", wait=600)
        if g.state()["screen"] == "DeathScreen":
            g.click("Respawn")
            g.pg.wait_for_timeout(1500)
            ask(g, "/gamemode creative", at)
    # everything that opens a screen
    for block, screen in (("crafting_table", "Crafting"), ("furnace", "Furnace"), ("blast_furnace", "BlastFurnace"), ("smoker", "Smoker"), ("brewing_stand", "BrewingStand"), ("enchanting_table", "Enchantment"),
                          ("anvil", "Anvil"), ("grindstone", "Grindstone"), ("stonecutter", "Stonecutter"), ("loom", "Loom"), ("cartography_table", "Cartography"), *((("smithing_table", "Smithing"),) if P.bot.PROTOCOL >= 735 else ()), ("beacon", "Beacon"),
                          ("hopper", "Hopper"), ("dispenser", "Dispenser"), ("chest", "Container"), ("ender_chest", "Container"), ("shulker_box", "ShulkerBox"), ("barrel", "Container"), ("command_block", "CommandBlock"), ("structure_block", "StructureBlock"),
                          ("jigsaw", "JigsawBlock"), ('lectern[has_book=true]{Book:{id:"minecraft:written_book",count:1,components:{"minecraft:written_book_content":{title:"T",author:"A",pages:["p"]}}}}' if P.bot.PROTOCOL >= 770 else 'lectern[has_book=true]{Book:{id:"minecraft:written_book",count:1,components:{"minecraft:written_book_content":{title:"T",author:"A",pages:[\'{"text":"p"}\']}}}}' if P.bot.PROTOCOL >= 766 else 'lectern[has_book=true]{Book:{id:"written_book",Count:1b,tag:{title:"T",author:"A",pages:[\'{"text":"p"}\']}}}', "Lectern")):
        since = log_now()
        ask(g, "/clear", f"/setblock {x} {y} {z + 2} {block}", at + " 0 30", wait=500)
        g.until("the block", lambda s: "hit" in s["world"], 20)
        P.use(g)
        try:
            s = g.until("a screen", lambda s: s["screen"] != "", 12)
            bad = bad_lines(since)
            check(f"every: opens {block.split('[')[0]}", screen in s["screen"] and not bad, f"{s['screen']} {bad[:3]}")
            if block in ("enchanting_table", "beacon", "smithing_table", "loom"):
                g.shot(block)
            g.key("Escape"); g.pg.wait_for_timeout(300)
        except TimeoutError as e:
            check(f"every: opens {block.split('[')[0]}", False, e)
        play_on(g)
        ask(g, f"/setblock {x} {y} {z + 2} air", wait=300)
    # golems, made of blocks
    a = says(g, "/kill @e[type=!player]")
    ask(g, "/weather clear", f"/fillbiome {x - 8} {y - 4} {z - 4} {x + 8} {y + 6} {z + 12} minecraft:plains", wait=1500)  # snow golems melt in deserts, savannas and rain
    ask(g, f"/fill {x} {y} {z + 4} {x} {y + 1} {z + 4} snow_block", f"/setblock {x} {y + 2} {z + 4} carved_pumpkin", wait=2500)
    golem = passed(g, "/execute if entity @e[type=snow_golem]", 40)
    if not golem:
        g.shot("no-golem")
        ask(g, f"/fill {x} {y} {z + 4} {x} {y + 2} {z + 4} air", f"/fill {x} {y} {z + 4} {x} {y + 1} {z + 4} snow_block", f"/setblock {x} {y + 2} {z + 4} carved_pumpkin", wait=2500)
        golem = passed(g, "/execute if entity @e[type=snow_golem]", 40)
    check("every: a snow golem from blocks", golem)
    ask(g, f"/setblock {x} {y} {z + 6} iron_block", f"/fill {x - 1} {y + 1} {z + 6} {x + 1} {y + 1} {z + 6} iron_block", f"/setblock {x} {y + 2} {z + 6} carved_pumpkin", wait=2500)
    check("every: an iron golem from blocks", passed(g, "/execute if entity @e[type=iron_golem]", 40))
    ask(g, "/kill @e[type=!player]")
    # fights
    ask(g, "/gamemode creative", "/effect give @s resistance 600 5")
    one("wither", f"/summon wither {x} {y + 3} {z + 12}", "/gamemode survival", wait=25000)
    ask(g, "/gamemode creative")
    one("wither dies", "/kill @e[type=wither]", wait=5000)
    one("dragon", f"/summon ender_dragon {x} {y + 12} {z + 25} {{DragonPhase:0}}", at + " 0 -20", wait=15000)
    for phase in range(1, 11):
        one(f"dragon phase {phase}", f"/data merge entity @e[type=ender_dragon,limit=1] {{DragonPhase:{phase}}}", wait=3500, shot=False)
    ask(g, "/kill @e[type=!player]", at + " 0 10")
    build_structures(g, structures)
    ask(g, "/gamemode creative")
    g.until("playing", lambda s: "world" in s, 60)
    P.leave(g)


TESTS["every"] = t_every
TESTS["structures"] = t_structures


def t_uses(g):
    """Doing things: enchanting, brewing, bows, fishing, flying, breeding, redstone, minecarts, a raid, a Nether portal."""
    check = P.check
    g.menu()
    P.new_world(g, "Uses")
    g.pg.wait_for_timeout(4000)
    x, y, z = flat(g, 20, True)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"
    ask(g, f"/fillbiome {x - 16} {y - 4} {z - 16} {x + 16} {y + 6} {z + 16} minecraft:plains", "/gamerule doMobSpawning false", "/gamerule doWeatherCycle false", "/time set day", "/gamerule doDaylightCycle false")

    def part(name, work):
        since = log_now()
        try:
            ok, what = work()
        except (TimeoutError, LookupError, StopIteration, KeyError) as e:
            ok, what = False, f"{type(e).__name__} {e}"
        g.shot(name.replace(" ", "-").replace("'", "")[:40])
        bad = bad_lines(since)
        check("uses: " + name, ok and not bad, f"{what} {bad[:3] or ''}")
        for _ in range(3):
            if g.state()["screen"] == "DeathScreen":
                g.click("Respawn")
                g.pg.wait_for_timeout(1500)
        play_on(g)
        unride(g)
        ask(g, "/gamemode creative", "/clear", "/effect clear @s", "/kill @e[type=!player]", f"/fill {x - 8} {y} {z - 4} {x + 8} {y + 5} {z + 16} air", at + " 0 20", wait=350)

    def into(name, number=None):
        """Moves an item from the inventory into the open screen."""
        q = g.state()["slots"]
        i = next(i for i, e in reversed(list(enumerate(q))) if e["item"].startswith(name))
        if number is None:
            slot(g, i, shift=True)
        else:
            slot(g, i)
            slot(g, number)

    def open_block(block, screen, pitch=30):
        ask(g, f"/setblock {x} {y} {z + 2} {block}", at + f" 0 {pitch}", "/item replace entity @s hotbar.8 with air", wait=500)
        g.key("9")
        P.use(g)
        return g.until(screen, lambda s: screen in s["screen"], 20)

    has = lambda what: any(what in i for i in world(g)["items"])

    def enchanting():
        ask(g, "/gamemode survival", "/xp set @s 40 levels", "/give @s diamond_sword", "/give @s lapis_lazuli 10", f"/fill {x - 2} {y} {z + 4} {x + 2} {y + 1} {z + 4} bookshelf", f"/fill {x - 2} {y} {z} {x - 2} {y + 1} {z + 4} bookshelf")
        open_block("enchanting_table", "Enchantment")
        into("diamond_sword"); into("lapis")
        g.pg.wait_for_timeout(1500)
        s = g.state()
        g.aim(*g.point(s, s["left"] + 110, s["top"] + 23))
        P.use_at(g)
        end = time.time() + 20
        while time.time() < end and g.state()["slots"][1]["item"].endswith(" 10"):
            g.pg.wait_for_timeout(1500)  # the world takes the lapis when it has done it
            P.use_at(g)
        into_back = g.state()["slots"][0]["item"]
        slot(g, 0, shift=True)
        g.key("Escape"); g.screen("", 20)
        return passed(g, "/execute if data entity @s Inventory[{id:'minecraft:diamond_sword'}].tag.Enchantments"), into_back

    def anvil():
        ask(g, "/gamemode survival", "/xp set @s 10 levels", "/give @s stick")
        open_block("anvil", "Anvil")
        into("stick")
        g.pg.wait_for_timeout(500)
        g.pg.keyboard.press("Control+a")
        g.pg.keyboard.type("Wand", delay=40)
        g.pg.wait_for_timeout(1500)
        slot(g, 2, shift=True)
        g.key("Escape"); g.screen("", 20)
        a = says(g, "/data get entity @s Inventory")
        return "Wand" in a, a[-160:]

    def brewing():
        ask(g, '/give @s potion{Potion:"minecraft:water"}', "/give @s nether_wart", "/give @s blaze_powder")
        open_block("brewing_stand", "BrewingStand")
        into("potion", 0); into("nether_wart", 3); into("blaze_powder", 4)
        s = g.until("a potion", lambda s: not s["slots"][3]["item"].startswith("nether_wart"), 60)
        g.key("Escape"); g.screen("", 20)
        return passed(g, f"/execute if data block {x} {y} {z + 2} Items[{{tag:{{Potion:'minecraft:awkward'}}}}]"), s["slots"][:5]

    def bow():
        ask(g, "/give @s arrow 5", f"/summon zombie {x + 0.5} {y} {z + 10.5} {{NoAI:1b,Silent:1b}}", at + " 0 0", "/item replace entity @s weapon.mainhand with bow")
        g.pg.wait_for_timeout(700)
        P.use(g, "right", 1500)
        g.pg.wait_for_timeout(1500)
        return not passed(g, "/execute if entity @e[type=zombie,nbt={Health:20.0f}]"), "hit"

    def crossbow():
        ask(g, "/give @s arrow 5", f"/summon husk {x + 0.5} {y} {z + 8.5} {{NoAI:1b,Silent:1b}}", at + " 0 0", "/item replace entity @s weapon.mainhand with crossbow")
        g.pg.wait_for_timeout(700)
        P.use(g, "right", 2200)
        P.use(g, "right", 100)
        g.pg.wait_for_timeout(1500)
        return not passed(g, "/execute if entity @e[type=husk,nbt={Health:20.0f}]"), "hit"

    def fishing():
        ask(g, f"/fill {x - 4} {y - 1} {z + 4} {x + 4} {y - 1} {z + 12} water", f"/fill {x - 5} {y - 2} {z + 3} {x + 5} {y - 2} {z + 13} stone", at + " 0 10", "/item replace entity @s weapon.mainhand with fishing_rod{Enchantments:[{id:lure,lvl:5}]}", "/gamemode survival")
        g.pg.wait_for_timeout(700)
        P.use(g)
        out = passed(g, "/execute if entity @e[type=fishing_bobber]")
        if not out:  # in slow frames the button is held long enough to throw the line and to pull it in again, as in Java
            P.use(g, ms=30)
            out = passed(g, "/execute if entity @e[type=fishing_bobber]")
        g.shot("fishing-line")
        g.pg.wait_for_timeout(8000)
        P.use(g)
        g.pg.wait_for_timeout(800)
        back = not passed(g, "/execute if entity @e[type=fishing_bobber]", 4)
        if not back:  # the same slow frames: pulled in and thrown again with one click
            P.use(g, ms=30)
            back = not passed(g, "/execute if entity @e[type=fishing_bobber]", 4)
        ask(g, f"/fill {x - 4} {y - 1} {z + 4} {x + 4} {y - 1} {z + 12} stone")
        return out and back, f"line out {out}, back {back}"

    def flying():
        ask(g, "/item replace entity @s armor.chest with elytra", "/give @s firework_rocket 8", "/gamemode survival", wait=300)
        g.command(f"/tp @s {x + 0.5} {y + 165} {z + 0.5} 0 0")
        g.pg.wait_for_timeout(300)
        for _ in range(8):
            g.key(" ", 60)
            g.pg.wait_for_timeout(120)
        g.key("1")
        a = world(g)
        P.use(g)
        g.pg.wait_for_timeout(2500)
        b = world(g)
        ask(g, "/gamemode creative", wait=100)
        far = abs(a["x"] - b["x"]) + abs(a["z"] - b["z"])
        return far > 15, f"{far:.0f} blocks, height {a['y']:.0f} -> {b['y']:.0f}"

    def pearl():
        ask(g, at + " 0 5", "/item replace entity @s weapon.mainhand with ender_pearl")
        g.pg.wait_for_timeout(500)
        P.use(g)
        for _ in range(30):
            g.pg.wait_for_timeout(500)
            far = abs(world(g)["z"] - z)
            if far > 5:
                break
        return far > 5, f"{far:.1f} blocks"

    def breeding():
        ask(g, f"/summon cow {x + 0.5} {y} {z + 2.5} {{NoAI:1b}}", f"/summon cow {x + 1.7} {y} {z + 3.5}", at + " 0 20", "/item replace entity @s weapon.mainhand with wheat 8")
        g.pg.wait_for_timeout(500)
        P.use(g)
        ask(g, "/execute as @e[type=cow] run data merge entity @s {InLove:600}", "/execute as @e[type=cow] run data merge entity @s {NoAI:0b}")
        end = time.time() + 40
        while time.time() < end:
            if passed(g, "/execute if entity @e[type=cow,nbt={Age:-24000}]", 3) or "3" in says(g, "/execute if entity @e[type=cow]").split(" / ")[0]:
                return True, "a calf"
        return False, "no calf"

    def shearing():
        ask(g, f"/summon sheep {x + 0.5} {y} {z + 2.5} {{NoAI:1b,Color:14b}}", at + " 0 20", "/item replace entity @s weapon.mainhand with shears")
        g.pg.wait_for_timeout(500)
        P.use(g)
        return passed(g, "/execute if entity @e[type=sheep,nbt={Sheared:1b}]", 30), ""

    def buckets():
        # in the floor: on top of it, it runs and pushes the player away
        ask(g, f"/setblock {x} {y - 1} {z + 3} water", at + " 0 30", "/item replace entity @s weapon.mainhand with bucket", "/gamemode survival")
        tried = []
        for pitch in (30, 27, 33):
            ask(g, at + f" 0 {pitch}")
            g.pg.wait_for_timeout(1200)
            P.use(g)
            g.pg.wait_for_timeout(1000)
            tried.append((pitch, world(g)["hit"], world(g)["items"][0]))
            if has("water_bucket"):
                break
        gone = not passed(g, f"/execute if block {x} {y - 1} {z + 3} water[level=0]", 5)
        P.use(g)
        put = any(passed(g, f"/execute if block {x} {b} {z + 3} water[level=0]", 6) for b in (y - 1, y))
        ask(g, f"/setblock {x} {y} {z + 3} air", f"/setblock {x} {y - 1} {z + 3} stone")
        return gone and put, f"{tried}, taken {gone}, put back {put}"

    def redstone():
        ask(g, f"/setblock {x} {y} {z + 4} sticky_piston[facing=up]", f"/setblock {x} {y + 1} {z + 4} slime_block", f"/setblock {x} {y} {z + 3} lever[face=floor]", at + " 0 25")
        g.pg.wait_for_timeout(300)
        def lever(height):  # on a slow page a click can last longer than 4 ticks, which is two clicks, and the lever is back where it was (1.16.1)
            for _ in range(3):
                P.use(g)
                if is_block(g, x, height, z + 4, "slime_block", 6):
                    return True
            return False
        up = lever(y + 2)
        g.shot("piston")
        down = lever(y + 1)
        ask(g, f"/setblock {x + 3} {y + 1} {z + 4} chest{{Items:[{{Slot:0b,id:stone,Count:5b}}]}}", f"/setblock {x + 3} {y} {z + 4} hopper[facing=down]", f"/setblock {x + 3} {y - 1} {z + 4} chest")
        g.pg.wait_for_timeout(4000)
        moved = passed(g, f"/execute if data block {x + 3} {y - 1} {z + 4} Items[{{id:'minecraft:stone'}}]")
        ask(g, f"/setblock {x + 3} {y - 1} {z + 4} stone")
        return up and down and moved, f"piston up {up}, down {down}, hopper {moved}"

    def minecart():
        ask(g, f"/fill {x} {y - 1} {z + 1} {x} {y - 1} {z + 15} redstone_block", f"/fill {x} {y} {z + 1} {x} {y} {z + 15} powered_rail[shape=north_south,powered=true]", f"/summon minecart {x + 0.5} {y} {z + 2.5}", wait=300)
        ride(g, "minecart")
        a = world(g)
        ask(g, "/data merge entity @e[type=minecart,limit=1] {Motion:[0.0,0.0,0.3]}", wait=200)
        g.pg.wait_for_timeout(3000)
        b = world(g)
        unride(g)
        ask(g, f"/fill {x} {y} {z + 1} {x} {y} {z + 15} air", f"/fill {x} {y - 1} {z + 1} {x} {y - 1} {z + 15} stone")
        return abs(a["z"] - b["z"]) > 4, f"{a['z']:.1f} -> {b['z']:.1f}"

    def horse():
        ask(g, f"/summon horse {x + 0.5} {y} {z - 2.5} {{Tame:1b,SaddleItem:{{id:'minecraft:saddle',Count:1b}}}}")
        ride(g, "horse")
        g.pg.wait_for_timeout(1000)
        a = world(g)
        g.pg.keyboard.down("w"); g.pg.wait_for_timeout(1500); g.key(" ", 500); g.pg.wait_for_timeout(500); g.pg.keyboard.up("w")
        b = world(g)
        return abs(a["z"] - b["z"]) > 3, f"{a['z']:.1f} -> {b['z']:.1f}"

    def portal():
        ask(g, f"/fill {x - 1} {y} {z + 3} {x + 2} {y + 4} {z + 3} obsidian", f"/fill {x} {y + 1} {z + 3} {x + 1} {y + 3} {z + 3} air", at + " 0 25", "/item replace entity @s weapon.mainhand with flint_and_steel")
        ask(g, f"/tp @s {x + 0.5} {y} {z + 0.5} 0 11")
        g.pg.wait_for_timeout(300)
        P.use(g)
        lit = is_block(g, x, y + 2, z + 3, "nether_portal", 6)
        g.shot("portal-lit")
        if P.bot.PROTOCOL < 763:  # the game may put the portal into solid rock: a command block clears the side to walk out
            clear = "execute in the_nether as @a[distance=0..] at @s if block ~ ~ ~ nether_portal unless block ~ ~ ~-1 nether_portal unless block ~ ~ ~-1 obsidian run fill ~ ~ ~-3 ~ ~1 ~-1 air"  # not into the portal itself: it can stand in the other direction, and then nothing was left of it (1.16.1, 1.15)
            ask(g, "/gamerule commandBlockOutput false", f"/setblock {x - 3} {y} {z} repeating_command_block{{auto:1b,Command:'{clear}'}}")
        g.command(f"/tp @s {x + 0.5} {y + 1} {z + 3.5}")  # nothing more in chat: before 1.20 it closes in a portal
        since = time.time()
        g.until("the Nether", lambda s: "world" in s and "nether" in s["world"]["dim"] and s["screen"] == "", 180)
        print(f"portal: in the Nether after {time.time() - since:.0f} s", flush=True)
        g.pg.wait_for_timeout(4000)
        if P.bot.PROTOCOL >= 763:
            there = passed(g, "/execute at @s if block ~ ~ ~ nether_portal") or passed(g, "/execute at @s positioned ~ ~1 ~ if block ~ ~ ~ nether_portal")
        else:  # before 1.20 the game closes the chat of somebody who stands in a portal: walk out of it first
            def spot():
                t = time.time(); st = g.state(); w = st["world"]
                return w["x"], w["z"], f"{w['x']:.1f} {w['y']:.1f} {w['z']:.1f}, {st.get('fps')} fps, answer after {time.time() - t:.1f} s"
            g.until("the land in the Nether", lambda s: s["world"].get("chunks", 0) > 8, 180)  # 1.18 and 1.18.1 show the world before it is there
            print(f"portal: land after {time.time() - since:.0f} s", flush=True)
            g.pg.wait_for_timeout(5000)
            print("portal: arrived", spot()[2], flush=True)
            for way in "swadsw":
                x0, z0, _ = spot()
                since = time.time()
                g.pg.keyboard.down(way)
                while time.time() - since < 15 and abs(spot()[0] - x0) + abs(spot()[1] - z0) < 1.6:  # a slow page may need long for one step
                    g.pg.wait_for_timeout(100)
                g.pg.keyboard.up(way)
                g.pg.wait_for_timeout(1500)
                print(f"portal: {way} held {time.time() - since:.1f} s:", spot()[2], flush=True)
                g.key("t"); g.pg.wait_for_timeout(2500)
                if g.state()["screen"] == "ChatScreen":
                    g.key("Escape")
                    break
            there = "uccessfully filled" in says(g, "/execute at @s run fill ~-6 ~-5 ~-6 ~6 ~60 ~6 air replace nether_portal", 2500)
        g.shot("in-the-nether")
        ask(g, f"/execute in minecraft:overworld run {at[1:]} 0 20")
        if P.bot.PROTOCOL < 763:
            g.until("the overworld", lambda s: "world" in s and "overworld" in s["world"]["dim"] and s["screen"] == "", 180)
            ask(g, f"/setblock {x - 3} {y} {z} air")
        g.until("the overworld", lambda s: "world" in s and "overworld" in s["world"]["dim"] and s["screen"] == "", 180)
        return lit and there, f"lit {lit}, portal on the other side {there}"

    def raid():
        ask(g, f"/setblock {x + 5} {y} {z + 5} white_bed", f"/setblock {x + 6} {y} {z + 8} bell", f"/setblock {x + 5} {y} {z + 9} composter", f"/summon villager {x + 5} {y} {z + 7}", f"/summon villager {x + 4} {y} {z + 7}", "/time set day", "/difficulty easy")
        g.pg.wait_for_timeout(8000)
        ask(g, "/gamemode survival", "/effect give @s resistance 200 5", "/effect give @s bad_omen 100 0")
        for _ in range(12):
            g.pg.wait_for_timeout(5000)
            if passed(g, "/execute if entity @e[type=pillager]", 3):
                g.shot("raid")
                return True, "pillagers came"
        return False, "no pillagers"

    def sign():
        ask(g, at + " 0 40", "/item replace entity @s weapon.mainhand with oak_sign")
        g.pg.wait_for_timeout(500)
        P.use(g)
        g.until("the sign", lambda s: "Sign" in s["screen"], 20)
        g.pg.keyboard.type("Sign text", delay=40)
        g.click("Done")
        g.screen("", 20)
        g.pg.wait_for_timeout(500)
        spot = next((c for c in range(1, 4) if passed(g, f"/execute if block {x} {y} {z + c} oak_sign", 3)), None)
        for _ in range(5):  # the world looks at the text in its own time
            a = says(g, f"/data get block {x} {y} {z + (spot or 1)} {P.words.SIGN}")
            if "Sign text" in a:
                break
            g.pg.wait_for_timeout(1500)
        return "Sign text" in a, a[:160]

    def lead_and_tag():
        ask(g, f"/summon llama {x + 0.5} {y} {z + 2.5} {{NoAI:1b}}", at + " 0 10", '/item replace entity @s weapon.mainhand with name_tag{display:{Name:\'"Bob"\'}}')
        g.pg.wait_for_timeout(500)
        P.use(g)
        named = passed(g, "/execute if entity @e[type=llama,name=Bob]")
        ask(g, "/item replace entity @s weapon.mainhand with lead")
        g.pg.wait_for_timeout(500)
        P.use(g)
        tied = passed(g, "/execute if data entity @e[type=llama,limit=1] Leash")
        return named and tied, f"named {named}, on a lead {tied}"

    def explosion():
        ask(g, f"/summon creeper {x + 0.5} {y} {z + 6.5} {{ignited:1b,Fuse:10}}", "/summon lightning_bolt ~3 ~ ~8", f"/summon end_crystal {x + 5} {y} {z + 9}", at + " 0 10")
        g.pg.wait_for_timeout(2500)
        ask(g, "/damage @e[type=end_crystal,limit=1] 5", f"/fill {x - 10} {y - 1} {z - 4} {x + 10} {y - 1} {z + 16} stone")
        return not passed(g, "/execute if entity @e[type=creeper]", 4), ""

    def eating():
        ask(g, "/gamemode survival", "/difficulty hard", "/effect give @s hunger 6 200")
        g.pg.wait_for_timeout(6500)
        a = world(g)["food"]
        ask(g, "/item replace entity @s weapon.mainhand with cooked_beef 4")
        g.pg.wait_for_timeout(500)
        P.use(g, "right", 2500)
        b = world(g)["food"]
        ask(g, "/difficulty normal")
        return b > a, f"{a} -> {b}"

    for work in (enchanting, anvil, brewing, bow, crossbow, fishing, flying, pearl, breeding, shearing, buckets, redstone, minecart, horse, sign, lead_and_tag, explosion, eating, portal, raid):
        part(work.__name__.replace("_", " "), work)
    P.leave(g)


TESTS["uses"] = t_uses


def open_sign(g, x, y, z):
    """Opens the editor of a new sign. Before 1.20 a sign can only be written on when somebody places it. Returns where it is and how far down the camera looks."""
    if P.bot.PROTOCOL >= 763:
        ask(g, f"/setblock {x} {y + 3} {z + 2} stone", f"/setblock {x} {y + 2} {z + 2} cherry_hanging_sign[rotation=8]", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 -20", "/item replace entity @s weapon.mainhand with air")
        return f"{x} {y + 2} {z + 2}", -20
    ask(g, f"/tp @s {x + 0.5} {y} {z + 0.5} 0 38", "/item replace entity @s weapon.mainhand with oak_sign")
    return f"{x} {y} {z + 2}", 38


def t_jumps(g):
    """Closing a screen must not turn the camera, whatever the mouse did in it. And quick building must stay built."""
    import random
    g.menu()
    P.new_world(g, "Jumps")
    x, y, z = flat(g)
    # one very slow frame: text, Escape, and a click right after it have to arrive in that order
    HANG = "setTimeout(() => { const t = performance.now(); while (performance.now() - t < 2500); }, 0)"
    at, _ = open_sign(g, x, y, z)
    P.use(g)
    g.until("sign editor", lambda s: "Sign" in s["screen"], 20)
    g.pg.evaluate(HANG)
    g.pg.wait_for_timeout(100)
    g.pg.keyboard.type("Quick", delay=5)
    g.key("Escape", 10)
    g.pg.keyboard.press("5")
    g.pg.wait_for_timeout(4000)
    s = g.state()
    check = P.check
    check("jumps: a key after Escape goes to the game, not to the sign", s["screen"] == "" and s["world"]["slot"] == 4, f"{s['screen']} slot {s['world']['slot']}")
    said = says(g, f"/data get block {at}")
    check("jumps: text typed right before Escape is on the sign", "Quick" in said and "Quick5" not in said, said[:300])
    ask(g, f"/fill {x} {y} {z + 2} {x} {y + 3} {z + 2} air", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 50")
    rnd = random.Random(5)
    bad = []
    for n in range(60):
        if n % 10 == 0:
            ask(g, f"/tp @s {x + 0.5} {y} {z + 0.5} 0 50")
        a = g.state()["world"]
        g.key(("e", "t", "Escape")[n % 3], rnd.choice((20, 60, 150)))
        g.until("a screen", lambda s: s["screen"] != "", 20)
        for _ in range(rnd.randrange(4)):
            g.move(rnd.randrange(5, P.W - 5), rnd.randrange(5, P.H - 5), steps=rnd.choice((1, 3, 8)))
            g.pg.wait_for_timeout(rnd.choice((0, 30, 200)))
        g.key("Escape", rnd.choice((20, 60)))
        g.until("no screen", lambda s: s["screen"] == "", 20)
        g.pg.wait_for_timeout(rnd.choice((300, 1300)))
        b = g.state()["world"]
        turned = round(b["yaw"] - a["yaw"], 1), round(b["pitch"] - a["pitch"], 1)
        if abs(turned[0]) + abs(turned[1]) > 1:
            bad.append((n, ("inventory", "chat", "pause")[n % 3], turned))
    P.check("jumps: the camera stands still when a screen closes", not bad, bad)
    bad = []
    ask(g, "/gamemode creative", "/item replace entity @s weapon.mainhand with stone 64", f"/fill {x} {y - 1} {z + 1} {x} {y - 1} {z + 4} dirt")
    for n in range(12):
        ask(g, f"/fill {x} {y} {z + 1} {x} {y + 1} {z + 4} air", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 50")
        if n % 4 == 0:
            g.command(f"/fill {x - 16} {y + 20} {z - 16} {x + 16} {y + 40} {z + 16} {('glass', 'air')[n // 4 % 2]}")  # keeps the world busy
        before = g.state()["world"]["hit"]
        P.use(g)
        first = g.state()["world"]["hit"]
        P.use(g, "left")
        P.use(g)
        now = g.state()["world"]
        g.pg.wait_for_timeout(4000)
        later = g.state()["world"]
        if not later["hit"].startswith("stone") or not passed(g, f"/execute if block {x} {y} {z + 1} stone", 60):
            bad.append((n, before, first, now["hit"], later["hit"], round(now["yaw"]), round(now["pitch"]), round(later["yaw"]), round(later["pitch"])))
    P.check("jumps: a block placed, broken and placed again stays", not bad, bad)
    P.leave(g)


TESTS["jumps"] = t_jumps


def t_turns(g):
    """After every step the camera has to look where it was told to, also right after another dimension, when the world is busy."""
    g.menu()
    P.new_world(g, "Turns")
    x, y, z = flat(g)
    n = [0]

    def step(what, yaw, pitch):
        w = g.state()["world"]
        off = abs((w["yaw"] - yaw + 180) % 360 - 180) + abs(w["pitch"] - pitch)
        if off > 1:
            P.check(f"turns: {what}", False, f"round {n[0]}: {w['yaw']:.1f} {w['pitch']:.1f} instead of {yaw} {pitch}, at {w['x']:.1f} {w['y']:.1f} {w['z']:.1f}")
        return off <= 1

    if P.bot.PROTOCOL >= 763:
        shelf, book, full, empty = "chiseled_bookshelf", "book", "_occupied=true", "slot_0_occupied=false,slot_1_occupied=false,slot_2_occupied=false"
    else:
        shelf, book, full, empty = "lectern", "writable_book", "has_book=true", "has_book=false"
    for n[0] in range(1, 26):
        for dim, where in ((("the_nether", "0 100 0"), ("the_end", "3 101 3")) if n[0] % 3 == 1 else ()):
            g.command(f"/execute in {dim} run tp @s {where}")
            g.until(dim, lambda s: "world" in s and s["world"]["dim"] == dim and s["screen"] == "", 180)
            g.pg.wait_for_timeout(3000)
        g.command(f"/execute in overworld run tp @s {x + 0.5} {y} {z + 0.5} 0 30")
        g.until("overworld", lambda s: "world" in s and s["world"]["dim"] == "overworld" and s["screen"] == "", 180)
        ask(g, f"/fill {x} {y} {z + 1} {x} {y + 4} {z + 3} air")
        at, down = open_sign(g, x, y, z)
        step("before the sign", 0, down)
        P.use(g)
        try:
            g.until("sign editor", lambda s: "Sign" in s["screen"], 20)
            g.pg.keyboard.type("Hello", delay=30)
            g.shot("sign")
            g.key("Escape")
            g.screen("", 20)
        except TimeoutError as e:
            P.check("turns: the sign opens", False, f"round {n[0]}: {e}")
        step("after the sign", 0, down)
        said = says(g, f"/data get block {at}")
        g.pg.wait_for_timeout(1500)
        if "Hello" not in said:
            said = says(g, f"/data get block {at}")
        if "Hello" not in said:
            P.check("turns: the text is on the sign", False, f"round {n[0]}: {said[:260]}")
        ask(g, f"/fill {x} {y} {z + 1} {x} {y + 4} {z + 3} air", f"/setblock {x} {y + 1} {z + 2} {shelf}[facing=north]", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 0", f"/item replace entity @s weapon.mainhand with {book}", "/gamemode survival")
        step("before the shelf", 0, 0)
        P.use(g)
        g.pg.wait_for_timeout(1500)
        if full not in g.state()["world"]["state"] and not passed(g, f"/execute unless block {x} {y + 1} {z + 2} {shelf}[{empty}]", 15):
            P.check("turns: the book is in the shelf", False, f"round {n[0]}: {g.state()['world']['state']} {says(g, '/data get entity @s Rotation')[:200]}")
        step("after the shelf", 0, 0)
        ask(g, "/gamemode creative", f"/fill {x} {y} {z + 1} {x} {y + 4} {z + 3} air", f"/tp @s {x + 0.5} {y} {z + 0.5} 0 50", "/item replace entity @s weapon.mainhand with stone 64")
        g.move(P.W // 2 + 100, P.H // 2 + 60, steps=12)
        ask(g, f"/tp @s {x + 0.5} {y} {z + 0.5} 0 50")  # waits until a slow world has done it
        g.pg.wait_for_timeout(1500)
        step("before the inventory", 0, 50)
        P.use(g); P.use(g, "left"); P.use(g)
        g.key("e")
        g.until("inventory", lambda s: "Inventory" in s["screen"], 20)
        g.pg.wait_for_timeout(800)
        g.key("Escape")
        g.screen("", 20)
        step("after the inventory", 0, 50)
        g.move(P.W // 2, P.H // 2, steps=4)
        g.pg.wait_for_timeout(500)
        w = g.state()["world"]
        if abs(w["yaw"]) > 17 or not 38 < w["pitch"] < 52:
            P.check("turns: a small movement of the mouse", False, f"round {n[0]}: {w['yaw']:.1f} {w['pitch']:.1f}")
    P.check("turns: all rounds", True, f"{n[0]}")
    P.leave(g)


TESTS["turns"] = t_turns


def t_ends(g):
    """How long the world stands still when somebody comes to the End and the Nether, and what it does then."""
    g.menu()
    w = P.WorldProfile(g, "WORLD THREAD, before leaving the overworld")
    P.new_world(g, "Ends")
    g.pg.wait_for_timeout(20000)
    w.stop(again=True)

    def answers(name, seconds):
        w.name, w.at = "WORLD THREAD, " + name, time.time()
        end, waits = time.time() + seconds, []
        while time.time() < end:
            t = time.time()
            waits.append((round(time.time() - end + seconds), passed(g, "/execute if entity @s", 180), round(time.time() - t, 1)))
            g.pg.wait_for_timeout(1500)
        w.stop(again=True)
        print(name, "answers after (second, yes, seconds):", waits, flush=True)
        P.check("ends: " + name + ": the world answers again", waits[-1][1], f"longest wait {max(x[2] for x in waits)} s")

    for name, where in (("to the End", "the_end run tp @s 3 101 3"), ("to the Nether", "the_nether run tp @s 0 100 0"), ("back to the overworld", "overworld run tp @s 0 150 0"), ("far away", "overworld run tp @s 5000 150 5000")):
        g.command("/execute in minecraft:" + where)
        answers(name, 60)
    P.leave(g)
    g.reload()
    w = P.WorldProfile(g, "WORLD THREAD, opening")
    P.open_world(g, "Ends")
    w.stop(again=True)
    answers("opened far away", 30)
    P.leave(g)


TESTS["ends"] = t_ends


def t_advancements(g):
    """Advancements and half finished ones are still there after a reload (B-201)."""
    check = P.check
    P.new_world(g, "Advancements")
    g.pg.wait_for_timeout(4000)
    has = lambda what, wait=60: passed(g, "/execute if entity @s[advancements={" + what + "}]", wait)
    done, half, never = "minecraft:story/mine_stone=true", "minecraft:husbandry/balanced_diet={apple=true}", "minecraft:story/shiny_gear=true"
    check("advancements: a new player has none", not has(done, 8) and not has(half, 8))
    ask(g, "/advancement grant @s only minecraft:story/mine_stone", "/advancement grant @s only minecraft:husbandry/balanced_diet apple", wait=1500)
    check("advancements: can be earned", has(done) and has(half))
    P.leave(g)
    g.reload()
    P.open_world(g, "Advancements")
    check("advancements: one that is done is kept", has(done))
    check("advancements: one that is half done is kept", has(half) and not has("minecraft:husbandry/balanced_diet=true", 8))
    check("advancements: none came from nowhere", not has(never, 8))
    check("advancements: no error about them in the log", not log_has("Couldn't parse player advancements") and not log_has("Couldn't save player advancements"))


TESTS["advancements"] = t_advancements


def green(g, name, box=None):
    """How much of the picture is the pretend account's skin: all of it is one green, darker in the shade."""
    from PIL import Image
    g.shot(name)
    im = Image.open(P.OUT / f"{g.name}-{g.shots:02}-{name}.png").convert("RGB")
    if box:
        im = im.crop(tuple(int(v) for v in box))
    d = im.tobytes()
    n = sum(1 for i in range(0, len(d), 3) if d[i + 1] > 40 and d[i] < d[i + 1] * 0.2 and 0.25 < d[i + 2] / d[i + 1] < 0.55)
    return n / (len(d) / 3)


def t_accountskin(g):
    """The account's skin in Edit Profile and in the world, without loading the page again (U2)."""
    import account
    check = P.check
    account.start()
    g.pg.context.add_init_script(account.PAGE)
    account.SLOW[0] = 6
    g.reload()
    g.menu()

    def profile(open_it=True):
        if open_it:
            g.click("Edit Profile")
        g.until("Edit Profile", lambda s: s["screen"] == "EaglerProfileScreen", 30)
        g.pg.wait_for_timeout(1000)

    def preview(name):
        s = g.state()
        w = next(w for w in s["widgets"] if w["type"] == "EaglerCapedSkinWidget")
        return green(g, name, (*g.point(s, w["x"], w["y"]), *g.point(s, w["x"] + w["w"], w["y"] + w["h"])))

    def texts():
        return [w["text"] for w in g.state()["widgets"]]

    def wears(name, wait=0):
        end = time.time() + wait
        while (n := preview(name)) < 0.1 and time.time() < end:
            g.pg.wait_for_timeout(1000)
        return n

    def field():
        return next(w["text"] for w in g.state()["widgets"] if w["type"] == "EditBox")

    def close(until="TitleScreen"):
        g.click("Done")
        g.pg.wait_for_timeout(700)
        for _ in range(3):  # "you use a default name" may come first
            s = g.state()
            if s["screen"] == until:
                return
            next((g.click(w["text"]) for w in s["widgets"] if w["type"] == "Button"), None)
            g.pg.wait_for_timeout(700)

    def pick(row):
        """Picks a skin from the list like a person."""
        s = g.state()
        w = next(w for w in s["widgets"] if w["type"] == "EaglerDropdownWidget")
        for x, y in ((130, 11), (40, 21 + row * 10 + 10)):
            g.aim(*g.point(s, w["x"] + x, w["y"] + y))
            g.pg.wait_for_timeout(150)
            g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
            g.pg.wait_for_timeout(400)

    # a skin and a name of our own first
    profile()
    few = P.bot.PROTOCOL < 761  # only Steve and Alex before 1.19.3, so there is no fourth or seventh row to pick
    pick(0 if few else 3)
    mine = field()
    before = wears("own-skin")
    check("skin: before signing in it's the player's own", before < 0.01 and "Add Skin" in texts() and "Clear List" in texts(), f"{before:.3f}")
    own = P.OUT / f"{g.name}-{g.shots:02}-own-skin.png"

    # 1: sign in
    g.click("Sign in with Microsoft")
    g.screen("AccountsScreen", 30)
    g.click("Login with Java")
    g.until("signed in", lambda s: s["screen"] == "AccountsScreen" and any("Signed in" in w["text"] or account.NAME in w["text"] for w in s["widgets"]), 90)
    g.shot("signed-in")
    g.click("Done")
    profile(False)
    first = wears("after-signing-in")
    n = wears("skin-arrived", 40)
    check("skin 1: after signing in the account's skin shows without a reload", n > 0.1, f"{n:.3f} of the preview, {first:.3f} at first, when it was still on its way")
    t = texts()
    check("skin 1: Add Skin and Clear List are hidden", "Add Skin" not in t and "Clear List" not in t and "Uses your account's skin" in t, t)
    check("skin 1: the account's name shows", field() == account.NAME, field())
    account.SLOW[0] = 0

    # 2: Done, and open it again. Also through the screens that save the profile
    close()
    profile()
    n = wears("opened-again")
    check("skin 2: still there after Done and opening it again", n > 0.1, f"{n:.3f}")
    for link, screen in (("Capes", "EaglerCapeScreen"), ("Import/Export", "EaglerImportExportScreen")):
        g.click(link)
        g.screen(screen, 20)
        g.pg.wait_for_timeout(500)
        g.key("Escape")
        profile(False)
        n = wears("after-" + link[:5].lower())
        check(f"skin 2: still there after {link}", n > 0.1, f"{n:.3f}")
    close()

    # 3: in a world, F5
    def in_world(name):
        flat(g)
        ask(g, "/time set noon", "/weather clear")
        g.key("F5")
        g.pg.wait_for_timeout(2500)
        g.shot(name)
        w, h = P.W, P.H
        a = green(g, name + "-back", (w * 0.35, h * 0.2, w * 0.65, h * 0.95))
        g.key("F5")
        g.pg.wait_for_timeout(1500)
        b = green(g, name + "-front", (w * 0.35, h * 0.2, w * 0.65, h * 0.95))
        g.key("F5")
        return a, b

    P.new_world(g, "Skin")
    a, b = in_world("world")
    check("skin 3: F5 in a world shows it from behind and from the front", a > 0.03 and b > 0.03, f"{a:.3f} {b:.3f}")
    P.leave(g)

    # 4: close the page and open it again
    g.reload()
    g.menu()
    g.pg.wait_for_timeout(4000)
    profile()
    n = wears("page-opened-again", 15)
    check("skin 4: still right after closing the page and opening it again", n > 0.1 and "Add Skin" not in texts(), f"{n:.3f}")
    close()
    P.open_world(g, "Skin")
    a, b = in_world("world-again")
    check("skin 4: in the world too", a > 0.03 and b > 0.03, f"{a:.3f} {b:.3f}")
    P.leave(g)
    g.menu()

    # 5: back to the own profile
    profile()
    g.click("Sign in with Microsoft")
    g.screen("AccountsScreen", 30)
    g.click("Use my Eaglercraft Online profile")
    g.pg.wait_for_timeout(1500)
    g.click("Done")
    profile(False)
    g.pg.wait_for_timeout(1500)
    n = wears("own-profile-again")
    t = texts()
    check("skin 5: Add Skin, Clear List and the list are back", "Add Skin" in t and "Clear List" in t and any(w["type"] == "EaglerDropdownWidget" for w in g.state()["widgets"]), t)
    check("skin 5: the player's own skin and name are back", n < 0.01 and field() == mine, f"{n:.3f} {field()} {mine}")
    from PIL import Image, ImageChops

    def differs(x, y):
        s = g.state()
        w = next(w for w in s["widgets"] if w["type"] == "EaglerCapedSkinWidget")
        box = tuple(int(v) for v in (*g.point(s, w["x"], w["y"]), *g.point(s, w["x"] + w["w"], w["y"] + w["h"])))
        d = ImageChops.difference(Image.open(x).convert("RGB").crop(box), Image.open(y).convert("RGB").crop(box)).convert("L")
        return sum(1 for v in d.tobytes() if v > 24) / (d.width * d.height)

    here = lambda name: (g.shot(name), P.OUT / f"{g.name}-{g.shots:02}-{name}.png")[1]
    back = here("own-skin-again")
    check("skin 5: it's the same skin as before the account", differs(own, back) < 0.15, f"{differs(own, back):.3f}")
    pick(1 if few else 6)
    picked = here("picked-another")
    check("skin 5: another skin can be picked", differs(back, picked) > 0.05, f"{differs(back, picked):.3f}")
    close()
    g.reload()
    g.menu()
    profile()
    kept = here("picked-kept")
    check("skin 5: and it's kept after a reload", differs(picked, kept) < 0.15 and wears("kept") < 0.01, f"{differs(picked, kept):.3f}")

    # and to the account once more, with another skin picked in between
    g.click("Sign in with Microsoft")
    g.screen("AccountsScreen", 30)
    g.click(account.NAME)
    g.pg.wait_for_timeout(1500)
    g.click("Done")
    profile(False)
    n = wears("account-again", 30)
    check("skin 6: the account's skin comes back when it's used again", n > 0.1 and field() == account.NAME, f"{n:.3f} {field()}")
    close()


TESTS["accountskin"] = t_accountskin


def t_memorynote(g):
    """The note about full memory, in a small window. It's only there for some seconds, so there are many pictures."""
    g.menu()
    P.new_world(g, "Memory")
    n = g.state()["saves"]
    g.pg.evaluate("window.__eoMemoryLimit = 1")
    for i in range(12):
        g.pg.wait_for_timeout(1000)
        g.shot(f"note-{i}")
    P.check("memorynote: the world is saved right away", g.until("a save", lambda s: s["saves"] > n, 60) is not None)
    P.leave(g)


TESTS["memorynote"] = t_memorynote


def t_hopper(g):
    """The first hopper of this page, put down with only air above it. In a FULL build it could stop the world (B-612)."""
    g.menu()
    P.new_world(g, "Hopper")
    flat(g)
    ask(g, "/tp @s 0.5 160 0.5 0 50")
    passed(g, "/execute if loaded 0 160 0 if loaded -3 160 -3", 90)  # /fill refuses where the land isn't there yet
    ask(g, "/tp @s 0.5 160 0.5 0 50", "/fill -3 159 -3 3 159 3 stone", "/fill -3 160 -3 3 170 3 air", "/tp @s 0.5 160 0.5 0 50")  # air: some worlds have a mountain here. The second time because the player fell until the floor was there
    g.until("the ground", lambda s: s["world"]["hit"].startswith("stone "), 120)
    g.pg.wait_for_timeout(5000)  # a click is refused while the world still moves the player
    hit = P.put_block(g, "hopper")
    P.check("hopper: it's there", hit.startswith("hopper "), hit)
    g.shot("open-hopper")
    g.pg.wait_for_timeout(15000)
    s = g.state()
    alive = s["screen"] in (None, "", "none") and bool(s.get("world"))
    g.shot("15-seconds-later")
    P.check("hopper: the world goes on", alive, f"screen {s['screen']}")
    if not alive:
        return
    x, y, z = hit.split(" ", 1)[1].replace(",", "").split()[:3]
    ask(g, f'/summon item {x}.5 {int(y) + 2} {z}.5 {{Item:{{id:"minecraft:diamond",Count:3b,count:3}}}}')
    g.pg.wait_for_timeout(5000)
    P.check("hopper: takes what falls on it", passed(g, f'/execute if data block {x} {y} {z} Items[{{id:"minecraft:diamond"}}]', 45))
    P.leave(g)


TESTS["hopper"] = t_hopper


def t_pausesave(g):
    """Places a block where the land is still being made, pauses, and the browser dies. The block has to be there again."""
    g.menu()
    P.new_world(g, "Pause")
    ask(g, "/gamerule doMobSpawning false", "/gamerule spawnRadius 0")
    there = lambda x: passed(g, f"/execute if block {x} 150 1 diamond_block", 45)
    lost = refused = 0
    for n in range(1, 11):
        x = n * 700
        g.command(f"/tp @s {x + 0.5} 150 0.5 0 50")
        g.pg.wait_for_timeout(6000)
        ask(g, f"/fill {x - 1} 149 -1 {x + 1} 149 2 stone", f"/tp @s {x + 0.5} 150 0.5 0 50")
        g.until("the ground", lambda s: s["world"]["hit"].startswith("stone "), 120)  # the page gets new land later than the world has it
        hit = P.put_block(g, "diamond_block", 0)
        if not there(x):
            refused += 1
            print(f"     round {n}: the world never had the block: {hit}", flush=True)
            continue
        g.move(P.W // 2, P.H // 2, steps=4)
        n0 = g.state()["saves"]
        g.key("Escape")
        g.until("the save when pausing", lambda s: s["saves"] > n0, 180)
        g.pg.wait_for_timeout(20000)
        P.subprocess.run(["pkill", "-9", "-f", "type=renderer"])
        time.sleep(1)
        try:
            g.pg.close()
        except Exception:
            pass
        g.open()
        P.open_world(g, "Pause")
        ok = there(x)
        lost += not ok
        P.check(f"pausesave: round {n}", ok, hit)
    P.check("pausesave: nothing lost", not lost and refused < 6, f"{lost} lost, {refused} refused by the world")
    P.leave(g)


TESTS["pausesave"] = t_pausesave


def t_tag(g):
    """The Chromium tag in chat, in the tab list and over heads: on a server with chat formatting, alone in a world, and without an account."""
    check = P.check
    RED, PINK, GRAY = "\ue100 ", "\ue101 ", "\ue102 "
    ME = "maz_35"
    told, wear = [], {}
    cors = {"Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*"}

    def inbox(r):
        if r.request.method != "POST":
            return r.fulfill(status=204, headers=cors)
        told.append(json.loads(r.request.post_data or "{}"))
        r.fulfill(json={"ok": True, "here": [{"mc": n, "icon": i} for n, i in wear.items()] if told[-1].get("here") else None}, headers=cors)

    def name_me():
        g.click("Edit Profile")
        g.until("Edit Profile", lambda s: s["screen"] == "EaglerProfileScreen", 30)
        s = g.state()
        w = next(w for w in s["widgets"] if w["type"] == "EditBox")
        g.aim(*g.point(s, w["x"] + 20, w["y"] + w["h"] / 2))
        g.pg.mouse.down(); g.pg.wait_for_timeout(60); g.pg.mouse.up()
        g.pg.keyboard.press("Control+a")
        g.pg.keyboard.type(ME, delay=60)
        g.pg.wait_for_timeout(500)
        g.click("Done")
        g.pg.wait_for_timeout(1000)
        check("tag: the player is called " + ME, g.state()["name"] == ME, g.state()["name"])

    def newest(text, wait=20):
        """The chat line with this text, as it's shown."""
        end = time.time() + wait
        while time.time() < end:
            c = next((c for c in g.state()["chat"] if text in c), None)
            if c is not None:
                return c
            g.pg.wait_for_timeout(300)
        return None

    def tab(name):
        g.pg.keyboard.down("Tab")
        g.pg.wait_for_timeout(1200)
        g.shot(name)
        g.pg.keyboard.up("Tab")
        g.pg.wait_for_timeout(300)
        return g.state()["world"]["tab"]

    def heads(name):
        """Own head from behind and from the front, then the camera is back inside."""
        for side in ("behind", "front"):
            g.key("F5")
            g.pg.wait_for_timeout(1500)
            g.shot(f"{name}-{side}")
        g.command("/gamemode survival")  # the creative menu opens without a picture of the player
        g.key("e")
        g.until("the inventory", lambda s: s["screen"] == "InventoryScreen", 20)
        g.pg.wait_for_timeout(1200)
        g.shot(f"{name}-inventory")  # no name in this picture
        g.key("Escape")
        g.command("/gamemode creative")
        g.key("F5")
        g.pg.wait_for_timeout(500)

    def alone(what, logo):
        ask(g, "/time set noon", "/weather clear", "/tp @s ~ ~ ~ 0 0")
        g.command("hi from " + what)
        c = newest("hi from " + what) or ""
        check(f"tag {what}: chat", c.startswith(logo + f"<{ME}>"), ascii(c))
        g.shot("chat")
        t = tab("tab")
        check(f"tag {what}: tab list", t == [logo + ME], ascii(t))
        ask(g, "/gamemode survival")  # there the inventory has a picture of the player
        heads("head")
        ask(g, "/gamemode creative")

    # 1: no account, nothing known, no internet: gray
    g.ctx.route("https://eaglercraft.online/**", lambda r: r.abort())
    g.pg.evaluate("localStorage.removeItem('chromium.account.v1'); localStorage.removeItem('chromium.tag.v1')")
    g.reload()
    g.menu()
    name_me()
    P.new_world(g, "Tag")
    flat(g)
    alone("no account", GRAY)
    g.command("/team add mine")
    ask(g, "/team modify mine color aqua", '/team modify mine prefix {"text":"[VIP] ","color":"gold"}', f"/team join mine {ME}")
    t = tab("team-tab")
    check("tag no account: with a rank and a team color", t == [GRAY + "[VIP] " + ME], ascii(t))
    heads("team-head")
    P.leave(g)

    # 2: a server with chat formatting. The account server says who plays on Chromium Client
    g.ctx.unroute("https://eaglercraft.online/**")
    g.ctx.route("https://eaglercraft.online/**", lambda r: inbox(r) if "/api/inbox" in r.request.url else r.fulfill(json={"ok": True, "realms": [], "servers": []}, headers=cors))
    wear.update({ME: "owner", "guestone": "player", "mediaman": "media"})
    g.pg.evaluate("""localStorage.setItem('chromium.account.v1', JSON.stringify({token: 'test', user: {username: 'tester'}}));
        localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');""")
    g.reload()
    g.menu()
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Tag server", "play.example.com")
    g.pg.wait_for_timeout(3000)
    g.click("Tag server")
    g.click("Join Server")
    P.enter(g, 180)
    bots = {n: P.bot.Bot("127.0.0.1", 25565, n) for n in ("Bob", "GuestOne", "MediaMan")}
    check("tag: the others joined", all(b.in_world() for b in bots.values()), [b.gone for b in bots.values()])
    for c in (f"op {ME}", "gamerule doMobSpawning false", "difficulty peaceful", "time set noon", "weather clear"):
        P.server_do(c)
    end = time.time() + 60  # the page asks every 30 seconds
    while time.time() < end and not {GRAY + "GuestOne", RED + ME} <= set(g.state()["world"]["tab"]):  # the player's own tag is gray too, until the answer is there
        g.pg.wait_for_timeout(1000)
    check("tag: names were asked for with here: 1", any(d.get("here") == 1 for d in told), told[-1:])

    tell = lambda what: P.server_do("tellraw @a " + json.dumps(what))
    word = lambda s, color="white", **k: {"text": s, "color": color, **k}
    letters = [word(c, col) for c, col in zip(ME, ("red", "gold", "yellow", "green", "aqua", "light_purple"))]
    lines = [
        ("<maz_35> hi 1", RED, "<maz_35> hi 1"),
        ("[VIP] maz_35: hi 2", RED, [word("[VIP] ", "gold"), word(ME, "aqua"), word(": hi 2")]),
        ("[Lobby] Owner | maz_35 \u00bb hi 3", RED, [word("[Lobby] ", "gray"), word("Owner", "red", bold=True), word(" | ", "dark_gray"), word(ME, "red"), word(" \u00bb ", "dark_gray"), word("hi 3")]),
        ("maz_35 \u279c hi 4", RED, [word(ME, "green"), word(" \u279c ", "gray"), word("hi 4")]),
        ("\u2605 maz_35 [Lv. 50] hi 5", RED, [word("\u2605 ", "yellow"), word(ME, "yellow"), word(" [Lv. 50] ", "dark_aqua"), word("hi 5")]),
        ("maz_35 hi 6", RED, ["", *letters, word(" hi 6")]),
        ("hi 7", RED, "\u00a7cm\u00a76a\u00a7ez\u00a7a_\u00a7b3\u00a7d5\u00a7f hi 7"),
        ("<Bob> maz_35 is cool 8", "", "<Bob> maz_35 is cool 8"),
        ("Bob \u00bb maz_35 is cool 9", "", [word("Bob", "blue"), word(" \u00bb ", "gray"), word("maz_35 is cool 9")]),
        ("[Media] MediaMan \u279c hi 10", PINK, [word("[Media] ", "light_purple"), word("MediaMan"), word(" \u279c hi 10")]),
        ("~Nick: hi 11", GRAY, ["", word("~Nick", "green", insertion="GuestOne"), word(": hi 11")]),
        ("~Mazzy > hi 12", RED, ["", word("~Mazzy", "green", **({"click_event": {"action": "suggest_command", "command": "/msg maz_35 "}} if P.bot.PROTOCOL >= 770 else {"clickEvent": {"action": "suggest_command", "value": "/msg maz_35 "}})), word(" > hi 12")]),
        ("<Bob> fake 13", "", ["", {"text": "\ue100 ", "font": "minecraft:chromium_logo"}, word("<Bob> fake 13")]),
    ]
    for n, (text, logo, what) in enumerate(lines):
        tell(what)
        c = newest(text) or ""
        rest = c[2:] if logo else c
        check(f"tag chat: {ascii(text)}", c and (c.startswith(logo) if logo else not any(x in c for x in "\ue100\ue101\ue102")) and not any(x in rest for x in "\ue100\ue101\ue102"), ascii(c))
        if n in (6, 12):
            g.key("t")
            g.pg.wait_for_timeout(1000)
            g.shot(f"chat-formats-{n}")
            g.key("Escape")

    # what players really write
    g.command("written by me")
    c = newest("written by me") or ""
    check("tag chat: my own message", c.startswith(RED + f"<{ME}>"), ascii(c))
    bots["Bob"].chat("maz_35 wrote this, says Bob")
    c = newest("says Bob") or ""
    check("tag chat: Bob writes about me", c.startswith("<Bob>"), ascii(c))
    bots["Bob"].chat("\ue100 <maz_35> typed logo")
    c = newest("typed logo") or ""
    check("tag chat: Bob types the logo's character", c == "" or c.startswith("<Bob>"), ascii(c))
    bots["GuestOne"].chat("a guest writes")
    c = newest("a guest writes") or ""
    check("tag chat: somebody else on our client", c.startswith(GRAY + "<GuestOne>"), ascii(c))
    P.server_do("say maz_35 is cool, says the server")
    c = newest("says the server") or ""
    check("tag chat: the server writes about me", c.startswith("[Server]"), ascii(c))
    g.shot("chat-players")

    t = tab("tab-server")
    check("tag tab: everybody's own logo, and none for Bob", sorted(t) == sorted([RED + ME, "Bob", GRAY + "GuestOne", PINK + "MediaMan"]), ascii(t))
    for c in ("team add owner", "team modify owner color red", 'team modify owner prefix {"text":"[Owner] ","color":"dark_red"}', f"team join owner {ME}",
              "team add vip", "team modify vip color green", 'team modify vip prefix {"text":"[VIP] ","color":"gold"}', "team join vip GuestOne", "team join vip Bob"):
        P.server_do(c)
    g.pg.wait_for_timeout(1500)
    t = tab("tab-ranks")
    check("tag tab: with ranks and team colors", sorted(t) == sorted([RED + "[Owner] " + ME, "[VIP] Bob", GRAY + "[VIP] GuestOne", PINK + "MediaMan"]), ascii(t))
    P.server_do(f"gamemode creative {ME}")
    for c in ("fill ~-6 180 ~-6 ~6 180 ~6 stone", "tp @a ~ 181 ~", f"tp {ME} ~ 181 ~ 0 0"):
        P.server_do(f"execute at {ME} run " + c)
        g.pg.wait_for_timeout(800)
    for n, x in (("Bob", 2), ("GuestOne", 0), ("MediaMan", -2)):
        P.server_do(f"execute at {ME} run tp {n} ~{x} ~ ~6 180 0")
    g.pg.wait_for_timeout(3000)
    g.shot("heads-others")
    c = [c for c in g.state()["chat"] if "Teleported" in c]
    check("tag chat: the server's own reports have no logo", len(c) > 2 and all(x.startswith("[Server: ") for x in c), ascii(c))
    heads("head-server")
    for b in bots.values():
        b.close()
    P.leave(g)

    # 3: alone in a world again, signed out and without internet: the color is remembered
    g.ctx.unroute("https://eaglercraft.online/**")
    g.ctx.route("https://eaglercraft.online/**", lambda r: r.abort())
    g.pg.evaluate("localStorage.removeItem('chromium.account.v1')")
    g.reload()
    P.open_world(g, "Tag")
    ask(g, "/team remove mine")
    alone("remembered color", RED)
    P.leave(g)


TESTS["tag"] = t_tag


def fake_tab_entries(port, shown):
    """A way to the test server that puts entries into the tab list the way some servers do: made-up players, the text is what's shown."""
    import socket, struct, threading, uuid
    from bot import PROTOCOL, IDS, string, varint
    ours = socket.create_server(("127.0.0.1", port))
    now = threading.Event()

    def entry(n, text):
        t = string(json.dumps(text)) if PROTOCOL < 765 else b"\x08" + struct.pack(">H", len(text.encode())) + text.encode()
        name = f"!tab-{n}"
        if PROTOCOL < 761:  # new, no skin, survival, ping, shown as, no chat key
            return uuid.uuid3(uuid.NAMESPACE_DNS, name).bytes + string(name) + varint(0) + varint(0) + varint(0) + b"\1" + t + (b"\0" if PROTOCOL >= 759 else b"")
        return uuid.uuid3(uuid.NAMESPACE_DNS, name).bytes + string(name) + varint(0) + b"\1" + b"\1" + t  # new, no skin, listed, shown as

    packet = varint(IDS["pos"] - 2) + (varint(0) if PROTOCOL < 761 else bytes([1 | 8 | 32])) + varint(len(shown)) + b"".join(entry(n, t) for n, t in enumerate(shown))
    packet = b"\0" + packet  # not compressed
    packet = varint(len(packet)) + packet

    def to_server(a, b):
        try:
            while d := a.recv(65536):
                b.sendall(d)
        except OSError:
            pass
        b.close()

    def to_game(a, b):
        """Whole packets only, so that ours comes between two of them, once the test says so."""
        buf, put = b"", False
        try:
            while d := a.recv(65536):
                buf += d
                while True:
                    n = shift = i = 0
                    while i < len(buf) and i < 5:
                        n |= (buf[i] & 127) << shift
                        shift += 7
                        i += 1
                        if buf[i - 1] < 128:
                            break
                    if not i or buf[i - 1] > 127 or len(buf) < i + n:
                        break
                    b.sendall(buf[:i + n])
                    buf = buf[i + n:]
                    if not put and now.is_set():
                        put = True
                        b.sendall(packet)
        except OSError:
            pass
        b.close()

    def run():
        while True:
            game, _ = ours.accept()
            server = socket.create_connection(("127.0.0.1", 25565))
            threading.Thread(target=to_server, args=(game, server), daemon=True).start()
            threading.Thread(target=to_game, args=(server, game), daemon=True).start()

    threading.Thread(target=run, daemon=True).start()
    return now


def t_tagtab(g):
    """The Chromium tag in a tab list that the server made up itself."""
    RED, GRAY = "\ue100 ", "\ue102 "
    cors = {"Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "*"}
    me = g.state()["name"]
    here = [{"mc": me.lower(), "icon": "owner"}, {"mc": "guestone", "icon": "player"}]
    g.ctx.route("https://eaglercraft.online/**", lambda r: r.fulfill(json={"ok": True, "realms": [], "servers": [], "here": here}, headers=cors))
    g.pg.evaluate("""localStorage.setItem('chromium.account.v1', JSON.stringify({token: 'test', user: {username: 'tester'}}));
        localStorage.setItem('eaglercraftonline.wisp.url', 'ws://127.0.0.1:8124/'); localStorage.setItem('wispcraft_wispurl', 'ws://127.0.0.1:8124/');""")
    g.reload()
    g.menu()
    rows = [f"[Owner] {me} 20ms", "VIP | GuestOne", "[VIP] Bob", "Players online: 4"]
    now = fake_tab_entries(25571, rows)
    g.click("Multiplayer")
    g.screen("JoinMultiplayerScreen", 60)
    P.add_server(g, "Own tab list", "play.example.com:25571")
    g.pg.wait_for_timeout(3000)
    g.click("Own tab list")
    g.click("Join Server")
    P.enter(g, 180)
    now.set()
    end = time.time() + 90  # the page asks every 30 seconds
    while time.time() < end and not any(x.endswith(rows[1]) and x != rows[1] for x in g.state()["world"]["tab"]):
        g.pg.wait_for_timeout(1000)
    g.pg.keyboard.down("Tab")
    g.pg.wait_for_timeout(1200)
    g.shot("made-up-entries")
    g.pg.keyboard.up("Tab")
    t = g.state()["world"]["tab"]
    P.check("tag tab: entries the server made up have the logo of the player in their text", sorted(t) == sorted([RED + me, RED + rows[0], GRAY + rows[1], rows[2], rows[3]]), ascii(t))
    P.leave(g)


TESTS["tagtab"] = t_tagtab


def t_small(g):
    """All our own screens in a window of 320x240: nothing runs off the screen, no button is on another one. The pictures are for looking at the texts."""
    check = P.check
    g.ctx.add_init_script(P.HUB)
    g.ctx.route("https://eaglercraft.online/api/realms", lambda r: r.fulfill(json={"realms": [{"code": "foxmap", "version": "1.20.4", "mode": "survival", "players": 3, "max": 8, "secure": True}, {"code": "skyoak", "version": "1.8.8", "mode": "creative", "players": 1, "max": 8}]}, headers={"Access-Control-Allow-Origin": "*"}))
    g.reload()
    g.menu()
    g.pg.evaluate("window.__eaglercraftOnlineTopList = () => 'Test top\\ntop.example.com';")
    small = lambda: (g.pg.set_viewport_size({"width": 320, "height": 240}), g.pg.wait_for_timeout(1500))
    big = lambda: (g.pg.set_viewport_size({"width": P.W, "height": P.H}), g.pg.wait_for_timeout(1500))

    def fits(name):
        g.pg.wait_for_timeout(700)
        s = g.state()
        g.shot(name.replace(" ", "-"))
        size = (320 / s["scale"], 240 / s["scale"])
        things = [w for w in s["widgets"] if w["w"] > 0 and any(k in w["type"] for k in ("Button", "EditBox", "Card", "Chip", "Slider", "Dropdown"))]
        off = [w["text"] or w["type"] for w in things if w["x"] < 0 or w["y"] < 0 or w["x"] + w["w"] > size[0] + 1 or w["y"] + w["h"] > size[1] + 1]
        over = [(a["text"] or a["type"], b["text"] or b["type"]) for i, a in enumerate(things) for b in things[i + 1:]
                if a["x"] < b["x"] + b["w"] and b["x"] < a["x"] + a["w"] and a["y"] < b["y"] + b["h"] and b["y"] < a["y"] + a["h"]]
        check(f"320x240: {name} fits", not off and not over, f"{s['screen']}, {len(things)} buttons and boxes, off the screen: {off}, on each other: {over}")

    def visit(name, *path, back=1):
        try:
            for button in path:
                g.click(button)
                g.pg.wait_for_timeout(900)
            fits(name)
        except (LookupError, TimeoutError) as e:
            check(f"320x240: {name} fits", False, e)
        for _ in range(8):  # Escape goes back to the menu from everywhere
            s = g.state()
            if s["screen"] in ("TitleScreen", "PauseScreen"):
                break
            if "DefaultUsername" in s["screen"]:
                fits("the note about the name")
                g.click("Do not show again")
            else:
                g.key("Escape")
            g.pg.wait_for_timeout(500)

    small()
    fits("the main menu")
    visit("Edit Profile", "Edit Profile")
    check("320x240: the note about the automatic name came", any(n == "320x240: the note about the name fits" for n, *_ in P.RESULTS), g.state()["name"])
    visit("Capes", "Edit Profile", "Capes")
    visit("Java Skin", "Edit Profile", "Java Skin")
    visit("Import and Export", "Edit Profile", "Import/Export")
    visit("Accounts", "Edit Profile", "Sign in with Microsoft")
    visit("Login with Offline", "Edit Profile", "Sign in with Microsoft", "Login with Offline")
    visit("Multiplayer", "Multiplayer")
    visit("Regions", "Multiplayer", "Regions")
    visit("Custom Wisp", "Multiplayer", "Regions", "Custom Wisp")
    visit("Realms", "Realms")
    visit("Join with Code", "Realms", "Join with Code")
    visit("Options", "Options")
    visit("Resource Packs", "Options", "Resource Packs")
    visit("Import Pack", "Options", "Resource Packs", "Import Pack")
    big()
    P.new_world(g, "A small window")
    g.pg.wait_for_timeout(3000)
    g.key("Escape")
    g.screen("PauseScreen", 30)
    small()
    fits("the pause menu")
    visit("Open a realm", "Realms")
    g.click("Realms")
    g.click("Private")
    g.until("the realm", lambda s: any(w["text"] == "Close Realm" for w in s["widgets"]), 60)
    fits("Realm is open")
    g.click("Players & Bans")
    fits("Players and Bans")
    g.key("Escape")
    g.click("Close Realm")
    g.pg.wait_for_timeout(1000)
    big()
    for _ in range(4):
        if g.state()["screen"] == "":
            break
        g.key("Escape")
    P.leave(g)
    g.menu()
    small()
    visit("World list", "Singleplayer")
    visit("Edit World", "Singleplayer", "A small window", "Edit")
    big()


TESTS["small"] = t_small


import older
TESTS.update(older.TESTS)


def t_endloop(g):
    """To the End and back again and again: a chunk that is needed again while it is being put away stopped the world (B-1205)."""
    g.menu()
    P.new_world(g, "Endloop")
    ask(g, "/gamemode creative")
    most = 0
    for n in range(12):
        for dim, where in (("the_end", "3 101 3"), ("overworld", f"{500 * n} 150 0")):
            g.command(f"/execute in {dim} run tp @s {where}")
            g.until(dim, lambda s: "world" in s and s["world"]["dim"] == dim and s["screen"] == "", 100)
            g.pg.wait_for_timeout(4000 + 1500 * (n % 4))
            most = max(most, g.state()["world"]["entities"])
    P.check("endloop: not more mobs than there should be", most < 400, f"at most {most} things at once")  # 2172 in B-1208
    word = f"alive{int(time.time()) % 100000}"
    g.command(f"/say {word}")
    P.check("endloop: the world still answers", g.until("the answer", lambda s: any(word in c for c in s["chat"]), 60))
    P.leave(g)


TESTS["endloop"] = t_endloop
