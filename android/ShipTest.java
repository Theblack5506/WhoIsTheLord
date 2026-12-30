package game.reef.whoisthelord;
import static game.reef.whoisthelord.Room.*;
import java.io.*;
public class ShipTest{
 static Room fresh(int n){
  Room r=new Room("Captain",false);
  for(int i=1;i<n;i++){int j=r.join("Crew"+i,"V23"+r.pin);assert j==i;}
  r.start();r.now=60;for(Player p:r.ps)if(p!=null&&!p.bad){p.op=new Op();p.tasks=0;while(Integer.bitCount(p.tasks)<4)p.tasks|=1<<r.rng.nextInt(16);}return r;
 }
 static State state(Room r,int i)throws Exception{return Room.read(new DataInputStream(new ByteArrayInputStream(r.snapshot(i))));}
 static void solve(Room r,int i,int k){
  Player h=r.ps[i];
  if(k==5){for(char c:(h.code.equals("5")?"134313434313":"134313").toCharArray())r.command(i,"water"+c);}
  if(k==6)for(int j=0;j<3;j++)for(int t=0;t<3&&!h.code.isEmpty()&&((h.bits>>(2*j))&3)!=0;t++)r.command(i,"ring"+j);
  if(k==7){for(char c:(h.code.equals("3A8")?"12326A989ABF":"489A62326ABF").toCharArray())r.command(i,"fly"+c);}
  if(k==8)for(int m=0;m<64;m++)if(Integer.bitCount(m)==3&&alloy(m)==Integer.parseInt(h.code)){for(int j=0;j<6;j++)if((m&(1<<j))!=0)r.command(i,"ore"+j);break;}
  if(k==9)for(int j=0;j<4;j++){r.now+=.5;r.command(i,"shot"+asteroid(r.now-h.started,0));}
  if(k==10)for(int j=0;j<4;j++)for(int n=0;n<4&&!h.code.isEmpty()&&((h.bits>>(2*j))&3)!=PIPES[j];n++)r.command(i,"pipe"+j);
  if(k==11){r.now+=5;r.command(i,"scan");}
  if(k==12)for(int j=1;j<LASER.length;j++)r.command(i,"maze"+"0123456789ABCDEF".charAt(LASER[j]));
  if(k==13)for(char c:h.code.toCharArray())r.command(i,"chip"+c);
  if(k==14)for(int j=0;j<3;j++){r.now=h.started+Math.acos(-10./49)/(1.72+j*.24);r.command(i,"fuel");}
  if(k==15){int id=0;while(id==i||r.ps[id].bad)id++;r.ps[id].x=X[2];r.ps[id].y=0;r.command(id,"assist");r.command(i,"link");}
  assert h.code.isEmpty():k+" "+h.bits;
 }
 static void repair(Room m,int i)throws Exception{
  Player p=m.ps[i];m.command(i,"repair");
  if(p.code.isEmpty())return;
  assert state(m,i).station==PANEL;
  if(m.crisis==1){
   m.command(i,"stabilize");assert p.station==PANEL;
   m.now+=.95;m.command(i,"stabilize");
  }else if(m.crisis==2){
   m.command(i,"valve"+((p.code.charAt(0)-48+1)%3));assert p.bits==0;
   for(char v:p.code.toCharArray())m.command(i,"valve"+v);
  }else if(m.crisis==6){
   for(int mask=1;mask<16;mask++){
    int bits=p.bits;for(int z=0;z<4;z++)if((mask&(1<<z))!=0)bits^=LINKS[z];
    if(bits==15){for(int z=0;z<4;z++)if((mask&(1<<z))!=0)m.command(i,"fuse"+z);break;}
   }
  }
  assert p.code.isEmpty();
 }
 static void operations()throws Exception{
  Room r=fresh(6);int i=0;while(r.ps[i].bad)i++;int h=i+1;while(r.ps[h].bad)h++;int b=0;while(!r.ps[b].bad)b++;
  Player p=r.ps[i],z=r.ps[h],m=r.ps[b];r.total=999;
  boolean[] seen=new boolean[41];
  for(int a=0;a<300;a++){p.tasks=0;r.deal(p);assert Integer.bitCount(p.tasks)==4;for(int d:p.op.deck)seen[d]=true;}
  for(int d=16;d<=40;d++)assert seen[d];
  p.op=new Op();p.x=TX[16];p.y=TY[16];
  for(int d=16;d<=40;d++){
   p.x=TX[16];p.y=TY[16];p.tasks=1<<16;Op u=p.op;u.deck[16]=d;
   r.command(i,"sync");assert state(r,i).tasks==65536&&state(r,i).op.id==d;
   if(d==34){r.command(i,"op1");r.command(i,"op3");assert u.a==0&&u.b==0;}
   if(d==32){r.command(i,"op"+((u.seq.charAt(0)-47)%9));assert u.n==0&&state(r,i).op.feedback<0;}
   if(d==18){r.command(i,"op11");assert u.a==9;}
   if(d==27){r.command(i,"op1");r.command(i,"op2");assert u.a==0;}
   if(d==25){u.age=100;r.command(i,"op4");assert u.age==0;}
   if(d==24){u.b=0;u.c=-8;r.runOp(p);assert u.b==0;}
   if(d>=36){
    assert state(r,i).op.seq.isEmpty();r.command(i,"op0");assert u.n==0;
    z.x=X[supportRoom(p)];z.y=Y[supportRoom(p)];if(d==38){z.x=p.x;z.y=p.y;}
    assert state(r,h).op.aid==i;r.command(h,"aid"+i);
   }
   for(int j=0;j<600&&p.tasks!=0;j++){
    int v=u.n<u.seq.length()?u.seq.charAt(u.n)-48:0;
    switch(d){
     case 16:case 19:if(Math.abs(aim(u)-target(u))>6){r.runOp(p);continue;}break;
     case 17:v=3-v;break;
     case 18:v=1;break;
     case 21:r.command(i,"op0");for(int a=0;a<40;a++)r.runOp(p);v=1;break;
     case 22:case 29:case 31:v=tile(u);break;
     case 23:v=j;break;
     case 24:if(u.c>=8)r.command(i,u.a<50?"op0":"op1");r.runOp(p);continue;
     case 25:if(u.age<u.goal*14){r.runOp(p);continue;}break;
     case 26:v=(v+1)%4;break;
     case 27:v=(u.goal-u.a)%3==0?0:1;break;
     case 28:v=u.n;break;
     case 30:r.command(i,"op4");break;
     case 33:v=Integer.numberOfTrailingZeros(u.a);break;
     case 34:v=u.b==6?2:u.seq.charAt(u.b)-48;break;
     case 35:r.runOp(p);if(p.tasks==0)continue;break;
     case 38:p.x=p.y=z.x=z.y=0;r.runOp(p);continue;
     case 39:r.command(h,"aid"+i);break;
    }
    r.command(i,"op"+v);
   }
   assert p.tasks==0&&r.done==d-15:"mission "+d;
  }
  m.x=p.x;m.y=p.y;r.command(i,"trick2");assert state(r,i).op.warning==-1;
  r.command(b,"trick0");assert state(r,i).people[b].working;r.now+=9;
  r.command(b,"trick1");assert p.tasks==65536&&r.done==24;r.now+=26;
  r.command(b,"trick2");assert state(r,i).op.warning==16;r.now+=26;
  r.command(b,"trick3");r.command(i,"sync");assert p.code.isEmpty();r.now+=13;r.command(i,"sync");assert r.active(p);
  r.meeting(z,null);assert !r.active(p);r.resumeRound();
  p.x=z.x=TX[16];p.y=z.y=TY[16];p.op.deck[16]=38;r.command(i,"sync");r.command(h,"aid"+i);assert p.op.c==1;
  r.leave(h);r.runOp(p);assert p.op.c==0&&p.tasks!=0;
  System.out.println("25 mission solutions, partner disconnect, interruption, Aurora Bay and four tricks passed");
 }
 public static void main(String[] args)throws Exception{
  operations();
  for(int[] w:WAY)assert legal(w[0],w[1]);
  for(int[] e:TRACK)for(int t=0;t<=100;t++)assert legal(e[0]+(e[2]-e[0])*t/100.,e[1]+(e[3]-e[1])*t/100.);
  for(int pass=0;pass<2;pass++){
   Room test=fresh(6);int id=0;while(test.ps[id].bad)id++;
   Player h=test.ps[id];h.tasks=480;assert state(test,id).tasks==480;
   for(int k=5;k<=8;k++){
    h.x=TX[k];h.y=TY[k];assert legal(h.x,h.y);test.command(id,"sync");assert h.station==k;
    if(k==5)h.code=pass==0?"5":"6";
    if(k==7)h.code=pass==0?"3A8":"8A3";
    solve(test,id,k);
   }
  }
  for(int n=4;n<=8;n++){
   Room r=fresh(n);int bad=0;
   for(int i=0;i<n;i++){State s=state(r,i);if(s.mole)bad++;else assert Integer.bitCount(s.tasks)==4;}
   assert bad==(n>=7?2:1);
  }
  Room r=fresh(6);int b=0;while(!r.ps[b].bad)b++;int a=(b+1)%6;
  Player q=r.ps[a],p=r.ps[b];
  q.x=VX[0];q.y=VY[0];r.command(a,"vent");assert q.y==VY[0];
  p.x=VX[0];p.y=VY[0];r.command(b,"vent");assert p.y==VY[1];
  r.command(b,"lock1");q.x=0;q.y=-867;r.command(a,"m 0 100");r.tick();assert q.y==-867;
  r.command(b,"jam");assert r.dark==0;r.now+=9;r.tick();r.command(a,"m 0 100");r.tick();assert q.y>-867;
  q.x=1540;q.y=0;p.x=0;p.y=0;assert state(r,a).feed[b]!=null&&state(r,b).feed[b]==null;
  p.y=1092;assert state(r,a).feed[b]==null;
  for(int k=0;k<VX.length;k++){
   p.x=VX[k];p.y=VY[k];p.vent=0;r.command(b,"vent");
   assert p.x==VX[k^1]&&p.y==VY[k^1]&&area(p.x,p.y)==EXIT_ROOM[k];
   r.command(b,"vent");assert p.x==VX[k^1];
  }
  r.now+=17;r.command(b,"jam");assert state(r,a).dark&&!state(r,b).dark;
  r.now+=11;assert !state(r,a).dark;
  q.x=q.y=0;r.command(a,"report");assert r.phase==VOTE;
  r.command(a,"v"+b);r.command(b,"v"+b);r.now+=54;r.tick();assert p.alive&&r.phase==DIVE;
  r.command(a,"report");assert r.phase==DIVE;
  r=fresh(6);
  for(int i=0;i<6;i++)if(!r.ps[i].bad){
   Player h=r.ps[i];
   for(int k=0;k<TX.length;k++)if((h.tasks&(1<<k))!=0){
    h.x=TX[k];h.y=TY[k];r.command(i,"sync");assert h.station==k;
    if(k>=5)solve(r,i,k);else if(k==0){
     for(int mask=1;mask<=15;mask++){
      int bits=h.bits;for(int j=0;j<4;j++)if((mask&(1<<j))!=0)bits^=LINKS[j];
      if(bits==15){assert Integer.bitCount(mask)>=3;for(int j=0;j<4;j++)if((mask&(1<<j))!=0)r.command(i,"b"+j);break;}
     }
    }else if(k==2){
     r.command(i,"stop");assert !h.code.isEmpty();
     for(int n=0;n<3;n++){
      assert step(h)==n;r.now=h.started+Math.acos((50.-GOAL[n])/49)/(1.72+n*.24);r.command(i,"stop");
     }
    }else if(k==3){
     r.command(i,"ok"+h.code);assert !h.code.isEmpty();r.now+=2.6;
     assert state(r,i).code.equals("hidden");r.command(i,"ok00000");assert h.code.length()==5;
     r.now+=2.6;r.command(i,"ok"+h.code);
    }else if(k==4){r.now+=3.3;for(char c:h.code.toCharArray())r.command(i,"echo"+c);}
    else for(int j=0;j<3;j++){char l=h.code.charAt(3+j);r.command(i,"w"+l+h.code.indexOf(l));}
    assert h.code.isEmpty();
   }
  }
  assert r.phase==END&&r.done==20;
  r=fresh(5);Player runner=r.ps[0];runner.x=runner.y=0;r.ps[1].x=248;r.ps[1].y=0;
  assert state(r,0).people[1]==null;r.ps[1].x=225;assert state(r,0).people[1]!=null;
  r.command(0,"m 100 0");r.tick();assert runner.x>8&&runner.x<12;
  double x=runner.x;r.command(0,"m 0 0");for(int n=0;n<10;n++)r.tick();
  assert runner.x-x<4&&runner.vx==0;
  r=fresh(6);
  for(int i=0;i<6;i++){r.ps[i].bad=i==0;r.ps[i].x=150+i*10;r.ps[i].y=0;}
  r.command(1,"jam");r.command(1,"lock4");assert r.dark==0&&r.locked==0;
  r.command(0,"strike");assert !r.ps[1].alive;
  r.command(1,"hunt2");r.tick();assert state(r,1).hunt==2&&r.ps[1].x==r.ps[2].x;
  assert state(r,0).people[1].x==160;
  r.command(1,"protect");assert state(r,2).shield&&state(r,1).spent;
  r.now+=50;r.command(0,"strike");assert r.ps[2].alive&&!state(r,2).shield&&state(r,2).saved;
  r.command(1,"protect");assert !r.ps[2].shield;
  r.now+=50;r.command(0,"strike");r.tick();assert !r.ps[2].alive&&state(r,1).hunt==-1;
  r.ps[1].bad=true;r.command(1,"jam");assert r.dark==0&&!state(r,1).mole;
  Room fx=fresh(8);int mask=0;
  for(int j=0;j<8;j++){fx.ps[j].bad=j==0;fx.ps[j].x=j*10;fx.ps[j].y=0;}
  for(int j=1;j<=4;j++){
   fx.now+=51;fx.command(0,"strike");Player v=state(fx,0).people[j];
   assert v.wreck&&v.death==0;assert v.attacker==fx.ps[0].color&&state(fx,j).people[j].attacker==v.attacker&&state(fx,7).people[j].attacker==-1;mask|=1<<v.effect;
   assert state(fx,0).cool==50;
   fx.now+=49;fx.command(0,"strike");assert fx.ps[j+1].alive;
   fx.now+=1.3;assert state(fx,0).people[j].death==1;
  }
  assert mask==15;
  Room echo=fresh(5);Player pilot=echo.ps[0];pilot.bad=false;pilot.tasks=16;pilot.x=TX[4];pilot.y=TY[4];echo.command(0,"sync");
  String pattern=pilot.code;assert state(echo,0).code.equals("echo")&&state(echo,0).bits>=10;
  echo.command(0,"echo"+pattern.charAt(0));assert pilot.bits==0;
  echo.now+=3.4;echo.command(0,"echo"+pattern.charAt(0));assert pilot.bits==1;
  echo.command(0,"echo"+pattern.charAt(0));assert pilot.bits==0&&state(echo,0).bits>=10;
  echo.now+=3.4;for(char c:pattern.toCharArray())echo.command(0,"echo"+c);
  assert pilot.tasks==0&&echo.done==1;
  for(int job=9;job<16;job++){
   Room m=fresh(6);int id=0;while(m.ps[id].bad)id++;Player pilot2=m.ps[id];
   pilot2.tasks=1<<job;pilot2.x=TX[job];pilot2.y=TY[job];assert legal(pilot2.x,pilot2.y);
   m.command(id,"sync");assert state(m,id).station==job;
   solve(m,id,job);assert m.done==1&&pilot2.tasks==0;
  }
  for(int n=0;n<2;n++){
   Room m=fresh(6);int j=0,u=0,c=0;
   while(!m.ps[j].judge)j++;while(!m.ps[u].shifter)u++;while(c==j||c==u)c++;
   m.command(u,"shape"+c);assert state(m,j).people[u].name.equals(m.ps[c].name);
   m.now+=13;assert state(m,j).people[u].name.equals(m.ps[u].name);
   m.meeting(m.ps[j],null);m.command(j,"v"+c);assert m.ps[j].vote<0;m.now+=9;
   m.command(j,"rule"+u);assert m.phase==VOTE;m.ps[j].completed=2;
   m.command(j,"rule"+(n==0?u:c));assert !m.ps[n==0?u:j].alive&&m.ps[j].ruled;
  }
  for(int k=1;k<=6;k++){
   Room m=fresh(6);int u=0;while(!m.ps[u].bad)u++;int j=(u+1)%6,c=(u+2)%6;
   m.command(j,"crisis"+k);assert m.crisis==0;m.command(u,"crisis"+k);assert state(m,c).crisis==k;
   if(k==5)assert state(m,c).people[j].name.equals("???");
   if(k==6)assert state(m,j).dark;
   for(int z=0;z<FIX[k].length;z++){
    int index=FIX[k][z];m.ps[j].x=X[index];m.ps[j].y=Y[index];repair(m,j);
    if(z==1&&k==1){assert m.crisis==1;m.ps[c].x=X[index];m.ps[c].y=Y[index];repair(m,c);}
   }
   m.now+=21;m.tick();assert m.crisis==0;
  }
  Room chaos=fresh(6);chaos.opts[0]=3;chaos.chaosAt=chaos.now;chaos.disaster(6);chaos.tick();
  assert state(chaos,0).surge>=4&&chaos.crisis==6&&state(chaos,0).chaosIn==30;
  chaos.now+=16;chaos.tick();assert chaos.surge==0&&chaos.crisis==6;
  Room comm=fresh(6);comm.disaster(3);assert state(comm,0).tasks==0&&state(comm,0).total==0;
  comm.now+=21;comm.tick();assert state(comm,0).total==20;
  for(int mode=0;mode<4;mode++){
   Room m=new Room("Host",true);m.opts[0]=mode;m.start();m.now=61;
   if(mode==0){m.disaster(2);m.now+=41;m.tick();assert m.phase==END;}
   if(mode==1){m.now=184;m.tick();assert m.phase==END&&m.notice.startsWith("Crew");}
   if(mode==2){m.jam=m.now+25;assert state(m,0).dark;m.command(0,"torch");m.tick();assert !state(m,0).dark&&m.ps[0].battery<100;}
   if(mode==3){m.tick();assert m.crisis>0;}
  }
  System.out.println("Seven new jobs, Judge, Shapeshifter, six disasters and four modes passed");
  System.out.println("Echo pads timing, privacy, retry and completion passed");
  System.out.println("Ghost privacy, tracking, one-use shield and sabotage permissions passed");
  System.out.println("Acceleration, braking and reduced sight passed");
  System.out.println("Role thresholds, vent, lockdown, radar privacy, lights, vote majority and all jobs passed");
 }
}

