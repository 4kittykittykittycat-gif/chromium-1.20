"""Puts the Eaglercraft login into one source tree. usage: put.py <tree>"""
import sys, re, shutil, difflib
from pathlib import Path
R=Path(sys.argv[1]); H=Path("/home/claude/work/ws")
web=R/"web/client/src/web"
for f in ("server-net.js","eaglercraft-online-net.js"): shutil.copy(H/f, web/f)
sys.path.insert(0,str(H)); from again import again
l=web/"wispcraft-login.js"; l.write_text(again(l.read_text()))
w=R/"versions/1.20.4/overlay/net/lax1dude/eaglercraft/v1_8/minecraft/WispTcp.java"; shutil.copy(H/"WispTcp.java",w); s=w.read_text()
if "__eoEaglerAddress" not in s:
    a='	@JSBody(params = "a", script = "return a.done;")\n'; assert s.count(a)==1
    s=s.replace(a,'''	@JSBody(params = "url", script = "return window.__eoEaglerAddress(url);")
	private static native String eaglerAddress(String url);

	/** An Eaglercraft server's address starts with wss:// (or ws://). The game's own parser gets a short name for it. */
	public static String address(String typed) {
		String t = typed == null ? "" : typed.replaceAll("[\\\\s\\\\u200b\\\\ufeff]+", "");
		if (t.regionMatches(true, 0, "wss://", 0, 6) || t.regionMatches(true, 0, "ws://", 0, 5)) {
			return eaglerAddress(t);
		}
		int i = t.indexOf("://"); // a link from the browser: only the name in it counts
		if (i >= 0) {
			t = t.substring(i + 3);
		}
		i = t.indexOf('/');
		return i >= 0 ? t.substring(0, i) : t;
	}

'''+a); w.write_text(s)
C="net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp.address(v0)"
def patch(name,lines):
    old=Path(lines).read_text().splitlines(True); new=[]
    for l in old:
        if "HostAndPort.fromString(v0)" in l: l=l.replace("HostAndPort.fromString(v0)",f"HostAndPort.fromString({C})")
        if l=='			String[] v1 = v0.split(":");\n': new.append(f"			v0 = {C};\n")
        if l=="			if (v6 == 25565) {\n": l="			if (v6 == 25565 && !net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.isActive()) { // WispTcp.find does it later, this one may be the thread that draws\n"
        new.append(l)
    return "".join(difflib.unified_diff(old,new,"a/"+name,"b/"+name,n=1))
P=Path("/home/claude/work/port")
for v in sorted(R.glob("versions/*/")):
    if not (v/"version.json").exists() and not (v/"patches").exists(): continue
    n=tuple(map(int,(v.name.split(".")+["0"])[1:3]))
    if n<(17,0): name="net/minecraft/client/multiplayer/ServerAddress.java"; src=P/("1.15.2" if n[0]==15 else "1.16.5")
    else: name="net/minecraft/client/multiplayer/resolver/ServerAddress.java"; src=P/("1.21.11" if n==(21,11) else "1.21.8" if n>=(19,3) else "1.17.1")
    d=patch(name,src/"cache/decompiled"/name); assert d.count("@@ -")==(2 if n[0]<17 else 2),(v,d)
    t=v/"patches"/(name+".patch")
    if n[0]<17: assert t.exists(),t
    t.parent.mkdir(parents=True,exist_ok=True); t.write_text(d)
shutil.copy(H/"eagler.py",R/"tests/game/eagler.py"); shutil.copy("/home/claude/work/inputfix/held.py",R/"tests/game/held.py")
p=R/"tests/game/play.py"; s=p.read_text()
if "import eagler" not in s:
    a="TESTS.update(held.TESTS)\n"; assert a in s; s=s.replace(a,a+"import eagler\nTESTS.update(eagler.TESTS)\n"); p.write_text(s)
