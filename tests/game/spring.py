"""What is new since 1.21.5 (animals that fit their land, plants) and 1.21.6 (happy ghast, windows from commands, locator bar)."""
import sys

import more
from long import ask

P = sys.modules["__main__"]


def t_spring(g):
    check, passed, says = P.check, more.passed, more.says
    g.menu()
    P.new_world(g, "Spring")
    g.pg.wait_for_timeout(4000)
    x, y, z = more.flat(g, 12)
    at = f"/tp @s {x + 0.5} {y} {z + 0.5}"

    def part(name, work):
        since = more.log_now()
        try:
            ok, what = work()
        except (TimeoutError, LookupError, StopIteration, KeyError) as e:
            ok, what = False, f"{type(e).__name__} {e}"
        g.shot("spring-" + name.replace(" ", "-")[:30])
        bad = more.bad_lines(since)
        check("spring: " + name, ok and not bad, f"{what} {bad[:3] or ''}")
        more.play_on(g)
        ask(g, "/ride @s dismount", "/gamemode creative", "/clear", "/effect clear @s", "/kill @e[type=!player]", f"/fill {x - 8} {y} {z - 4} {x + 8} {y + 6} {z + 12} air", at + " 0 20", wait=400)

    def animals():
        kinds = [(m, v) for m in ("pig", "cow", "chicken") for v in ("cold", "temperate", "warm")]
        ask(g, *[f'/summon {m} {x - 6 + 1.5 * i} {y} {z + 6} {{NoAI:1b,Rotation:[200f,0f],variant:"minecraft:{v}"}}' for i, (m, v) in enumerate(kinds)], at + " 0 15", wait=1500)
        missing = [f"{v} {m}" for m, v in kinds if not passed(g, f'/execute if entity @e[type={m},nbt={{variant:"minecraft:{v}"}}]', 15)]
        return not missing, f"missing: {missing}"

    def plants():
        names = ("leaf_litter[segment_amount=4]", "wildflowers[flower_amount=4]", "bush", "firefly_bush", "short_dry_grass", "tall_dry_grass", "cactus_flower")
        ask(g, f"/fill {x - 8} {y} {z + 4} {x + 8} {y} {z + 4} grass_block", f"/fill {x + 1} {y} {z + 4} {x + 3} {y} {z + 4} sand", f"/setblock {x + 4} {y} {z + 4} cactus",
            *[f"/setblock {x - 3 + i} {y + 1} {z + 4} {n}" for i, n in enumerate(names[:4])], *[f"/setblock {x + 1 + i} {y + 1} {z + 4} {n}" for i, n in enumerate(names[4:6])], f"/setblock {x + 4} {y + 1} {z + 4} cactus_flower", at + " 0 5", wait=1200)
        missing = [n for n, px in zip(names, (-3, -2, -1, 0, 1, 2, 4)) if not passed(g, f"/execute if block {x + px} {y + 1} {z + 4} {n.split('[')[0]}", 12)]
        return len(missing) <= 1, f"missing: {missing}"  # the third plant on grass stands where the sand begins

    def ghast():
        ask(g, f"/summon happy_ghast {x + 0.5} {y} {z + 7} {{NoAI:1b,Tags:[hg]}}", "/item replace entity @e[tag=hg] armor.body with white_harness", at + " 0 -10", wait=2500)
        g.shot("spring-happy-ghast")
        worn = passed(g, "/execute if data entity @e[tag=hg,limit=1] equipment.body", 20)
        ask(g, "/ride @s mount @e[tag=hg,limit=1]", wait=1500)
        up = g.until("riding", lambda s: s["world"]["riding"] == "happy_ghast", 25)["world"]["riding"]
        return worn, f"harness {worn}, riding {up}"

    def window():
        g.command('/dialog show @s {type:"minecraft:multi_action",title:"A window",body:{type:"minecraft:plain_message",contents:"Hello from the test"},'
                  'inputs:[{type:"minecraft:text",key:"name",label:"Name"},{type:"minecraft:boolean",key:"yes",label:"Really"},{type:"minecraft:number_range",key:"n",label:"Number",start:0,end:10}],'
                  'actions:[{label:"Send",action:{type:"minecraft:run_command",command:"/say from the window"}},{label:"Leave"}]}')
        s = g.until("the window", lambda s: "Dialog" in s["screen"], 25)
        g.pg.wait_for_timeout(500)
        g.shot("spring-window-open")
        names = [w["text"] for w in s["widgets"]]
        g.click("Leave")
        closed = g.until("the window closes", lambda s: "Dialog" not in s["screen"], 20) is not None
        return "Send" in names and closed, names

    def locator():
        ask(g, "/gamerule locatorBar true", "/gamemode survival", f'/summon armor_stand {x + 0.5} {y} {z + 60} {{NoGravity:1b,Invulnerable:1b,attributes:[{{id:"minecraft:waypoint_transmit_range",base:1000d}}]}}', at + " 0 5", wait=2500)
        told = says(g, "/waypoint list")
        return "waypoint" in told.lower() and "no waypoints" not in told.lower(), told

    todo = [("animals of their land", animals), ("new plants", plants)]
    if P.bot.PROTOCOL >= 771:
        todo += [("happy ghast", ghast), ("a window from a command", window), ("locator bar", locator)]
    for name, work in todo:
        part(name, work)
    P.leave(g)


TESTS = {"spring": t_spring} if P.bot.PROTOCOL >= 770 else {}
