import asyncio,server as g
from aiohttp.test_utils import TestServer,TestClient
async def run():
    async with TestClient(TestServer(g.app)) as client:
        sockets=[await client.ws_connect('/play?name=p'+str(i)) for i in range(8)]
        extra=await client.ws_connect('/play')
        assert 'error' in await extra.receive_json()
        await sockets[0].send_json({'a':'start'})
        await asyncio.sleep(.15)
        assert g.phase=='dive'
        assert sum(g.state(i,0)['spy'] for i in g.players)==1
        mole=g.spy
        victim,caller=[i for i in g.players if i!=mole][:2]
        now=g.cool+1
        for p in g.players.values():p.update(x=480,y=270)
        g.action(mole,{'a':'jam'},now)
        assert g.state(victim,now)['dark']
        g.action(mole,{'a':'strike'},now)
        assert len(g.bodies)==1
        caller=next(i for i,p in g.players.items() if p['alive'] and i!=mole)
        g.action(caller,{'a':'report'},now)
        assert g.phase=='vote'
        for i in g.players:g.action(i,{'a':'vote','k':mole},now)
        g.step(now,.01)
        assert g.result=='Crew'
        g.clear();g.start(now)
        for i,p in g.players.items():
            if i==g.spy:continue
            for k in p['tasks'][:]:
                p['x'],p['y']=g.nodes[k]
                g.action(i,dict(a='solve',k=k),now)
                g.action(i,dict(a='solve',k=k,code=p['code']),now)
        assert g.result=='Crew' and g.done==21
        for w in sockets:await w.close()
        print('8 sockets, capacity, private roles, jam, wreck, report, council, vote win and puzzle win passed')
asyncio.run(run())
