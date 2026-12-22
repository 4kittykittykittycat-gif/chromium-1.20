import http.server, threading, functools, difflib
from playwright.sync_api import sync_playwright
class H(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*a): pass
s=http.server.ThreadingHTTPServer(('127.0.0.1',8198),functools.partial(H,directory='/tmp/sem')); threading.Thread(target=s.serve_forever,daemon=True).start()
with sync_playwright() as p:
    b=p.chromium.launch(); pg=b.new_page(); out=[]; pg.on('console',lambda x:out.append(x.text)); pg.on('pageerror',lambda e:out.append('ERR '+str(e)))
    pg.goto('http://127.0.0.1:8198/p.html')
    try: pg.evaluate("TeaVM.wasmGC.load('new/classes.wasm').then(t => t.exports.main([]))")
    except Exception as e: print('EX',str(e)[:900]); print('LAST',out[-2:])
    pg.wait_for_timeout(1000)
w=open('java.txt').read().split('\n'); g='\n'.join(out).split('\n')
print(len(w),len(g))
G=dict(l.split(' = ',1) for l in g if ' = ' in l); n=0
for l in w:
    if ' = ' in l:
        k,v=l.split(' = ',1)
        if G.get(k)!=v: n+=1; print(k,'\n   java',v[:230],'\n   ours',str(G.get(k))[:230])
print('different',n)
