from playwright.sync_api import sync_playwright
p=sync_playwright().start()
b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-angle=swiftshader','--enable-unsafe-swiftshader','--ignore-gpu-blocklist'])
g=b.new_page(); g.goto('about:blank'); g.add_script_tag(content=open(__import__('sys').argv[1]).read())
r=g.evaluate('''()=>{const gl=document.createElement('canvas').getContext('webgl2');const out=[];let ok=0;const sh={};
for(const k in S){if(k.endsWith('.json'))continue;const s=gl.createShader(k.endsWith('fsh')?35632:35633);gl.shaderSource(s,S[k]);gl.compileShader(s);if(!gl.getShaderParameter(s,35713)){const l=gl.getShaderInfoLog(s);const m=l.match(/0:(\\d+)/);out.push(k+' '+l.trim().slice(0,160)+' | '+(m?S[k].split('\\n')[m[1]-1]:''))}else{ok++;sh[k]=s}}
let lk=0;for(const k in S){if(!k.endsWith('.json'))continue;const d=k.split('/')[0]+'/';if(!S[k].vertex)continue;const n=x=>x.includes(':')?x.split(':')[1]:d+x;const v=sh[n(S[k].vertex)+'.vsh'],f=sh[n(S[k].fragment)+'.fsh'];if(!v||!f){out.push('skip '+k);continue}const p=gl.createProgram();gl.attachShader(p,v);gl.attachShader(p,f);gl.linkProgram(p);if(!gl.getProgramParameter(p,35714))out.push('LINK '+k+' '+gl.getProgramInfoLog(p));else lk++}
return [ok,lk,out]}''')
print(r[0],'shaders compile,',r[1],'programs link'); print('\n'.join(r[2])); b.close(); p.stop()
