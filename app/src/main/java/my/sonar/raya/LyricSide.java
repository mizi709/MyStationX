package my.sonar.raya;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
/**
 * Two things beside the sound that is heard, both only while somebody looks at the lyrics.
 *
 * A piece of ten seconds names its song at its start, so a new name comes up to ten seconds late. The plain stream of the
 * same station says it within two or three, and half a minute before the player gets there. This listens to that one, keeps
 * the frames that came with the name, and looks for them in the pieces. With Android's Data Saver on, only when the song may soon be over.
 *
 * And it asks the other stations, every 25 seconds, what they play: who changes to one of them in the middle of a song then knows when it
 * began. The owner wanted all of them. Suria FM is not asked: its log says it.
 */
final class LyricSide {
 static final int EVERY=25000,AFTER=12000,LIMIT=180000;
 private static final Pattern TITLE=Pattern.compile("StreamTitle='(.*?)';",Pattern.DOTALL);
 private final ExecutorService ear=thread("lyrics-plain"),find=thread("lyrics-find");
 private final Map<String,Long> lates=Collections.synchronizedMap(new LinkedHashMap<String,Long>(){protected boolean removeEldestEntry(Map.Entry<String,Long> e){return size()>8;}});
 static volatile long rest=3000;                // between two tries, and up to eight times that
 volatile String newest;                         // the newest piece that the player knows of
 private volatile boolean open=true;private volatile String wanted;private String on;private LyricCall call;
 private volatile long caught=Long.MIN_VALUE/2;  // when a new song was last heard there, and its frames kept
 private static ExecutorService thread(String n){return Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,n);t.setPriority(Thread.MIN_PRIORITY);t.setDaemon(true);return t;});}
 static String plain(String hls){return hls!=null&&hls.startsWith("https://stream.rcs.revma.com/")&&hls.endsWith("/hls.m3u8")?hls.substring(0,hls.length()-9):null;}
 private static String key(String artist,String title){return LyricMatch.artistKey(artist)+"\n"+LyricMatch.normalize(title);}
 /** How long after the name changed the piece began that was the first to say so, ms; below 0 when that piece was on already. Null: not known. */
 Long late(LyricTitles.Title t){return lates.get(key(t.artist,t.title));}
 /**
  * Whether listening there is worth it now. since: how long the song has been on in the newest sound, or -1; length: of its
  * recording, or 0; unknown: how long there has been no such song.
  */
 static boolean worth(boolean saving,long since,long length,long unknown,long caught){
  if(!saving)return true;if(caught<60000)return false;
  return since>=0?since>=(length>60000?length:210000)*7/10&&since<600000:unknown<LIMIT;
 }
 long caught(long now){return now-caught;}
 /** Main thread, at every look. Null: not now. */
 void want(String url){
  wanted=url;if(!open||url==null||url.equals(on)){if(url==null){on=null;stop();}return;}
  stop();on=url;final LyricCall c=call=new LyricCall(()->open&&url.equals(wanted));
  ear.execute(()->{
   int fails=0;while(open&&url.equals(wanted)){ // a road has places without a connection: never given up
    try{hear(url,c);fails=0;}catch(IOException|RuntimeException e){fails=Math.min(fails+1,3);}
    if(open&&url.equals(wanted))try{Thread.sleep(rest<<fails);}catch(InterruptedException end){return;}
   }
  });
 }
 private void stop(){if(call!=null)call.cancel();call=null;}
 void close(){open=false;wanted=null;stop();ear.shutdownNow();find.shutdownNow();ask.shutdownNow();}
 private void hear(String from,LyricCall c)throws IOException{
  String url=from;int code=0;
  try{
   for(int i=0;i<4;i++){code=c.icy(url,20000);if(code/100!=3)break;String to=c.h.getHeaderField("Location");c.done();if(to==null||!to.startsWith(url.startsWith("https:")?"https://":"http"))throw new IOException("where to");url=to;}
   int every=code==200?c.h.getHeaderFieldInt("icy-metaint",0):0;if(every<1000||every>200000)throw new IOException("no names");
   read(new DataInputStream(new BufferedInputStream(c.h.getInputStream(),8192)),every,()->open&&from.equals(wanted));
  }finally{c.done();}
 }
 /** Split from the connection for the test. */
 void read(DataInputStream i,int every,LyricCall.Allowed go)throws IOException{
  byte[] b=new byte[every],mark=new byte[AFTER];int have=-1;String name=null;String[] pair=null;long first=-1;
  while(go.yes()){
   i.readFully(b);
   if(have>=0){int n=Math.min(AFTER-have,every);System.arraycopy(b,0,mark,have,n);have+=n;if(have==AFTER){have=-1;List<String> m=LyricHls.frames(mark);String[] p=pair;long q=first;if(p!=null){find.execute(()->seek(p,m,q));caught=android.os.SystemClock.elapsedRealtime();}}} // only now: with Data Saver this ends the listening
   int n=16*i.readUnsignedByte();if(n==0)continue;byte[] t=new byte[n];i.readFully(t);
   Matcher m=TITLE.matcher(new String(t,StandardCharsets.UTF_8));if(!m.find()||m.group(1).equals(name))continue;
   boolean began=name!=null;name=m.group(1);if(!began)continue;                    // what was on when we came says nothing
   pair=Smart.song("",name);if(pair!=null&&!new LyricTitles.Title(pair[0],pair[1],0,true,0).song())pair=null; // a jingle between two songs is not what is waited for
   String u=newest;first=u==null?-1:LyricHls.number(u);have=pair==null?-1:0;
  }
 }
 /** The piece with those frames is still being made when its name is heard, so it is waited for. */
 private void seek(String[] pair,List<String> mark,long first){
  if(first<0)return;LyricCall c=new LyricCall(()->open);long n=first;
  for(int tries=0;tries<14&&open&&n<=first+5;){
   String u=newest;if(u==null)return;byte[] b=null;
   try{if(c.get(LyricHls.other(u,n),8000)==200)b=Library.read(c.h.getInputStream(),1000000);}catch(Exception e){}finally{c.done();}
   if(b==null){tries++;try{Thread.sleep(4000);}catch(InterruptedException end){return;}continue;}
   double at=LyricHls.place(b,mark);
   if(!Double.isNaN(at)){LyricHls.Head h=LyricHls.head(b);boolean named=h!=null&&LyricMatch.normalize(h.title).equals(LyricMatch.normalize(pair[1]));
    lates.put(key(pair[0],pair[1]),Math.round((named?-at:1-at)*LyricHls.PIECE));return;}
   n++;
  }
 }

 // ---- what other stations play

 /** The piece that was the first to name this song. */
 static final class Start {final String song;final long number;Start(String s,long n){song=s;number=n;}}
 private static final Map<String,Start> starts=new ConcurrentHashMap<>();
 static void began(String station,String artist,String title,long number){starts.put(station,new Start(key(artist,title),number));}
 /** How many pieces ago the song began that this station has on now, or -1. */
 static long ago(String station,LyricTitles.Title t,long number){Start s=starts.get(station);long n=s==null?-1:number-s.number;return n<0||n>90||!s.song.equals(key(t.artist,t.title))?-1:n;}
 static void forget(){starts.clear();}
 static final class Watch {String list,song;long number=-1;}
 static final List<String> STATIONS;
 static{List<String> s=new ArrayList<>();for(String c:new String[]{"gs7xxfmbv4uvv","azatk0tbv4uvv","5k0z5ssbv4uvv","v5pq3htbv4uvv","488kt4sbv4uvv","bn4ex8sbv4uvv","drakdf8mtd3vv","3930238mtd3vv","q17aka9mtd3vv"})s.add("https://stream.rcs.revma.com/"+c+"/hls.m3u8");STATIONS=Collections.unmodifiableList(s);}
 private final Map<String,Watch> watched=new ConcurrentHashMap<>();private final Set<String> asking=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());private long next;
 private final ExecutorService ask=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"lyrics-others");t.setPriority(Thread.MIN_PRIORITY);t.setDaemon(true);return t;}); // one that does not answer must not hold up the others
 /** Main thread. All but the one that is on. */
 void others(String now,long clock){
  if(!open||clock<next)return;next=clock+EVERY;
  for(String u:STATIONS)if(!u.equals(now)&&asking.add(u))ask.execute(()->{try{ask(u);}catch(IOException|RuntimeException e){Watch w=watched.get(u);if(w!=null)w.list=null;}finally{asking.remove(u);}});
 }
 void ask(String station)throws IOException{
  Watch w=watched.get(station);if(w==null)watched.put(station,w=new Watch());LyricCall c=new LyricCall(()->open);
  if(w.list==null){String[] u={station};String m=text(u,c),last=null;for(String l:m.split("[\\r\\n]+"))if(!l.isEmpty()&&l.charAt(0)!='#'){last=l.trim();break;}if(last==null)return;w.list=androidx.media3.common.util.UriUtil.resolve(u[0],last);}
  String[] u={w.list};look(station,w,LyricHls.items(text(u,c),u[0]));
 }
 static void look(String station,Watch w,List<LyricHls.Item> items){
  for(LyricHls.Item x:items){
   if(x.number<=w.number)continue;String s=x.title.isEmpty()||x.artist.isEmpty()?"":key(x.artist,x.title);
   if(!s.equals(w.song)){if(w.song!=null&&x.number==w.number+1&&!s.isEmpty())starts.put(station,new Start(s,x.number));else{Start old=starts.get(station);if(old==null||!old.song.equals(s))starts.remove(station);}} // what was known from listening to it stays
   w.song=s;w.number=x.number;
  }
 }
 /** url[0] becomes where the answer came from. */
 private static String text(String[] url,LyricCall c)throws IOException{
  for(int i=0;i<4;i++)try{
   int code=c.get(url[0],8000);
   if(code/100==3){String to=c.h.getHeaderField("Location");if(to==null||!to.startsWith("http"))throw new IOException("where to");url[0]=to;continue;}
   if(code!=200)throw new IOException("HTTP "+code);
   try{return new String(Library.read(c.h.getInputStream(),65536),StandardCharsets.UTF_8);}catch(IOException e){throw e;}catch(Exception e){throw new IOException(e);}
  }finally{c.done();}
  throw new IOException("round and round");
 }
}
