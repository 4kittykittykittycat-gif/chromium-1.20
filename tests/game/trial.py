"""What is new in 1.21: crafter, wind charge, mace, trial spawner, vault, new discs, enchantments that come from data."""
import sys, time

import more
from long import ask

P = sys.modules["__main__"]


def t_trial(g):
    check, passed, says = P.check, more.passed, more.says
    g.menu()
    P.new_world(g, "Trial")
    g.pg.wait_for_timeout(4000)
    x, y, z = more.flat(g, 12)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"
    b = f"{x} {y} {z + 2}"

    def part(name, work):
        since = more.log_now()
        try:
            ok, what = work()
        except (TimeoutError, LookupError, StopIteration, KeyError) as e:
            ok, what = False, f"{type(e).__name__} {e}"
        g.shot("trial-" + name.replace(" ", "-")[:30])
        bad = more.bad_lines(since)
        check("1.21: " + name, ok and not bad, f"{what} {bad[:3] or ''}")
        more.play_on(g)
        ask(g, "/gamemode creative", "/clear", "/effect clear @s", "/kill @e[type=!player]", f"/fill {x - 8} {y} {z - 4} {x + 8} {y + 6} {z + 12} air", at + " 0 20", wait=400)

    def crafter():
        ask(g, f"/setblock {x} {y} {z + 3} hopper", f"/setblock {x} {y + 1} {z + 3} crafter[orientation=down_north]{{Items:[{{Slot:0b,id:\"minecraft:oak_log\",count:1}}]}}", at + " 0 3", wait=600)  # straight ahead: lower down is the hopper
        P.use(g)
        opened = g.until("the crafter's screen", lambda s: "Crafter" in s["screen"], 20)["screen"]
        g.shot("trial-crafter-screen")
        g.key("Escape")
        ask(g, f"/setblock {x + 1} {y + 1} {z + 3} redstone_block", wait=1500)
        made = passed(g, f"/execute if data block {x} {y} {z + 3} Items[{{id:'minecraft:oak_planks'}}]", 30)
        return made, f"{opened} {says(g, f'/data get block {x} {y} {z + 3} Items')}"

    def wind():
        ask(g, "/item replace entity @s weapon.mainhand with wind_charge 8", "/gamemode survival", at + " 0 90", wait=600)
        P.use(g)
        top, end = y, time.time() + 6
        while time.time() < end:
            top = max(top, g.state()["world"]["y"])
            g.pg.wait_for_timeout(60)
        return top > y + 1.5, f"thrown {top - y:.1f} blocks up"

    def mace():
        # the smash: more damage the further you fall. Here the fall is counted by the game itself
        ask(g, f"/summon iron_golem {b.split()[0]}.5 {y} {z + 2}.5 {{NoAI:1b,Tags:[hit],Health:100f}}", "/item replace entity @s weapon.mainhand with mace[enchantments={levels:{'minecraft:density':5}}]",
            "/gamemode survival", f"/tp @s {x + 0.5} {y + 10} {z + 2.5} 0 90", wait=100)  # right above it, looking down
        for _ in range(14):
            P.use(g, "left", 60)
            g.pg.wait_for_timeout(120)
        hurt = not passed(g, "/execute if data entity @e[tag=hit,limit=1] {Health:100f}", 10)
        return hurt, says(g, "/data get entity @e[tag=hit,limit=1] Health")

    def spawner():
        ask(g, "/difficulty normal", "/gamerule doMobSpawning true", "/time set noon", f"/setblock {x} {y} {z + 5} trial_spawner{{normal_config:{{spawn_potentials:[{{data:{{entity:{{id:\"minecraft:breeze\"}}}},weight:1}}]}}}}",
            "/effect give @s resistance 600 4 true", "/gamemode survival", at + " 0 10", wait=800)
        there = passed(g, "/execute if entity @e[type=breeze]", 60)
        g.shot("trial-breeze")
        state = passed(g, f"/execute if block {x} {y} {z + 5} trial_spawner[trial_spawner_state=active]", 20)
        ask(g, "/gamerule doMobSpawning false", "/difficulty peaceful")
        return there and state, f"breeze {there}, active {state}"

    def vault():
        ask(g, f"/setblock {b} vault[facing=north]", "/item replace entity @s weapon.mainhand with trial_key", "/gamemode survival", at + " 0 25", wait=3000)
        P.use(g)
        loot = passed(g, "/execute if entity @e[type=item]", 60)
        g.shot("trial-vault-loot")
        used = not passed(g, "/execute if data entity @s Inventory[{id:'minecraft:trial_key'}]", 8)
        return loot and used, f"loot {loot}, key used {used}"

    def disc():
        ask(g, f"/setblock {b} jukebox", "/item replace entity @s weapon.mainhand with music_disc_creator", at + " 0 25", wait=600)
        P.use(g)
        g.pg.wait_for_timeout(2500)
        return passed(g, f"/execute if block {b} jukebox[has_record=true]", 20), "the disc is in, music isn't packed, so it's quiet"

    def enchant():
        ask(g, "/item replace entity @s weapon.mainhand with mace", "/enchant @s minecraft:wind_burst 3", wait=900)
        return passed(g, "/execute if items entity @s weapon.mainhand *[enchantments~[{enchantments:'minecraft:wind_burst',levels:3}]]", 20), says(g, "/data get entity @s SelectedItem")

    for name, work in (("crafter", crafter), ("wind charge", wind), ("mace", mace), ("trial spawner and breeze", spawner), ("vault", vault), ("new disc", disc), ("enchantments from data", enchant)):
        part(name, work)
    P.leave(g)


TESTS = {"trial": t_trial} if P.bot.PROTOCOL >= 767 else {}
