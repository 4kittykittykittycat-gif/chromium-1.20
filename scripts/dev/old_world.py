"""Converts a world of Mojang's 1.20.4 with Mojang's own server of the version given, in normal Java: once as it is,
once with our TypeToken in front. Shows what the chest has then, complaints, and which types the converter compares.
Usage: old_world.py <version> <work folder>. Runs only on GitHub."""
import glob, os, re, shutil, signal, subprocess, sys, time, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VERSION, WORK = sys.argv[1], Path(sys.argv[2]).resolve()
SERVER = ROOT / "tests/game/server.sh"


def serve(folder, version, before, commands, java=None, wait=20):
    folder.mkdir(parents=True, exist_ok=True)
    out = folder / "said.txt"
    with open(out, "w") as log:
        if java:
            (folder / "in").unlink(missing_ok=True)
            os.mkfifo(folder / "in")
            hold = os.open(folder / "in", os.O_RDWR)
            p = subprocess.Popen(java, cwd=folder, stdin=open(folder / "in"), stdout=log, stderr=log, start_new_session=True)
        else:
            p = subprocess.Popen(["bash", str(SERVER), str(folder)], stdout=log, stderr=log, start_new_session=True, env={**os.environ, "GAME_VERSION": version, "SERVER_PORT": "25599"})
    said = lambda: out.read_text(errors="replace")

    def until(t, seconds):
        end = time.time() + seconds
        while time.time() < end and t not in said() and p.poll() is None:
            time.sleep(1)
        return t in said()

    start = time.time()
    if not until("Done (", 400):
        print("did not start:", said()[-1500:])
    print(f"{version}: ready after {time.time() - start:.0f} s")
    with open(folder / "in", "w") as f:
        for c in before:
            f.write(c + "\n"); f.flush(); time.sleep(0.3)
        time.sleep(wait)
        for c in commands:
            f.write(c + "\n"); f.flush(); time.sleep(3)
        f.write("stop\n"); f.flush()
        until("All dimensions are saved", 120)
    time.sleep(6)
    try:
        os.killpg(p.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    return said()


old = WORK / "old"
serve(old, "1.20.4", ["gamerule doMobSpawning false", "setworldspawn 0 150 0", "gamerule spawnRadius 0", "forceload add -16 -16 31 31"],
      ["fill -5 149 -5 5 149 5 stone",
       "setblock 0 150 2 chest{Items:[{Slot:0b,id:\"minecraft:diamond_sword\",Count:1b,tag:{Damage:7,Enchantments:[{id:\"minecraft:sharpness\",lvl:5s}],display:{Name:'\"Old\"'}}},"
       "{Slot:1b,id:\"minecraft:potion\",Count:1b,tag:{Potion:\"minecraft:swiftness\"}},{Slot:2b,id:\"minecraft:bread\",Count:9b}]}",
       "summon wolf 3 150 3 {NoAI:1b,Tags:[old],PersistenceRequired:1b}", "save-all flush"])
subprocess.run([sys.executable, "-I", str(ROOT / "scripts/dev/chunks.py"), str(old / "world"), "5"])
sys.stdout.flush()
ask = ["data get block 0 150 2 Items"]
for name in ("original", "with ours"):
    here = WORK / name.replace(" ", "-")
    here.mkdir(parents=True)
    shutil.copytree(old / "world", here / "world")
    (here / "world/session.lock").unlink(missing_ok=True)
    java = None
    if name == "with ours":
        first = WORK / "original"
        cp = [str(WORK / "ours")] + glob.glob(str(first / "libraries/**/*.jar"), recursive=True) + glob.glob(str(first / "versions/**/*.jar"), recursive=True)
        (WORK / "ours").mkdir()
        subprocess.run(["javac", "-d", str(WORK / "ours"), str(ROOT / "versions/1.20.4/overlay/com/google/common/reflect/TypeToken.java")], check=True)
        for f in ("eula.txt", "server.properties"):
            shutil.copy(first / f, here / f)
        java = ["java", "-Xmx2G", "-cp", ":".join(cp), "net.minecraft.server.Main", "nogui"]
    s = serve(here, VERSION, ["forceload add -16 -16 31 31"], ask, java, 30)
    print(f"== {name}")
    for l in s.split("\n"):
        if re.search(r"block data|No key|erialization|WARN|ERROR|Exception", l):
            print("  ", l[:700])

dfu = glob.glob(str(WORK / "original/libraries/**/datafixerupper*.jar"), recursive=True)[0]
guava = glob.glob(str(WORK / "original/libraries/**/guava-*.jar"), recursive=True) + glob.glob(str(WORK / "original/libraries/**/failureaccess*.jar"), recursive=True)
names = [n[:-6].replace("/", ".") for n in zipfile.ZipFile(dfu).namelist() if n.endswith(".class")]
(WORK / "T.java").write_text("""import java.util.*; import com.google.common.reflect.TypeToken;
public class T { public static void main(String[] a) throws Exception { List<TypeToken<?>> l = new ArrayList<>();
for (String n : a) { Class<?> c; try { c = Class.forName(n, false, T.class.getClassLoader()); } catch (Throwable t) { continue; }
if (TypeToken.class.isAssignableFrom(c)) { try { var k = c.getDeclaredConstructors()[0]; k.setAccessible(true); l.add((TypeToken<?>) k.newInstance(new Object[k.getParameterCount()])); } catch (Throwable t) { System.out.println(n + " " + t); } } }
for (var x : l) { StringBuilder b = new StringBuilder(); for (var y : l) b.append(y.isSupertypeOf((TypeToken) x) ? '1' : '0'); System.out.println(x.getClass().getName() + " " + b); } } }""")
allcp = ":".join([dfu] + glob.glob(str(WORK / "original/libraries/**/*.jar"), recursive=True))
print("==", os.path.basename(dfu))
subprocess.run(["java", "-cp", allcp, str(WORK / "T.java"), *names])
