from collections import deque
from functools import lru_cache
import asyncio,math,random,time,json,socket
from pathlib import Path
from aiohttp import web

root=Path(__file__).parent
nodes=[(180,145),(480,145),(780,145),(180,395),(480,395),(780,395),(480,270)]
peers={}
players={}
serial=0
phase='lobby'
spy=None
votes={}
messages=[]
bodies=[]
result=''
reason=''
end=blackout=cool=sabotage=0
reported=''
total=done=0
practice=False
def clear():
    global phase,spy,reason,result,blackout,done,total,practice
    phase='lobby';spy=None;reason=result='';blackout=done=total=0;practice=False
    bodies.clear();messages.clear();votes.clear()
    for i in list(players):
        if i not in peers: del players[i]
        else: players[i]['alive']=True
def add(i,name):
    color=next(c for c in range(8) if all(p['color']!=c for p in players.values()))
    players[i]=dict(name=name,color=color,x=480,y=270,alive=True,dx=0,dy=0)
def gather():
    for j,p in enumerate(players.values()):
        a=j*math.tau/len(players)
        p.update(x=480+42*math.cos(a),y=270+32*math.sin(a),dx=0,dy=0)
def start(now):
    global phase,spy,cool,sabotage,total,practice
    practice=len(peers)<3
    if practice:
        for i,name in enumerate(['Kelp','Ray','Pearl','Finn','Gale'][0:5-len(players)]):add(-1-i,name)
    phase='dive';spy=random.choice(list(players)) if not practice else random.choice([i for i in players if i<0])
    cool=now+14;sabotage=now+8;total=(len(players)-1)*3
    for i,p in players.items():
        p.update(alive=True,tasks=random.sample(range(6),3),call=True,goal=random.randrange(6),next=now+random.uniform(7,14),code=[])
    gather()
def distance(p,xy):return math.hypot(p['x']-xy[0],p['y']-xy[1])
def pos(p):return p['x'],p['y']
def legal(x,y):
    return (any((x-a)**2+(y-b)**2<=79**2 for a,b in nodes) or
        (180<=x<=780 and min(abs(y-145),abs(y-395))<=27) or
        (145<=y<=395 and min(abs(x-a) for a in (180,480,780))<=27))
def finish(who,why):
    global phase,result,reason
    phase='end';result=who;reason=why
def check():
    if phase not in ('dive','vote'):return
    if spy not in players or not players[spy]['alive']:finish('Crew','The Mole was removed.')
    elif done>=total:finish('Crew','All research stations synchronized.')
    elif sum(p['alive'] for p in players.values())<=2:finish('Mole','The Mole took control of the reef.')
def meeting(i,body,now):
    global phase,end,reported,blackout
    phase='vote';end=now+45;blackout=0
    reported=players[i]['name']+(' found '+body['name'] if body else ' called a council')
    messages.clear();votes.clear();bodies.clear()
    for p in players.values():p.update(dx=0,dy=0,code=[])
def resolve(now):
    global phase,cool,reason,end
    tally={k:list(votes.values()).count(k) for k in set(votes.values())}
    top=[k for k,v in tally.items() if v==max(tally.values())]
    reason='No one was removed.'
    if len(top)==1 and top[0] in players:
        p=players[top[0]];p['alive']=False;reason=p['name']+' was removed.'
    phase='dive';cool=now+14;end=now+5;gather();check()
def task(i,k):
    global done
    p=players[i];p['tasks'].remove(k);p['code']=[]
    if i!=spy:done+=1
    check()
def action(i,d,now):
    global cool,blackout,sabotage
    p=players[i];a=d.get('a');k=d.get('k')
    if phase=='lobby' and a=='start' and i==next(iter(peers)):start(now);return
    if phase=='end' and a=='reset' and i==next(iter(peers)):clear();return
    if phase=='vote' and p['alive']:
        if a=='chat' and now>=p.get('chat',0):
            line=str(d.get('text','')).strip()[:100]
            if line:messages.append(p['name']+': '+line);p['chat']=now+.55
        if a=='vote' and i not in votes and type(k)==int and (k==0 or k in players and players[k]['alive']):votes[i]=k
        return
    if phase!='dive':return
    if a=='move':
        x,y=d.get('x'),d.get('y')
        if all(type(n) in (float,int) and -2<=n<=2 for n in (x,y)):
            m=max(1,math.hypot(x,y));p.update(dx=x/m,dy=y/m,last=now)
    if a=='solve' and type(k)==int and k in p['tasks'] and distance(p,nodes[k])<65:
        if not p['code']:p['code']=random.sample(range(6),4);p['station']=k
        elif p['station']==k and d.get('code')==p['code']:task(i,k)
        else:p['code']=[]
    if a=='cancel':p['code']=[]
    if not p['alive']:return
    if a=='report':
        body=next((b for b in bodies if distance(p,pos(b))<68),None)
        if body:meeting(i,body,now)
        elif distance(p,nodes[6])<55 and p['call']:p['call']=False;meeting(i,None,now)
    if a=='jam' and i==spy and now>=sabotage:blackout=now+10;sabotage=now+35
    if a=='strike' and i==spy and now>=cool:
        q=min((q for j,q in players.items() if j!=i and q['alive']),key=lambda q:distance(p,pos(q)),default=None)
        if q and distance(p,pos(q))<57:
            q.update(alive=False,code=[]);bodies.append(dict(x=q['x'],y=q['y'],name=q['name'],color=q['color']))
            cool=now+22;check()
def bot(i,p,now):
    if not p['alive'] and i==spy:return
    if phase=='vote' and p['alive'] and i not in votes and now>end-36:
        choices=[j for j,q in players.items() if q['alive'] and j!=i]
        votes[i]=random.choice(choices+[0,0]);return
    if phase!='dive':return
    if i!=spy and p['alive'] and any(distance(p,pos(b))<58 for b in bodies):
        action(i,{'a':'report'},now);return
    k=p['tasks'][0] if i!=spy and p['tasks'] else p['goal']
    x,y=nodes[k]
    if i==spy and now>=cool:
        target=min((q for j,q in players.items() if j!=i and q['alive']),key=lambda q:distance(p,pos(q)))
        x,y=pos(target);action(i,{'a':'strike'},now)
        if now<cool:p['goal']=random.randrange(6)
    elif distance(p,(x,y))<15:
        if now>=p['next']:
            if i!=spy and p['tasks']:task(i,k)
            p.update(goal=random.randrange(6),next=now+random.uniform(10,17))
        p.update(dx=0,dy=0);return
    src=cell(p['x'],p['y'])
    goal=cell(x,y)
    if src!=goal:x,y=routes(goal).get(src,goal)
    dx,dy=x-p['x'],y-p['y'];m=max(1,math.hypot(dx,dy));p.update(dx=dx/m,dy=dy/m)

grid={(x,y) for x in range(90,880,10) for y in range(60,480,10) if all(legal(x+a,y+b) for a,b in [(8,0),(-8,0),(0,8),(0,-8)])}
def cell(x,y):
    q=(round(x/10)*10,round(y/10)*10)
    return q if q in grid else min(grid,key=lambda v:(x-v[0])**2+(y-v[1])**2)
@lru_cache(maxsize=18)
def routes(goal):
    visit=deque([goal]);route={goal:goal}
    while visit:
        x,y=visit.popleft()
        for q in ((x+10,y),(x-10,y),(x,y+10),(x,y-10)):
            if q in grid and q not in route:
                route[q]=(x,y);visit.append(q)
    return route
def step(now,dt):
    for i,p in players.items():
        if i<0:bot(i,p,now)
        if phase!='dive':continue
        if i>0 and now-p.get('last',0)>.45:p.update(dx=0,dy=0)
        speed=dt*(87 if i<0 else 146)
        for axis in 'xy':
            old=p[axis];p[axis]+=p['d'+axis]*speed
            if not legal(*pos(p)):p[axis]=old
    if phase=='vote' and (now>=end or all(i in votes for i,p in players.items() if p['alive'])):resolve(now)
def state(i,now):
    p=players[i];dark=phase=='dive' and now<blackout and i!=spy and p['alive']
    def visible(q):return not p['alive'] or distance(p,pos(q))<(115 if dark else 230)
    people=[dict(id=j,**{k:q[k] for k in ('name','color','alive','x','y')}) for j,q in players.items()
            if phase!='dive' or j==i or (q['alive'] or not p['alive']) and visible(q)]
    return dict(id=i,host=i==next(iter(peers)),phase=phase,people=people,spy=i==spy,tasks=p.get('tasks',[]),code=p.get('code',[]),station=p.get('station'),call=p.get('call'),practice=practice,
        done=done,total=total,dark=dark,cool=max(0,math.ceil(cool-now)),jam=max(0,math.ceil(sabotage-now)),bodies=[b for b in bodies if visible(b)],reported=reported,
        messages=messages[-15:],voted=list(votes),time=max(0,math.ceil(end-now)),result=result,reason=reason if phase=='end' or phase=='dive' and end>now else '',mole=players.get(spy,{}).get('name','Disconnected') if phase=='end' else '')
async def tick(app):
    last=time.monotonic()
    while True:
        await asyncio.sleep(.05);now=time.monotonic();step(now,min(.09,now-last));last=now
        for i,w in list(peers.items()):
            if not w.closed and (not w.get('send') or w['send'].done()):w['send']=asyncio.create_task(w.send_json(state(i,now)))
async def connect(req):
    global serial,total
    if req.headers.get('Origin','http://'+req.host)!='http://'+req.host:raise web.HTTPForbidden()
    w=web.WebSocketResponse(heartbeat=10,max_msg_size=512);await w.prepare(req)
    if len(peers)>=8 or phase!='lobby':
        await w.send_json({'error':'Match in progress' if phase!='lobby' else 'Room full'});await w.close();return w
    serial+=1;i=serial;peers[i]=w
    name=req.query.get('name','').strip()[:12] or 'Diver'
    if any(p['name']==name for p in players.values()):name=name[:8]+str(i)
    add(i,name)
    try:
        async for msg in w:
            if msg.type!=web.WSMsgType.TEXT:break
            d=msg.json()
            if isinstance(d,dict):action(i,d,time.monotonic())
    except (ValueError,ConnectionError):pass
    finally:
        peers.pop(i);p=players.pop(i);votes.pop(i,None)
        if not peers:clear()
        else:
            if i!=spy:total=max(0,total-len(p.get('tasks',[])))
            check()
    return w
async def loop(app):
    t=asyncio.create_task(tick(app));yield;t.cancel();await asyncio.gather(t,return_exceptions=True)
async def home(req):return web.FileResponse(root/'index.html')
async def apk(req):
    return web.FileResponse(root/'WhoIsTheLord.apk',headers={'Content-Type':'application/vnd.android.package-archive','Content-Disposition':'attachment; filename="WhoIsTheLord.apk"'})
app=web.Application();app.cleanup_ctx.append(loop);app.add_routes([web.get('/',home),web.get('/WhoIsTheLord.apk',apk),web.get('/play',connect)])
if __name__=='__main__':
    print(socket.gethostbyname_ex(socket.gethostname())[2]);web.run_app(app,host='0.0.0.0',port=8083)
