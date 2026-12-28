#!/usr/bin/env python3
"""Collect the game's files for the page: what is in the jar, plus the extra files Mojang serves separately.

Usage: python3 -I scripts/make_assets.py <version> <cache dir> <decompiled dir> <output dir>
Writes <output>/assets and <output>/sounds. Music and records are left out (430 MB of the 660).
Sounds are packed smaller with ffmpeg when it is there (107 MB are too much for one page).
Results are Mojang's files: never commit or publish them.
"""
import hashlib, json, os, shutil, subprocess, sys, threading, urllib.request, zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
version, cache, game, out = sys.argv[1], *(Path(a).resolve() for a in sys.argv[2:5])
meta = json.loads((cache / "dl" / f"{version}.json").read_text())
index = meta["assetIndex"]
data = urllib.request.urlopen(index["url"], timeout=60).read()
if hashlib.sha1(data).hexdigest() != index["sha1"]:
    sys.exit("asset index checksum mismatch")
objects = json.loads(data)["objects"]
store = cache / "dl" / "objects"


def wanted(name):
    if name.startswith(("minecraft/sounds/music/", "minecraft/sounds/records/", "icons/")):
        return False
    return not name.startswith(("realms/textures/", "minecraft/resourcepacks/"))


def smaller(f):
    """The same sound with fewer bits, or the original when that isn't smaller."""
    if not FFMPEG:
        return f
    t = cache / "sounds" / (f.name + ".ogg")
    if not t.exists():
        t.parent.mkdir(parents=True, exist_ok=True)
        part = t.with_name(f"{f.name}.{threading.get_ident()}.part.ogg")
        r = subprocess.run([FFMPEG, "-v", "error", "-y", "-i", str(f), "-map", "0:a:0", "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "0", str(part)],
                           capture_output=True, text=True)
        if r.returncode or not part.stat().st_size:
            print("sound kept as it is:", f.name, r.stderr.strip()[:200])
            shutil.copyfile(f, part)
        os.replace(part, t)
    return t if t.stat().st_size < f.stat().st_size else f


FFMPEG = shutil.which("ffmpeg")


def get(item):
    name, o = item
    f = store / o["hash"]
    if not f.exists() or f.stat().st_size != o["size"]:
        b = urllib.request.urlopen(f"https://resources.download.minecraft.net/{o['hash'][:2]}/{o['hash']}", timeout=60).read()
        if hashlib.sha1(b).hexdigest() != o["hash"]:
            sys.exit("checksum mismatch: " + name)
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_bytes(b)
    # pack.mcmeta is the list of languages. The game looks for it next to "assets", not in it.
    t = out / "assets" / name if name == "pack.mcmeta" else out / ("sounds" if name.endswith(".ogg") else "assets") / "assets" / name
    t.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(smaller(f) if name.endswith(".ogg") else f, t)
    return o["size"]


shutil.rmtree(out, ignore_errors=True)
shutil.copytree(game / "resources", out / "assets")
# our own files: those of the version this one is built on first
chain = [version]
while below := json.loads((ROOT / "versions" / chain[0] / "version.json").read_text()).get("base"):
    chain.insert(0, below)
for v in chain:
    extra = ROOT / "versions" / v / "assets"
    if extra.exists():
        shutil.copytree(extra, out / "assets/assets", dirs_exist_ok=True)
with ThreadPoolExecutor(16) as pool:
    sizes = list(pool.map(get, [i for i in objects.items() if wanted(i[0])]))
# All of 1.16 share one list of extra files, and it names the pack format of the last one. With that, 1.16 and 1.16.1 show their own
# default pack in red, as made for a newer version (B-1216). The right number is in the jar.
own = json.loads(zipfile.ZipFile(cache / "dl" / "client.jar").read("version.json")).get("pack_version")
f = out / "assets/pack.mcmeta"
if isinstance(own, int) and f.exists():
    pack = json.loads(f.read_text())
    if pack.get("pack", {}).get("pack_format", own) != own:
        pack["pack"]["pack_format"] = own
        f.write_text(json.dumps(pack))
# the list of sounds must not name music that isn't there, or the game writes a warning for each file
f = out / "assets/assets/minecraft/sounds.json"
sounds = json.loads(f.read_text())
name = lambda x: x if isinstance(x, str) else x["name"]
for e in sounds.values():
    e["sounds"] = [x for x in e.get("sounds", []) if not name(x).startswith(("music/", "records/"))]
f.write_text(json.dumps(sounds, separators=(",", ":")))
print(len(sizes), "extra files,", round(sum(sizes) / 1e6, 1), "MB,", "sounds", round(sum(f.stat().st_size for f in (out / "sounds").rglob("*.ogg")) / 1e6, 1), "MB packed" if FFMPEG else "MB")
