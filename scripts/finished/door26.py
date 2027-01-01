import sys
d=open(sys.argv[1],encoding="utf-8",errors="surrogateescape",newline="").read()
assert "26.x speaks to its Wisp" not in d
import sys as y; y.path.insert(0,"/home/claude/work/ws"); from again import again; d=again(d)
i=max(d.rindex("__wispcraftTcp"), d.rindex("__eaglercraftOnlineAcctSession = function")); k=d.index("</script>",i)+9
W="/home/claude/work/ws/"
add="".join('\n<script type="text/javascript">\n'+open(W+f).read()+"</script>" for f in ("server-net.js","wisp-door.js"))
open(sys.argv[2],"w",encoding="utf-8",errors="surrogateescape",newline="").write(d[:k]+add+d[k:]); print("ok",len(d)>>20,"MB")
