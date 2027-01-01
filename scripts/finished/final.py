"""newest page scripts into a finished file. usage: final.py <in> <out>"""
import sys
sys.path.insert(0,"/home/claude/work/ws"); from again import again
W="/home/claude/work/ws/"; rd=lambda f:open(f,encoding="utf-8",errors="surrogateescape",newline="").read()
d=rd(sys.argv[1])
for a,b in ((rd(W+"built-server-net.js").strip(),rd(W+"server-net.js").strip()),(rd(W+"built-lib.js").strip(),again(rd(W+"built-lib.js")).strip())):
    if d.count(b)==1: continue
    assert d.count(a)==1,(d.count(a),a[:50]); d=d.replace(a,b)
open(sys.argv[2],"w",encoding="utf-8",errors="surrogateescape",newline="").write(d)
