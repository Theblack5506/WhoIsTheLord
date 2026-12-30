package game.reef.whoisthelord;
import java.io.*;
import java.net.*;
import static game.reef.whoisthelord.Room.*;
public class RoomTest{
 static class Guest implements AutoCloseable{
  Socket socket; DataInputStream in; DataOutputStream out;int id;
  Guest(String name,String pin)throws Exception{
   socket=new Socket("127.0.0.1",PORT);socket.setSoTimeout(2500);in=new DataInputStream(socket.getInputStream());out=new DataOutputStream(socket.getOutputStream());
   out.writeUTF("V23"+pin);out.writeUTF(name);id=in.readInt();
  }
  State request(String s)throws Exception{out.writeUTF(s);return Room.read(in);}
  public void close()throws IOException{socket.close();}
 }
 static State host(Room r)throws Exception{return Room.read(new DataInputStream(new ByteArrayInputStream(r.snapshot(0))));}
 public static void main(String[] args)throws Exception{
  Room r=new Room("Host",false);
  try{
   r.run();Guest[] guests=new Guest[8];
   try(Guest bad=new Guest("wrong","0000")){assert bad.id==-1;}
   for(int i=1;i<8;i++){guests[i]=new Guest("G"+i,r.pin);assert guests[i].id==i;}
   try(Guest extra=new Guest("Extra",r.pin)){assert extra.id==-3;}
   assert guests[1].request("start").phase==LOBBY;
   r.command(0,"start");int roles=host(r).mole?1:0;
   for(int i=1;i<8;i++){State s=guests[i].request("");if(s.mole)roles++;assert s.count==8&&s.phase==DIVE;}
   assert roles==2;
   synchronized(r){
    r.now=60;int attacker=0;while(!r.ps[attacker].bad)attacker++;
    for(Player p:r.ps){p.x=0;p.y=0;}
    r.command(attacker,"strike");int caller=0;while(!r.ps[caller].alive)caller++;
    r.command(caller,"report");assert r.phase==VOTE;
    r.now+=9;for(int i=0;i<8;i++)r.command(i,"v"+attacker);
    r.tick();assert r.phase==DIVE&&!r.ps[attacker].alive;
    int second=0;while(!r.ps[second].alive||!r.ps[second].bad)second++;
    r.ps[second].x=r.ps[second].y=0;r.command(second,"report");assert r.phase==VOTE;
    r.now+=9;for(int i=0;i<8;i++)r.command(i,"v"+second);r.tick();
    assert host(r).phase==END&&host(r).notice.startsWith("Crew");
    r.command(0,"again");assert host(r).phase==LOBBY;
   }
   for(int i=1;i<8;i++)guests[i].close();
   Thread.sleep(200);assert host(r).count==1;
   System.out.println("8 seats, wrong PIN, capacity, host control, private roles, report, vote, rematch and disconnect passed");
  }finally{r.close();}
  Room p=new Room("Solo",true);p.start();assert p.count()==5;int roles=0;for(Player q:p.ps)if(q!=null&&q.bad)roles++;assert roles==1;
  for(int j=0;j<600;j++)p.tick();
  assert p.phase==VOTE||p.done>0;
  System.out.println("Offline bot simulation passed");
 }
}

