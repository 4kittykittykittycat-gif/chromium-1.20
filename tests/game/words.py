"""The tests write commands the way 1.20.4 reads them. Since 1.20.5 (protocol 766) items keep their data in components.

now(text) gives the same command in the words of the version that is tested.
"""
import re

COLORS = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
PATTERNS = {"cs": "stripe_center", "bs": "stripe_bottom"}
RULES = (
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


def now(text, protocol):
    if protocol >= 766:
        for old, new in RULES:
            text = re.sub(old, new, text)
    return text
