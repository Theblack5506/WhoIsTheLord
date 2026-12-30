import server as g
g.peers[1]=True
g.add(1,'test')
g.start(0)
for j in range(2400):
 g.step(j*.05,.05)
 if j%400==399: print(j//20,g.phase,g.done,[(i,round(p['x']),round(p['y'])) for i,p in g.players.items()])
