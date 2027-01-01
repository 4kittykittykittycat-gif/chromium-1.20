"""Runs every command written in tests/game on Mojang's own server on this machine, and prints those it refuses.

Start the server first, in the same folder:  GAME_VERSION=<id> tests/game/server.sh "$PWD/s" > server.log 2>&1 &
Then: python3 <repo>/scripts/dev/check_commands.py <id>. Words with a 1 in them are gaps the test fills in, those lines are fine.
"""
import ast, json, os, re, sys, time
from pathlib import Path

GAME = Path(__file__).resolve().parents[2] / 'tests/game'
sys.path.insert(0, str(GAME))
W="advancement attribute clear clone damage data effect enchant execute experience fill fillbiome function gamemode gamerule give item kill locate loot particle place playsound ride scoreboard setblock summon tag team teleport tellraw time title tp weather worldborder xp say bossbar spawnpoint setworldspawn difficulty forceload spreadplayers trigger dialog waypoint".split()
out={}
def text(n):
    if isinstance(n,ast.Constant) and isinstance(n.value,str): return n.value
    if isinstance(n,ast.JoinedStr):
        r=''
        for v in n.values:
            r+= v.value if isinstance(v,ast.Constant) else '1'
        return r
for f in sorted(GAME.glob('*.py')):
    if f.name=='older.py': continue
    seen=set()
    for n in ast.walk(ast.parse(f.read_text())):
        if id(n) in seen: continue
        if isinstance(n,ast.JoinedStr):
            for v in ast.walk(n): seen.add(id(v))
        t=text(n)
        if not t or '\n' in t: continue
        w=t.lstrip('/').split(' ')[0]
        if w in W and ' ' in t: out.setdefault(t.lstrip('/'),f'{f.name}:{n.lineno}')
cmds = out
os.environ['GAME_VERSION']=sys.argv[1] if len(sys.argv)>1 else '1.21.11'
import bot,words
b=bot.Bot('127.0.0.1',25565,'Tester')
print('in world',b.in_world(),b.pos,b.gone)
f=open('s/in','w')
def do(x): f.write(x+'\n'); f.flush()
do('op Tester'); do('gamerule max_command_sequence_length 65536')
keys=[k for k in cmds if not k.startswith(('kill','title @a times'))]
start=os.path.getsize('server.log')
for i,k in enumerate(keys):
    k2=words.now(k,bot.PROTOCOL)
    if k2.startswith('execute as') or 1: do(f'say M{i}'); do(f'execute as Tester at Tester run {k2}')
    time.sleep(0.02)
do('say END'); b.command('list'); time.sleep(6)
print('chat',b.hears('commands.list',5),b.gone,b.heard[-1:])
log=open('server.log',errors='replace').read()[-(os.path.getsize('server.log')-start):]
parts=re.split(r'\[Server\] M(\d+)\n',log)
for i,t in zip(parts[1::2],parts[2::2]):
    if '<--[HERE]' in t:
        lines=[re.sub(r'^\[.*?\]: ','',l) for l in t.split('\n') if l]
        n=next(j for j,l in enumerate(lines) if '<--[HERE]' in l)
        k=keys[int(i)]; print(cmds[k],'|',words.now(k,bot.PROTOCOL)[:170],'\n     ',lines[n-1][:130] if n else '','|',lines[n][-60:])
