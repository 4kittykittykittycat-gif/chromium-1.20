"""What is new in 1.20.5 and 1.20.6: wolves, wolf armor, armadillos, items with components."""
import sys

import more
from long import ask, slot

P = sys.modules["__main__"]
WOLVES = ("ashen", "black", "chestnut", "pale", "rusty", "snowy", "spotted", "striped", "woods")


def t_fresh(g):
    check, passed, says = P.check, more.passed, more.says
    g.menu()
    P.new_world(g, "Fresh")
    g.pg.wait_for_timeout(4000)
    x, y, z = more.flat(g, 12)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"

    # wolves: all nine kinds next to each other
    since = more.log_now()
    ask(g, *(f'/summon wolf {x - 6 + i * 1.5} {y} {z + 6} {{NoAI:1b,variant:"minecraft:{n}",Tags:[{n}],Rotation:[180f]}}' for i, n in enumerate(WOLVES)), at + " 0 10", wait=400)
    g.pg.wait_for_timeout(2500)
    g.shot("wolves")
    there = [n for n in WOLVES if passed(g, f'/execute if data entity @e[type=wolf,tag={n},limit=1] {{variant:"minecraft:{n}"}}', 20)]
    check("fresh: nine kinds of wolves", len(there) == 9 and not more.bad_lines(since), f"{there} {more.bad_lines(since)[:3]}")
    ask(g, "/kill @e[type=wolf]")

    # wolf armor: put on by hand, colored, takes the hit, comes off with shears
    since = more.log_now()
    ask(g, f"/summon wolf {x + 0.5} {y} {z + 2.5} {{NoAI:1b,Tags:[dog]}}", "/data modify entity @e[tag=dog,limit=1] Owner set from entity @s UUID", "/gamemode survival", "/clear",
        "/item replace entity @s weapon.mainhand with wolf_armor[dyed_color={rgb:16711680}]", at + " 0 30")
    g.pg.wait_for_timeout(1500)
    P.use(g)
    g.pg.wait_for_timeout(1500)
    on = passed(g, "/execute if data entity @e[tag=dog,limit=1] body_armor_item", 30)
    g.shot("wolf-armor")
    check("fresh: wolf armor goes on by hand", on, says(g, "/data get entity @e[tag=dog,limit=1] body_armor_item"))
    ask(g, "/damage @e[tag=dog,limit=1] 5 minecraft:mob_attack", wait=900)
    check("fresh: the armor takes the hit", passed(g, "/execute if data entity @e[tag=dog,limit=1] body_armor_item.components.\"minecraft:damage\"", 30), says(g, "/data get entity @e[tag=dog,limit=1] body_armor_item"))
    ask(g, "/item replace entity @s weapon.mainhand with shears")
    P.use(g)
    g.pg.wait_for_timeout(1500)
    check("fresh: shears take the armor off", not passed(g, "/execute if data entity @e[tag=dog,limit=1] body_armor_item", 6))
    check("fresh: wolves without errors", not more.bad_lines(since), more.bad_lines(since)[:3])
    ask(g, "/kill @e[type=!player]", "/clear")

    # armadillos: a brush gives a scute, and they roll up
    since = more.log_now()
    ask(g, f"/summon armadillo {x + 0.5} {y} {z + 2.5} {{NoAI:1b,Tags:[arma]}}", "/item replace entity @s weapon.mainhand with brush", at + " 0 35")
    g.pg.wait_for_timeout(1500)
    g.shot("armadillo")
    P.use(g)
    g.pg.wait_for_timeout(2500)
    got = passed(g, "/execute if entity @e[type=item,nbt={Item:{id:'minecraft:armadillo_scute'}}]", 10) or passed(g, "/execute if data entity @s Inventory[{id:'minecraft:armadillo_scute'}]", 10)
    check("fresh: a brush gets a scute from an armadillo", got)
    # in a glass box, so it stays in the picture
    ask(g, "/kill @e[type=!player]", f"/fill {x - 1} {y} {z + 2} {x + 1} {y + 1} {z + 4} glass", f"/fill {x} {y} {z + 3} {x} {y + 1} {z + 3} air", f"/summon armadillo {x + 0.5} {y} {z + 3.5} {{Tags:[arma]}}", wait=1200)
    ask(g, "/damage @e[tag=arma,limit=1] 1 minecraft:mob_attack by @s", wait=1200)
    g.shot("armadillo-rolled")
    state = says(g, "/data get entity @e[tag=arma,limit=1] state")
    check("fresh: an armadillo rolls up when it's hit", any(w in state for w in ("rolling", "scared")), state)
    ask(g, f"/fill {x - 1} {y} {z + 2} {x + 1} {y + 1} {z + 4} air")
    check("fresh: armadillos without errors", not more.bad_lines(since), more.bad_lines(since)[:3])
    ask(g, "/kill @e[type=!player]", "/clear")

    # items: components survive a save and a new start of the page
    ask(g, "/give @s diamond_sword[custom_name='\"Fresh\"',enchantments={levels:{\"minecraft:sharpness\":3}},max_damage=77,rarity=epic]", "/give @s bread[food={nutrition:3,saturation:1,can_always_eat:true}]", wait=900)
    keep = ("/execute if data entity @s Inventory[{id:'minecraft:diamond_sword'}].components.\"minecraft:max_damage\"", "/execute if data entity @s Inventory[{id:'minecraft:bread'}].components.\"minecraft:food\"")
    check("fresh: items with components", all(passed(g, k, 20) for k in keep), says(g, "/data get entity @s Inventory"))
    P.leave(g)
    g.reload()
    P.open_world(g, "Fresh")
    g.pg.wait_for_timeout(3000)
    check("fresh: components are still there after a reload", all(passed(g, k, 30) for k in keep), says(g, "/data get entity @s Inventory"))
    P.leave(g)


TESTS = {"fresh": t_fresh} if P.bot.PROTOCOL >= 766 else {}
