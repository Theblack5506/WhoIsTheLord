function practice(name,mole){
 const people=[name,'Pearl','Kelp','Gale','Ray'].map((name,i)=>({id:i+1,color:i,name,alive:true,x:480+i*6,y:270}))
 const me=people[0],villain=mole?me:people[1+Math.floor(Math.random()*4)]
 const shuffle=()=>[0,1,2,3,4,5].sort(()=>Math.random()-.5)
 const s={id:1,host:true,phase:'dive',people,spy:mole,tasks:shuffle().slice(0,3),code:[],call:true,done:0,total:12,dark:false,bodies:[],messages:[],voted:[],time:0,reason:'',practice:true}
 let t=0,cool=15,jam=7,dark=0,votes=[],dx=0,dy=0,last=performance.now(),timer
 const path=[6,1,0,3,4,5,2,1,6,4,3,0,1,2,5,4]
 const bots=people.slice(1).map((q,i)=>({q,n:i%2?9:1,left:3,next:10+i*5,speed:65+i*11}))
 const range=(p,q)=>Math.hypot(p.x-q.x,p.y-q.y)
 function legal(x,y){return N.some(([a,b])=>Math.hypot(x-a,y-b)<79)||(x>=180&&x<=780&&Math.min(Math.abs(y-145),Math.abs(y-395))<27)||(y>=145&&y<=395&&[180,480,780].some(a=>Math.abs(x-a)<27))}
 function nearest(p){return people.filter(q=>q!==p&&q.alive).sort((a,b)=>range(p,a)-range(p,b))[0]}
 function strike(){
  const q=nearest(villain)
  if(!q||cool>t||range(villain,q)>=57)return
  q.alive=false;if(q===me)s.code=[]
  s.bodies.push({...q});cool=t+22;checkWin()
 }
 function checkWin(){
  if(!villain.alive||s.done===12||people.filter(q=>q.alive).length<=2){
   s.phase='end';s.result=!villain.alive||s.done===12?'Crew':'Mole';s.mole=villain.name
   s.reason=!villain.alive?'The Mole was removed.':s.done===12?'All stations synchronized.':'The Mole took the reef.'
  }
 }
 function report(q){
  const wreck=s.bodies.find(b=>range(q,b)<68)
  if(!wreck){
   if(q!==me||!s.call||dist(N[6])>=55)return
   s.call=false
  }
  s.reported=q.name+(wreck?' found '+wreck.name:' called a council')
  s.phase='vote';s.time=25;s.code=[];s.voted=[];votes=[];dx=dy=0;dark=0
  s.messages=bots.filter(b=>b.q.alive).map(b=>{
   const seen=wreck&&range(b.q,wreck)<140
   return b.q.name+': '+(seen?'I was near the wreck.':'I was checking '+rooms[N.map(([x,y])=>Math.hypot(x-b.q.x,y-b.q.y)).reduce((a,v,i,arr)=>v<arr[a]?i:a,0)]+'.')
  })
  s.bodies=[]
 }
 function resolve(){
  const count=people.concat([{id:0}]).map(q=>({id:q.id,n:votes.filter(k=>k===q.id).length})).sort((a,b)=>b.n-a.n)
  if(count[0].n>count[1].n&&count[0].id)people[count[0].id-1].alive=false
  s.phase='dive';cool=t+15;people.forEach((q,i)=>{q.x=480+i*6;q.y=270})
  bots.forEach((b,i)=>b.n=i%2?9:1);checkWin()
 }
 function act({a,k,text,code}){
  if(a==='reset'){clearInterval(timer);socket.onclose();return}
  if(s.phase==='vote'){
   if(me.alive&&a==='chat')s.messages.push(name+': '+text)
   if(me.alive&&a==='vote'&&!s.voted.includes(1)){votes.push(k);s.voted.push(1)}
   return
  }
  if(a==='move'){const m=Math.max(1,Math.hypot(arguments[0].x,arguments[0].y));dx=arguments[0].x/m;dy=arguments[0].y/m}
  if(a==='solve'&&s.tasks.includes(k)&&Math.hypot(me.x-N[k][0],me.y-N[k][1])<65){
   if(!s.code.length){s.code=shuffle().slice(0,4);s.station=k}
   else if(code?.join()===s.code.join()){s.code=[];s.tasks=s.tasks.filter(n=>n!==k);if(!mole)s.done++;checkWin()}
  }
  if(a==='cancel')s.code=[]
  if(!me.alive)return
  if(a==='report')report(me)
  if(a==='strike'&&mole)strike()
  if(a==='jam'&&mole&&t>=jam){dark=t+10;jam=t+35}
 }
 function frame(){
  const now=performance.now(),dt=Math.min(.1,(now-last)/1000);last=now;t+=dt
  if(s.phase==='vote'){
   s.time-=dt
   if(s.time<20)for(const {q} of bots)if(q.alive&&!s.voted.includes(q.id)){
    const pool=people.filter(p=>p.alive&&p!==q)
    votes.push(Math.random()<.35?0:pool[Math.floor(Math.random()*pool.length)].id);s.voted.push(q.id)
   }
   if(s.time<=0||s.voted.length>=people.filter(q=>q.alive).length)resolve()
  }else if(s.phase==='dive'){
   if(legal(me.x+dx*146*dt,me.y))me.x+=dx*146*dt
   if(legal(me.x,me.y+dy*146*dt))me.y+=dy*146*dt
   for(const b of bots){
    const q=b.q
    if(q===villain){
     if(t>=jam){dark=t+8;jam=t+38}
     strike();if(s.phase!=='dive')break
    }else if(q.alive&&dark<t&&s.bodies.some(w=>range(q,w)<63)){report(q);break}
    const [x,y]=N[path[b.n]],d=Math.hypot(x-q.x,y-q.y)
    if(d<5){
     if(t>=b.next&&b.left&&q!==villain&&path[b.n]!==6){b.left--;b.next=t+17;s.done++;checkWin();if(s.phase==='end')break}
     b.n=(b.n+1)%path.length
    }else{
     const step=Math.min(d,b.speed*dt*(dark>t&&q!==villain?.42:1))
     q.x+=(x-q.x)*step/d;q.y+=(y-q.y)*step/d
    }
   }
  }
  const limited=s.phase==='dive'&&me.alive,blind=limited&&!mole&&dark>t
  const visible=q=>!limited||range(me,q)<(blind?115:230)
  socket.onmessage({data:JSON.stringify({...s,people:people.filter(q=>visible(q)&&(!limited||q.alive)),bodies:s.bodies.filter(visible),time:Math.ceil(s.time),cool:Math.max(0,Math.ceil(cool-t)),jam:Math.max(0,Math.ceil(jam-t)),dark:blind})})
 }
 const socket={readyState:1,send:msg=>act(JSON.parse(msg))}
 timer=setInterval(frame,50);return socket
}
