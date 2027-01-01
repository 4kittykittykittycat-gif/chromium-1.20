"""The tests write commands the way 1.20.4 reads them. Since 1.20.5 (protocol 766) items keep their data in components.

now(text) gives the same command in the words of the version that is tested.
"""
import json, os, re
from pathlib import Path

COLORS = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
PATTERNS = {"cs": "stripe_center", "bs": "stripe_bottom"}
RULES = (
    (r"\b([a-z_]+)\{Damage:(\d+)\}", r"\1[damage=\2]"),
    (r"\b([a-z_]+)\{Enchantments:\[\{id:(\w+),lvl:(\d+)\}\]\}", r'\1[enchantments={levels:{"minecraft:\2":\3}}]'),
    (r'\b([a-z_]*(?:potion|arrow))\{Potion:"([a-z_:]+)"\}', r'\1[potion_contents={potion:"\2"}]'),
    (r"\b([a-z_]+)\{display:\{color:(\d+)\}\}", r"\1[dyed_color={rgb:\2}]"),
    (r"\b([a-z_]+)\{display:\{Name:('[^']*')\}\}", r"\1[custom_name=\2]"),
    (r"\{Pattern:\"(\w+)\",Color:(\d+)\}", lambda m: f'{{pattern:"minecraft:{PATTERNS[m[1]]}",color:"{COLORS[int(m[2])]}"}}'),
    (r"\{Patterns:\[", "{patterns:["),
    (r"\.tag\.Enchantments", '.components."minecraft:enchantments"'),
    (r"\{tag:\{Potion:(['\"][a-z_:]+['\"])\}\}", r'{components:{"minecraft:potion_contents":{potion:\1}}}'),
    (r"\bCount:(\d+)b", r"count:\1"),
    (r" Leash\b", " leash"),
)

# what changed after 1.21.1: (from this protocol on, old, new)
GAMERULES = dict(doDaylightCycle="advance_time", doWeatherCycle="advance_weather", doMobSpawning="spawn_mobs", spawnRadius="respawn_radius", doTileDrops="block_drops",
                 randomTickSpeed="random_tick_speed", sendCommandFeedback="send_command_feedback", mobGriefing="mob_griefing", commandBlockOutput="command_block_output", fallDamage="fall_damage",
                 doImmediateRespawn="immediate_respawn", keepInventory="keep_inventory", naturalRegeneration="natural_health_regeneration", doFireTick="fire_spread_radius_around_player")
LATER = (
    (768, r"\b(summon |type=)(minecraft:)?boat\b", r"\1oak_boat"),
    (770, r"\bSaddleItem:(\{[^}]*\})", r"equipment:{saddle:\1}"),
    (770, r"\{levels:(\{[^}]*\})\}", r"\1"),
    (770, r"\.levels\.", "."),
    (770, r"(custom_name=)'\"([^\"]*)\"'", r"\1'\2'"),  # texts are data now, not JSON inside of a text
    (770, r"messages:\[[^\]]*\]", lambda m: re.sub(r"'\"([^\"]*)\"'", r"'\1'", m[0])),
    (770, r"\bInventory\[\{id:'minecraft:golden_helmet'\}\]", "equipment{head:{id:'minecraft:golden_helmet'}}"),
    (770, r"dyed_color=\{rgb:(\d+)\}", r"dyed_color=\1"),
    (771, r"\bRotation:\[(-?\d+f)\]", r"Rotation:[\1,0f]"),
    (774, r"\bgamerule (\w+)", lambda m: "gamerule " + GAMERULES.get(m[1], m[1])),
)


# what came with 1.19.4, 1.20: (up to this protocol, old, new)
EARLIER = (
    (754, r"/item replace entity (\S+) (weapon\.\w+|armor\.\w+|hotbar\.\d+|inventory\.\d+|container\.\d+|enderchest\.\d+) with ", r"/replaceitem entity \1 \2 "),
    (754, r"/item replace block (\S+ \S+ \S+) (container\.\d+) with ", r"/replaceitem block \1 \2 "),
    (760, r"/fillbiome .* minecraft:plains", "/time query day"),  # the tests stand in plains already
    (762, r"\bfront_text:\{messages:\[([^\]]*)\]\}", lambda m: ",".join(f"Text{i + 1}:{t}" for i, t in enumerate(re.findall(r"'[^']*'", m[1])))),
    (761, r"/damage @s 200 minecraft:fall", "/effect give @s minecraft:instant_damage 1 10"),
    (761, r"/damage @e\[type=end_crystal,limit=1\] 5", "/execute at @e[type=end_crystal,limit=1] run summon arrow ~ ~4 ~ {Motion:[0.0,-2.0,0.0]}"),
)
SIGN = "Text1" if json.loads((Path(__file__).resolve().parents[2] / "versions" / os.environ.get("GAME_VERSION", "1.20.4") / "version.json").read_text())["protocol"] < 763 else "front_text.messages"


def now(text, protocol):
    if protocol >= 766:
        for old, new in RULES:
            text = re.sub(old, new, text)
    for until, old, new in EARLIER:
        if protocol <= until:
            text = re.sub(old, new, text)
    for since, old, new in LATER:
        if protocol >= since:
            text = re.sub(old, new, text)
    return text
