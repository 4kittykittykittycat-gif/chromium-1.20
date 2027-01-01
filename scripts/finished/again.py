"""The Wisp library never opens a new connection when the old one is gone. Now it does, when it is next needed."""
def again(s):
    if "/*eo-again*/" in s or "eoRetry(" in s: return s
    def r(a,b,n=1):
        nonlocal s
        assert s.count(a)==n,(s.count(a),a[:80]); s=s.replace(a,b)
    r('window.__wispcraftReconnect=async function(u){','/*eo-again*/let eoUrl="",eoBusy=null;function eoAgain(){return eoBusy||(eoBusy=(async()=>{try{await window.__wispcraftReconnect(eoUrl)}catch(e){}finally{eoBusy=null}})())}async function eoTry(f){for(let n=0;;n++){try{await HA;return await f()}catch(e){if(n>1||!/Mux|multiplex|websocket/i.test(String(e&&e.message||e)))throw e;await eoAgain()}}}window.__wispcraftReconnect=async function(u){')
    r('UA=new FA(A,I),LA()','eoUrl=A,UA=new FA(A,I),LA()')
    if 'async function dA(A,I){return await HA,await UA.fetch(A,I)}' in s: r('async function dA(A,I){return await HA,await UA.fetch(A,I)}','async function dA(A,I){return await eoTry(()=>UA.fetch(A,I))}')
    if 'window.__wispcraftTcp=async function(h){await HA;return await UA.connect_tcp(h)}' in s: r('window.__wispcraftTcp=async function(h){await HA;return await UA.connect_tcp(h)}','window.__wispcraftTcp=async function(h){return await eoTry(()=>UA.connect_tcp(h))}')
    r('async function(A){return await HA,await UA.connect_tcp(A)}','async function(A){return await eoTry(()=>UA.connect_tcp(A))}')
    return s
if __name__=="__main__":
    import sys
    for f in sys.argv[1:]:
        t=open(f,encoding="utf-8",errors="surrogateescape",newline="").read(); open(f,"w",encoding="utf-8",errors="surrogateescape",newline="").write(again(t)); print("ok",f.split("/")[-1])
