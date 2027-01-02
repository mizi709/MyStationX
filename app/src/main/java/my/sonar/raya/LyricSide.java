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
 /**
  * Where a station began a song, in its own pieces: ms after the start of piece 0. Kept for the whole process, for the engine ends with a pause
  * and the sound starts anew when the road had no connection; the song goes on. Good for this play only: later the song may come again.
  * The servers are of two groups, us1 and us2 in their names, that cut and number the same sound differently: a second apart at SINAR, forty at
  * GEGAR (2 January 2027). Who starts anew may get the other group, so the place is kept for each.
  */
 private static final class Begun {final long late,place,seen=android.os.SystemClock.elapsedRealtime();Begun(long l,long p){late=l;place=p;}}
 static final int PLAY=600000;
 private static final Map<String,Begun> places=Collections.synchronizedMap(new LinkedHashMap<String,Begun>(){protected boolean removeEldestEntry(Map.Entry<String,Begun> e){return size()>20;}});
 volatile String of="";                  // the station that is listened to
 private static final Pattern GROUP=Pattern.compile("-(us\\d+)\\.");
 static String group(String url){Matcher m=GROUP.matcher(url==null?"":url);return m.find()?m.group(1):"";}
 private static Begun begun(String plain,String url,LyricTitles.Title t){Begun b=places.get(plain+"\n"+group(url)+"\n"+key(t.artist,t.title));return b==null||android.os.SystemClock.elapsedRealtime()-b.seen>PLAY?null:b;}
 /**
  * How long this play of the song has been on at the place now, exactly; null when that is not known. The station may have played it twice, and been
  * left meanwhile: so the start that is known of this play has to agree. Without one, only what was found a moment ago is about this play.
  */
 static Long exact(String station,String url,LyricTitles.Title t,long now){
  synchronized(places){
   Begun b=begun(plain(station),url,t);if(b==null)return null;long on=now-b.place,ago=since(station,url,t,now);if(on<0||on>=PLAY)return null;
   return (ago<0?android.os.SystemClock.elapsedRealtime()-b.seen<AHEAD+30000:Math.abs(on-ago)<=2*LyricHls.PIECE+2000)?(Long)on:null;
  }
 }
 /**
  * All of this is changed under the lock of places, and epoch goes up when something is thrown away for good. An answer that was asked for before
  * that comes too late and is not kept.
  */
 private static volatile int epoch;static int epoch(){return epoch;}
 /** The same as late(), as a place: null when it is not known. */
 static Long place(String plain,String url,LyricTitles.Title t){Begun b=begun(plain,url,t);return b==null?null:b.place;}
 static volatile long rest=3000;                // between two tries, and up to eight times that
 volatile String newest;                         // the newest piece that the player knows of
 private volatile boolean open=true;private String on;private volatile LyricCall call;
 private final Object bell=new Object();private volatile Object turn;             // who may listen: a new one for each start, be it the same station
 private volatile long caught=Long.MIN_VALUE/2;  // when a new song was last heard there, and its frames kept
 private static ExecutorService thread(String n){return Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,n);t.setPriority(Thread.MIN_PRIORITY);t.setDaemon(true);return t;});}
 static String plain(String hls){return hls!=null&&hls.startsWith("https://stream.rcs.revma.com/")&&hls.endsWith("/hls.m3u8")?hls.substring(0,hls.length()-9):null;}
 private static String key(String artist,String title){return LyricMatch.artistKey(artist)+"\n"+LyricMatch.normalize(title);}
 /** How long after the name changed the piece began that was the first to say so, ms; below 0 when that piece was on already. Null: not known. */
 Long late(LyricTitles.Title t){Begun b=begun(of,newest,t);return b==null?null:b.late;}
 /** The same, but only when it is about this time that the song is played: at is where the piece began that named it. An earlier one is minutes away. */
 Long late(LyricTitles.Title t,long at){Begun b=begun(of,newest,t);return b==null||Math.abs(at-b.place-b.late)>LyricHls.PIECE+2000?null:(Long)b.late;}
 /** A name is heard. What was known of other songs of this station is over, but for the one that is about to come. */
 static void on(String station,LyricTitles.Title t){
  over(station,t.song()?key(t.artist,t.title):"");
 }
 private static void over(String station,String now){
  String p=plain(station);if(p==null)p=station;long clock=android.os.SystemClock.elapsedRealtime();
  synchronized(places){
   for(Iterator<Map.Entry<String,Begun>> i=places.entrySet().iterator();i.hasNext();){Map.Entry<String,Begun> e=i.next();if(e.getKey().startsWith(p+"\n")&&!(!now.isEmpty()&&e.getKey().endsWith("\n"+now))&&clock-e.getValue().seen>AHEAD)i.remove();}
   Start s=starts.get(station);if(s!=null&&!s.song.equals(now))starts.remove(station);
  }
 }
 static final int AHEAD=60000;                  // the plain stream is no further ahead of the player
 private static final Map<String,Long> clocks=new ConcurrentHashMap<>();
 /** The pieces are numbered by a clock. When it jumps, the servers began anew and nothing that was counted before is true. True: so it is. */
 static boolean clock(String station,String newest){
  long n=LyricHls.number(newest);if(n<0)return false;long now=n*LyricHls.PIECE-android.os.SystemClock.elapsedRealtime();
  synchronized(places){
   Long old=clocks.put(station+"\n"+group(newest),now);if(old==null||Math.abs(now-old)<=300000)return false;
   epoch++;String p=plain(station);if(p==null)p=station;starts.remove(station);
   for(Map<String,?> m:Arrays.asList(places,shifts))for(Iterator<String> i=m.keySet().iterator();i.hasNext();)if(i.next().startsWith(p+"\n"))i.remove();
  }
  return true;
 }
 /**
  * Whether listening there is worth it now. since: how long the song has been on in the newest sound, or -1; length: of its
  * recording, or 0; unknown: how long there has been no such song.
  */
 static boolean worth(boolean saving,long since,long length,long unknown,long caught){
  if(!saving)return true;if(caught<60000)return false;
  return since>=0?since>=(length>60000?length:210000)*7/10&&since<600000:unknown<LIMIT;
 }
 long caught(long now){return now-caught;}
 /** The player is at this station now. What is still looked for at another one is given up, for its pieces are not these. */
 void at(String station){if(station.equals(of))return;sought.incrementAndGet();newest=null;of=station;}
 /** Main thread, at every look. Null: not now. */
 void want(String url){
  if(url!=null)at(url);if(!open||url==null||url.equals(on)){if(url==null){on=null;stop();}return;}
  stop();on=url;final Object mine=turn=new Object();
  ear.execute(()->{
   int fails=0;while(open&&turn==mine){ // a road has places without a connection: never given up
    long began=android.os.SystemClock.elapsedRealtime();LyricCall c=call=new LyricCall(()->open&&turn==mine);
    try{hear(url,c,mine);fails=0;}catch(IOException|RuntimeException e){fails=android.os.SystemClock.elapsedRealtime()-began>60000?0:Math.min(fails+1,3);}
    synchronized(bell){if(open&&turn==mine)try{bell.wait(rest<<fails);}catch(InterruptedException end){return;}}
   }
  });
 }
 /** Whoever listens, or waits to try again, goes at once: the next one has the same thread. */
 private void stop(){LyricCall c;synchronized(bell){turn=null;c=call;call=null;bell.notifyAll();}if(c!=null)c.cancel();}
 void close(){open=false;stop();ear.shutdownNow();find.shutdownNow();ask.shutdownNow();}
 private void hear(String from,LyricCall c,Object mine)throws IOException{
  String url=from;int code=0;
  try{
   for(int i=0;i<4;i++){code=c.icy(url,20000);if(code/100!=3)break;String to=c.h.getHeaderField("Location");c.done();if(to==null||!to.startsWith(url.startsWith("https:")?"https://":"http"))throw new IOException("where to");url=to;}
   int every=code==200?c.h.getHeaderFieldInt("icy-metaint",0):0;if(every<1000||every>200000)throw new IOException("no names");
   read(new DataInputStream(new BufferedInputStream(c.h.getInputStream(),8192)),every,()->open&&turn==mine);
  }finally{c.done();}
 }
 /** Split from the connection for the test. */
 void read(DataInputStream i,int every,LyricCall.Allowed go)throws IOException{
  byte[] b=new byte[every],mark=new byte[AFTER];int have=-1;String name=null,near=null;String[] pair=null;long heard=0;
  while(go.yes()){
   i.readFully(b);
   if(have>=0){int n=Math.min(AFTER-have,every);System.arraycopy(b,0,mark,have,n);have+=n;if(have==AFTER){have=-1;List<String> m=LyricHls.frames(mark);String[] p=pair;String s=of,q=near;long w=heard;if(p!=null&&q!=null){final int mine=sought.incrementAndGet(),era=epoch;find.execute(()->seek(s,p,m,q,w,mine,era));caught=android.os.SystemClock.elapsedRealtime();}}} // only now: with Data Saver this ends the listening
   int n=16*i.readUnsignedByte();if(n==0)continue;byte[] t=new byte[n];i.readFully(t);
   Matcher m=TITLE.matcher(new String(t,StandardCharsets.UTF_8));if(!m.find()||m.group(1).equals(name))continue;
   boolean began=name!=null;name=m.group(1);if(!began)continue;                    // what was on when we came says nothing
   pair=Smart.song("",name);if(pair!=null&&!new LyricTitles.Title(pair[0],pair[1],0,true,0).song())pair=null; // a jingle between two songs is not what is waited for
   near=newest;heard=android.os.SystemClock.elapsedRealtime();have=pair==null?-1:0;
  }
 }
 /** The piece with those frames is still being made when its name is heard, so it is waited for. */
 private final java.util.concurrent.atomic.AtomicInteger sought=new java.util.concurrent.atomic.AtomicInteger();                   // only the last song is looked for, and for two minutes
 private void seek(String station,String[] pair,List<String> mark,String near,long heard,int mine,int era){
  final long until=android.os.SystemClock.elapsedRealtime()+120000;LyricCall.Allowed go=()->open&&sought.get()==mine&&epoch==era&&android.os.SystemClock.elapsedRealtime()<until;
  LyricCall c=new LyricCall(go);long first=LyricHls.number(near),n=first;if(first<0)return;
  for(int tries=0;tries<14&&go.yes()&&n<=first+5;){ // always from the servers that it was heard with, whatever the player has since
   Boolean is=look(station,pair,mark,LyricHls.other(near,n),c,go);
   if(is==null){tries++;try{Thread.sleep(rest*4/3);}catch(InterruptedException end){return;}continue;}
   if(is){elsewhere(station,pair,mark,n,near,heard,c,go);return;}
   n++;
  }
 }
 /** Whether the frames are in this piece, and then their place is kept, if it may still be; null when there is no such piece yet. */
 private static Boolean look(String station,String[] pair,List<String> mark,String url,LyricCall c,LyricCall.Allowed go){
  byte[] b=null;try{if(c.get(url,8000)==200)b=Library.read(c.h.getInputStream(),1000000);}catch(Exception e){}finally{c.done();}
  if(b==null)return null;double at=LyricHls.place(b,mark);if(Double.isNaN(at))return false;
  LyricHls.Head h=LyricHls.head(b);boolean named=h!=null&&LyricMatch.normalize(h.title).equals(LyricMatch.normalize(pair[1]));
  synchronized(places){if(!go.yes())return false;places.put(station+"\n"+group(url)+"\n"+key(pair[0],pair[1]),new Begun(Math.round((named?-at:1-at)*LyricHls.PIECE),Math.round((LyricHls.number(url)+at)*LyricHls.PIECE)));}
  return true;
 }
 /** The same in the other group of servers, one of which is mostly given at the second or third asking. */
 private void elsewhere(String station,String[] pair,List<String> mark,long number,String near,long heard,LyricCall c,LyricCall.Allowed go){
  String here=group(near);if(here.isEmpty())return;
  for(int i=0;i<8&&go.yes();i++)try{
   String[] u={station+"/hls.m3u8"};String list=variant(u,c);if(list==null||group(list).isEmpty()||group(list).equals(here))continue;
   u[0]=list;List<LyricHls.Item> l=LyricHls.items(text(u,c),u[0]);if(l.isEmpty())continue;String any=l.get(l.size()-1).url;
   long ours=LyricHls.number(near)+(android.os.SystemClock.elapsedRealtime()-heard)/LyricHls.PIECE,about=number+LyricHls.number(any)-ours; // the newest pieces are about the same sound
   for(long n=about-2,tries=0;n<=about+2&&go.yes();){
    Boolean is=look(station,pair,mark,LyricHls.other(any,n),c,go);if(is==null&&n>=about&&tries++<4){Thread.sleep(rest*4/3);continue;}
    if(is!=null&&is){
     String k="\n"+key(pair[0],pair[1]);
     synchronized(places){Begun a=places.get(station+"\n"+here+k),b=places.get(station+"\n"+group(any)+k);if(go.yes()&&a!=null&&b!=null)shifted(station,here,group(any),b.place-a.place);}
     return;
    }
    n++;
   }
   return;
  }catch(IOException|RuntimeException e){}catch(InterruptedException end){return;}
 }
 /** How much later the clock of one group is than that of the other, ms, by station. It did not change in hours. */
 private static final Map<String,Long> shifts=new ConcurrentHashMap<>();
 private static void shifted(String station,String from,String to,long by){shifts.put(station+"\n"+from+"\n"+to,by);shifts.put(station+"\n"+to+"\n"+from,-by);}
 private static Long shift(String station,String from,String to){return from.equals(to)?(Long)0L:shifts.get(station+"\n"+from+"\n"+to);}
 /**
  * Another station comes on in the middle of a song, from the other group than the one that was asked about it. Then the same sound is looked for
  * in both, and done is told that it was found.
  */
 void compare(String plain,String here,Runnable done){
  Start s=starts.get(plain+"/hls.m3u8");if(s==null)return;final String known=s.newest;if(known.isEmpty()||shift(plain,group(known),group(here))!=null||!comparing.add(plain))return;
  final int era=epoch;find.execute(()->{
   LyricCall.Allowed go=()->open&&epoch==era;LyricCall c=new LyricCall(go);
   try{
    long there=LyricHls.number(known),ours=LyricHls.number(here);byte[] b=c.get(known,8000)==200?Library.read(c.h.getInputStream(),1000000):null;c.done();if(b==null)return;
    List<String> mark=LyricHls.frames(b);if(mark.size()>60)mark=mark.subList(0,60);double from=LyricHls.place(b,mark);if(Double.isNaN(from))return;
    for(int i=0;i<9&&go.yes();i++){ // the one that is heard is older by twenty seconds or so
     long n=ours+2+(i%2==0?i/2:-(i+1)/2);byte[] x=null;try{if(c.get(LyricHls.other(here,n),8000)==200)x=Library.read(c.h.getInputStream(),1000000);}catch(IOException gone){}finally{c.done();}
     double at=x==null?Double.NaN:LyricHls.place(x,mark);if(Double.isNaN(at))continue;
     synchronized(places){if(!go.yes())return;shifted(plain,group(known),group(here),Math.round((n+at-there-from)*LyricHls.PIECE));}done.run();return;
    }
   }catch(IOException|RuntimeException e){}finally{c.done();comparing.remove(plain);}
  });
 }
 private final Set<String> comparing=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
 /** What the first list names: the list with the pieces. */
 private static String variant(String[] u,LyricCall c)throws IOException{
  String m=text(u,c);for(String l:m.split("[\\r\\n]+"))if(!l.isEmpty()&&l.charAt(0)!='#')return androidx.media3.common.util.UriUtil.resolve(u[0],l.trim());return null;
 }

 // ---- what other stations play

 /** The piece that was the first to name this song. */
 static final class Start {final String song;final long number;volatile String newest;volatile long seen=android.os.SystemClock.elapsedRealtime();Start(String s,long n,String u){song=s;number=n;newest=u;}
  void still(String u){seen=android.os.SystemClock.elapsedRealtime();if(group(newest).equals(group(u)))newest=u;}
  boolean lost(){return android.os.SystemClock.elapsedRealtime()-seen>LOST;}} // newest: the last piece known from the same servers
 private static final Map<String,Start> starts=new ConcurrentHashMap<>();
 static void began(String station,String artist,String title,long number){began(station,artist,title,number,"");}
 /** It is on still, heard or asked about: the last piece that says so. */
 static void still(String station,LyricTitles.Title t,String url){Start s=starts.get(station);if(s!=null&&s.song.equals(key(t.artist,t.title)))s.still(url);}
 /** The sound broke off before the name was heard, and then the song was found by its exact place: that is a start as good as one that was heard, and the next break asks for it. */
 static void found(String station,LyricTitles.Title t,String newest){
  synchronized(places){Begun b=begun(plain(station),newest,t);Start s=starts.get(station);if(b!=null&&(s==null||s.lost()||!s.song.equals(key(t.artist,t.title))))began(station,t.artist,t.title,Math.round((b.place+b.late)/(double)LyricHls.PIECE),newest);}
 }
 static final int LOST=150000;                   // nobody knew for so long what was on: it may have ended and come again
 static void began(String station,String artist,String title,long number,String url){starts.put(station,new Start(key(artist,title),number,url));}
 /** How many pieces ago the song began that this station has on now, or -1. */
 static long ago(String station,LyricTitles.Title t,long number){long ms=since(station,"",t,number*LyricHls.PIECE);return ms<0?-1:ms/LyricHls.PIECE;}
 /** The same in ms at a place in the sound of the servers that url is of; -1 also when theirs cannot be compared yet. */
 static long since(String station,String url,LyricTitles.Title t,long place){
  Start s=starts.get(station);if(s==null||!s.song.equals(key(t.artist,t.title)))return -1;String p=plain(station);Long by=shift(p==null?station:p,group(s.newest),group(url));
  long ms=by==null?-1:place-s.number*LyricHls.PIECE-by;return s.lost()||ms>90L*LyricHls.PIECE?-1:ms;
 }
 static void forget(){synchronized(places){epoch++;starts.clear();places.clear();shifts.clear();clocks.clear();}}
 static final class Watch {String list,song,group="";long number=-1;}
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
  final int era=epoch;
  Watch w=watched.get(station);if(w==null)watched.put(station,w=new Watch());LyricCall c=new LyricCall(()->open);
  if(w.list==null&&(w.list=variant(new String[]{station},c))==null)return;
  String[] u={w.list};List<LyricHls.Item> l=LyricHls.items(text(u,c),u[0]);synchronized(places){if(open&&epoch==era)look(station,w,l);}
 }
 static void look(String station,Watch w,List<LyricHls.Item> items){
  if(!items.isEmpty()){ // other servers count otherwise, and so do the same ones when they began anew
   String u=items.get(items.size()-1).url,g=group(u);boolean anew=clock(station,u);if(anew||!g.equals(w.group)){w.group=g;w.number=-1;w.song=null;}
  }
  for(LyricHls.Item x:items){
   if(x.number<=w.number)continue;if(!x.named){w.song=null;w.number=x.number;continue;}String s=x.title.isEmpty()||x.artist.isEmpty()?"":key(x.artist,x.title);
   Start was=starts.get(station);if(was!=null&&was.song.equals(s)&&was.lost())starts.remove(station);
   if(!s.equals(w.song)){over(station,s);if(w.song!=null&&x.number==w.number+1&&!s.isEmpty())starts.put(station,new Start(s,x.number,x.url));else{Start old=starts.get(station);if(old==null||!old.song.equals(s))starts.remove(station);}} // what was known from listening to it stays
   w.song=s;w.number=x.number;Start on=starts.get(station);if(on!=null&&on.song.equals(s))on.still(x.url);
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
