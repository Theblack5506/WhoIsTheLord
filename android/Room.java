package game.reef.whoisthelord;
import java.io.*;
import java.util.*;
import java.net.*;
import java.util.concurrent.*;
import java.security.SecureRandom;

final class Room {
 static final int PORT=38261;
 static final int LOBBY=0,DIVE=1,VOTE=2,END=3;
 static final int[] X={0,0,1540,0,-1540,-1540,1540,1540,-1540,0},Y={0,-1092,0,1092,0,-1092,-1092,1092,1092,-2184};
 static final String[] LAB={"Meeting Hub","Generator","Security","Medbay","Vault","Hydroponics","Observatory","Hangar","Foundry","Aurora Bay"};
 static final int[] TX={200,1890,346,-1736,-1344,-1355,1736,1344,-1725,1310,-1750,-210,1770,-1300,1760,0,180},TY={-1225,28,1119,-53,-91,-1154,-1154,1162,1162,-1100,-1070,1092,1060,1080,105,-1092,-2100};
 static final String[] JOB={"Flip breakers","Match wires","Calibrate meter","Crack the PIN","Echo pads","Mix coolant","Align star rings","Pilot the drone","Cast an alloy","Asteroid patrol","Seal the pipes","Medical scan","Laser maze","Robot repair","Fuel transfer","Link terminals"};
 static final int[] VX={265,134,-1722,1764,-1316,1330},VY={-955,1210,129,-966,1204,973};
 static final int[] EXIT_ROOM={3,1,6,4,7,8},CAMS={0,1,4};
 static boolean console(Player p){return p.alive&&dist(p,X[2],-120)<128;}
 static boolean watched(int room){for(int c:CAMS)if(c==room)return true;return false;}
 static final int[] WEIGHTS={2,3,5,7,11,13};
 static final int[][] TRACK={{0,-2184,0,1092},{-1540,-1092,1540,-1092},{-1540,0,1540,0},{-1540,-1092,-1540,1554},{1540,-1092,1540,1554},{-1540,1554,1540,1554}};
 static int jobRoom(int k){return area(TX[k],TY[k]);}
 static int alloy(int bits){int sum=0;for(int i=0;i<6;i++)if((bits&(1<<i))!=0)sum+=WEIGHTS[i];return sum;}
 static int rotate(int bits,int dial){
  for(int i=dial;i<=Math.min(2,dial+1);i++){int v=1<<(2*i);bits=(bits&~(3*v))|(((bits/v+1)%4)*v);}return bits;
 }
 static final String[] OPT={"Mode","Impostors","Kill delay","Speed","Vision","Jobs","Difficulty","Vote time","Judge","Shapeshifter","Disasters","Secret votes","Show role","Discussion"};
 static final String[][] CH={{"Classic","Hunt","Blackout","Chaos"},{"Auto","1","2"},{"50s","30s","20s","65s"},{"Normal","Fast","Slow"},{"Normal","Wide","Short"},{"4","6","2"},{"Normal","Hard","Easy"},{"45s","60s","30s"},{"On","Off"},{"On","Off"},{"Normal","Hard","Easy"},{"On","Off"},{"On","Off"},{"8s","15s","Off"}};
 static final String[] ALERT={"","Reactor","Oxygen","Comms","Gravity","Scramble","Power"};
 static final int[][] FIX={{},{1,8},{5,3},{},{},{},{1}};
 static final String[] SAB={"Lights out","Lock Vault","Lock Generator","Reactor","Oxygen","Comms","Gravity","Scramble","Power"};
 static final String[] CMD={"jam","lock4","lock1","crisis1","crisis2","crisis3","crisis4","crisis5","crisis6"};
 static final int[] PIPES={2,1,0,3},LASER={0,1,5,6,10,9,13,14,15};
 static int fixAt(Player p,int event){for(int n=0;n<FIX[event].length;n++){int r=FIX[event][n];if(dist(p,X[r],Y[r])<115)return n;}return -1;}
 static final String[] OPS={"Meteor defense","Alien DNA","Satellite alignment","Magnetic crane","Planet ID","Charge battery","Alien infestation","Frozen engine","Moon landing","Decode transmission","Bomb disposal","Chemical mixing","Mechanical repair","Alien garden","Cargo sorting","Virus removal","Star mapping","Fire control","Program robot","Black hole escape","Blind repair","Dual keys","Heavy cargo","Emergency surgery","Secret password"};
 static final int[][] POOLS={{20,22,23,28,29,31},{16,17,18,19,21,25,26,30,32},{24,27,33,34,35}};
 static final class Op{
  int feedback;int[] deck=new int[17];int id,n,a,b,c,goal,age,aid=-1,room,warning=-1,broken=-1,wait,history;
  String seq="",hint="";double fake,ready,key,other,blocked;
  void write(DataOutputStream out)throws IOException{
   for(int d:deck)out.writeByte(d);
   for(int d:new int[]{id,n,a,b,c,goal,age,aid,room,warning,broken,wait})out.writeInt(d);
   out.writeInt(feedback);out.writeUTF(seq);out.writeUTF(hint);
  }
  void read(DataInputStream in)throws IOException{
   for(int i=0;i<deck.length;i++)deck[i]=in.readByte();
   id=in.readInt();n=in.readInt();a=in.readInt();b=in.readInt();c=in.readInt();goal=in.readInt();age=in.readInt();aid=in.readInt();room=in.readInt();warning=in.readInt();broken=in.readInt();wait=in.readInt();feedback=in.readInt();seq=in.readUTF();hint=in.readUTF();
  }
 }
 double warningEnd,breakEnd;int warn,broken;
 void deal(Player p){
  Op u=p.op=new Op();List<Integer> stations=new ArrayList<>();
  for(int k=0;k<17;k++)stations.add(k);
  Collections.shuffle(stations,rng);
  boolean pair=!p.bot&&rng.nextBoolean();
  for(int j=0;j<jobs();j++){
   int k=stations.get(j),d=0;
   if(pair&&j==jobs()-1)d=36+rng.nextInt(5);
   else if(j!=3||k==16){
    int[] pool=POOLS[j%3];
    do{d=pool[rng.nextInt(pool.length)];}while(contains(u.deck,d));
   }
   u.deck[k]=d;p.tasks|=1<<k;
  }
 }
 static boolean contains(int[] values,int v){for(int a:values)if(a==v)return true;return false;}
 void beginOp(Player p){
  Op u=p.op;p.code="op";u.feedback=0;u.id=u.deck[p.station];u.a=u.b=u.c=u.age=u.n=0;u.goal=need();u.seq="";u.key=u.other=-1;
  for(int j=0;j<u.goal;j++)u.seq+=rng.nextInt(4);
  switch(u.id){
   case 18:u.a=1+rng.nextInt(11);break;
   case 23:u.goal=12;break;
   case 24:u.a=45;u.b=10;u.c=0;break;
   case 27:u.goal=12+rng.nextInt(12);break;
   case 28:u.goal=4;break;
   case 32:u.seq="";while(u.seq.length()<u.goal){String v=""+rng.nextInt(9);if(!u.seq.contains(v))u.seq+=v;}break;
   case 33:u.a=273;break;
   case 34:u.goal=6;u.seq="";int rights=3;for(int i=6;i>0;i--){if(rng.nextInt(i)<rights){u.seq+="0";rights--;}else u.seq+="1";}break;
   case 35:u.a=80;break;
   case 37:case 38:u.goal=1;break;
  }
 }
 static int supportRoom(Player p){return p.op.id==38?jobRoom(p.station):jobRoom(p.station)==2?1:2;}
 boolean active(Player p){return p!=null&&p.code.equals("op")&&p.op.id>=36;}
 void help(Player z,int i){
  Player p=ps[i];if(!active(p)||z==p||z.bad||!z.code.isEmpty()||z.hunt>=0||area(z.x,z.y)!=supportRoom(p)||crisis==3)return;
  Op u=p.op;u.other=now;
  if(u.id==37&&now-u.key<=1.5&&u.key>=0)finish(p);
  if(u.id==38&&dist(z,p.x,p.y)<135){p.code="";u.c=1;u.a=Arrays.asList(ps).indexOf(z);}
 }
 void hints(Player z){
  Op v=z.op;v.hint="";v.aid=-1;v.warning=now<warningEnd?warn:-1;v.broken=now<breakEnd?broken:-1;v.wait=seconds(v.ready);
  if(z.bad){
   int k=terminal(z,-1);if(k>=0)for(Player q:ps)if(q!=null&&!q.bad&&(q.op.history&(1<<k))!=0)v.aid=-3;
   return;
  }
  if(crisis==3||phase!=DIVE)return;
  for(int i=0;i<8;i++){
   Player p=ps[i];if(p==null)continue;Op u=p.op;
   if(u.id==38&&u.c>0&&(p==z||u.c==1&&ps[u.a]==z)){v.hint="Carry together to Meeting Hub";v.aid=-2;return;}
   if(p==z||!active(p))continue;
   int r=supportRoom(p);boolean here=area(z.x,z.y)==r;
   if(v.aid>=0&&!here)continue;
   v.aid=i;v.room=r;v.hint=OPS[u.id-16]+" / "+LAB[r];
   if(here){
    if(u.id==36||u.id==40)v.hint=u.other<0?"Read code for "+p.name:"Tell "+p.name+"  "+digits(u.seq);
    if(u.id==37)v.hint="Turn key with "+p.name;
    if(u.id==38)v.hint="Stand beside "+p.name+" and lift";
    if(u.id==39)v.hint=u.other>=0&&now-u.other<=6?"Scan sent to "+p.name:"Scan for "+p.name;
    return;
   }
  }
 }
 static String digits(String v){String s="";for(char c:v.toCharArray())s+=(c-47)+" ";return s;}
 static int wave(int a){return Math.abs((a+1000)%200-100);}
 static int tile(Op u){return (u.age/13*5+u.n*2+u.seq.charAt(u.n)-48)%9;}
 static int aim(Op u){return wave(u.age*2);}
 static int target(Op u){return 15+(u.seq.charAt(u.n)-48)*23;}
 void runOp(Player p){
  Op u=p.op;
  if(u.id==38&&u.c==2){if(area(p.x,p.y)==0){u.c=0;finish(p);}return;}
  if(u.id==38&&u.c==1){
   Player z=ps[u.a];
   if(z==null||dist(p,z.x,z.y)>235||!p.code.isEmpty()||!z.code.isEmpty()){u.c=0;return;}
   if(area(p.x,p.y)==0&&area(z.x,z.y)==0){u.c=0;finish(p);}return;
  }
  if(!p.code.equals("op"))return;
  u.age++;
  if(practice&&u.id>=36&&u.age>=50){u.other=now;if(u.id==38){u.c=2;p.code="";return;}}
  if(u.id==17&&u.age%100==0)u.seq=u.seq.substring(0,u.n)+rng.nextInt(4)+u.seq.substring(u.n+1);
  if(u.id==21&&u.b==1&&++u.a>55){u.a=u.b=0;feedback(u,false);}
  if(u.id==24){
   u.c=Math.min(14,u.c+1);u.b=Math.max(0,u.b+u.c/4);
   if(u.b>=100){if(Math.abs(u.a-50)<=15&&u.c<=9)finish(p);else{u.a=45;u.b=10;u.c=0;feedback(u,false);}}
  }
  if(u.id==33&&u.age%38==0)u.a|=1<<rng.nextInt(9);
  if(u.id==35){u.a-=2;if(u.a<=0){u.a=80;u.age=0;feedback(u,false);}if(u.age>=20*need())finish(p);}
 }
 void feedback(Op u,boolean good){u.feedback=(Math.abs(u.feedback)+1)*(good?1:-1);}
 void input(Player p,int v){
  Op u=p.op;int d=u.id;boolean ok=false;int next=u.n<u.seq.length()?u.seq.charAt(u.n)-48:0;
  switch(d){
   case 16:case 19:ok=Math.abs(aim(u)-target(u))<=11;if(ok){u.age=0;if(d==19){u.b^=1;ok=u.b==0;if(!ok)u.seq=u.seq.substring(0,u.n)+((next+2)%4)+u.seq.substring(u.n+1);}}break;
   case 17:ok=v==3-next;break;
   case 18:if(v>13)return;u.a=v>=2?v-2:(u.a+(v==0?11:1))%12;if(u.a==0)finish(p);return;
   case 20:ok=v==next;break;
   case 21:if(v==0){u.b=1;return;}ok=u.b==1&&u.a>=32&&u.a<=48;u.b=u.a=0;break;
   case 22:case 29:case 31:ok=v==tile(u)||u.age%13<3&&v==(tile(u)+4)%9;break;
   case 23:if(v<12){u.a|=1<<v;if(u.a==4095)finish(p);}return;
   case 24:u.c=Math.max(-9,u.c-8);u.a=Math.max(0,Math.min(100,u.a+(v==0?5:-5)));return;
   case 25:if(v==4){u.n=u.age=0;return;}if(u.age<u.goal*14)return;ok=v==next;break;
   case 26:ok=v==(next+1)%4;break;
   case 27:if(v==2){u.a=0;return;}u.a+=v==0?3:5;if(u.a==u.goal)finish(p);else if(u.a>u.goal){u.a=0;feedback(u,false);}return;
   case 28:if(v==u.n&&++u.b==3){u.b=0;ok=true;}else return;break;
   case 30:ok=u.b==1&&v==next;u.b=v==4?1:0;if(v==4)return;break;
   case 32:if(v>8||u.seq.substring(0,u.n).contains(""+v))return;ok=v==next;if(!ok){feedback(u,false);return;}break;
   case 33:if(v<9)u.a&=~(1<<v);if(u.a==0)finish(p);return;
   case 34:if(v==3&&u.b>0){u.b--;u.a>>=1;return;}if(v<2&&u.b<6){u.a=(u.a<<1)|v;u.b++;}else if(v==2&&u.b==6){if(u.a==Integer.parseInt(u.seq,2))finish(p);else feedback(u,false);u.a=u.b=0;}return;
   case 35:u.a=Math.min(100,u.a+12);return;
   case 37:u.key=now;if(u.other>=0&&now-u.other<=1.5)finish(p);return;
   case 38:return;
   case 36:case 39:case 40:if(u.other<0||d==39&&now-u.other>6)return;ok=v==next;if(d==39)u.other=-1;break;
  }
  feedback(u,ok||d==19&&u.b==1&&u.age==0);
  if(ok){if(++u.n>=u.goal)finish(p);}
  else if(d==25||d>=36){u.n=u.age=0;}
  else if(d==29||d==31)u.n=Math.max(0,u.n-1);
 }
 void trick(Player p,int n){
  Op u=p.op;int k=terminal(p,-1);if(now<u.ready||k<0)return;
  if(n==0){u.fake=now+6;u.ready=now+8;return;}
  if(n==1){
   boolean found=false;
   for(Player q:ps)if(q!=null&&!q.bad&&(q.op.history&(1<<k))!=0){
    q.op.history&=~(1<<k);q.tasks|=1<<k;q.completed--;done--;found=true;break;
   }if(!found){u.ready=now+1;return;}
  }
  if(n==2){warn=k;warningEnd=now+14;}
  if(n==3){broken=k;breakEnd=now+12;for(Player q:ps)if(q!=null&&q.station==k)q.code="";}
  u.ready=now+25;
 }
 static final class Player{
  Op op=new Op();
  boolean judge,shifter,ruled,torch;
  int ballot=-1,style,mask=-1,completed;double nextShot,shiftEnd,shiftReady,battery=100;

  String name,code="";boolean bot,alive=true,call=true,wreck,bad,working;
  int effect,attacker=-1;int hunt=-1;boolean spent,shield;double saved;
  int reaction;double until;
  int color,tasks,station=-1,vote=-1,route,bits;
  double vx,vy,x,y,dx,dy,last,cool,wx,wy,started,vent,death,next;
  Player(String n,int c){name=n;color=c;}
 }
 static final class State{ Op op=new Op();
  int[] opts=new int[OPT.length];int surge,surgeLeft,chaosIn,pair,gauge,survive,crisis,repairs,talk,shape,shapeCool,battery,completed,partner,eject=-1,delay;
  boolean judge,shifter,ruled,torch;String[] targets=new String[8];String roster="",verdict="",publicRole="";

  int id,phase,count,done,total,time,cool,jam,tasks,station,locked,remaining,reveal,bits,vent;
  boolean mole,dark,call,practice;
  int hunt;boolean spent,shield,saved;
  String code,notice;Player[] feed=new Player[8];
  Player[] people=new Player[8];
 }
 final Player[] ps=new Player[8];
 final Random rng=new SecureRandom();
 final String pin=String.valueOf(1000+rng.nextInt(9000));
 final boolean practice;
 int phase,done,total,locked;
 double now,jam,dark,end,unlock,reveal;
 final int[] opts=new int[OPT.length];
 int crisis,repairs,first=-1,eject=-1,helper=-1;String verdict="";
 int surge;double surgeEnd;
 double pairUntil,crisisEnd,chaosAt,talkUntil,ejectUntil,linkUntil,huntEnd;
 int delay(){return opts[0]==1?10:new int[]{50,30,20,65}[opts[2]];}
 int jobs(){return new int[]{4,6,2}[opts[5]];}
 int need(){return opts[6]==1?5:opts[6]==2?3:4;}
 static final int PANEL=-2;
 static int band(int level){return level==1?10:level==2?21:15;}
 void closePanels(){
  for(Player p:ps)if(p!=null&&p.station==PANEL){p.code="";p.station=-1;p.bits=0;}
 }
 void panel(int id,String cmd){
  Player p=ps[id];int n=fixAt(p,crisis);
  if(n<0||p.bad||!p.alive||now>=crisisEnd||(repairs&(1<<n))!=0||crisis==1&&first==id)return;
  if(cmd.matches("aid[0-7]")){help(p,cmd.charAt(3)-48);return;}
  if(p.op.id==38&&p.op.c>0&&!cmd.equals("report"))return;
  if(cmd.equals("repair")){
   if(!p.code.isEmpty())return;
   p.station=PANEL;p.started=now;p.vx=p.vy=p.dx=p.dy=0;p.bits=0;
   if(crisis==1)p.code="pulse";
   if(crisis==2)p.code=new String[]{"012","021","102","120","201","210"}[rng.nextInt(6)];
   if(crisis==6){p.code="grid";p.bits=rng.nextInt(14)+1;}
   return;
  }
  if(p.station!=PANEL||p.code.isEmpty())return;
  boolean solved=false;
  if(crisis==1&&cmd.equals("stabilize")){
   solved=Math.abs(meter(now-p.started,0)-55)<=band(opts[10]);
   if(!solved)p.started=now;
  }else if(crisis==2&&cmd.matches("valve[0-2]")){
   if(cmd.charAt(5)==p.code.charAt(p.bits))solved=++p.bits==3;else p.bits=0;
  }else if(crisis==6&&cmd.matches("fuse[0-3]")){
   p.bits^=LINKS[cmd.charAt(4)-48];solved=p.bits==15;
  }
  if(solved)fix(id);
 }
 void clearEvent(){closePanels();crisis=repairs=0;first=-1;crisisEnd=0;}
 void disaster(int k){
  if(crisis!=0||now<dark||locked!=0)return;
  if(k==3)for(Player t:ps)if(t!=null)t.code="";
  crisis=k;repairs=0;first=-1;
  int duration=new int[]{0,35,40,20,12,15,0}[k];
  crisisEnd=k==6?Double.POSITIVE_INFINITY:now+duration*(opts[10]==1?(k<=2?.8:1.3):opts[10]==2?(k<=2?1.35:.75):1);
  jam=now+25;
 }
 void fix(int id){
  Player q=ps[id];int n=fixAt(q,crisis);
  if(n<0||!q.alive||q.bad||(repairs&(1<<n))!=0)return;
  if(crisis==1&&first==id)return;
  for(Player z:ps)if(z!=null&&z.station==PANEL&&fixAt(z,crisis)==n){z.code="";z.station=-1;z.bits=0;}
  repairs|=1<<n;first=id;pairUntil=now+10;
  if(repairs==(1<<FIX[crisis].length)-1)clearEvent();
 }
 Player look(Player q){return phase==DIVE&&q.alive&&q.mask>=0&&now<q.shiftEnd&&ps[q.mask]!=null?ps[q.mask]:q;}
 void expel(Player q){
  q.alive=false;eject=q.color;ejectUntil=now+2.6;
  verdict=q.name+" ejected"+(opts[12]==0?(q.bad?"  /  Impostor":"  /  Crew"):"");
  notice=verdict;
 }
 void resumeRound(){phase=DIVE;end=now+4;jam=Math.max(jam,now+5);gather();check();}
 final List<Integer> effects=new ArrayList<>();
 int lastEffect=-1;
 int chooseEffect(){
  if(effects.isEmpty()){
   Collections.addAll(effects,0,1,2,3);
   do{Collections.shuffle(effects,rng);}while(effects.get(3)==lastEffect);
  }
  return lastEffect=effects.remove(effects.size()-1);
 }
 String notice="",names="";
 volatile boolean closed;
 ServerSocket listener;
 final Set<Socket> links=Collections.newSetFromMap(new ConcurrentHashMap<Socket,Boolean>());
 final ScheduledExecutorService clock=Executors.newSingleThreadScheduledExecutor();
 Room(String name,boolean solo){practice=solo;ps[0]=new Player(name,0);}
 static String clean(String s,int max){s=s.replaceAll("[\\p{Cntrl}]"," ").trim();return s.substring(0,Math.min(max,s.length()));}
 int count(){int n=0;for(Player p:ps)if(p!=null)n++;return n;}
 boolean used(int c){for(Player p:ps)if(p!=null&&p.color==c)return true;return false;}
 int free(){int c=0;while(used(c))c++;return c;}
 synchronized int join(String name,String key){
  if(!("V23"+pin).equals(key))return -1;
  if(phase!=LOBBY||closed||practice)return -2;
  name=clean(name,12);if(name.isEmpty())return -4;
  for(Player p:ps)if(p!=null&&p.name.equalsIgnoreCase(name))return -4;
  for(int i=1;i<8;i++)if(ps[i]==null){ps[i]=new Player(name,free());return i;}
  return -3;
 }
 synchronized void leave(int i){
  if(i<=0||ps[i]==null)return;
  if((phase==DIVE||phase==VOTE)&&!ps[i].bad)total-=Integer.bitCount(ps[i].tasks);
  ps[i]=null;if(helper==i){helper=-1;linkUntil=0;}check();
 }
 static double dist(Player p,double x,double y){return Math.hypot(p.x-x,p.y-y);}
 static int area(double x,double y){
  for(int i=0;i<LAB.length;i++){
   double u=Math.abs(x-X[i]),v=Math.abs(y-Y[i]);
   if(u<=399&&v<=227&&(i!=0||u+v*1.6<535))return i;
  }return -1;
 }
 static boolean legal(double x,double y){
  if(area(x,y)>=0)return true;
  for(int[] e:TRACK)if(x>=e[0]-102&&x<=e[2]+102&&y>=e[1]-102&&y<=e[3]+102)return true;
  return false;
 }
 static int terminal(Player p,int tasks){
  for(int k=0;k<TX.length;k++)if((tasks&(1<<k))!=0&&dist(p,TX[k],TY[k])<88)return k;
  return -1;
 }
 static int grate(Player p){for(int k=0;k<VX.length;k++)if(dist(p,VX[k],VY[k])<59)return k;return -1;}
 void gather(){
  int j=0;
  for(Player p:ps)if(p!=null){
   double a=j++*Math.PI*2/count();
   p.op.c=0;p.x=90*Math.cos(a);p.y=70*Math.sin(a);p.vx=p.vy=p.dx=p.dy=0;p.mask=-1;p.hunt=-1;p.until=0;p.vote=-1;p.code="";p.wreck=false;p.route=j%2==0?0:26;
   p.cool=Math.max(p.cool,now+delay());
  }
 }
 synchronized void start(){
  if(phase!=LOBBY)return;
  if(practice)for(int i=1;i<=4;i++)ps[i]=null;
  if(practice)for(int i=1;i<=4;i++){ps[i]=new Player(new String[]{"","Vega","Jet","Sol","Ray"}[i],free());ps[i].bot=true;}
  if(count()<4)return;
  ArrayList<Player> roster=new ArrayList<>();
  for(Player p:ps)if(p!=null){
   roster.add(p);p.spent=p.shield=false;p.saved=0;p.bad=false;p.alive=p.call=true;p.cool=p.vent=0;p.tasks=0;p.next=now+6;
   p.judge=p.shifter=p.ruled=p.torch=false;p.completed=0;p.battery=100;p.shiftReady=p.shiftEnd=p.nextShot=0;
   deal(p);
  }
  warningEnd=breakEnd=0;Collections.shuffle(roster,rng);int villains=opts[0]==1?1:opts[1]==0?(count()>=7?2:1):Math.min(opts[1],(count()-1)/2);
  roster.get(villains).judge=opts[8]==0&&opts[0]!=1;
  roster.get(0).shifter=opts[9]==0&&opts[0]!=1;
  surge=0;clearEvent();eject=-1;ejectUntil=linkUntil=0;helper=-1;chaosAt=now+33;huntEnd=now+183;

  names="";for(int i=0;i<villains;i++){Player q=roster.get(i);q.bad=true;q.tasks=0;names+=(i==0?"":", ")+q.name;}
  effects.clear();done=0;total=jobs()*(count()-villains);phase=DIVE;reveal=now+3;jam=reveal+5;dark=unlock=end=0;locked=0;notice="";gather();
  for(Player p:ps)if(p!=null)p.cool=reveal+delay();
 }
 void check(){
  if(phase!=DIVE&&phase!=VOTE)return;
  int bad=0,crew=0;for(Player p:ps)if(p!=null&&p.alive){if(p.bad)bad++;else crew++;}
  if(bad==0||done>=total||(opts[0]==1?crew==0:bad>=crew)){phase=END;notice=(bad==0||done>=total?"Crewmates win":"Impostors win")+"  /  "+names;}
 }
 void meeting(Player p,Player b){
  if(opts[0]==1||crisis==1||crisis==2)return;
  talkUntil=now+new int[]{8,15,0}[opts[13]];phase=VOTE;end=talkUntil+new int[]{45,60,30}[opts[7]];
  surge=0;closePanels();if(crisis!=6)clearEvent();helper=-1;linkUntil=0;dark=unlock=0;locked=0;
  notice=p.name+(b==null?" called a meeting":" reported "+b.name);
  for(Player q:ps)if(q!=null){q.mask=-1;q.vote=-1;q.dx=q.dy=0;q.code="";q.wreck=false;}
 }
 void resolve(){
  int[] scores=new int[9];int live=0;
  for(Player p:ps)if(p!=null&&p.alive){live++;if(p.vote>=0)scores[p.vote]++;}
  notice="No majority - nobody ejected";
  for(int i=0;i<8;i++)if(scores[i]>live/2&&ps[i]!=null){expel(ps[i]);}
  resumeRound();
 }
 static final int[] LINKS={3,7,14,12},GOAL={34,71,47},WIDTH={14,12,10};
 static int meter(double t,int round){return (int)(50-49*Math.cos(Math.max(0,t)*(1.72+round*.24)));}
 static int step(Player p){return p.code.charAt(1)-48;}
 static int puzzleValue(Player p,double now){
  if(p.code.equals("op"))return 0;
  if(p.station==PANEL&&p.code.equals("pulse"))return meter(now-p.started,0);
  if(!p.code.isEmpty()&&p.station==2)return meter(now-p.started,step(p));
  if(!p.code.isEmpty()&&p.station==3)return Math.max(0,(int)Math.ceil((p.started+2.5-now)*10));
  if(!p.code.isEmpty()&&p.station==4){
   double elapsed=now-p.started;
   if(elapsed<3.25){
    int index=(int)(elapsed/.65);
    return elapsed-index*.65<.45?10+p.code.charAt(index)-48:9;
   }
  }
  return p.bits;
 }
 void finish(Player p){p.op.history|=1<<p.station;p.completed++;p.tasks&=~(1<<p.station);p.code="";done++;check();}
 void open(Player p,int k){
  p.station=k;p.started=now;p.vx=p.vy=p.dx=p.dy=0;p.bits=0;
  if(p.op.deck[k]>0){beginOp(p);return;}
  if(k>=9){
   p.code="job";
   if(k==10){do{p.bits=rng.nextInt(256);}while(p.bits==198);}
   if(k==13){p.code="";for(int j=0;j<need();j++)p.code+=rng.nextInt(4);}
  }
  else if(k==0){int mask=15^(rng.nextBoolean()?0:1<<rng.nextInt(4));p.bits=15;for(int j=0;j<4;j++)if((mask&(1<<j))!=0)p.bits^=LINKS[j];p.code="B";}
  else if(k==4){
   p.code="";int prev=-1;
   for(int j=0;j<5;j++){int next;do{next=rng.nextInt(4);}while(next==prev);p.code+=next;prev=next;}
  }
  else if(k==1){String[] orders={"120","201","210","102","021"};p.code=orders[rng.nextInt(orders.length)]+orders[rng.nextInt(orders.length)];}
  else if(k==2)p.code="M0";
  else if(k==5)p.code=""+(rng.nextBoolean()?5:6);
  else if(k==6){p.code="orbit";p.bits=rng.nextInt(63)+1;}
  else if(k==7)p.code=rng.nextBoolean()?"3A8":"8A3";
  else if(k==8){int mask;do{mask=rng.nextInt(64);}while(Integer.bitCount(mask)!=3);p.code=""+alloy(mask);}
  else p.code=""+(10000+rng.nextInt(90000));
 }
 synchronized void command(int i,String cmd){
  Player p=ps[i];if(p==null||cmd.isEmpty())return;
  if(phase==LOBBY&&i==0&&cmd.matches("opt[0-9]{1,2}")){
   int k=Integer.parseInt(cmd.substring(3));if(k<opts.length)opts[k]=(opts[k]+1)%CH[k].length;return;
  }
  if(phase==LOBBY&&cmd.matches("style[0-9]{1,3}")){p.style=Integer.parseInt(cmd.substring(5))%256;return;}
  if(phase==LOBBY&&cmd.matches("c[0-7]")){int c=cmd.charAt(1)-48;if(!used(c))p.color=c;return;}
  if(i==0&&phase==LOBBY&&cmd.equals("start")){start();return;}
  if(i==0&&phase==END&&cmd.equals("again")){
   phase=LOBBY;notice="";total=done=0;reveal=0;
   for(int j=0;j<8;j++)if(ps[j]!=null){Player q=ps[j];if(q.bot)ps[j]=null;else{q.bad=false;q.alive=true;q.tasks=0;}}
   gather();return;
  }
  if(phase==VOTE&&now<talkUntil)return;
  if(phase==VOTE&&p.vote<0&&p.alive&&p.judge&&!p.ruled&&p.completed>=2&&cmd.matches("rule[0-7]")){
   Player q=ps[cmd.charAt(4)-48];if(q!=null&&q!=p&&q.alive){p.ruled=true;expel(q.bad?q:p);resumeRound();}return;
  }
  if(phase==VOTE&&p.alive&&cmd.matches("v[0-8]")&&p.vote<0){
   int k=cmd.charAt(1)-48;if(k==8||ps[k]!=null&&ps[k].alive)p.vote=k;return;
  }
  if(phase!=DIVE||now<reveal)return;
  if(cmd.startsWith("m ")){
   String[] a=cmd.split(" ");if(a.length!=3)return;
   try{double x=Integer.parseInt(a[1])/100.,y=Integer.parseInt(a[2])/100.,l=Math.max(1,Math.hypot(x,y));p.dx=x/l;p.dy=y/l;p.last=now;}catch(NumberFormatException ignored){}return;
  }
  if(p.alive&&cmd.equals("torch")&&opts[0]==2){p.torch=!p.torch&&p.battery>5;return;}
  if(cmd.matches("aid[0-7]")){help(p,cmd.charAt(3)-48);return;}
  if(p.op.id==38&&p.op.c>0&&!cmd.equals("report"))return;
  if(cmd.equals("repair")){panel(i,cmd);return;}
  if(p.station==PANEL&&!p.code.isEmpty()){
   if(cmd.equals("cancel")){p.code="";p.station=-1;p.bits=0;}else panel(i,cmd);
   return;
  }
  if(p.code.isEmpty()&&crisis!=3&&!p.bad&&cmd.equals("assist")&&dist(p,X[2],Y[2])<115){helper=i;linkUntil=now+18;return;}
  if(p.alive&&p.shifter&&p.bad&&now>=p.shiftReady&&cmd.matches("shape[0-7]")){
   int id=cmd.charAt(5)-48;if(id!=i&&ps[id]!=null&&ps[id].alive){p.mask=id;p.shiftEnd=now+12;p.shiftReady=now+40;}return;
  }
  if(cmd.equals("cancel")){p.code="";return;}
  if(!p.code.isEmpty()){
   int k=p.station;
   if(dist(p,TX[k],TY[k])>=88){p.code="";return;}
   if(p.code.equals("op")){if(cmd.matches("op[0-9]{1,2}"))input(p,Integer.parseInt(cmd.substring(2)));return;}
   if(k>=9){mission(p,i,cmd);return;}
   if(k==5&&cmd.matches("water[0-5]")){
    int a=p.bits/8,b=p.bits%8;
    switch(cmd.charAt(5)){
     case '0':a=4;break;case '1':b=7;break;
     case '2':int u=Math.min(a,7-b);a-=u;b+=u;break;
     case '3':int v=Math.min(b,4-a);b-=v;a+=v;break;
     case '4':a=0;break;case '5':b=0;break;
    }
    p.bits=a*8+b;if(b==Integer.parseInt(p.code))finish(p);
   }else if(k==6&&cmd.matches("ring[0-2]")){
    p.bits=rotate(p.bits,cmd.charAt(4)-48);if(p.bits==0)finish(p);
   }else if(k==7&&cmd.matches("fly[0-9A-F]")){
    int cell=p.bits%16,n=Character.digit(cmd.charAt(3),16),stage=p.bits/16;
    if(Math.abs(cell%4-n%4)+Math.abs(cell/4-n/4)!=1)return;
    if(n==5||n==7||n==13){p.bits=0;return;}
    if(stage<3&&cmd.charAt(3)==p.code.charAt(stage))stage++;
    p.bits=stage*16+n;if(stage==3&&n==15)finish(p);
   }else if(k==8&&cmd.matches("ore[0-5]")){
    p.bits^=1<<(cmd.charAt(3)-48);
    if(Integer.bitCount(p.bits)==3&&alloy(p.bits)==Integer.parseInt(p.code))finish(p);
   }else if(k==0&&cmd.matches("b[0-3]")){p.bits^=LINKS[cmd.charAt(1)-48];if(p.bits==15)finish(p);}
   else if(k==4){
    if(cmd.equals("replay")){p.bits=0;p.started=now;}
    else if(now-p.started>=3.25&&cmd.matches("echo[0-3]")){
     if(cmd.charAt(4)!=p.code.charAt(p.bits)){p.bits=0;p.started=now;}
     else if(++p.bits==5)finish(p);
    }
   }
   else if(k==1&&cmd.matches("w[0-2][0-2]")){
    int left=cmd.charAt(1)-48;
    if(p.code.charAt(cmd.charAt(2)-48)==cmd.charAt(1)&&p.code.charAt(3+Integer.bitCount(p.bits))==cmd.charAt(1))p.bits|=1<<left;
    else p.bits=0;
    if(p.bits==7)finish(p);
   }else if(k==2&&cmd.equals("stop")&&now>=p.started){
    int n=step(p);
    boolean good=Math.abs(meter(now-p.started,n)-GOAL[n])<=WIDTH[n];
    if(good&&n==2)finish(p);
    else{p.code="M"+(good?n+1:Math.max(0,n-1));p.started=now+.18;}
   }else if(k==3&&now-p.started>=2.5&&cmd.matches("ok[0-9]{5}")){
    if(cmd.equals("ok"+p.code))finish(p);else open(p,k);
   }
   return;
  }
  if(!p.alive){
   if(cmd.equals("release")){p.hunt=-1;return;}
   if(cmd.matches("hunt[0-7]")){
    int id=cmd.charAt(4)-48;
    if(ps[id]!=null&&ps[id].alive){p.hunt=id;p.dx=p.dy=p.vx=p.vy=0;}
    return;
   }
   if(cmd.equals("protect")&&!p.spent&&p.hunt>=0){
    Player ally=ps[p.hunt];
    if(ally!=null&&ally.alive&&!ally.shield){ally.shield=true;p.spent=true;}
    return;
   }
   if(p.hunt>=0)return;
  }
  if(cmd.equals("sync")){if(crisis==3)return;int k=terminal(p,p.tasks);if(k>=0&&!p.bad&&(k!=broken||now>=breakEnd))open(p,k);return;}
  if(!p.alive)return;
  if(cmd.matches("ping[1-4]")&&now>=p.until){
   p.reaction=cmd.charAt(4)-48;p.until=now+2;return;
  }
  if(cmd.equals("report")&&opts[0]!=1&&crisis!=1&&crisis!=2){
   for(Player q:ps)if(q!=null&&q.wreck&&dist(p,q.wx,q.wy)<94&&seen(p,q.wx,q.wy)){meeting(p,q);return;}
   if(p.call&&dist(p,0,0)<78){p.call=false;meeting(p,null);}return;
  }
  if(!p.bad)return;
  if(cmd.matches("trick[0-3]")){trick(p,cmd.charAt(5)-48);return;}
  if(cmd.equals("vent")&&now>=p.vent){int k=grate(p);if(k>=0){p.x=VX[k^1];p.y=VY[k^1];p.vent=now+2;p.vx=p.vy=p.dx=p.dy=0;}return;}
  if(now>=jam&&crisis==0){
   if(cmd.matches("crisis[1-6]"))disaster(cmd.charAt(6)-48);
   if(cmd.equals("jam")){dark=now+10;jam=now+25;}
   if(cmd.equals("lock1")||cmd.equals("lock4")){locked=cmd.charAt(4)-48;unlock=now+8;jam=now+25;}
  }
  if(cmd.equals("strike")&&now>=p.cool){
   Player target=null;double d=92;
   for(Player q:ps)if(q!=null&&!q.bad&&q.alive&&dist(p,q.x,q.y)<d&&seen(p,q.x,q.y)){target=q;d=dist(p,q.x,q.y);}
   if(target!=null&&target.shield){
    target.shield=false;target.saved=p.saved=now+2;p.cool=now+delay();return;
   }
   if(target!=null){for(Player q:ps)if(q!=null&&q.op.id==38&&q.op.c==1&&ps[q.op.a]==target)q.op.c=0;target.op.c=0;target.alive=false;target.wreck=true;target.wx=target.x;target.wy=target.y;target.code="";target.death=now;target.effect=chooseEffect();target.attacker=p.color;p.cool=now+delay();check();}
  }
 }
 static int asteroid(double time,int level){return (int)(Math.max(0,time)*(level==1?1.9:level==2?1:1.4)) *5%9;}
 void mission(Player p,int i,String cmd){
  int k=p.station;double elapsed=now-p.started;
  if(k==9&&cmd.matches("shot[0-8]")){
   int n=cmd.charAt(4)-48;if(now>=p.nextShot&&(n==asteroid(elapsed,opts[6])||n==asteroid(elapsed-.12,opts[6]))){p.nextShot=now+.28;if(++p.bits>=need())finish(p);}
  }else if(k==10&&cmd.matches("pipe[0-3]")){
   int j=cmd.charAt(4)-48,shift=2*j;p.bits=(p.bits&~(3<<shift))|((((p.bits>>shift)+1)&3)<<shift);
   if(p.bits==198)finish(p);
  }else if(k==11&&cmd.equals("scan")&&elapsed>=need()){finish(p);}
  else if(k==12&&cmd.matches("maze[0-9A-F]")){
   int n=Character.digit(cmd.charAt(4),16);
   if(n==LASER[p.bits+1]){if(++p.bits==8)finish(p);}else p.bits=0;
  }else if(k==13&&cmd.matches("chip[0-3]")){
   if(cmd.charAt(4)==p.code.charAt(p.bits)){if(++p.bits==p.code.length())finish(p);}else p.bits=0;
  }else if(k==14&&cmd.equals("fuel")){
   if(Math.abs(meter(elapsed,p.bits)-60)<=new int[]{12,8,17}[opts[6]]){if(++p.bits==3)finish(p);}
   else p.bits=0;p.started=now;
  }else if(k==15&&cmd.equals("link")&&linkUntil>now&&helper!=i&&helper>=0&&ps[helper]!=null&&!ps[helper].bad){finish(p);}
 }
 boolean seen(Player p,double x,double y){
  for(int j=1;j<=12;j++){double a=j/12.;double u=p.x+(x-p.x)*a,v=p.y+(y-p.y)*a;
   if(!legal(u,v)||locked!=0&&(area(p.x,p.y)==locked)!=(area(u,v)==locked))return false;}
  return true;
 }
 static final int[][] WAY={{0,0},{0,-1092},{200,-1225},{0,-1092},{1540,-1092},{1736,-1154},{1540,-1092},{1540,0},{1890,28},{1540,0},{1540,1092},{1344,1162},{1540,1092},{1540,1554},{-1540,1554},{-1540,1092},{-1725,1162},{-1540,1092},{-1540,0},{-1736,-53},{-1344,-91},{-1540,0},{-1540,-1092},{-1355,-1154},{-1540,-1092},{0,-1092},{0,0},{0,1092},{346,1119},{0,1092},{0,-2184},{180,-2100},{0,-2184},{0,0}};
 void bot(Player p,int i){
  if(p.alive&&!p.bad){
   if(fixAt(p,crisis)>=0)fix(i);
   if(dist(p,X[2],Y[2])<115){helper=i;linkUntil=now+18;}
  }
  if(p.bad&&p.alive){if(now>=jam)command(i,rng.nextBoolean()?"jam":"lock4");command(i,"strike");if(phase!=DIVE)return;}
  else if(p.alive&&opts[0]!=1&&crisis!=1&&crisis!=2)for(Player b:ps)if(b!=null&&b.wreck&&dist(p,b.wx,b.wy)<85){meeting(p,b);return;}
  int[] a=WAY[p.route];double d=dist(p,a[0],a[1]);
  if(d<17){
   int k=terminal(p,p.tasks);
   if(k<0)for(int n=9;n<16;n++)if((p.tasks&(1<<n))!=0&&area(p.x,p.y)==jobRoom(n)){k=n;break;}
   if(k>=0&&(k!=broken||now>=breakEnd)&&now>=p.next){p.station=k;p.next=now+5;finish(p);}
   p.route=(p.route+(i%2==0?1:WAY.length-1))%WAY.length;return;
  }
  double f=Math.min(1,.045*(267+i*18)*speed()/18/d);
  double x=p.x+(a[0]-p.x)*f,y=p.y+(a[1]-p.y)*f;
  if(!p.alive||locked==0||(area(x,y)==locked)==(area(p.x,p.y)==locked)){p.x=x;p.y=y;}
 }
 synchronized void tick(){
  now+=.05;if(now>=unlock)locked=0;
  if(phase==DIVE&&now>=reveal){
   if(crisis==1&&first>=0&&(now>=pairUntil||ps[first]==null||!ps[first].alive)){first=-1;repairs=0;}
   if(opts[0]==1&&now>=huntEnd){phase=END;notice="Crew survives  /  "+names;return;}
   if(crisis!=0&&now>=crisisEnd){
    if(crisis<=2){phase=END;notice=ALERT[crisis]+" failed  /  Impostors win  /  "+names;return;}
    clearEvent();
   }
   if(now>=surgeEnd)surge=0;
   if(opts[0]==3&&now>=chaosAt){
    if(crisis==0&&now>=dark&&locked==0)disaster(1+rng.nextInt(6));
    else{
     surge=crisis==4?5:crisis==5?4:4+rng.nextInt(2);
     surgeEnd=now+(surge==4?12:15);
    }
    chaosAt+=30*(1+Math.floor((now-chaosAt)/30));
   }
   for(Player v:ps)if(v!=null&&v.alive&&opts[0]==2){
    v.battery=Math.max(0,Math.min(100,v.battery+(v.torch?-.5:.24)));if(v.battery==0)v.torch=false;
   }
  }
  if(phase==VOTE){
   if(opts[0]==3)chaosAt+=.05;
   if(now<talkUntil)return;
   boolean all=true;for(Player p:ps)if(p!=null&&p.alive){
    if(p.bot&&p.vote<0&&now>talkUntil+3){int v=rng.nextInt(9);p.vote=v<8&&ps[v]!=null&&ps[v].alive?v:8;}
    if(p.vote<0)all=false;
   }
   if(all||now>=end)resolve();return;
  }
  if(now<reveal)return;
  for(int i=0;i<8&&phase==DIVE;i++){
   Player p=ps[i];if(p==null)continue;
   if(!p.alive&&p.hunt>=0){
    Player ally=ps[p.hunt];
    if(ally!=null&&ally.alive){p.x=ally.x;p.y=ally.y;continue;}
    p.hunt=-1;
   }
   if(p.bot){bot(p,i);continue;}
   if(now<p.op.fake&&terminal(p,-1)<0)p.op.fake=0;
   runOp(p);if(!p.code.isEmpty())continue;
   if(now-p.last>.24)p.dx=p.dy=0;
   double response=(crisis==4||surge==4)?.085:p.dx==0&&p.dy==0?.78:.52;
   p.vx+=(p.dx-p.vx)*response;p.vy+=(p.dy-p.vy)*response;
   if(Math.abs(p.vx)<.008)p.vx=0;
   if(Math.abs(p.vy)<.008)p.vy=0;
   for(int j=0;j<2;j++){
    double x=p.x+(j==0?p.vx*speed():0),y=p.y+(j==1?p.vy*speed():0);
    if(legal(x,y)&&(!p.alive||locked==0||(area(x,y)==locked)==(area(p.x,p.y)==locked))){p.x=x;p.y=y;}
   }
  }
 }
 double speed(){return opts[3]==1?22:opts[3]==2?15:18;}
 int seconds(double until){return Math.max(0,(int)Math.ceil(until-now));}
 synchronized byte[] snapshot(int i)throws IOException{
  Player p=ps[i];boolean limited=phase==DIVE&&p.alive,blind=limited&&((!p.bad&&(dark>now||crisis==6))||(opts[0]==2&&!p.torch));
  ByteArrayOutputStream buf=new ByteArrayOutputStream();DataOutputStream o=new DataOutputStream(buf);
  boolean offline=phase==DIVE&&crisis==3;
  for(int v:new int[]{i,phase,count(),offline?0:done,offline?0:total,seconds(end),p.bad?seconds(p.cool):0,p.bad?seconds(jam):0,offline?0:p.tasks&255,p.station,locked,crisis==6?1:seconds(Math.max(crisisEnd,Math.max(unlock,dark))),seconds(reveal),puzzleValue(p,now),seconds(p.vent)})o.writeByte(v);
  o.writeByte(offline?0:p.tasks>>8);o.writeBoolean(p.bad&&p.alive);o.writeBoolean(blind);o.writeBoolean(p.call);o.writeBoolean(practice);
  o.writeUTF(p.code.equals("op")?"op":p.station==4&&!p.code.isEmpty()?"echo":p.station==3&&!p.code.isEmpty()&&now-p.started>=2.5?"hidden":p.code);o.writeUTF(phase==DIVE&&now>=end?"":notice);
  o.writeByte(p.hunt);o.writeBoolean(p.spent);
  Player tracked=p.hunt<0?p:ps[p.hunt];
  o.writeBoolean(tracked!=null&&tracked.shield);o.writeBoolean(tracked!=null&&now<tracked.saved);
  for(int v:opts)o.writeByte(v);
  for(int v:new int[]{crisis,repairs,seconds(talkUntil),seconds(p.shiftEnd),seconds(p.shiftReady),(int)p.battery,p.completed,seconds(linkUntil),ejectUntil>now?eject:-1,delay()})o.writeByte(v);
  o.writeBoolean(p.judge);o.writeBoolean(p.shifter);o.writeBoolean(p.ruled);o.writeBoolean(p.torch);
  o.writeUTF(ejectUntil>now?verdict:"");o.writeUTF(opts[0]==1?names:"");o.writeShort(seconds(huntEnd));
  int gauge=p.station==9?asteroid(now-p.started,opts[6]):p.station==11?(int)Math.min(100,100*(now-p.started)/need()):p.station==14?meter(now-p.started,p.bits):0;
  o.writeByte(surge);o.writeByte(surge==0?0:seconds(surgeEnd));o.writeByte(opts[0]==3?seconds(chaosAt):0);
  o.writeByte(gauge);o.writeByte(crisis==1&&first>=0?seconds(pairUntil):0);
  for(Player q:ps)o.writeUTF(p.shifter&&q!=null&&q.alive?q.name:"");
  boolean monitor=phase==DIVE&&console(p)&&!blind&&crisis!=3;
  for(Player q:ps){
   boolean visible=monitor&&q!=null&&(q.alive||q.wreck);
   double x=visible?(q.alive?q.x:q.wx):0,y=visible?(q.alive?q.y:q.wy):0;
   if(!visible||!watched(area(x,y))){o.writeByte(-1);continue;}
   o.writeByte(crisis==5||surge==5?7:look(q).color);o.writeShort((int)x);o.writeShort((int)y);o.writeBoolean(q.wreck);
  }
  for(Player q:ps){
   boolean body=q!=null&&q.wreck&&q!=p&&phase==DIVE;
   double x=q==null?0:body?q.wx:q.x,y=q==null?0:body?q.wy:q.y;
   boolean show=q!=null&&(phase!=DIVE||q==p||q.alive||body)&&(!limited||q==p||(q.alive||body)&&dist(p,x,y)<(blind?100:opts[4]==1?325:opts[4]==2?170:240)&&seen(p,x,y));
   o.writeBoolean(show);if(!show)continue;
   boolean mix=phase==DIVE&&(crisis==5||surge==5)&&q.alive;Player face=look(q);
   o.writeUTF(mix?"???":face.name);o.writeByte(mix?7:face.color);o.writeByte(mix?0:face.style);
   o.writeByte(phase==VOTE&&opts[11]==1?q.vote:-1);o.writeByte(q.alive&&now<q.until?q.reaction:0);o.writeBoolean(q.alive);o.writeBoolean(q.wreck);o.writeBoolean(!q.code.isEmpty()||now<q.op.fake);
   o.writeShort((int)x);o.writeShort((int)y);o.writeShort((int)q.wx);o.writeShort((int)q.wy);o.writeBoolean(q.vote>=0);o.writeByte(q.effect);o.writeByte(q==p||q.attacker==p.color?q.attacker:-1);o.writeByte(q.wreck?Math.min(24,(int)Math.round((now-q.death)*20)):24);
  }
  o.writeByte(offline?0:p.tasks>>16);hints(p);
  Op u=p.op;String raw=u.seq;
  if(active(p)){
   u.b=u.other>=0&&(u.id!=39||now-u.other<=6)?1:0;
   if(u.id==37)u.b=u.key>=0&&now-u.key<=1.5?2:0;
   if(!practice||u.age<50)u.seq=u.id==39&&u.b==1?""+raw.charAt(u.n):"";
  }
  u.write(o);u.seq=raw;
  return buf.toByteArray();
 }
 static State read(DataInputStream in)throws IOException{
  State s=new State();s.id=in.readByte();s.phase=in.readByte();s.count=in.readByte();s.done=in.readByte();s.total=in.readByte();s.time=in.readByte();s.cool=in.readByte();s.jam=in.readByte();s.tasks=in.readUnsignedByte();s.station=in.readByte();s.locked=in.readByte();s.remaining=in.readByte();s.reveal=in.readByte();s.bits=in.readUnsignedByte();s.vent=in.readByte();
  s.tasks|=in.readUnsignedByte()<<8;s.mole=in.readBoolean();s.dark=in.readBoolean();s.call=in.readBoolean();s.practice=in.readBoolean();
  s.code=in.readUTF();s.notice=in.readUTF();s.hunt=in.readByte();s.spent=in.readBoolean();s.shield=in.readBoolean();s.saved=in.readBoolean();
  for(int n=0;n<s.opts.length;n++)s.opts[n]=in.readByte();
  s.crisis=in.readByte();s.repairs=in.readByte();s.talk=in.readByte();s.shape=in.readByte();s.shapeCool=in.readByte();s.battery=in.readByte();s.completed=in.readByte();s.partner=in.readByte();s.eject=in.readByte();s.delay=in.readByte();
  s.judge=in.readBoolean();s.shifter=in.readBoolean();s.ruled=in.readBoolean();s.torch=in.readBoolean();
  s.verdict=in.readUTF();s.publicRole=in.readUTF();s.survive=in.readShort();s.surge=in.readByte();s.surgeLeft=in.readByte();s.chaosIn=in.readByte();s.gauge=in.readByte();s.pair=in.readByte();
  for(int n=0;n<8;n++)s.targets[n]=in.readUTF();
  for(int i=0;i<8;i++){
   int c=in.readByte();if(c<0)continue;
   Player v=s.feed[i]=new Player("",c);v.x=in.readShort();v.y=in.readShort();v.wreck=in.readBoolean();
  }
  for(int i=0;i<8;i++)if(in.readBoolean()){
   String name=in.readUTF();Player p=s.people[i]=new Player(name,in.readByte());p.style=in.readUnsignedByte();p.ballot=in.readByte();p.reaction=in.readByte();p.alive=in.readBoolean();p.wreck=in.readBoolean();p.working=in.readBoolean();p.x=in.readShort();p.y=in.readShort();p.wx=in.readShort();p.wy=in.readShort();p.vote=in.readBoolean()?1:-1;p.effect=in.readUnsignedByte();p.attacker=in.readByte();p.death=in.readUnsignedByte()/24.;
  }s.tasks|=in.readUnsignedByte()<<16;s.op.read(in);return s;
 }
 void run()throws IOException{
  if(!practice){
   listener=new ServerSocket();listener.setReuseAddress(true);listener.bind(new InetSocketAddress(PORT));
   new Thread(()->{while(!closed)try{
    Socket s=listener.accept();if(links.size()>=14){s.close();continue;}
    links.add(s);new Thread(()->serve(s)).start();
   }catch(IOException ex){break;}}).start();
  }
  clock.scheduleAtFixedRate(this::tick,0,50,TimeUnit.MILLISECONDS);
 }
 void serve(Socket socket){
  int id=-1;
  try(Socket s=socket){
   s.setSoTimeout(8000);s.setTcpNoDelay(true);
   DataInputStream in=new DataInputStream(s.getInputStream());DataOutputStream out=new DataOutputStream(s.getOutputStream());
   String pass=in.readUTF();id=join(in.readUTF(),pass);out.writeInt(id);
   if(id<0)return;
   while(!closed){String cmd=in.readUTF();if(cmd.length()>150)break;command(id,cmd);out.write(snapshot(id));}
  }catch(IOException ignored){}finally{links.remove(socket);leave(id);}
 }
 void close(){
  closed=true;clock.shutdownNow();
  try{if(listener!=null)listener.close();}catch(IOException ignored){}
  for(Socket s:links)try{s.close();}catch(IOException ignored){}
 }
}
