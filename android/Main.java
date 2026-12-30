package game.reef.whoisthelord;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.text.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import static game.reef.whoisthelord.Room.*;

public final class Main extends Activity {
 Board board;
 android.media.SoundPool pool;
 boolean soundOn,foreground;
 final int[] clips=new int[8];
 final float[] gains={.82f,.79f,.76f,.76f,.58f,.32f,.46f,.43f};
 final android.media.MediaPlayer[] music=new android.media.MediaPlayer[2];
 final boolean[] ready=new boolean[2],playing=new boolean[2];
 final float[] levels=new float[2];
 long musicClock;
 void loadMusic(int id,String file){
  android.media.MediaPlayer m=new android.media.MediaPlayer();music[id]=m;
  try(android.content.res.AssetFileDescriptor fd=getAssets().openFd(file)){
   m.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME)
     .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());
   m.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
   m.setOnErrorListener((mp,what,extra)->{ready[id]=playing[id]=false;return true;});
   m.setOnPreparedListener(mp->{mp.setLooping(true);mp.setVolume(0,0);ready[id]=true;});
   m.prepareAsync();
  }catch(IOException ex){android.util.Log.w("WITL","Music unavailable",ex);}
 }
 void pauseMusic(){
  for(int i=0;i<2;i++)if(playing[i]){music[i].pause();playing[i]=false;levels[i]=0;}
  musicClock=0;
 }
 void score(State s){
  if(!foreground||!soundOn)return;
  long now=SystemClock.uptimeMillis();
  float dt=musicClock==0?.016f:Math.min(.1f,(now-musicClock)/1000f);musicClock=now;
  boolean meeting=s!=null&&s.phase==VOTE;
  boolean alert=meeting||s!=null&&s.phase==DIVE&&s.remaining>0;
  for(int i=0;i<2;i++){
   if(!ready[i])continue;
   float target=i==1?(meeting?.155f:alert?.32f:0):alert?0:s==null||s.phase!=DIVE?.15f:.27f;
   float step=dt*(alert?.48f:.19f);
   float level=levels[i]+Math.max(-step,Math.min(step,target-levels[i]));
   if(Math.abs(target-level)<.0001f)level=target;
   if(level==levels[i])continue;
   levels[i]=level;music[i].setVolume(level,level);
   if(level>0&&!playing[i]){music[i].start();playing[i]=true;}
   if(level==0&&playing[i]){music[i].pause();playing[i]=false;if(i==1)music[i].seekTo(0);}
  }
 }
 int rounds,style;
 void award(){rounds++;getPreferences(0).edit().putInt("rounds",rounds).apply();}
 void dress(int n){style=n;getPreferences(0).edit().putInt("style",n).apply();send("style"+n);}
 void initSound(){
  rounds=getPreferences(0).getInt("rounds",0);style=getPreferences(0).getInt("style",0);
  loadMusic(0,"mission.ogg");loadMusic(1,"emergency.ogg");
  soundOn=getPreferences(0).getBoolean("sound",true);
  android.media.AudioAttributes attr=new android.media.AudioAttributes.Builder()
   .setUsage(android.media.AudioAttributes.USAGE_GAME).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
  pool=new android.media.SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attr).build();
  for(int j=0;j<clips.length;j++)try(android.content.res.AssetFileDescriptor fd=getAssets().openFd("fx"+j+".wav")){
   clips[j]=pool.load(fd,1);
  }catch(IOException ex){android.util.Log.w("WITL","Missing sound "+j,ex);}
 }
 void sound(int id){
  if(soundOn&&foreground&&pool!=null&&clips[id]!=0)pool.play(clips[id],gains[id],gains[id],id==5?1:2,0,1);
 }
 void toggleAudio(){
  soundOn=!soundOn;getPreferences(0).edit().putBoolean("sound",soundOn).apply();
  if(!soundOn){pool.autoPause();pauseMusic();}else sound(5);
 }
 public void onResume(){super.onResume();foreground=true;}
 public void onPause(){foreground=false;pauseMusic();if(pool!=null)pool.autoPause();super.onPause();}

 volatile Session session;
 String name="Pilot",ip="",message="";
 void full(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)full();}
 public void onCreate(Bundle b){
  super.onCreate(b);full();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  name=getPreferences(0).getString("name","Pilot"+(int)(100+Math.random()*900));ip=getPreferences(0).getString("ip","");
  initSound();board=new Board();setContentView(board);
 }
 public void onBackPressed(){
  if(session==null){finish();return;}
  new AlertDialog.Builder(this).setTitle(session.host&&!session.solo?"Close room for everyone?":"Leave match?").setPositiveButton("Leave",(d,i)->leave("")).setNegativeButton("Stay",null).show();
 }
 public void onDestroy(){leave("");for(android.media.MediaPlayer m:music)if(m!=null)m.release();if(pool!=null){pool.release();pool=null;}super.onDestroy();}
 void leave(String msg){
  Session old=session;session=null;message=msg;
  if(old!=null){old.stop=true;new Thread(old::shutdown).start();}
  if(board!=null)board.reset();
 }
 EditText input(String hint,String value,int type,int length){
  EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setSingleLine(true);e.setText(value);e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});return e;
 }
 void setup(int mode){
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(42,0,42,0);
  EditText who=input("Call sign",name,1,12),addr=input("Host IP, e.g. 192.168.43.1",ip,InputType.TYPE_CLASS_PHONE,15),pin=input("Room PIN","",2,4);

  l.addView(who);if(mode==1){l.addView(addr);l.addView(pin);}
  ScrollView sc=new ScrollView(this);sc.addView(l);
  AlertDialog d=new AlertDialog.Builder(this).setTitle(new String[]{"Create room","Join room","Offline practice"}[mode]).setView(sc).setNegativeButton("Cancel",null).setPositiveButton(mode==1?"Join":"Continue",null).show();
  d.getButton(-1).setOnClickListener(v->{
   String n=Room.clean(who.getText().toString(),12),a=addr.getText().toString().trim(),pass=pin.getText().toString();
   if(n.isEmpty()){who.setError("Choose a name");return;}
   if(mode==1){
    if(!android.util.Patterns.IP_ADDRESS.matcher(a).matches()||!a.matches("(192[.]168|10[.][0-9]+|172[.](1[6-9]|2[0-9]|3[01]))[.][0-9]+[.][0-9]+")){addr.setError("Enter the host's local IPv4 address");return;}
    if(pass.length()!=4){pin.setError("Enter four digits");return;}ip=a;
   }
   name=n;getPreferences(0).edit().putString("name",name).putString("ip",ip).apply();
   d.dismiss();message="Connecting…";Session s=new Session(mode,pass);session=s;new Thread(s).start();
  });
 }
 void send(String a){Session s=session;if(s!=null)s.queue.offer(a);}
 static String addresses()throws Exception{
  ArrayList<String> ips=new ArrayList<>();
  for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces()))
   for(InetAddress a:Collections.list(n.getInetAddresses()))if(a instanceof Inet4Address&&a.isSiteLocalAddress())ips.add(a.getHostAddress());
  return ips.isEmpty()?"Enable Wi-Fi or hotspot, then reopen room":String.join("   /   ",ips);
 }
 class Session implements Runnable{
  final boolean host,solo;final String pass;
  volatile boolean stop;volatile State state;volatile String info="";
  volatile Socket sock;volatile Room room;volatile int x,y;
  final BlockingQueue<String> queue=new ArrayBlockingQueue<>(24);
  Session(int mode,String p){host=mode!=1;solo=mode==2;pass=p;}
  void shutdown(){if(room!=null)room.close();try{if(sock!=null)sock.close();}catch(IOException ignored){}}
  public void run(){
   String issue=host?"Room unavailable. Check Wi-Fi or try again.":"Host unreachable. Check Wi-Fi, IP and hotspot isolation.";
   try{
    DataInputStream in=null;DataOutputStream out=null;
    if(host){
     room=new Room(name,solo);if(stop)return;room.run();
     if(solo)info="Practice with four bots";else info=addresses()+"     PIN  "+room.pin;
    }else{
     sock=new Socket();sock.connect(new InetSocketAddress(ip,PORT),4500);sock.setSoTimeout(6500);sock.setTcpNoDelay(true);
     in=new DataInputStream(sock.getInputStream());out=new DataOutputStream(sock.getOutputStream());
     out.writeUTF("V23"+pass);out.writeUTF(name);int id=in.readInt();
     if(id<0){issue=id==-1?"Incorrect room PIN":id==-2?"Match already started":id==-3?"Room full":"Choose a different call sign";return;}
     info="Host  "+ip;issue="Room closed or connection lost";
    }
    while(!stop){
     long before=System.nanoTime();String cmd=queue.poll();if(cmd==null)cmd="m "+x+" "+y;
     if(host){room.command(0,cmd);state=Room.read(new DataInputStream(new ByteArrayInputStream(room.snapshot(0))));}
     else{out.writeUTF(cmd);state=Room.read(in);}
     Thread.sleep(Math.max(1,50-(System.nanoTime()-before)/1000000));
    }
   }catch(Exception ignored){}finally{
    shutdown();final String why=issue;runOnUiThread(()->{if(session==this)leave(why);});
   }
  }
 }
 class Board extends View{
  final int mint=0xff78f6cc,white=0xffedffff,dim=0xff9bc5d6,ink=0xff061b2c,gold=0xffffc469,red=0xffff806c;
  final int[] colors={0xffff5963,0xff41baff,0xffaff044,gold,0xffb680ff,0xffff78bd,mint,white};
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Canvas g;float w,h,t;int stick=-1,previous=-1;String typed="",lastCode="";
  ArrayList<RectF> boxes=new ArrayList<>();ArrayList<Runnable> actions=new ArrayList<>();
  Board(){super(Main.this);loadArt();p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));}
  void reset(){opId=grip=-1;page=0;judging=false;shapes=false;phaseTime=t;lastPuzzle=-1;scene=null;stick=-1;previous=-1;Arrays.fill(tracked,false);typed=lastCode="";menu=false;camera=-1;hunting=false;reacting=false;expanded=false;selected=-1;if(session!=null){session.x=0;session.y=0;}}
  void rect(float x,float y,float a,float b,float r,int color){p.setColor(color);g.drawRoundRect(x,y,x+a,y+b,r,r,p);}
  void dot(double x,double y,float r,int color){p.setColor(color);g.drawCircle((float)x,(float)y,r,p);}
  void line(float x,float y,float a,float b,float width,int color){p.setStrokeWidth(width);p.setColor(color);g.drawLine(x,y,a,b,p);}
  void text(String s,float x,float y,float size,int color,float max){
   p.setTextAlign(Paint.Align.CENTER);p.setColor(color);p.setTextSize(size);float len=p.measureText(s);if(len>max)p.setTextSize(size*max/len);
   g.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
  }
  float tapTime=-9,tapX,tapY,puzzleTime=-9;
  int lastPuzzle=-1,oldBits=-1,lastPulse=-1;
  float changed=-9;
  void face(float x,float y,float size,int col,boolean angry){
   g.save();g.translate(x,y);g.scale(size/40,size/40);
   float blink=(t+x*.01f)%3<.12f?2:10;
   rect(-20,-14,40,28,12,0xff101831);
   for(int d:new int[]{-1,1}){
    if(angry)line(d*4,-1,d*12,-6,4,col);
    else rect(d*8-2.5f,-3-blink/2,5,blink,2,col);
    dot(d*14,4,1.7f,0xffff91b4);
    line(0,8,d*5,5,2,col);
   }
   g.restore();
  }
  float spring(float x,float y,float w,float h){
   float age=t-tapTime;
   if(age<0||age>.32f||Math.abs(tapX-x)>w*.5f||Math.abs(tapY-y)>h*.5f)return 0;
   return (float)Math.sin(age*24)*(1-age/.32f);
  }
  void btn(String title,float x,float y,float a,float b,int col,Runnable run){
   boolean active=run!=null,bright=col==mint||col==gold||col==red||col==dim||col==colors[1]||col==colors[2]||col==colors[0];
   float cx=x+a/2,cy=y+b/2,f=spring(cx,cy,a,b);
   float r=Math.min(Math.min(a,b)*.43f,34);
   boolean mascot=active&&a>=210&&b>=54&&!title.isEmpty();
   float bob=mascot?2*(float)Math.sin(t*3+y*.04f):0;
   g.save();g.translate(cx,cy+bob+4*f);g.scale(1+.045f*f,1-.14f*f);g.translate(-cx,-cy);
   int fill=active?col:0xff1b2a41;
   rect(x-2,y+4,a+4,b+3,r,0xff050d21);
   rect(x,y,a,b+4,r,active?(bright?col:0xff5180aa):0xff38485e);
   rect(x,y+4,a,b,r,0x6605122b);rect(x+2,y+1,a-4,b-4,r-2,fill);
   rect(x+8,y+4,a-16,(b-8)*.39f,r*.56f,active?0x20ffffff:0x08ffffff);
   if(active){rect(x+r*.65f,y+5,Math.min(29,a*.27f),3,2,0x80ffffff);dot(x+a-r*.62f,y+b-11,2,0x55ffffff);}
   if(mascot)face(x+33,cy-1,Math.min(34,b*.55f),bright?white:mint,false);
   text(title,cx+(mascot?15:0),cy-1,19,active?(bright?ink:white):dim,a-(mascot?63:14));
   g.restore();
   if(active){boxes.add(new RectF(x,y,x+a,y+b));actions.add(run);}
  }
  void oval(float x,float y,float rx,float ry,int color){
   p.setColor(color);g.drawOval(x-rx,y-ry,x+rx,y+ry,p);
  }
  boolean menu=false;int selected=-1;
  final Bitmap[] art=new Bitmap[7];
  final int[] centers={151,362,567,773,977,1182};
  final int[] top={246,255,239,268,229,218};
  final float[] lastX=new float[8],lastY=new float[8],stride=new float[8];
  final boolean[] left=new boolean[8];
  final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  final Path cut=new Path();
  void loadArt(){
   for(int j=0;j<7;j++)try(InputStream f=getAssets().open(j+".jpg")){art[j]=BitmapFactory.decodeStream(f);}catch(IOException e){throw new IllegalStateException(e);}
  }
  void picture(int id,int l,int u,int r,int b,float x,float y,float w,float h){
   g.drawBitmap(art[id],new Rect(l,u,r,b),new RectF(x,y,x+w,y+h),imagePaint);
  }
  void polygon(float... pts){
   cut.reset();cut.moveTo(pts[0],pts[1]);for(int i=2;i<pts.length;i+=2)cut.lineTo(pts[i],pts[i+1]);cut.close();g.clipPath(cut);
  }
  final String[] pilots={"Fox","Penguin","Frog","Bear","Cat","Rabbit","Axolotl","Panda"};
  final int[] fur={0xffff8a49,0xff294574,0xff91df59,0xffbc7442,0xffac8cf4,0xffffb8d4,0xff83e4d8,0xfffff4e2};
  void triangle(float x,float y,float ax,float ay,float bx,float by,int c){
   g.save();polygon(x,y,ax,ay,bx,by);
   float l=Math.min(x,Math.min(ax,bx)),top=Math.min(y,Math.min(ay,by));
   rect(l-1,top-1,Math.max(x,Math.max(ax,bx))-l+2,Math.max(y,Math.max(ay,by))-top+2,0,c);g.restore();
  }
  void helmet(int id,float turn,float wiggle){
   int rim=0xff161831,suit=colors[id],coat=fur[id],cream=0xfffff2d9,pink=0xffff87a7;
   float side=(float)Math.sin(turn*Math.PI),front=(float)Math.cos(turn*Math.PI);
   for(int d:new int[]{-1,1}){
    g.save();g.translate(d*70,-53);g.rotate(d*(9+wiggle*6));
    if(id==0||id==4){
     triangle(-48,15,9,-71,49,27,rim);triangle(-34,9,8,-53,34,16,coat);
     triangle(-17,5,7,-34,21,9,pink);
    }else if(id==5){
     oval(0,-19,29,59,rim);oval(0,-19,21,51,coat);oval(0,-21,10,37,pink);
    }else if(id==3||id==7){
     dot(0,-23,39,rim);dot(0,-23,28,id==7?0xff38344a:coat);dot(0,-23,17,id==7?0xff706682:0xfff5b589);
    }else if(id==6){
     for(int n=0;n<3;n++){float x=d*(46+14*(n%2)),y=-26+34*n;
      line(0,34,x,y,24,rim);dot(x,y,12,rim);line(0,34,x,y,13,pink);dot(x,y,7,pink);}
    }else if(id==2){dot(0,-14,39,rim);dot(0,-14,30,coat);dot(0,-14,15,cream);}
    g.restore();
   }
   if(id==1){triangle(-23,-78,-12,-116,15,-80,rim);triangle(-5,-79,19,-112,29,-75,rim);}
   oval(0,0,114,96,rim);oval(0,-1,104,86,suit);
   oval(0,13,104,74,0x38061743);oval(3,2,96,79,rim);oval(3,1,88,71,0xff33618a);
   if(front>-.18f){
    g.save();g.translate(10+42*side,4);g.scale(Math.max(.05f,1-turn*1.55f),1);
    oval(0,5,78,60,coat);
    if(id==0||id==1){for(int d:new int[]{-1,1})oval(d*32,18,39,id==1?44:34,cream);}
    if(id==2)oval(0,27,64,34,0xffd7f997);
    if(id==3||id==4||id==5||id==7)oval(0,26,37,24,cream);
    for(int d:new int[]{-1,1}){
     float ex=33*d+5,ey=id==2?-12:0;
     if(id==7){g.save();g.rotate(d*-24,ex,ey);oval(ex,ey,23,28,0xff3a3447);g.restore();}
     if(id==4||id==0)for(int j=0;j<2;j++)line(d*53,19+11*j,d*82,11+17*j,4,rim);
     if(id==2)dot(ex,ey,21,cream);
     oval(d*53,22,12,6,pink);
     if(stunned){line(ex-10,ey-10,ex+10,ey+10,7,rim);line(ex+10,ey-10,ex-10,ey+10,7,rim);}
     else if(!posing&&(t+id*.38f)%3.6f<.135f)rect(ex-12,ey,24,5,2,rim);
     else{
      oval(ex,ey,13,17,rim);dot(ex+4,ey-6,5,white);dot(ex-4,ey+6,2.5f,0xff72caff);
      if(posing)line(ex-d*15,ey-9,ex+d*17,ey-24,8,rim);
     }
    }
    if(id==1){oval(6,20,19,11,rim);oval(6,19,15,7,gold);}
    else if(id==2||id==6){line(-15,15,3,25,5,rim);line(3,25,21,15,5,rim);}
    else{oval(5,15,10,7,id==5?pink:rim);line(5,19,5,25,4,rim);line(5,25,-6,30,4,rim);line(5,25,16,30,4,rim);}
    g.restore();
   }
   if(turn>.37f){
    float k=easeInOut(turn,.37f,.75f);oval(-18+18*k,0,84*k,68,suit);
    for(int j=-1;j<=1;j++)rect(-27*k,j*14-5,54*k,9,4,rim);
   }
   for(int d:new int[]{-1,1}){oval(d*102,5,17,34,rim);oval(d*102,5,10,24,suit);}
   oval(-36,-51,24,7,0xafffffff);dot(-66,-34,6,0xaaffffff);
  }
  void actor(float x,float y,int color,float height,boolean ghost,boolean moving,boolean working,boolean flip){
   int j=color%6;float a=height/340;
   g.save();g.translate(x,y);g.scale(flip?-a:a,a);
   if(ghost){
    g.translate(0,(float)Math.sin(t*3+color)*13);
    for(int n=0;n<6;n++)dot(-n*9,-145+n*23,60-n*8,0x663cf2ff);
    g.translate(0,-210);helmet(color,0,(float)Math.sin(t*4));oval(0,0,117,100,0x7929cffa);
    for(int n=0;n<4;n++)dot(64+n*8,-4+(t*57+n*42)%166,4+n,0x999cffff);
    g.restore();return;
   }
   int suit=colors[color],rim=0xff10142e;
   float beat=(float)Math.sin(t*14+color*.42f),step=moving?beat*49:0;
   for(int d:new int[]{-1,1}){
    float bx=d*(40+step+brace*28),by=-28-(moving?Math.max(0,d*beat)*56:0)-Math.max(0,d*foot)*42;
    if(posing||moving){
     float knee=bx*.65f+brace*28+(moving?Math.max(0,d*beat)*25:0);
     line(d*32,-91,knee,-65,38,rim);line(knee,-65,bx,by,34,rim);
     dot(knee,-65,21,rim);dot(knee,-65,13,suit);
    }else
    line(d*32,-95,bx,by,38,rim);
    rect(bx-32,by-18,77,45,20,rim);rect(bx-23,by-12,59,27,13,suit);
   }
   if(posing){g.translate(0,brace*23);g.rotate(lean,0,-75);}
   if(moving&&!posing)g.rotate(5+beat*2,0,-90);
   g.translate(0,moving?-Math.abs(beat)*22:(float)Math.sin(t*4+color)*5);
   g.rotate(moving?7:2*(float)Math.sin(t*3+color),0,-100);
   rect(-91,-163,61,106,21,rim);rect(-82,-152,41,80,14,suit);
   rect(-68,-176,141,131,42,rim);rect(-57,-165,119,107,35,suit);
   rect(-51,-102,110,20,10,0x55000044);rect(-33,-120,77,53,16,rim);rect(-25,-113,61,30,8,0xff385375);
   rect(-17,-108,29,9,4,mint);dot(26,-102,6,gold);
   rect(-68,-147,137,22,11,rim);rect(-59,-144,120,11,5,0xffd7efff);
   rect(-94,-134,15,36,5,mint);
   if(!posing)for(int d:new int[]{-1,1}){
    float ax=d*72-d*step*.73f,ay=working?-136+beat*20*d:-95+d*step;
    line(d*50,-140,ax,ay,34,rim);dot(ax,ay,31,rim);dot(ax,ay,21,suit);
   }
   if(posing)g.rotate(headTilt,0,-166);
   else if(!stunned)g.rotate(working?8+3*(float)Math.sin(t*7):moving?-4*beat:2*(float)Math.sin(t*3+color),0,-166);
   g.save();g.translate(0,-224);helmet(color,0,moving?beat:(float)Math.sin(t*3+color)*.46f);g.restore();
   if(working){rect(30,-138,91,65,10,rim);rect(38,-130,75,49,7,mint);}
   g.restore();
  }
  void ring(float x,float y,float r,int col){
   p.setColor(col);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);g.drawCircle(x,y,r,p);p.setStyle(Paint.Style.FILL);
  }
  float camX,camY;
  void lane(int x,int y,int a,int b){
   int stripe=y==1554?0xffff9864:x==a?(x<0?0xff9eef77:0xff55dffc):y<0?0xffad94ff:0xffffcc59;
   int length=Math.abs(a-x)+Math.abs(b-y);
   for(int j=0;j<length;j+=96){
    if(Math.abs((x==a?x:x+j)-camX)>670||Math.abs((x==a?y+j:y)-camY)>470)continue;
    g.save();g.translate(x==a?x:x+j,x==a?y+j:y);if(x==a)g.rotate(90);
    g.scale(Math.min(96,length-j)/96f,1);
    rect(-1,-150,98,300,0,0xff091224);
    rect(0,-106,96,212,0,0xff324258);
    rect(2,-80,92,160,10,0xff607689);rect(5,-76,86,152,9,0xff526477);
    for(int d:new int[]{-1,1}){
     g.save();g.scale(1,d);
     rect(0,106,96,39,0,0xff3b526a);rect(0,138,96,6,0,0xff829bb1);
     rect(10,112,76,21,5,0xff111e36);rect(15,115,66,5,2,stripe);
     for(int m=0;m<6;m++)line(23+m*10,123,20+m*10,130,3,0xff435877);
     rect(-4,99,13,50,3,ink);rect(0,102,6,41,2,0xff7c93ab);
     rect(0,86,96,10,1,ink);rect(1,88,94,4,1,stripe);
     rect(8,54,80,13,4,0xff26384e);
     for(int n=0;n<8;n++)line(14+9*n,56,18+9*n,65,3,0xff698395);
     dot(13,43,3,ink);dot(83,43,3,ink);
     line(35,0,53,19,5,0xff91a5b2);
     g.restore();
    }
    float pulse=(t*102)%96;rect(pulse,88,6,4,2,white);
    g.restore();
   }
  }
  void gate(int room,int dx,int dy,int locked){
   g.save();g.translate(Room.X[room]+dx*409,Room.Y[room]+dy*241);g.scale(1.4f,1.4f);if(dx!=0)g.rotate(90);
   boolean shut=room==locked&&room!=0;
   rect(-80,-20,160,40,4,shut?0xff99293e:0xff22384c);
   for(int j:new int[]{-1,1})rect(j*79-3,-25,6,50,2,shut?red:mint);
   for(int j=-68;j<70;j+=17)line(j,-7,j+9,7,5,shut?white:gold);
   g.restore();
  }
  void annex(int id){
   int col=new int[]{mint,0xffba9bff,0xff70d9ff,0xffff975e,0xff80fadd}[id-5];
   g.save();g.translate(Room.X[id],Room.Y[id]);g.scale(1.4f,1.4f);
   rect(-302,-182,604,364,35,0xff647a8d);rect(-296,-176,592,352,32,ink);
   rect(-281,-158,562,316,20,0xff33475c);
   for(int i=-4;i<=4;i++)for(int j=-2;j<=2;j++){
    float x=i*62-30,y=j*62-30;
    rect(x,y,60,60,5,0xff233447);rect(x+1,y+1,58,57,4,(i+j)%2==0?0xff3b5166:0xff394c60);
    line(x+6,y+3,x+54,y+3,1,0xff607688);
    for(int k:new int[]{6,54})dot(x+k,y+54,1.6f,ink);
   }
   for(int side:new int[]{-1,1}){
    rect(-274,side*145-10,548,20,6,ink);
    for(int j=-2;j<=2;j++)rect(j*100-36,side*145-2,72,4,2,col);
    int x=side*216;
    rect(x-48,-124,96,248,13,ink);rect(x-42,-119,84,238,10,0xff53667a);
    for(int j=-1;j<=1;j++){
     int y=j*78;rect(x-38,y-35,76,70,8,0xff132939);
     if(id==5){
      rect(x-33,y-30,66,60,7,0xff125055);
      for(int n=0;n<6;n++){g.save();g.translate(x,y);g.rotate(60*n+j*25);oval(0,-13,7,14,n%2==0?0xff38bc86:0xff90db80);g.restore();}
      dot(x,y,6,gold);
     }else if(id==6){
      dot(x,y,29,0xff101437);ring(x,y,23,0xff8074b1);dot(x,y,10,col);dot(x+22*Math.cos(t+j),y+22*Math.sin(t+j),4,white);
     }else if(id==7){
      for(int n:new int[]{-1,1}){rect(x+19*n-6,y-22,12,44,4,dim);dot(x+19*n,y+21,4,col);}
      rect(x-13,y-17,26,36,6,0xff526b81);rect(x-9,y-13,18,11,3,col);
     }else{
      for(int n=0;n<6;n++)rect(x-29+n*10,y-24,6,48,2,n%2==0?0xffcc4023:col);
      for(int n:new int[]{-1,1})rect(x-32,y+n*13-4,64,8,2,0xff25303c);
     }
    }
   }
   if(id==6){
    dot(0,0,108,ink);dot(0,0,100,0xff101c39);
    for(int j=0;j<42;j++)dot(Math.cos(j*7)*j*2.2,Math.sin(j*7)*j*2.2,1.5f,white);
    for(int j=1;j<=3;j++){ring(0,0,28*j,0xff655e9e);dot(Math.cos(t/j+j)*28*j,Math.sin(t/j+j)*28*j,6,col);}
    dot(0,0,12,gold);
   }else{
    ring(0,0,86,0xff63768a);ring(0,0,78,0xff192f44);
    text(id==5?"BIO":id==7?"H":"Fe",0,0,58,0xff94a9ba,100);
   }
   if(id==9){
    rect(-166,-121,332,196,19,0xff061332);
    for(int i=0;i<85;i++)dot(-155+i*47%310,-109+i*61%169,1+i%2,white);
    for(int i=-150;i<=150;i+=3){
     float h=-34+21*(float)Math.sin(i*.032+t)+12*(float)Math.cos(i*.054-t);
     line(i,h-43,i,h,3,0x883f8dc9);line(i,h-22,i,h,3,0xaa40dabe);dot(i,h,2,col);
    }
    oval(0,61,145,24,0xff4056ab);oval(0,68,133,21,0xff1a255f);
    text("A U R O R A    /    10",0,110,17,col,215);
   }
   int port=id==9?16:id;
   float u=(TX[port]-Room.X[id])/1.4f,v=(TY[port]-Room.Y[id])/1.4f;
   line(u,v,u<0?-216:216,v,9,ink);line(u,v,u<0?-216:216,v,3,col);
   rect(u-31,v-22,62,52,7,ink);rect(u-25,v-17,50,31,5,col);
   for(int n=0;n<4;n++)rect(u-20+n*11,v-10,6,7+n*3,1,ink);
   rect(-84,-153,168,24,6,ink);text(LAB[id].toUpperCase(),0,-141,16,col,158);
   g.restore();
  }
  void ship(State s){
   camX=drawX[s.id];camY=drawY[s.id];
   for(int n=0;n<610;n++){
    float sx=(n*613%4800)-2400+camX*.25f,sy=(n*347%3800)-1900+camY*.25f;
    if(Math.abs(sx-camX)>490||Math.abs(sy-camY)>280)continue;
    dot(sx,sy,n%6==0?2.6f:1.7f,0xffd4eaff);
    if(n%9==0){float r=5+3*(float)Math.sin(t*2+n);line(sx-r,sy,sx+r,sy,1,white);line(sx,sy-r,sx,sy+r,1,white);}
   }
   for(int side:new int[]{-1,1})for(int sign:new int[]{-1,1}){
    float x=side*(sign>0?990:680),y=sign*(sign>0?264:306);
    if(Math.abs(x-camX)>700||Math.abs(y-camY)>535)continue;
    g.save();g.translate(x,y);g.rotate(side*18);
    int hue=side==sign?0xff6c55b7:0xff227f99;
    for(int n=5;n>0;n--)dot(0,0,104+n*9,0x104d9aff);
    dot(0,0,103,hue);dot(19,9,87,0x66481d69);
    oval(-20,-44,60,9,0x557ddfff);oval(14,26,78,12,0x44312059);
    for(int n=0;n<72;n++){double ang=n*Math.PI/36;dot(164*Math.cos(ang),38*Math.sin(ang),n%3==0?4:2,0xffb9b6ea);}
    dot(149*Math.cos(t*.33),95*Math.sin(t*.33),13,0xffb0c3dc);g.restore();
   }
   for(int[] e:TRACK)lane(e[0],e[1],e[2],e[3]);
   g.save();g.scale(1.4f,1.4f);
   for(int side:new int[]{-1,1}){
    rect(side*1100-76,1010,152,176,9,0xff50637e);
    dot(side*1100,1110,90,0xff33495f);ring(side*1100,1110,71,dim);
    text("BYPASS",side*1100,1110,20,white,111);
   }
   g.save();polygon(-303,-89,-173,-182,173,-182,303,-89,303,89,173,182,-173,182,-303,89);
   picture(0,245,24,1099,734,-303,-182,606,364);g.restore();
   picture(1,114,80,1230,684,-300,-960,600,360);
   picture(2,205,72,1140,680,800,-180,600,360);
   picture(3,104,76,1234,666,-300,600,600,360);
   picture(4,181,269,432,492,-1400,-180,600,360);
   g.restore();
   for(int i=5;i<LAB.length;i++)if(Math.abs(drawX[s.id]-Room.X[i])<920&&Math.abs(drawY[s.id]-Room.Y[i])<535)annex(i);
   for(int i=0;i<LAB.length;i++){
    if(i!=9&&i!=3&&i!=7&&i!=8){
     if(Room.X[i]>-1540)gate(i,-1,0,s.locked);
     if(Room.X[i]<1540)gate(i,1,0,s.locked);
    }
    if(i==1||Room.Y[i]>-1092)gate(i,0,-1,s.locked);
    if(i!=3)gate(i,0,1,s.locked);
   }
   rect(-420,-1344,312,35,4,ink);rect(108,-1344,312,35,4,ink);rect(-420,1315,840,29,4,ink);
   float wave=3*(float)Math.sin(t*4);ring(0,0,33+wave,red);
   for(int n=0;n<FIX[s.crisis].length;n++){
    int r=FIX[s.crisis][n];if((s.repairs&(1<<n))==0){
     int x=Room.X[r],y=Room.Y[r];ring(x,y,63+wave,red);
     rect(x-47,y-40,94,79,13,ink);rect(x-42,y-35,84,49,8,0xff3b2542);
     for(int j=0;j<4;j++){float h=13+7*(float)Math.sin(5*t+j);
      rect(x-34+j*18,y-12-h,12,h+14,4,j%2==0?gold:red);}
     text("REPAIR",x,y+26,14,white,76);
    }
   }
   for(int k=0;k<TX.length;k++)if(s.crisis!=3&&(s.tasks&(1<<k))!=0){
    if(k>=9){rect(TX[k]-20,TY[k]-18,40,36,8,ink);face(TX[k],TY[k],34,mint,false);}
    ring(TX[k],TY[k],29+wave,gold);dot(TX[k],TY[k]-35,12,gold);text("!",TX[k],TY[k]-35,17,ink,18);
   }
   for(int j=0;j<TX.length;j++){
    if(s.mole)ring(TX[j],TY[j],31,0xffab91ff);
    if(j==s.op.warning||j==s.op.broken){ring(TX[j],TY[j],42+wave,red);text(j==s.op.broken?"OFFLINE":"ALERT",TX[j],TY[j]-54,18,red,120);}
   }
   rect(1480,-140,120,39,10,ink);text("CAMERAS",1540,-120,17,mint,109);
   for(int i=0;i<VX.length;i++){int x=VX[i],y=VY[i];dot(x,y,26,ink);ring(x,y,27,s.mole?mint:dim);
    if(s.mole){rect(x-65,y+30,130,23,7,ink);text(LAB[EXIT_ROOM[i]],x,y+42,15,mint,121);}
    for(int j=-2;j<=2;j++)line(x+7*j,y-16,x+7*j,y+16,3,dim);}
  }
  int camera=-1;
  boolean expanded;
  void scanner(State s){
   int room=CAMS[camera];
   rect(0,0,960,540,0,0xff080e21);
   rect(117,49,726,394,17,0xff486888);
   g.save();polygon(122,54,838,54,838,438,122,438);
   g.translate(480,246);g.scale(1.2f,1.2f);
   if(room==0)picture(0,245,24,1099,734,-303,-182,606,364);
   if(room==1)picture(1,114,80,1230,684,-300,-180,600,360);
   if(room==4)picture(4,181,269,432,492,-300,-180,600,360);
   for(Player v:s.feed)if(v!=null&&area(v.x,v.y)==room){
    float x=(float)v.x-Room.X[room],y=(float)v.y-Room.Y[room];
    g.save();g.translate(x/1.4f,Math.max(-103,y/1.4f));if(v.wreck)g.rotate(85);
    actor(0,9,v.color,76,false,false,false,false);g.restore();
   }
   g.restore();
   for(int y=56;y<438;y+=5)line(123,y,837,y,1,0x240a3350);
   dot(144,26,6,red);text("LIVE   /   "+LAB[room],480,26,21,white,500);
   for(int j=0;j<CAMS.length;j++){
    final int id=j;btn(LAB[CAMS[j]],76+205*j,459,194,59,camera==j?mint:0xff254563,()->camera=id);
   }
   btn("Exit",712,459,170,59,gold,()->camera=-1);
  }
  void map(State s,Player me){
   float a=expanded?.254f:.049f,b=expanded?.139f:.033f,x=expanded?480:885,y=expanded?295:124;
   a/=1.4f;b/=1.4f;
   if(expanded)rect(74,32,812,482,24,0xfa071524);else rect(806,60,149,112,13,0xee071522);
   for(int[] e:TRACK)line(x+e[0]*a,y+e[1]*b,x+e[2]*a,y+e[3]*b,expanded?9:3,0xff538197);
   for(int i=0;i<LAB.length;i++){
    boolean job=false;for(int k=0;k<TX.length;k++)if(jobRoom(k)==i&&(s.tasks&(1<<k))!=0)job=true;
    float cx=x+Room.X[i]*a,cy=y+Room.Y[i]*b;
    int col=(s.op.warning>=0&&jobRoom(s.op.warning)==i)||s.locked==i&&i!=0?red:job?gold:0xff518bad;
    for(int n=0;n<FIX[s.crisis].length;n++)if(FIX[s.crisis][n]==i&&(s.repairs&(1<<n))==0)col=red;
    if(expanded){rect(cx-80,cy-32,160,64,12,col);rect(cx-77,cy-29,154,58,10,ink);text(LAB[i],cx,cy-12,17,white,150);}
    else dot(cx,cy,8,col);
   }
   dot(x+(float)me.x*a,y+(float)me.y*b,expanded?9:5,white);
   if(expanded)text("White: you     Gold: jobs     Red: alert     /     Tap to close",480,480,17,dim,750);
   boxes.add(expanded?new RectF(0,0,960,540):new RectF(806,60,955,172));actions.add(()->{expanded=!expanded;stick=-1;session.x=session.y=0;});
  }
  protected void onDraw(Canvas canvas){
   super.onDraw(canvas);g=canvas;w=getWidth();h=getHeight();if(w==0||h==0)return;
   float scale=Math.min(w/960,h/540);t=SystemClock.uptimeMillis()%1000000/1000f;
   g.drawColor(ink);g.save();g.translate((w-960*scale)/2,(h-540*scale)/2);g.scale(scale,scale);
   p.setShader(new LinearGradient(0,0,240,540,0xff32225a,0xff080f27,Shader.TileMode.CLAMP));g.drawRect(0,0,960,540,p);p.setShader(null);
   boxes.clear();actions.clear();Session z=session;State s=z==null?null:z.state;score(s);
   if(s==null||s.phase!=DIVE||s.reveal>0){
    picture(4,0,0,1344,756,0,0,960,540);rect(0,0,960,540,0,0xc0051021);
   }
   if(s==null){
    actor(155,403,0,282,false,false,false,false);actor(810,403,4,282,false,false,false,true);
    rect(264,43,432,451,26,0xf509192b);
    text("ORBITAL EXPRESS   /   23",480,90,16,mint,390);
    text("WhoIsTheLord",480,145,48,white,395);
    text("Nine rooms. Four jobs. Trust no one.",480,194,17,dim,380);
    if(z==null){
     btn("Create room",300,229,360,59,mint,()->setup(0));
     btn("Join room",300,300,360,59,0xff23576e,()->setup(1));
     btn("Offline practice",300,371,360,59,0xff1d384b,()->setup(2));
    }
    text(message.isEmpty()?"4-8 PLAYERS   /   WI-FI + HOTSPOT":message,480,462,15,gold,410);
   }else{
    cues(s);if(previous!=s.phase){
     if(s.phase==END&&previous>=0)award();
     if(s.phase==LOBBY)send("style"+style);
     reset();previous=s.phase;
    }
    if(s.phase==LOBBY||s.phase==END)lobby(s,z);
    else if(s.phase==VOTE)council(s);
    else if(s.reveal>0){
     rect(0,0,960,540,0,0xe6000710);
     text("PRIVATE ROLE    /    "+s.reveal,480,177,15,0xff688598,355);
     text(s.shifter?"SHAPESHIFTER":s.judge?"JUDGE":s.mole?"IMPOSTOR":"CREWMATE",480,247,46,s.mole?0xffa55760:0xff629b99,480);
     text(s.opts[0]==1?"Hunter: "+s.publicRole+"   /   Survive 180 seconds":s.judge?"Finish two jobs to unlock one verdict. A mistake ejects you.":s.shifter?"Copy a living player for 12 seconds. Cooldown 40s.":s.mole?"Eliminate crew and sabotage systems":"Finish your jobs and vote out the impostors",480,306,18,0xff8398aa,590);
    }else if(!s.code.isEmpty()){
     if(s.code.equals("op"))animateJob(s);else if(s.station==PANEL)repairPanel(s);else puzzle(s);
     if(s.crisis>0&&s.station!=PANEL){
      rect(230,1,500,29,12,0xff7e2944);
      text(ALERT[s.crisis]+(s.crisis==6?"  /  Generator":"   "+s.remaining+"s")+"   /   Back to ship to respond",480,15,16,white,485);
     }
    }
    else{opId=-1;grip=-1;lastCode="";lastPuzzle=-1;dive(s,z);}
    if(s.phase==DIVE){
     for(Player v:s.people)if(v!=null&&v.wreck&&v.attacker>=0&&v.death<.35&&(scene==null||scene.color!=v.color)){
      scene=v;hitPlayed=false;sceneStart=t-(float)v.death*1.2f;
     }
     if(scene!=null&&t>=sceneStart&&t-sceneStart<1.8f){
      float lead=scene.effect==2?.21f:scene.effect==3?.13f:.045f;
      if(!hitPlayed&&t-sceneStart>=.74f-lead){hitPlayed=true;sound(scene.effect);}
      cinematic(scene,(t-sceneStart)/1.8f);
      boxes.clear();actions.clear();
     }
    }
    if(s.eject>=0&&s.phase!=LOBBY){
     if(lastEject!=s.eject){lastEject=s.eject;outTime=t;}
     float f=Math.min(1,(t-outTime)/2.55f);
     boxes.clear();actions.clear();rect(0,0,960,540,0,0xff080d21);
     for(int n=0;n<110;n++)dot((n*283+960-f*180)%960,n*173%540,n%3+1,0xff9fc8e9);
     g.save();g.translate(-80+1120*f,248+46*(float)Math.sin(6*f));g.rotate(690*f);actor(0,62,s.eject,132,false,false,false,false);g.restore();
     text(s.verdict,480,414,31,white,790);
    }else lastEject=-1;
    if(s.phase!=DIVE)btn("Leave",844,10,102,44,0xff193548,Main.this::onBackPressed);
   }
   if(s==null||s.phase==LOBBY||s.phase==END)btn(soundOn?"Sound on":"Muted",14,12,132,46,0xff264760,()->toggleAudio());
   g.restore();postInvalidateOnAnimation();
  }
  int page,lastEject=-1;float phaseTime,outTime;boolean judging,shapes;
  int part(int id,int j){return id/new int[]{1,3,9,27,81}[j]%3;}
  void outfit(Player q,float x,float y,boolean moving){
   int id=q.style;float bob=3*(float)Math.sin(t*4+q.color);
   if(!q.alive){
    int ghost=part(id,4);
    if(ghost>0)for(int n=0;n<6;n++)dot(x+35*Math.cos(t*3+n*1.047),y-40+32*Math.sin(t*3+n*1.047),3,ghost==1?mint:gold);
    return;
   }
   if(part(id,0)==1){rect(x-24,y-88,48,7,3,gold);for(int d=-1;d<=1;d++){line(x+d*16,y-85,x+d*21,y-98,6,gold);dot(x+d*21,y-98,4,red);}}
   if(part(id,0)==2){rect(x-27,y-84,54,7,3,ink);rect(x-17,y-100,34,20,5,ink);rect(x-17,y-89,34,5,2,0xffcd90ff);}
   int pet=part(id,1);
   if(pet!=0){oval(x-47,y-12+bob,17,14,pet==1?gold:mint);face(x-47,y-12+bob,27,white,false);dot(x-47,y+5+bob,3,red);}
   int eyes=part(id,2);if(eyes!=0)for(int d:new int[]{-1,1}){
    float ex=x+10*d;line(ex-5,y-64,ex+5,y-64+(eyes==1?0:-5*d),3,eyes==1?gold:red);
   }
   int trail=part(id,3);if(moving&&trail!=0)for(int n=0;n<8;n++){float f=(t*2+n*.125f)%1;dot(x+11*Math.sin(n*7),y+f*38,5*(1-f),trail==1?mint:colors[n]);}
  }
  void settings(State s,Session z){
   rect(0,0,960,540,0,0xff09162b);
   text(page==1?"Room settings":"Suit locker   /   "+rounds+" rounds",480,38,26,white,560);
   if(page==1)for(int j=0;j<OPT.length;j++){
    int i=j;btn(OPT[j]+"   /   "+CH[j][s.opts[j]],64+j%2*422,80+j/2*54,410,45,0xff244867,z.host?()->send("opt"+i):null);
   }else{
    String[][] names={{"No hat","Crown","Top hat"},{"No pet","Honey bot","Ice bot"},{"Classic visor","Happy","Grumpy"},{"No trail","Comet","Rainbow"},{"Plain ghost","Ice orbit","Solar orbit"}};
    Player model=new Player("",s.people[s.id].color);model.style=style;
    actor(270,248,model.color,100,false,true,false,false);outfit(model,270,248,true);
    model.alive=false;actor(270,375,model.color,90,true,false,false,false);outfit(model,270,375,false);
    for(int j=0;j<5;j++){
     int i=j,n=part(style,j),next=(n+1)%3;
     btn(names[j][n],438,86+j*69,361,55,0xff315276,()->dress(style+((next==2&&rounds<i+1?0:next)-n)*new int[]{1,3,9,27,81}[i]));
    }
    text("Play 1 to 5 rounds to unlock each final style.",480,448,17,dim,690);
   }
   btn("Done",334,466,292,55,mint,()->page=0);
  }
  void lobby(State s,Session z){
   if(page!=0){settings(s,z);return;}

   text(s.phase==END?s.notice:"Ready room    /    "+s.count+" of 8",480,49,31,white,680);
   text(s.phase==END?"ROUND COMPLETE":z.info,480,94,22,mint,850);
   for(int i=0;i<8;i++){
    Player q=s.people[i];int x=162+i%4*212,y=159+i/4*106;rect(x-98,y-45,196,99,14,0xdb081a30);
    if(q==null)text("Open",x,y,16,dim,160);else{actor(x,y+22,q.color,64,false,false,false,false);text(q.name+(i==0?" / Host":""),x,y+38,16,colors[q.color],176);}
   }
   if(s.phase==LOBBY){
    text(pilots[s.people[s.id].color],149,373,19,white,140);
    for(int j=0;j<8;j++){int k=j,x=264+k*79;boolean busy=false;
     for(Player q:s.people)if(q!=null&&q.color==k)busy=true;
     if(!busy){boxes.add(new RectF(x-31,342,x+31,403));actions.add(()->send("c"+k));}
     g.save();g.translate(x,369);g.scale(.19f,.19f);helmet(k,0,0);g.restore();
     if(s.people[s.id].color==k)ring(x,369,27,colors[k]);else if(busy){dot(x+20,354,9,ink);text("X",x+20,354,12,white,15);}
     text(pilots[k],x,409,13,colors[k],75);
    }
   }
   if(s.phase==LOBBY){
    btn("Locker",30,436,204,54,gold,()->page=2);
    btn(CH[0][s.opts[0]]+" / Settings",705,436,230,54,0xff265579,()->page=1);
   }
   if(z.host)btn(s.phase==END?"Play again":!s.practice&&s.count<4?"Need 4 players":"Start",278,428,404,68,mint,s.phase==LOBBY&&!s.practice&&s.count<4?null:()->send(s.phase==END?"again":"start"));
   else text("Waiting for host",480,455,22,white,400);
  }
  void council(State s){
   Player me=s.people[s.id];
   if(t-phaseTime<1.4f){
    float k=easeInOut(t-phaseTime,0,.24f);rect(0,270-101*k,960,202*k,0,0xffa6264c);
    text(s.notice.contains("reported")?"BODY FOUND":"EMERGENCY MEETING",480,241,42,white,810);
    text(s.notice,480,306,24,white,805);return;
   }
   text((s.talk>0?"DISCUSS   /   ":judging?"JUDGE   /   ":"VOTE   /   ")+(s.talk>0?s.talk:s.time)+"s",480,42,21,mint,580);text(s.notice,480,86,28,white,725);
   for(int j=0;j<8;j++){
    int i=j;Player q=s.people[i];if(q==null)continue;
    int x=54+216*(i%4),y=124+147*(i/4);
    btn("",x,y,202,134,0xff18344d,s.talk==0&&me.alive&&me.vote<0&&q.alive&&(!judging||i!=s.id)?()->send((judging?"rule":"v")+i):null);
    actor(x+101,y+87+(q.vote>=0?3*(float)Math.sin(t*6+i):0),q.color,76,!q.alive,false,false,false);
    if(q.vote>=0){
     float h=y+26+3*(float)Math.sin(t*6+i);rect(x+151,h,36,23,4,gold);
     line(x+151,h,x+169,h+13,2,ink);line(x+169,h+13,x+187,h,2,ink);
     if(q.ballot>=0)text(q.ballot==8?"Skip":s.people[q.ballot]==null?"Left":s.people[q.ballot].name,x+168,h+36,12,white,64);
    }
    text(q.name+(q.alive?q.vote>=0?" / voted":"":" / out"),x+101,y+111,17,colors[q.color],184);
   }
   if(s.judge&&!s.ruled&&me.alive)btn(judging?"Cancel verdict":"Judge "+Math.min(s.completed,2)+"/2",38,432,230,54,red,s.talk==0&&me.vote<0&&s.completed>=2?()->judging=!judging:null);
   btn(!me.alive?"Observer":me.vote>=0?"Vote recorded":"Skip vote",300,427,360,61,gold,s.talk==0&&me.alive&&me.vote<0?()->send("v8"):null);
   text(judging?"Choose an impostor. A wrong verdict ejects YOU.":s.opts[11]==0?"Secret votes. A majority of living players must agree.":"Open votes. A majority of living players must agree.",480,515,16,dim,790);
  }
  float previousTime;
  final float[] drawX=new float[8],drawY=new float[8];
  final boolean[] tracked=new boolean[8];
  void actionPad(String title,float cy,int accent,Runnable run){
   int x=879;boolean enabled=run!=null;
   float f=spring(x,cy,126,106),bob=enabled?3*(float)Math.sin(t*4+cy):0;
   int c=enabled?accent:0xff637991;
   g.save();g.translate(x,cy+bob+f*4);g.scale(1+.07f*f,1-.17f*f);
   g.rotate(enabled?3*(float)Math.sin(t*3+cy):0);
   for(int d:new int[]{-1,1}){
    line(d*23,-32,d*34,-51,7,ink);dot(d*34,-51,8,ink);dot(d*34,-51,5,c);
    oval(d*58,4,10,16,ink);oval(d*58,4,6,11,c);
   }
   rect(-60,-43,120,98,32,0xff070f24);rect(-56,-40,112,89,29,c);
   rect(-49,-36,98,47,23,0x39ffffff);
   face(0,-13,58,enabled?white:dim,accent==red);
   text(title,0,27,17,ink,102);g.restore();
   if(enabled){boxes.add(new RectF(x-64,cy-54,x+64,cy+54));actions.add(run);}
  }
  void repairPanel(State s){
   stick=-1;session.x=session.y=0;
   int event=s.crisis;
   rect(97,32,766,476,32,0xffab4059);rect(101,36,758,468,28,ink);
   for(int d:new int[]{-1,1})for(int n=0;n<4;n++)
    rect(472+d*(250+n*20),69,12,23,5,Math.sin(t*6+n)>.05?red:0xff502b48);
   String title=event==6?"Power failure":ALERT[event]+"   /   "+s.remaining+"s";
   text(title,480,82,31,white,450);
   if(event==1){
    text("Lock the pulse in the green band",480,146,24,mint,620);
    text(s.pair>0?"Partner ready!  "+s.pair+"s left":"Two crew needed at Generator and Foundry",480,184,18,white,650);
    int w=band(s.opts[10]);
    rect(200,243,560,52,14,0xff304864);
    rect(508-w*5.6f,243,w*11.2f,52,8,mint);
    for(int n=1;n<20;n++)line(200+n*28,245,200+n*28,n%5==0?269:256,2,ink);
    rect(193+s.bits*5.6f,224,14,89,6,white);
    btn("Stabilize",332,346,296,60,gold,()->send("stabilize"));
   }else if(event==2){
    text("Close the valves in order",480,144,23,white,610);
    for(int n=0;n<3;n++){
     int id=n,x=285+n*195;boolean ok=s.code.indexOf((char)(48+n))<s.bits;
     int c=ok?mint:gold;
     dot(404+n*76,193,24,n<s.bits?mint:0xff385677);
     text(""+(s.code.charAt(n)-47),404+n*76,193,22,n<s.bits?ink:white,45);
     line(x,226,x,400,24,0xff496682);dot(x,298,57,0xff18243a);ring(x,298,51,c);
     g.save();g.translate(x,298);g.rotate(ok?45:t*24);
     for(int j=0;j<4;j++){g.rotate(90);line(0,0,0,-50,7,c);}g.restore();
     dot(x,298,22,c);text(""+(n+1),x,298,23,ink,40);
     btn(ok?"Sealed":"Valve "+(n+1),x-77,361,154,49,c,ok?null:()->send("valve"+id));
    }
   }else{
    text("Restore all four circuits",480,151,24,mint,610);
    text("Each switch also flips its neighbors.",480,190,18,white,600);
    for(int n=0;n<4;n++){
     int id=n,x=200+n*145;boolean on=(s.bits&(1<<n))!=0;
     btn("",x,224,125,155,0xff29425e,()->send("fuse"+id));
     rect(x+14,on?240:302,97,60,16,on?mint:red);text(on?"ON":"OFF",x+63,on?270:332,20,ink,83);
    }
   }
   btn("Back",370,433,220,52,0xff274462,()->send("cancel"));
  }
  void newJob(State s){
   int n=s.bits,goal=new int[]{4,5,3}[s.opts[6]];
   switch(s.station){
    case 9:
     text("Tap the moving asteroid   /   "+n+" of "+goal,480,132,21,white,590);
     for(int j=0;j<9;j++){
      int id=j,x=295+j%3*128,y=155+j/3*88;
      btn("",x,y,116,78,0xff19364f,()->send("shot"+id));
      if(j==s.gauge){
       g.save();g.translate(x+58,y+38);g.rotate(t*120);dot(0,0,27,gold);
       dot(-12,-8,8,0xff995424);dot(8,10,6,0xffb66623);dot(9,-13,4,ink);g.restore();
      }
     }break;
    case 10:
     text("Turn the elbows to connect IN to OUT",480,144,21,white,590);
     // Down, right, up, right through four elbows.
     for(int j=0;j<4;j++){
      int id=j,x=360+j%2*118,y=177+j/2*117,d=(n>>(j*2))&3;
      btn("",x,y,110,108,0xff264866,()->send("pipe"+id));
      g.save();g.translate(x+55,y+54);g.rotate(90*d);
      int c=d==PIPES[j]?mint:gold;
      line(0,0,0,-55,16,c);line(0,0,56,0,16,c);dot(0,0,12,c);dot(0,0,5,ink);g.restore();
     }
     text("IN",316,230,20,mint,80);text("OUT",635,230,20,mint,80);break;
    case 11:
     actor(480,339,s.people[s.id].color,158,false,false,false,false);
     for(int j=-1;j<=1;j+=2)rect(480+j*91,170,6,168,3,dim);
     rect(382,169+s.gauge*1.69f,196,5,2,mint);
     text("Stay inside the scanner   /   "+s.gauge+"%",480,132,21,mint,560);
     btn("Save scan",348,357,264,55,mint,s.gauge==100?()->send("scan"):null);break;
    case 12:
     text("Move one tile at a time. Avoid the red lasers.",480,130,20,white,625);
     for(int j=0;j<16;j++){
      int id=j,x=301+j%4*91,y=154+j/4*66,index=-1;
      for(int m=0;m<LASER.length;m++)if(LASER[m]==j)index=m;
      btn(index==n?"YOU":j==15?"EXIT":"",x,y,83,57,index<0?0xff4a2034:index<=n?mint:0xff284664,()->send("maze"+"0123456789ABCDEF".charAt(id)));
      if(index<0){float h=y+28+14*(float)Math.sin(t*5+j);line(x+7,h,x+76,h,5,red);}
     }break;
    case 13:
     text("Install the chips in the order shown",480,132,20,white,590);
     face(480,196,94,n==0?red:mint,n==0);
     for(int j=0;j<s.code.length();j++){int x=480+(2*j-s.code.length()+1)*36;dot(x,270,24,colors[s.code.charAt(j)-48]);text(j<n?"OK":""+(s.code.charAt(j)-47),x,270,17,ink,40);}
     for(int j=0;j<4;j++){int id=j;btn("Chip "+(j+1),200+j*142,333,132,62,colors[j],()->send("chip"+id));}break;
    case 14:
     text("Stop in the green zone three times   /   "+n+" of 3",480,142,21,white,580);
     int width=new int[]{12,8,17}[s.opts[6]];
     rect(230,211,500,72,18,0xff2a4058);rect(230,211,5*s.gauge,72,18,gold);
     rect(530-5*width,211,10*width,72,6,0xbb3adea6);rect(225+5*s.gauge,197,10,100,5,white);
     btn("Cut fuel",330,332,300,65,gold,()->send("fuel"));break;
    case 15:
     text("Ask another crewmate to tap Assist in Security.",480,149,21,white,610);
     line(320,240,640,240,6,dim);dot(320+(t*125)%320,240,10,mint);
     face(320,240,88,mint,false);face(640,240,88,s.partner>0?mint:gold,s.partner==0);
     text("Generator",320,300,20,white,200);text("Security",640,300,20,white,200);
     btn(s.partner>0?"Link now  "+s.partner+"s":"Waiting for partner",316,345,328,59,mint,s.partner>0?()->send("link"):null);break;
   }
  }
  void extraPuzzle(State s){
   if(s.station==5){
    text("Leave exactly "+s.code+" L in tank B",480,128,21,mint,620);
    for(int j=0;j<2;j++){
     int x=320+j*320,n=j==0?s.bits/8:s.bits%8,cap=j==0?4:7;
     rect(x-130,161,260,52,10,0xff213d54);
     float prev=j==0?fromBits/8:fromBits%8;
     float fill=252f*(prev+(n-prev)*tween())/cap;
     rect(x-126,165,fill,44,7,0xff167b93);
     for(int m=0;m<9;m++)if(m*27+13<fill)dot(x-117+m*27,204-(t*31+17*m)%34,2+m%3,0x809afaff);
     text((j==0?"A":"B")+"   "+n+" / "+cap+" L",x,194,22,white,240);
     for(int row=0;row<3;row++){
      final int id=2*row+j;
      btn(row==0?"Fill":row==1?(j==0?"Pour into B":"Pour into A"):"Drain",x-130,225+row*65,260,55,row==2?gold:mint,()->send("water"+id));
     }
    }
   }else if(s.station==6){
    text("Point north. Each turn also moves the ring to its right.",480,134,20,dim,630);
    for(int j=0;j<3;j++){
     final int id=j;int x=280+j*200,d=(s.bits>>(2*j))&3,c=d==0?mint:gold;
     dot(x,244,71,0xff16334a);ring(x,244,67,c);
     for(int t=0;t<12;t++)dot(x+58*Math.sin(t*Math.PI/6),244-58*Math.cos(t*Math.PI/6),t==0?6:2,t==0?mint:dim);
     int old=(fromBits>>(2*j))&3;float angle=(old+((d-old+4)%4)*tween())*1.5707963f;
     dot(x+60*Math.sin(t+j),244-60*Math.cos(t+j),4,white);
     line(x,244,x+(float)Math.sin(angle)*46,244-(float)Math.cos(angle)*46,7,c);dot(x,244,9,white);
     btn("Turn  +90",x-85,342,170,62,c,()->send("ring"+id));
    }
   }else if(s.station==7){
    text("Tap adjacent tiles. Visit 1, 2, 3 then EXIT. Avoid X.",480,128,19,dim,630);
    for(int j=0;j<16;j++){
     final char ch="0123456789ABCDEF".charAt(j);
     int step=s.code.indexOf(ch);boolean here=j==s.bits%16,hazard=j==5||j==7||j==13;
     String label=here?"":hazard?"X":j==15?"EXIT":step<0?"":step<s.bits/16?"OK":""+(step+1);
     btn(label,282+j%4*100,151+j/4*67,94,60,here?mint:hazard?red:step>=0||j==15?gold:0xff274462,()->send("fly"+ch));
    }
    float f=tween();int a=fromBits%16,b=s.bits%16;
    float x=329+100*(a%4+(b%4-a%4)*f),y=181+67*(a/4+(b/4-a/4)*f)+3*(float)Math.sin(t*7);
    face(x,y,45,white,false);
    for(int d:new int[]{-1,1}){float w=10*(float)Math.cos(t*28);line(x+d*25-w,y-11,x+d*25+w,y-11,4,white);}
   }else{
    text("Select three ingots to cast "+s.code+" kg",480,138,23,white,610);
    int weight=alloy(s.bits),goal=Integer.parseInt(s.code);
    rect(261,201,438,9,4,0xff24364e);rect(261,201,438f*Math.min(weight,goal)/goal,9,4,weight>goal?red:mint);
    text(Integer.bitCount(s.bits)+" / 3 selected     "+alloy(s.bits)+" kg",480,184,21,mint,600);
    for(int j=0;j<6;j++){
     final int id=j;boolean on=(s.bits&(1<<j))!=0;
     btn((on?"* ":"")+WEIGHTS[j]+" kg",188+j%3*199,220+j/3*97,185,83,on?gold:0xff264760,()->send("ore"+id));
    }
   }
  }
  int fromBits;
  float tween(){return easeInOut(t-changed,0,.17f);}
  void echoPuzzle(State s){
   boolean watch=s.bits>=9;
   text(watch?"Watch the five flashes":"Your turn! Repeat the pattern",480,132,21,watch?gold:mint,570);
   for(int n=0;n<5;n++)dot(416+n*32,163,8,!watch&&n<s.bits?mint:0xff3e5570);
   for(int n=0;n<4;n++){
    int id=n,x=241+n*122,c=colors[n];boolean lit=s.bits==10+n;
    if(lit){dot(x+55,254,65,0x448affff);ring(x+55,254,60,white);}
    btn("",x,201,110,105,c,()->{if(!watch)send("echo"+id);});
    if(lit)rect(x+1,202,108,102,36,white);
    face(x+55,239+(lit?-8:2),lit?62:44,c,false);
    text(""+(n+1),x+55,282,22,ink,80);
   }
   btn("Replay",365,343,230,59,0xff314767,watch?null:()->send("replay"));
  }
  int grip=-1,lastCell=-1;float dragX,dragY;
  void choice(int v,String label,float x,float y,float w,int col){btn(label,x-w/2,y-31,w,62,col,()->send("op"+v));}
  void planet(int i,float x,float y,boolean shade){
   int c=shade?0xff172238:colors[i];dot(x,y,19+i*4,c);
   if(i==1||i==3)for(int j=0;j<48;j++)dot(x+(32+i*4)*Math.cos(j*.132),y+10*Math.sin(j*.132),2,shade?ink:gold);
   if(i>1)dot(x+30,y-26,7,c);
  }
  int opId=-1,signal,frameAge,oldA,oldB,oldN,dial=-1,starStep;
  float opened,flash=-10,frameAt,blendAt,sourceA,sourceB,visualA,visualB,traceX,traceY;
  void animateJob(State s){
   Op u=s.op;
   if(stick>=0){stick=-1;session.x=session.y=0;}
   if(opId!=u.id){
    opId=u.id;opened=t;signal=u.feedback;flash=t-2;frameAge=u.age;frameAt=t;
    visualA=sourceA=oldA=u.a;visualB=sourceB=oldB=u.b;oldN=u.n;blendAt=t-1;grip=dial=-1;
   }
   if(frameAge!=u.age){frameAge=u.age;frameAt=t;}
   if(oldA!=u.a||oldB!=u.b||oldN!=u.n){
    sourceA=visualA;sourceB=visualB;blendAt=t;
    if(u.id==18)sourceA=u.a+((visualA-u.a+18)%12)-6;
    oldA=u.a;oldB=u.b;oldN=u.n;
   }
   float f=Math.min(1,Math.max(0,(t-blendAt)/(u.id==27||u.id==18||u.id==34?.16f:.055f)));
   visualA=sourceA+(u.a-sourceA)*f;visualB=sourceB+(u.b-sourceB)*f;
   if(signal!=u.feedback){signal=u.feedback;flash=t;if(signal>0)sound(5);}
   float enter=easeInOut(t-opened,0,.17f),age=t-flash;
   float wobble=signal<0&&age<.25f?6*(1-age*4)*(float)Math.sin(age*82):0;
   g.save();g.translate(480+wobble,270+12*(1-enter));g.scale(.96f+.04f*enter,.96f+.04f*enter);g.translate(-480,-270);
   opUI(s);
   if(age<.72f&&age>=0){
    String tip=signal>0?"Good":u.id==21?"Outside green":u.id==24?"Land slower":u.id==27?"Overflow":u.id==34?"Check route":u.id==35?"Pulled in":"Try again";
    text(tip,480,467,19,signal>0?mint:red,218);
   }
   g.restore();
  }
  void opUI(State s){
   Op u=s.op;int d=u.id,n=u.n,navy=0xff254464;
   int next=u.seq.length()>n?u.seq.charAt(n)-48:0;
   String help=new String[]{"Fire as the cannon lines up with the meteor","Pair A with T and C with G before mutation","Drag the dish around the dial to the gold beacon","Grab the crate, then drop it into the bay","Match the planet silhouette","Hold to charge. Release inside the green band","Catch the alien before it jumps","Swipe across all ice panels","Tap jets to slow down. Land on green at speed 9 or less","Watch the pulses, then repeat them","Cut the wire AFTER the marked one. After 4 comes 1","Pour exactly "+u.goal+" ml. Overflow resets the tank","Tighten screws in order, three turns each","Water the sprout. Avoid poisonous mushrooms","Drag the moving parcel to its numbered dock","Zap the red virus. Spare healthy cells","Swipe through the numbered stars in order, or tap each one","Swipe over flames before they spread","Follow the route with six moves, then press Run","Tap thrust to resist gravity until rescue","Have your partner read the repair sequence","Turn both keys within 1.5 seconds","Meet here and carry the crate together to the Hub","Have your partner scan, then choose the tool","Get the password from the other terminal"}[d-16];
   rect(111,34,738,478,30,0xff407c97);rect(114,37,732,472,28,ink);
   text(OPS[d-16],480,75,31,white,635);text(help,480,116,19,dim,692);
   rect(158,144,644,283,23,0xff10243c);
   for(int j=0;j<58;j++)dot(170+(j*127+t*(3+j%7))%618,156+j*59%256,1.4f+.65f*(float)Math.sin(t*3+j),0x886faad2);
   for(int side:new int[]{-1,1})for(int j=0;j<4;j++)rect(476+side*(258+15*j),68,8,14,4,j==((int)(t*4)%4)?mint:0xff305671);
   if(d!=18&&d!=24&&d!=33){
    float frac=d==23?Integer.bitCount(u.a)/12f:d==27?visualA/u.goal:d==34?visualB/6:d==35?u.age/(20f*u.goal):n/(float)u.goal;
    rect(188,133,584,5,2,navy);rect(188,133,584*Math.min(1,frac),5,2,mint);
   }
   btn("Back to ship",148,442,181,48,navy,()->send("cancel"));
   text(d==27?u.a+" ml":d==23?Integer.bitCount(u.a)+" / 12":d==35?Math.min(100,u.age*5/u.goal)+"%":d==34?u.b+" / 6":d==18?(100-Math.min(u.a,12-u.a)*16)+"%":d==33?Integer.bitCount(u.a)+" fires":d==24?"Speed  "+u.c:d==28||d==16||d==17||d==19||d==20||d==21||d==22||d==25||d==26||d==29||d==30||d==31||d==32||d>=36?n+" / "+u.goal:"",717,464,20,mint,170);
   if(d==16||d==19){
    float phase=(u.age+Math.min(1,Math.max(0,t-frameAt)*20))*2;
    float x=230+5*Math.abs(phase%200-100),h=230+5*target(u);
    boolean aligned=Math.abs(x-h)<=55;
    rect(h-55,153,110,177,14,aligned?0x3859ffcd:0x1926769f);
    if(d==16){
     for(int j=0;j<9;j++){float q=(t*2+j/9f)%1;dot(h-23*q,209-47*q,13*(1-q),j%2==0?gold:red);}
     g.save();g.rotate(t*64,h,208);dot(h,208,25,gold);dot(h-8,202,7,0xffbf6542);dot(h+11,216,5,0xffaa5232);g.restore();
     if(t-tapTime<.16f&&tapY>340)line(480,324,x,210,10,white);
     dot(480,324,31,navy);line(480,324,x,210,3,mint);line(480,324,480+(x-480)*.32f,288,15,mint);ring(x,210,31,aligned?mint:white);
    }else{
     line(210,175,750,175,6,dim);line(x,175,x,246,6,gold);dot(x,246,14,gold);
     rect(h-43,303,86,19,5,mint);float crate=u.b==0?h:x,cy=255-visualB*14;rect(crate-24,cy,48,46,7,0xffea9456);
     line(crate-19,cy+5,crate+19,cy+41,5,gold);line(crate+19,cy+5,crate-19,cy+41,5,gold);
    }
    choice(0,d==16?"Fire":u.b==0?"Grab":"Drop",480,377,180,aligned?mint:gold);return;
   }
   if(d==18){
    for(int j=0;j<12;j++){double angle=j*Math.PI/6;dot(480+77*Math.sin(angle),250-77*Math.cos(angle),5,dim);}
    ring(480,250,77,dim);ring(480,173,16+5*(float)Math.sin(5*t),gold);dot(480,173,10,gold);g.save();g.rotate(visualA*30,480,250);line(480,250,480,177,5,mint);oval(480,249,40,14,mint);dot(480,222,8,white);g.restore();
    choice(0,"Left",358,370,175,navy);choice(1,"Right",602,370,175,navy);return;
   }
   if(d==21){
    rect(235,218,495,59,11,ink);rect(235+32*9,218,16*9,59,6,0xff267755);rect(235,236,visualA*9,22,6,u.a>48?red:u.a>=32?mint:gold);
    for(int j=1;j<11;j++)line(235+j*45,225,235+j*45,265,2,ink);
    text(u.a>48?"Overheating":u.a>=32?"Release now":"Charge",480,182,21,u.a>48?red:mint,350);
    rect(320,321,320,73,32,mint);text(u.b==1?"Release in green":"Hold to charge",480,357,23,ink,295);return;
   }
   if(d==24||d==35){
    if(d==24){rect(404,312,152,9,4,mint);for(int i=0;i<19;i++)oval(185+i*33,325,19,5+i%5,0xff405574);
     float x=230+visualA*5,y=177+visualB*1.18f;
     for(int side:new int[]{-1,1}){rect(x+side*26-5,y-3,10,21,4,dim);if(u.c<4)oval(x+side*26,y+21,4,10+5*(float)Math.sin(t*44),gold);}
     face(x,y,41,u.c>9?red:mint,false);
     choice(0,"Left jet",332,375,186,navy);choice(1,"Right jet",628,375,186,navy);}
    else{for(int j=5;j>0;j--)ring(282,260,38+j*8,0xff653f91);dot(282,260,54,0xff010311);for(int j=0;j<45;j++){double a=t*3+j*.32,r=55+j%15*3;dot(282+r*Math.cos(a),260+r*.7*Math.sin(a),2+j%3,j%2==0?gold:0xffbd90ff);}
     face(312+visualA*4,260+6*(float)Math.sin(t*4),52,mint,false);choice(0,"Thrust",480,372,190,gold);}return;
   }
   if(d==27){rect(230,221,500,47,10,ink);rect(230,221,500*visualA/u.goal,47,9,mint);
    for(int j=1;j<u.goal;j++)line(230+500*j/u.goal,222,230+500*j/u.goal,235,2,dim);
    for(int j=0;j<16;j++)if(j*31+12<500*visualA/u.goal)dot(238+j*31,262-(t*39+j*17)%35,3,white);text(u.a+" / "+u.goal+" ml",480,188,23,white,300);
    choice(0,"+3 ml",295,356,150,navy);choice(1,"+5 ml",480,356,150,navy);choice(2,"Drain",665,356,150,navy);return;}
   if(d==34){
    int x=369,y=175;float rx=x,ry=y;boolean valid=true;
    for(int j=0;j<6;j++){int a=x,b=y;if(u.seq.charAt(j)=='0')x+=74;else y+=46;if(j<u.b&&((u.a>>(u.b-j-1))&1)!=u.seq.charAt(j)-48)valid=false;
     line(a,b,x,y,5,j<u.b?(valid?mint:red):dim);dot(x,y,8,j==5?gold:white);
     if(valid&&j<u.b){float progress=Math.min(1,Math.max(0,visualB-j));rx=a+(x-a)*progress;ry=b+(y-b)*progress;}}
    face(rx,ry,39,valid?mint:red,false);String path="";for(int j=u.b-1;j>=0;j--)path+=((u.a>>j)&1)==0?"R  ":"D  ";text(path,708,243,19,gold,150);
    choice(0,"Right",261,374,134,navy);choice(1,"Down",407,374,134,navy);choice(3,"Undo",553,374,134,navy);btn("Run",632,343,134,62,mint,u.b==6?()->send("op2"):null);return;
   }
   if(d==22||d==23||d==29||d==31||d==32||d==33){
    int cols=d==23?4:3;
    if(d==32){
     text(digits(u.seq),480,166,21,gold,420);
     for(int j=1;j<n;j++){int l=u.seq.charAt(j-1)-48,r=u.seq.charAt(j)-48;
      line(352+l%3*128,213+l/3*76,352+r%3*128,213+r/3*76,6,mint);}
    }
    for(int j=0;j<cols*3;j++){
     int x=480+(2*(j%cols)-cols+1)*64,y=213+j/cols*76,v=j;
     boolean hot=d==33||d==23?(u.a&(1<<j))!=0:j==tile(u);
     rect(x-58,y-32,116,64,13,d==23&&!hot?0xff79cde8:navy);
     if(d==22&&hot){oval(x,y,30,26,mint);face(x,y,44,mint,true);}
     if(d==23)text(hot?"OK":"*",x,y,31,white,88);
     if(d==29){line(x,y+16,x,y-7,6,white);
      if(hot){oval(x-10,y-10,12,7,mint);oval(x+10,y-5,12,7,mint);dot(x,y-18,6,gold);}
      else{oval(x,y-9,23,12,red);dot(x-8,y-10,4,white);dot(x+9,y-7,3,white);}}
     if(d==31){dot(x,y,19,hot?red:mint);text(hot?"X":"+ ",x,y,22,ink,48);}
     if(d==32){dot(x,y,23,u.seq.substring(0,n).contains(""+j)?mint:gold);text(""+(j+1),x,y,20,ink,44);}
     if(d==33&&hot){float flick=4*(float)Math.sin(t*17+j);oval(x+flick,y,18,23+flick,red);oval(x,y+7,10,14-flick,gold);dot(x+flick,y-24,3,gold);}
     if(d==23&&!hot){line(x-36,y+22,x-3,y-7,3,white);line(x-3,y-7,x+24,y-24,2,white);line(x-3,y-7,x+25,y+19,3,white);}
     if(d==32&&j==next)ring(x,y,27+3*(float)Math.sin(t*6),mint);
     if(d!=23&&d!=33){boxes.add(new RectF(x-58,y-32,x+58,y+32));actions.add(()->send("op"+v));}
    }
    if(grip>=0&&d==32&&starStep>0&&starStep<=u.seq.length()){
     int k=u.seq.charAt(starStep-1)-48;line(352+k%3*128,213+k/3*76,dragX,dragY,4,mint);
    }
    if(grip>=0&&(d==23||d==33)){
     ring(dragX,dragY,25,white);
     for(int i=0;i<7;i++)dot(dragX+Math.sin(t*8+i)*15,dragY-(t*120+i*8)%48,3,mint);
    }return;
   }
   if(d>=36){
    text(s.practice?"Practice  /  robot helper":"Help requested  /  "+LAB[d==38?jobRoom(s.station):jobRoom(s.station)==2?1:2],480,193,21,mint,600);
    if(d==37){choice(0,u.b==2?"Key active":"Turn key",480,303,189,gold);return;}
    if(d==38){rect(438,240,84,68,8,0xffbe814d);rect(449,240,9,68,2,gold);rect(502,240,9,68,2,gold);face(480,275,43,gold,false);text("Stay close on the way back",480,366,22,white,475);return;}
    String[] tools={"Clamp","Laser","Patch","Probe"};
    text(u.b==0?"Awaiting partner":d==39?"Use "+tools[u.seq.charAt(s.practice?n:0)-48]:s.practice?digits(u.seq):"Enter the sequence",480,260,25,gold,540);
    for(int i=0;i<4;i++)choice(i,d==39?tools[i]:""+(i+1),267+i*142,360,127,navy);return;
   }
   if(d==30){
    float x=grip>=0?dragX:230+wave(u.age)*5,y=grip>=0?dragY:222;
    for(int i=0;i<4;i++){rect(210+i*140,320,120,78,12,navy);text(""+(i+1),270+i*140,359,26,white,90);}
    rect(x-35,y-35,70,70,11,gold);text(""+(next+1),x,y,27,ink,60);return;
   }
   if(d==17)for(int k=0;k<14;k++){float a=173+k*9,b=24*(float)Math.sin(t*3+k*.6);for(int side:new int[]{-1,1}){float x=480+side*197;line(x-b,a,x+b,a,2,dim);dot(x-b,a,5,mint);dot(x+b,a,5,gold);}}
   if(d==17)text("DNA   /   "+"ACGT".charAt(next),480,226,36,mint,390);
   if(d==20){dot(480,230,65,dim);planet(next,480,230,true);}
   if(d==25){text(u.age<u.goal*14?"Watch":"Repeat",480,210,27,white,390);btn("Replay",622,177,140,54,navy,()->send("op4"));
    for(int j=0;j<u.goal;j++)dot(480+(j-(u.goal-1)/2f)*46,269,11,j<n?mint:navy);}
   if(d==26)text("Marked   /   "+(next+1),480,221,31,red,400);
   if(d==28)text("Screw "+(n+1)+"   /   "+u.b+" turns",480,213,25,white,470);
   for(int j=0;j<4;j++){
    int x=267+j*142;
    boolean lit=d==25&&u.age/14<u.goal&&u.age%14<10&&u.seq.charAt(u.age/14)-48==j;
    choice(j,d==17?""+"ACGT".charAt(j):d==20||d==28?"":""+(j+1),x,353,126,lit?gold:navy);
    if(d==20)planet(j,x,353,false);
    if(d==26)line(x,271,x,317,8,colors[j]);
    if(d==28){g.save();g.rotate(j==n?45*visualB:0,x,353);dot(x,353,24,j<n?mint:dim);line(x-17,353,x+17,353,6,ink);g.restore();}
   }
  }
  void puzzle(State s){
   if(lastPuzzle!=s.station){
    lastPuzzle=s.station;puzzleTime=t;oldBits=fromBits=s.bits;changed=t-1;lastPulse=-1;
   }
   if(s.bits!=oldBits){fromBits=oldBits;changed=t;oldBits=s.bits;}
   if(s.station==4&&s.bits!=lastPulse){if(s.bits>=10)sound(5);lastPulse=s.bits;}
   float enter=easeInOut(t-puzzleTime,0,.19f);
   g.save();g.translate(480,270);g.scale(.94f+.06f*enter,.88f+.12f*enter);g.translate(-480,-270);

   if(stick>=0){stick=-1;session.x=session.y=0;}
   if(!lastCode.equals(s.code)){typed="";lastCode=s.code;selected=-1;}
   rect(134,32,692,482,28,0xff467d8d);rect(136,34,688,478,26,ink);rect(412,35,136,4,2,mint);text(JOB[s.station],480,83,32,white,500);
   for(int side:new int[]{-1,1})for(int j=0;j<3;j++)dot(480+side*(260+j*16),83,3+1.6f*(float)Math.sin(t*5-j),j==0?gold:mint);
   if(s.station>=9)newJob(s);else if(s.station==4)echoPuzzle(s);else if(s.station>=5)extraPuzzle(s);else if(s.station==0){
    text("Each flips its neighbors too. Make all four green.",480,145,20,dim,560);
    for(int j=0;j<4;j++){int i=j,x=230+i*130;boolean on=(s.bits&(1<<i))!=0;
     btn("",x,192,110,182,0xff233d57,()->send("b"+i));float sy=on?204:295,old=(fromBits&(1<<i))!=0?204:295;
     sy=old+(sy-old)*tween();rect(x+12,sy,86,65,16,on?mint:red);
     rect(x+25,sy+5,60,4,2,0x88ffffff);
     text(on?"ON":"OFF",x+55,sy+33,19,ink,80);
    }
   }else if(s.station==2){
    int n=s.code.charAt(1)-48;
    text("Lock "+(n+1)+" of 3   /   A miss costs one lock",480,141,20,dim,590);
    for(int j=0;j<3;j++)rect(369+77*j,172,68,7,3,j<n?mint:0xff304d61);
    rect(206,214,548,55,12,0xff344e69);
    rect(206+(GOAL[n]-WIDTH[n])*5.48f,214,WIDTH[n]*10.96f,55,7,mint);
    for(int j=1;j<20;j++)line(206+j*27.4f,215,206+j*27.4f,j%5==0?239:225,2,ink);
    dot(206+s.bits*5.48f,242,21,0x5599ffff);
    rect(199+s.bits*5.48f,195,14,94,5,ink);rect(202+s.bits*5.48f,199,8,86,4,white);
    btn("LOCK",323,317,314,72,gold,()->send("stop"));
   }else if(s.station==3){
    boolean hide=s.code.equals("hidden");
    text(hide?"ENTER FROM MEMORY":"MEMORIZE",279,178,17,dim,210);
    text(hide?typed+"_____".substring(typed.length()):s.code,279,234,42,gold,217);
    if(!hide)rect(184,280,s.bits*7.6f,6,3,s.bits<8?red:mint);
    else btn("Clear",200,302,160,58,0xff20485b,()->typed="");
    for(int j=0;j<10;j++){String n=""+((j+1)%10);
     btn(n,426+(j==9?1:j%3)*112,127+(j/3)*71,102,61,0xff20516b,!hide?null:()->{typed+=n;if(typed.length()==5){send("ok"+typed);typed="";}});
    }
   }else{
    String order=s.code.substring(3).replace('0','A').replace('1','B').replace('2','C');
    text("Match left to right in order:  "+order+"   /   Wrong pair resets",480,136,18,dim,624);
    for(int j=0;j<3;j++){int i=j,k=s.code.charAt(i)-48,y=180+i*82;
     if((s.bits&(1<<i))!=0){
      int ty=209+82*s.code.indexOf(""+i);line(314,y+29,646,ty,9,colors[i]);
      float e=(t*1.4f+i*.3f)%1;dot(314+332*e,y+29+(ty-y-29)*e,6,white);
     }
     btn("ABC".substring(i,i+1),212,y,102,60,colors[i],(s.bits&(1<<i))!=0?null:()->selected=i);
     if(selected==i)ring(263,y+30,37,white);
     btn("ABC".substring(k,k+1),646,y,102,60,colors[k],(s.bits&(1<<k))!=0?null:()->{if(selected>=0)send("w"+selected+i);selected=-1;});
    }
   }
   btn("Back",371,431,218,57,0xff29475b,()->send("cancel"));g.restore();
  }
  boolean hunting,reacting;
  final String[] calls={"","Hey!","Sus!","Follow!","Help!"};
  void suitPart(Player q,boolean upper,boolean diagonal){
   g.save();
   float l=diagonal?-31:-43,r=diagonal?-68:-43;
   polygon(-55,l,55,r,55,upper?-125:15,-55,upper?-125:15);
   actor(0,0,q.color,100,false,false,false,false);
   g.restore();
  }
  float easeInOut(float v,float a,float b){
   float f=Math.max(0,Math.min(1,(v-a)/(b-a)));return f*f*(3-2*f);
  }
  boolean posing,stunned;
  float brace,lean,foot,headTilt;
  void stage(float u,int accent,float hit){
   rect(0,0,960,540,0,0xff070f24);
   for(int j=0;j<94;j++){
    float x=(j*353+u*34)%960,y=(j*73)%336;
    dot(x,y,j%5==0?2:1,0xffacc3ed);
    if(j%11==0)line(x-5,y,x+5,y,1,white);
   }
   float px=495-54*u;
   for(int j=8;j>0;j--)dot(px,678,565+j*7,0x132db9ff);
   dot(px,678,567,0xffb3faff);dot(px,682,566,0xff4dbdeb);
   dot(px+8,697,568,0xff205e9a);dot(px+56,750,584,0xff152952);
   for(int i=0;i<24;i++){
    float x=(i*149+u*39)%950;
    float y=160+(x-px)*(x-px)/1100+(i%6)*26;
    oval(x,y,20+i%5*13,4+i%4,0x305ad9ff);
   }
   for(int d:new int[]{-1,1}){
    g.save();g.translate(480,0);g.scale(d,1);
    for(int j=0;j<2;j++){
     float x=215+j*198;
     line(x+63,0,x,345,48,ink);line(x+63,0,x,345,34,0xff34435d);
     line(x+54,0,x-9,345,5,0xff748da9);
     line(x+50,70,x+37,145,6,accent);
    }
    g.restore();
   }
   rect(0,0,960,44,0,ink);rect(0,42,960,5,0,0xff445572);
   rect(0,324,960,58,0,ink);rect(0,327,960,9,0,0xff547397);
   for(int j=0;j<8;j++){
    rect(j*120+4,343,111,29,4,0xff2a3851);
    rect(j*120+15,351,90,6,3,accent);rect(j*120+17,352,86,2,1,white);
    rect(j*120+27,13,66,5,2,0xff89cbea);
   }
   rect(0,382,960,158,0,0xff26344f);
   for(int j=-8;j<=8;j++)line(480+j*75,382,480+j*136,540,3,0xff121c30);
   for(int h:new int[]{389,421,484}){line(0,h,960,h,4,ink);line(0,h+3,960,h+3,1,0xff50688c);}
   for(int j=0;j<12;j++)rect(j*88,496,69,5,2,accent);
   if(hit>0){
    for(int i=0;i<38;i++){
     double a=i*2.39996;float r=122+i%5*34;
     float dx=(float)Math.cos(a),dy=(float)Math.sin(a);
     line(603+dx*r,263+dy*r,603+dx*650,263+dy*650,2+i%4,((int)(155*hit)<<24)|0xfafaff);
    }
    rect(0,0,960,540,0,((int)(52*hit)<<24)|0xffdece);
   }
  }
  Player scene;
  float sceneStart;
  boolean hitPlayed;
  int priorVent,priorTasks,priorCrisis;
  void cues(State s){
   if(previous!=s.phase&&s.phase==VOTE)sound(7);
   if(previous==DIVE&&s.phase==DIVE){
    if(s.vent>priorVent)sound(4);
    if(s.crisis!=3&&(priorTasks&~s.tasks)!=0)sound(6);
   }
   if(s.crisis!=priorCrisis&&(s.crisis==1||s.crisis==2))sound(7);priorCrisis=s.crisis;
   priorTasks=s.tasks;priorVent=s.vent;
  }
  void knockout(Player q){
   float f=easeInOut((float)q.death,.45f,1);
   g.save();g.translate((float)q.wx,(float)q.wy);
   oval(0,3,49,11,0x88000820);oval(4,5,43*f,10*f,0xff831832);
   g.rotate(86*f);actor(0,43*f,q.color,100-15*f,false,false,false,false);g.restore();
  }
  void arm(int col,float x,float y,float bend){
   float ex=x*.45f,ey=(y-40)*.5f+bend;
   for(int k=0;k<2;k++){
    int c=k==0?ink:colors[col];float w=k==0?15:9;
    line(0,-40,ex,ey,w,c);line(ex,ey,x,y,w,c);dot(ex,ey,w/2,c);
   }
   dot(x,y,10,ink);dot(x,y,7,colors[col]);dot(x-2,y-3,2,white);
  }
  void bite(float x,float y,float open,int col){
   oval(x,y,37,open+11,ink);
   for(int d:new int[]{-1,1}){
    oval(x,y+d*(open+7),37,12,ink);oval(x,y+d*(open+7),34,9,colors[col]);
    for(int j=-3;j<=3;j++){
     float a=x+j*9,b=y+d*(open+3);
     for(int k=0;k<8;k++)line(a-3+k*.4f,b-d*k,a+3-k*.4f,b-d*k,1.4f,white);
    }
   }
  }
  void turningHelmet(int col,float turn,float settle){
   g.save();g.translate(0,-66);g.rotate(-11*turn+7*settle);g.scale(.29412f,.29412f);
   helmet(col,turn,settle);g.restore();
  }
  void cinematic(Player v,float u){
   int mode=v.effect,col=v.attacker;
   // Hold the contact pose briefly before releasing the fall.
   u=u<.41f?u:u<.462f?.41f:.41f+(u-.462f)*(.59f/.538f);
   float wind=easeInOut(u,.04f,.28f),strike=easeInOut(u,.27f,.42f);
   float fall=easeInOut(u,.49f,.87f),recover=easeInOut(u,.57f,.93f);
   float kick=easeInOut(u,.41f,.49f)*(1-easeInOut(u,.49f,.68f));
   float grab=easeInOut(u,.09f,.295f),turn=easeInOut(u,.333f,.409f),release=easeInOut(u,.48f,.68f);
   float hold=grab*(1-release);
   if(mode==1){strike=grab;fall=easeInOut(u,.55f,.86f);recover=easeInOut(u,.48f,.77f);}
   float pulse=(float)Math.sin(fall*Math.PI),shake=kick*5;
   float open=easeInOut(u,0,.1f)*(1-easeInOut(u,.89f,1));
   if(open<=0)return;
   g.save();polygon(0,270-270*open,960,270-270*open,960,270+270*open,0,270+270*open);
   float hit=easeInOut(u,.384f,.42f)*(1-easeInOut(u,.46f,.59f));
   int accent=mode==0?0xffffb243:mode==1?0xffff556d:mode==2?mint:0xffdd74ff;
   stage(u,accent,hit);
   g.translate(480-47*strike+41*recover+shake*(float)Math.sin(109*u),417+shake*(float)Math.cos(91*u));
   float scale=2.52f+.32f*strike+.19f*hit-.26f*recover;g.scale(scale,scale);
   float x=-78-10*wind+(mode==0?15:mode==1?94:mode==2?74:70)*strike-(mode==0?14:33)*recover-8*kick;
   if(mode==1)x=-76+69*grab-7*turn-34*recover;
   float y=-9*(float)Math.sin(strike*Math.PI);
   oval(x,2,34,6,0x99050919);oval(69,2,41,6,0x99050919);
   if(fall>0)oval(80,3,42*fall,6*fall,0xff9d1b3b);
   g.save();g.translate(x,y);
   brace=.82f*wind-.48f*strike+.34f*kick-.34f*recover;
   lean=-12*wind+24*strike-12*recover-14*kick;
   foot=(float)Math.sin(strike*Math.PI)-(float)Math.sin(recover*Math.PI);
   headTilt=-lean*.55f+5*kick;
   if(mode==1)arm(col,14+hold*(79-34*turn),-28-57*hold,5);
   else arm(col,-18-21*strike+19*recover,-25-17*wind+12*recover,7);
   posing=true;actor(0,0,col,100,false,false,false,false);posing=false;brace=foot=0;
   g.restore();
   stunned=u>=.41f;
   float bounce=(float)Math.sin(Math.PI*easeInOut(u,.835f,.96f));
   float vx=67+fall*10+pulse*(mode==0?22:6)+7*kick;
   g.save();g.translate(vx,-pulse*(mode==0?25:8)-bounce*5);g.rotate(86*fall+kick*10-6*bounce);g.translate(0,40*fall);g.scale(-1,1);
   if(mode==0)actor(0,0,v.color,100,false,false,false,false);
   else{
    suitPart(v,false,mode==2);
    if(mode==1)turningHelmet(v.color,turn,release);
    if(mode==2){g.save();g.translate(-22*fall,-pulse*19);g.rotate(27*fall,0,-62);suitPart(v,true,true);g.restore();}
    if(mode==3&&u<.43f)suitPart(v,true,false);
   }
   g.restore();stunned=false;
   g.save();g.translate(x,y);
   if(mode==0){
    float aim=wind-recover,hand=24+aim*16-kick*11;
    g.save();g.translate(hand,-42-aim*13);g.rotate(45*(1-aim)-kick*19);
    rect(-5,-8,42,13,3,ink);rect(-3,-6,33,6,2,dim);rect(25,-5,14,7,1,ink);rect(3,-9,7,2,1,gold);
    rect(-2,1,10,14,2,ink);
    if(u>.39f&&u<.48f){
     line(38,-2,112,-2,3,gold);line(38,-2,112,-2,1,white);
     for(int n=0;n<9;n++){g.rotate(40,39,-2);line(39,-2,55+n%3*6,-2,4,gold);}dot(39,-2,9,white);
    }
    g.restore();
    if(u>.41f&&u<.84f){
     float e=(u-.41f)/.43f;
     g.save();g.translate(53-89*e,-63-65*e+121*e*e);g.rotate(e*680);
     rect(-5,-3,11,6,1,ink);rect(-4,-2,9,4,1,gold);g.restore();
    }
    arm(col,hand,-36-aim*13,10);
   }else if(mode==1){
    float hx=17+hold*(32+30*turn),hy=-33-18*hold-3*turn*hold;
    arm(col,hx,hy,12-7*turn*hold);
    if(hold>.4f){
     for(int j=0;j<3;j++)rect(hx-4+j*4,hy-11,3,7,1.4f,colors[col]);
    }
    if(u>.33f&&u<.55f){
     float sweep=easeInOut(u,.33f,.55f);
     for(int j=0;j<22;j++){
      double a=-2.7+sweep*4.1-j*.078;
      dot(67-x+47*Math.cos(a),-64+28*Math.sin(a),2.4f-j*.102f,0xb0dcfeff);
     }
    }
   }else if(mode==2){
    float a=-32-84*wind+161*strike+26*recover;
    float hx=20+17*strike,hy=-39-33*wind+29*strike;
    if(u>.3f&&u<.57f)for(int n=0;n<32;n++){
     double angle=Math.toRadians(a-n*3);
     dot(hx+85*Math.cos(angle),hy+85*Math.sin(angle),4-n*.11f,n<6?white:0x9a75fff9);
    }
    for(int n=7;n>0;n--){
     g.save();g.translate(hx,hy);g.rotate(a-n*6);
     if(u>.28f&&u<.51f)line(12,0,88,0,8,0x386deeff);g.restore();
    }
    g.save();g.translate(hx,hy);g.rotate(a);
    line(-16,0,90,0,7,ink);line(8,0,90,0,5,mint);line(8,-1,90,-1,2,white);line(7,-9,7,9,4,gold);g.restore();
    arm(col,hx,hy,15);
   }else{
    float reach=strike*(1-recover);
    arm(col,17+31*reach,-28-8*reach,8);
    line(9,-59,21+51*reach,-65,23,ink);
    for(int n=1;n<6;n++)dot(9+n*10*reach,-60-5*Math.sin(n*.5),11-n*.5f,n%2==0?colors[col]:0xff71234d);
    bite(21+51*reach,-65,3+27*wind*(1-easeInOut(u,.36f,.44f)),col);
   }
   g.restore();
   if(mode==1&&u>=.41f&&u<.59f){
    float f=(u-.41f)/.18f;
    for(int j=0;j<8;j++){
     float a=j*.7854f,dx=(float)Math.cos(a),dy=(float)Math.sin(a),r=34+f*24;
     line(67+dx*r,-64+dy*r,67+dx*(r+14*(1-f)),-64+dy*(r+14*(1-f)),3*(1-f),j%2==0?white:gold);
    }
   }else if(mode!=1&&u>.4f&&u<.82f){
    float f=(u-.4f)/.42f;
    for(int n=0;n<24;n++){
     double a=n*2.4;float r=(float)Math.sqrt(f)*(34+n%6*13);
     dot(63+Math.cos(a)*r,-60+Math.sin(a)*r+53*f*f,(1-f)*(2+n%4),n%4==0?0xffffcb6c:0xffe52047);
    }
   }
   g.restore();
  }
  void dive(State s,Session z){
   Player me=s.people[s.id];int k=s.crisis==3?-1:terminal(me,s.tasks),area=area(me.x,me.y);
   boolean report=false,hit=false;
   float dt=Math.max(0,Math.min(.1f,t-previousTime));previousTime=t;
   for(int j=0;j<8;j++){
    Player v=s.people[j];if(v==null){tracked[j]=false;continue;}
    float ease=!tracked[j]||Math.hypot(v.x-drawX[j],v.y-drawY[j])>112?1:1-(float)Math.exp(-dt*(j==s.id?27:20));
    drawX[j]+=(v.x-drawX[j])*ease;drawY[j]+=(v.y-drawY[j])*ease;tracked[j]=true;
   }
   g.save();g.translate(480-drawX[s.id],270-drawY[s.id]);ship(s);
   if(!console(me)||s.dark||s.crisis==3||s.crisis==1||s.crisis==2)camera=-1;
   if(camera>=0){g.restore();scanner(s);return;}
   for(int order=0;order<8;order++){
    int i=(s.id+order+1)%8;Player q=s.people[i];if(q==null)continue;
    if(q.wreck){
     knockout(q);
     if(dist(me,q.wx,q.wy)<94)report=true;
    }
    if(!q.alive&&i!=s.id)continue;
    float x=drawX[i],y=drawY[i];
    if(!q.alive&&s.hunt>=0){x+=86;y-=16;}
    if(s.shield&&i==(s.hunt<0?s.id:s.hunt)){
     dot(x,y-42,66,0x4043edff);ring(x,y-42,64+3*(float)Math.sin(t*5),mint);
    }
    if(Math.abs(x-lastX[i])>.5)left[i]=x<lastX[i];
    if(Math.hypot(x-lastX[i],y-lastY[i])>.55)stride[i]=t+.105f;
    lastX[i]=x;lastY[i]=y;
    if(i!=s.id&&q.alive&&dist(me,x,y)<92)hit=true;
    oval(x,y+5,27,9,0x88020d14);if(i==s.id)ring(x,y,25,mint);
    if(stride[i]>t)for(int u=1;u<=3;u++){
     float f=(t*3+u/3f)%1;
     dot(x+(left[i]?1:-1)*(12+f*32),y-f*14,6*(1-f),0x95b9f7ff);
    }
    boolean floatMode=q.alive&&(s.crisis==4||s.surge==4);
    if(floatMode){
     y-=14+8*(float)Math.sin(t*3+i);
     g.save();g.rotate(12*(float)Math.sin(t*2+i),x,y-40);
    }
    actor(x,y+9,q.color,100,!q.alive,!floatMode&&stride[i]>t,q.working,left[i]);
    if(floatMode)g.restore();
    outfit(q,x,y,stride[i]>t);
    if(q.reaction>0){
     float by=y-161+4*(float)Math.sin(t*8);
     dot(x,by+38,8,white);rect(x-53,by,106,39,18,white);
     text(calls[q.reaction],x,by+20,21,ink,98);
    }
    rect(x-59,y-110,118,22,6,0xcd031529);text(i==s.id?"YOU":q.name,x,y-99,15,colors[q.color],108);
   }
   g.restore();
   if(me.alive){
    p.setShader(new RadialGradient(480,270,s.dark?123:330,new int[]{0,0,s.dark?0xf9080e19:0x930c1030},new float[]{0,.57f,1},Shader.TileMode.CLAMP));
    g.drawRect(0,0,960,540,p);p.setShader(null);
   }
   rect(253,9,454,53,14,0xef06192a);text("TASKS",306,34,17,mint,80);rect(349,26,266,16,8,0xff29445a);
   if(s.done>0)rect(349,26,266f*s.done/Math.max(1,s.total),16,8,mint);
   text(s.done+"/"+s.total,661,34,17,white,65);
   if(s.crisis==3){rect(253,9,454,53,14,ink);text("COMMUNICATIONS OFFLINE",480,35,19,red,420);}
   if(s.opts[0]==3){
    text("Chaos in "+s.chaosIn+"s",120,68,17,gold,215);
    if(s.surge>0)text(ALERT[s.surge]+"  "+s.surgeLeft+"s",120,95,17,red,222);
   }
   text(area<0?"Corridor":LAB[area],123,32,20,white,224);
   String msg=s.remaining>0?(s.locked==0?"Lights out":LAB[s.locked]+" locked")+"  "+s.remaining+"s":s.notice;
   if(s.crisis!=0){
    msg=ALERT[s.crisis]+(s.crisis==6?"": " "+s.remaining+"s");
    for(int j=0;j<FIX[s.crisis].length;j++)if((s.repairs&(1<<j))==0)msg+=" / "+LAB[FIX[s.crisis][j]];
   }else if(s.saved)msg="Shield blocked an attack!";
   else if(!me.alive)msg=s.hunt>=0&&s.people[s.hunt]!=null?"Hunting  /  "+s.people[s.hunt].name:"Ghost  /  Invisible to everyone";
   else if(s.shield)msg="Ghost shield  /  One hit";
   if(s.pair>0)msg+="  /  Pair "+s.pair+"s";
   if(!msg.isEmpty()){rect(266,63,428,32,9,s.crisis>0?0xff76213c:ink);text(msg,480,79,17,gold,415);}
   if(s.crisis==1)text("Two crew must repair within 10s",480,111,16,white,400);
   if(s.crisis!=3){map(s,me);if(expanded)return;}else expanded=false;
   if(s.opts[0]==1)text("Hunter: "+s.publicRole+"   "+s.survive+"s",122,66,17,red,226);
   if(s.opts[0]==2&&me.alive&&!reacting)btn((s.torch?"Light on ":"Light off ")+s.battery+"%",15,230,164,55,gold,()->send("torch"));

   if(!s.mole&&s.crisis!=3&&dist(me,Room.X[2],Room.Y[2])<115)btn(s.partner>0?"Linked "+s.partner+"s":"Assist",421,459,161,61,gold,()->send("assist"));
   if(s.op.aid==-2){
    float cy=274+3*(float)Math.sin(t*5);
    rect(452,cy-21,56,42,6,ink);rect(455,cy-18,50,36,5,0xffd88245);
    for(int xx:new int[]{462,492})rect(xx,cy-18,6,36,2,gold);
    text("10",480,cy,14,ink,20);
   }
   if(!s.op.hint.isEmpty()){
    boolean here=s.op.aid>=0&&area==s.op.room;
    btn(s.op.hint+(here?"  /  Help":""),260,294,440,51,here?gold:0xff235371,()->{if(here)send("aid"+s.op.aid);});
   }
   int repair=fixAt(me,s.crisis);
   if(me.alive&&!s.mole&&repair>=0&&(s.repairs&(1<<repair))==0)btn(s.crisis==6?"Breakers":s.crisis==2?"Valves":"Repair",355,363,250,60,red,()->send("repair"));
   for(int i=0,j=0;i<TX.length;i++)if(s.crisis!=3&&(s.tasks&(1<<i))!=0){
    String title=LAB[jobRoom(i)]+" / "+(s.op.deck[i]>0?OPS[s.op.deck[i]-16]:JOB[i]);
    rect(788,175+j*19,168,18,5,0xdc061727);text(title,872,184+j*19,14,gold,163);j++;
   }
   dot(81,459,70,0xaa031425);ring(81,459,65,0xff5598a9);ring(81,459,52,0xff29475c);
   for(int j=0;j<8;j++){double angle=j*Math.PI/4;dot(81+59*Math.cos(angle),459+59*Math.sin(angle),2,dim);}
   float knobX=81+z.x*.385f,knobY=459+z.y*.385f;
   dot(knobX,knobY,25,0xff205569);ring(knobX,knobY,24,mint);dot(knobX,knobY,17,0xff85dfda);
   if(me.alive){
    btn(reacting?"Close":"React",18,302,125,55,0xff534297,()->reacting=!reacting);
    if(reacting)for(int j=1;j<=4;j++){
     final int id=j;
     btn(calls[j],18,302-61*j,125,54,j==2?red:j==3?gold:mint,()->{send("ping"+id);reacting=false;});
    }
   }
   if(!me.alive){
    if(s.hunt<0&&k>=0)actionPad("Use task",462,mint,()->send("sync"));
    btn(hunting?"Close":"Hunt",19,300,140,56,0xff534297,()->hunting=!hunting);
    if(s.hunt>=0){
     btn("Stop hunt",610,457,150,60,0xff264760,()->send("release"));
     btn(s.spent?"Used":s.shield?"Shielded":"Protect",770,457,170,60,mint,s.spent||s.shield?null:()->send("protect"));
    }
    if(hunting){
     rect(179,110,602,320,24,ink);
     text("Follow a living player",480,142,22,white,550);
     text(s.spent?"Protection used":"Protect once per round to block one attack",480,171,17,mint,560);
     for(int j=0,n=0;j<8;j++){
      final int id=j;Player v=s.people[j];if(v==null||!v.alive)continue;
      btn(v.name,199+284*(n%2),192+57*(n/2),275,50,s.hunt==id?gold:0xff264760,()->{send("hunt"+id);hunting=false;stick=-1;z.x=z.y=0;});n++;
     }
    }
    return;
   }
   if(console(me)&&!s.dark&&(s.crisis==0||s.crisis>3))btn("Cameras",618,459,166,61,mint,()->{stick=-1;z.x=z.y=0;camera=0;menu=false;reacting=false;});
   boolean meetings=s.opts[0]!=1&&s.crisis!=1&&s.crisis!=2;report&=meetings;
   boolean meet=meetings&&me.call&&dist(me,0,0)<78,vent=s.mole&&grate(me)>=0&&s.vent==0;
   if(!s.mole){
    if(me.alive&&report)actionPad("Report",340,red,me.alive&&report?()->send("report"):null);
    if(k>=0&&k==s.op.broken)actionPad("Offline",462,red,null);else if(meet&&me.alive||k>=0)actionPad(meet&&me.alive?"Meeting":"Use task",462,mint,meet&&me.alive?()->send("report"):k>=0?()->send("sync"):null);
   }else{
    if(vent&&!menu)btn("Vent",620,360,164,62,mint,()->send("vent"));
    if(report||meet||hit)actionPad(report?"Report":meet?"Meeting":s.cool>0?"Kill "+s.cool:"Eliminate",340,red,
      report||meet?()->send("report"):s.cool==0&&hit?()->send("strike"):null);
    if(!menu&&!shapes&&terminal(me,-1)>=0){
     String[] tricks={"Fake repair","Corrupt job","Fake alert","Jam panel"};
     for(int j=0;j<4;j++){int id=j;btn(s.op.wait>0?"Wait "+s.op.wait:tricks[j],194+j*144,305,138,54,0xff774797,s.op.wait>0||id==1&&s.op.aid!=-3?null:()->send("trick"+id));}
    }
    boolean blocked=s.jam>0||s.crisis>0;
    actionPad(menu?"Close":s.jam>0?"Sabotage "+s.jam:"Sabotage",462,gold,blocked&&!menu?null:()->{menu=!menu;shapes=false;});
    if(s.shifter&&!menu)btn(shapes?"Close":s.shape>0?"Shifted "+s.shape:s.shapeCool>0?"Shift "+s.shapeCool:"Shift",620,444,164,62,0xff624699,()->shapes=!shapes);
    if(menu||shapes){
     rect(170,98,620,316,25,0xf6091429);
     text(menu?"Sabotage":"Copy a player for 12 seconds",480,131,22,white,560);
     if(menu){
      for(int j=0;j<CMD.length;j++){int id=j;btn(SAB[j],190+j%3*196,160+j/3*80,185,65,j==3||j==4?red:0xff285277,blocked?null:()->{send(CMD[id]);menu=false;});}
     }else for(int j=0;j<8;j++){
      int id=j;if(j==s.id||s.targets[j].isEmpty())continue;
      btn(s.targets[j],193+j%4*145,177+j/4*95,132,77,0xff654da2,s.shapeCool==0?()->{send("shape"+id);shapes=false;}:null);
     }
    }
   }
  }
  public boolean onTouchEvent(MotionEvent e){
   float a=Math.min(getWidth()/960f,getHeight()/540f);
   int act=e.getActionMasked(),j=e.getActionIndex();
   float x=(e.getX(j)-getWidth()/2f)/a+480,y=(e.getY(j)-getHeight()/2f)/a+270;
   Session z=session;
   if(z!=null&&z.state!=null&&"op".equals(z.state.code)){
    Op u=z.state.op;int d=u.id;
    if(act==MotionEvent.ACTION_DOWN){
     grip=-1;lastCell=-1;dial=-1;starStep=u.n;
     if(d==18&&Math.hypot(x-480,y-250)<109&&y<339)grip=e.getPointerId(j);
     if(d==32&&y>=175&&y<=420&&x>=285&&x<675)grip=e.getPointerId(j);
     if(d==21&&x>=320&&x<=640&&y>=321&&y<=394){grip=e.getPointerId(j);send("op0");}
     if(d==30&&Math.abs(x-230-wave(u.age)*5)<65&&Math.abs(y-222)<55){grip=e.getPointerId(j);send("op4");}
     if((d==23||d==33)&&y>=162&&y<=420)grip=e.getPointerId(j);
    }
    if(grip>=0){
     int idx=e.findPointerIndex(grip);
     boolean up=act==MotionEvent.ACTION_CANCEL||idx<0||act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_POINTER_UP&&e.getPointerId(j)==grip;
     if(idx>=0){dragX=(e.getX(idx)-getWidth()/2f)/a+480;dragY=(e.getY(idx)-getHeight()/2f)/a+270;}
     if(d==18&&Math.hypot(dragX-480,dragY-250)>33){
      int notch=((int)Math.round(Math.atan2(dragX-480,250-dragY)*6/Math.PI)+12)%12;
      if(notch!=dial){dial=notch;send("op"+(2+dial));}
     }
     if(d==32&&starStep<u.seq.length()){
      int expected=u.seq.charAt(starStep)-48;
      if(Math.hypot(dragX-(352+expected%3*128),dragY-(213+expected/3*76))<40){
       send("op"+expected);starStep++;sound(5);
      }else if(act==MotionEvent.ACTION_DOWN){
       for(int q=0;q<9;q++)if(Math.hypot(x-(352+q%3*128),y-(213+q/3*76))<35)send("op"+q);
      }
     }
     if(d==23||d==33){
      int cols=d==23?4:3,c=(int)Math.floor((dragX-480+64*cols)/128),r=(int)Math.floor((dragY-175)/76);
      if(c>=0&&c<cols&&r>=0&&r<3&&lastCell!=r*cols+c){lastCell=r*cols+c;send("op"+lastCell);}
     }
     if(up){
      if(d==21)send("op1");
      if(d==30&&dragY>=307&&dragY<=418&&dragX>=200&&dragX<760)send("op"+(int)((dragX-200)/140));
      grip=-1;
     }
     return true;
    }
   }else grip=-1;
   if(act==MotionEvent.ACTION_DOWN||act==MotionEvent.ACTION_POINTER_DOWN){
    for(int i=boxes.size()-1;i>=0;i--)if(boxes.get(i).contains(x,y)){tapX=x;tapY=y;tapTime=t;sound(5);actions.get(i).run();return true;}
    if(camera<0&&z!=null&&z.state!=null&&z.state.phase==DIVE&&z.state.hunt<0&&z.state.code.isEmpty()&&x<225&&y>310)stick=e.getPointerId(j);
   }
   if(stick>=0&&z!=null){
    int k=e.findPointerIndex(stick);
    if(k<0||act==MotionEvent.ACTION_CANCEL||act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_POINTER_UP&&e.getPointerId(j)==stick){stick=-1;z.x=z.y=0;}
    else{
     double dx=(e.getX(k)-getWidth()/2f)/a+399,dy=(e.getY(k)-getHeight()/2f)/a-189,m=Math.max(46,Math.hypot(dx,dy));
     double len=Math.hypot(dx,dy),strength=Math.pow(Math.min(1,Math.max(0,(len-6)/43)),1.26);
     z.x=(int)Math.round(dx*100*strength/Math.max(1,len));z.y=(int)Math.round(dy*100*strength/Math.max(1,len));
    }
   }
   return true;
  }
 }
}
