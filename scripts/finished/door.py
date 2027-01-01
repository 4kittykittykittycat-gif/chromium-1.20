"""puts eagler-door.js behind the last of our scripts. usage: door.py <in> <out>"""
import sys,re
d=open(sys.argv[1],encoding="utf-8",errors="surrogateescape",newline="").read()
j=open("/home/claude/work/ws/eagler-door.js").read()
assert "class Either extends" not in d
import sys as y; y.path.insert(0,"/home/claude/work/ws"); from again import again; d=again(d)
i=max(d.index("__eaglercraftOnlineAcctSession = function"), d.index("construct(I,[g,C])")); k=d.index("</script>",i)+9
open(sys.argv[2],"w",encoding="utf-8",errors="surrogateescape",newline="").write(d[:k]+"\n<script type=\"text/javascript\">\n"+j+"</script>"+d[k:])
print(i,k,len(d))
