from playwright.sync_api import sync_playwright
p=sync_playwright().start()
b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-angle=swiftshader','--enable-unsafe-swiftshader','--ignore-gpu-blocklist'])
g=b.new_page(); g.goto('about:blank'); g.add_script_tag(content=open(__import__('sys').argv[1]).read())
r=g.evaluate('''()=>{const gl=document.createElement('canvas').getContext('webgl2');const out=[];let ok=0,qk=0;
const sh=(t,s,n)=>{const x=gl.createShader(t);gl.shaderSource(x,s);gl.compileShader(x);if(!gl.getShaderParameter(x,35713)){const l=gl.getShaderInfoLog(x);const m=l.match(/0:(\\d+)/);out.push(n+' '+l.trim().slice(0,200)+' | '+(m?s.split('\\n')[m[1]-1]:''));return null}return x};
for(const p of P){const v=sh(35633,p.v,p.n+'.vsh'),f=sh(35632,p.f,p.n+'.fsh');if(!v||!f)continue;const g=gl.createProgram();p.a.forEach((a,i)=>gl.bindAttribLocation(g,i,a[0]));gl.attachShader(g,v);gl.attachShader(g,f);gl.linkProgram(g);
if(!gl.getProgramParameter(g,35714)){out.push('LINK '+p.n+' '+gl.getProgramInfoLog(g));continue}ok++;
const n=gl.getProgramParameter(g,35721);const INT=[5124,35667,35668,35669];for(let i=0;i<n;i++){const a=gl.getActiveAttrib(g,i);if(a.name.startsWith('gl_'))continue;const w=p.a.find(z=>z[0]==a.name);if(!w)out.push('ATTR missing '+p.n+' '+a.name);else if(w[1]==INT.includes(a.type))out.push('ATTR TYPE '+p.n+' '+a.name+' type '+a.type)}
const B=gl.getProgramParameter(g,35382);for(let i=0;i<B;i++){const u=gl.getActiveUniformBlockName(g,i);if(!p.u.find(z=>z[0]==u)&&!['Projection','Lighting','Fog','Globals'].includes(u))out.push('BLOCK '+p.n+' '+u)}
for(const s of p.s)if(!gl.getUniformLocation(g,s))out.push('unused sampler '+p.n+' '+s)}
for(const [n,s] of Q){if(sh(n.endsWith('fsh')?35632:35633,s,'post/'+n))qk++}
return [ok,P.length,qk,Q.length,out]}''')
print(r[0],'of',r[1],'pipelines link;',r[2],'of',r[3],'post shaders compile'); print('\n'.join(r[4])); b.close(); p.stop()
