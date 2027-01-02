package my.sonar.raya;
import android.os.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
/**
 * Lyrics with the radio, for Ambient mode and Android Auto. They are up as soon as they are found, four lines at a time. The title says
 * which song and roughly when it began, or the listener points at the line that is sung; how well the lyric lines fit the
 * singing may later say exactly when. Not knowing the time, it shows all lines and lets the listener scroll.
 * It listens to the audio on its way to the speaker, never the microphone, and leaves the player alone.
 */
final class Lyrics {
 interface Screen {void lyrics(LyricLines l);void line(int i);void state(String s);/** How well the time of the line is known, see LyricSheet. */default void place(int how){}/** In Dev builds only: why there is a line or none. */default void why(String s){}}
 static volatile byte[] model;
 static final int EVERY=5000,LEAST=20,BLOCKS=200,TURN=40; // 200 blocks are ten seconds and 1.3 MB
 private static final class Block {final float[] pcm;final long at;final int generation;Block(float[] p,long t,int g){pcm=p;at=t;generation=g;}}
 final Audio a;final Screen screen;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable tick=this::tick;
 private final ExecutorService worker=thread("lyrics"),net=thread("lyrics-net");
 final ArrayDeque<Block> queue=new ArrayDeque<>();private boolean draining; // both under the queue's lock
 private final LyricEar.Out tap=this::hear;
 private volatile boolean open;
 private int voiceGeneration=Integer.MIN_VALUE;private LyricVoice voice;                       // worker thread only
 /** What is being heard, for the memory: worker thread only. */
 private static final class Note {final String key;final long from;final LyricTracker.Range began;Note(String k,long f,LyricTracker.Range b){key=k;from=f;began=b;}}
 private final LyricMemory memory;private Note note;
 private boolean busy;private long next,fittedAt;
 private int breaks;
 LyricTitles.Title song;private List<LyricLines> found=Collections.emptyList();private List<float[]> sung=Collections.emptyList();
 private LyricCall call;
 private long cue=Long.MIN_VALUE;                // where Triton's log puts the start, when it has it
 private boolean logged;                         // and near enough to go by until the singing or the listener knows better
 private LyricSide side;private LyricTitles.Title looked;private long unknown,asked;private boolean saving;private String way=""; // see LyricSide
 private LyricLines shown;private long start;    // confirmed by the singing, while it lasts
 private LyricLines placed;private long best;    // the last such place, or the listener's
 private boolean picked;private LyricLines up;
 private LyricPlaces.Place kept;private String keep=""; // where this station started this song before, when not where the title says
 private final LyricLean lean=new LyricLean();
 private LyricGate gate=new LyricGate();
 private LyricTitles.Edge edge=new LyricTitles.Edge();private boolean over,stale; // the next song may have begun; the title is too old
 private int answer;private volatile long cost;
 private final boolean dev;private String rows="",heard="";
 static final int ASKING=0,NONE=1,FOUND=2,FAILED=3;

 Lyrics(Audio service,Screen s){a=service;screen=s;memory=new LyricMemory(LyricMode.folder(a));dev=(a.getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0;}
 private static ExecutorService thread(String name){return Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,name);t.setPriority(Thread.MIN_PRIORITY);return t;});}

 void open(){
  if(open||!LyricMode.on(a))return;open=true;breaks=a.lyricMode.ear.breaks;a.lyricMode.ear.broken=false;
  worker.execute(()->{try{if(model==null)model=Library.read(a.getAssets().open("voice.bin"),65536);voice=new LyricVoice(model);}catch(Exception e){voice=null;}});
  tick();
 }
 boolean runs(){return open;}
 List<LyricLines> found(){return found;}
 /** Looks now, not at the next tick. */
 void look(){if(open)tick();}
 void close(){
  if(!open)return;open=false;LyricLog.flush(a);if(a.lyricMode.ear.out==tap)a.lyricMode.ear.out=null;h.removeCallbacksAndMessages(null);
  if(call!=null)call.cancel();if(side!=null)side.close();side=null;net.shutdownNow();synchronized(queue){queue.clear();}worker.shutdown();shown=null;put(null);screen.state("");
 }
 private void put(LyricLines l){if(up!=l){up=l;screen.lyrics(l);}}
 /** Two new fits must agree before the singing has a say again. */
 private void doubt(){shown=null;gate.down();}
 /** The listener says that this line has just begun. That goes before everything else until the next song. */
 void pick(LyricLines l,int i){
  long at=a.lyricMode.ear.heard();if(!open||l!=up||l.untimed||at==Long.MIN_VALUE)return;picked=true;placed=l;best=at-l.time(i)-LATER;keep(l,best,true);tick();
 }

 /** Where the song began by the log or its title, or MIN_VALUE when neither says. */
 private long said(LyricTitles.Timing g){
  return g==null||song==null?Long.MIN_VALUE:g.triton!=null&&logged?cue+LOGGED:known(song,g)?song.at-(g.early+g.late)/2:Long.MIN_VALUE;
 }
 private void keep(LyricLines l,long start,boolean tapped){
  long by=said(a.item==null||a.item.k!=0?null:LyricTitles.timing(a.stream));if(keep.isEmpty()||by==Long.MIN_VALUE)return;
  LyricPlaces.keep(a,keep,start-by,l,tapped);
 }
 /** What the singing says again and again moves a place that is approximate. Nearly sure of it after a minute and a half, it is kept for the next time. */
 private void lean(LyricTracker.Fit f,LyricLines l,long by,long seconds){
  if(!lean.says(f,l)||picked||by==Long.MIN_VALUE)return;
  if(f.sure>=LyricLean.KEEP&&seconds>=LyricLean.HEARD)keep(l,f.start,false);
  if(Math.abs(f.start-(placed!=null?best:kept!=null?by+kept.off:by))>LyricPlaces.NEAR){placed=l;best=f.start;}
 }

 /** On the player's thread: only puts the block in a queue of fixed length. When this device cannot keep up, the oldest go. */
 private void hear(float[] pcm,long at){
  synchronized(queue){if(!open)return;if(queue.size()>=BLOCKS){queue.poll();}queue.add(new Block(pcm,at,a.lyricMode.ear.breaks));if(draining)return;draining=true;}
  try{worker.execute(this::drain);}catch(RejectedExecutionException closed){}
 }
 /** The song is over, and the next one began no earlier than end (ms); or MIN_VALUE when it broke off, and then it is not noted. */
 private void store(long end){
  Note n=note;note=null;if(n!=null&&n.began!=null&&voice!=null&&end!=Long.MIN_VALUE)try{memory.keep(voice,voice.at(n.from),voice.at(end*1000),n.began);}catch(RuntimeException fault){}
  memory.restart();
 }
 /** Two seconds of sound at a time, so that a fit gets its turn even when this device can hardly keep up. */
 private void drain(){
  for(int i=0;i<TURN&&open;i++){
   Block b;synchronized(queue){b=queue.poll();if(b==null){draining=false;return;}}
   try{if(voice!=null&&b.generation==a.lyricMode.ear.breaks){if(voiceGeneration!=b.generation){store(Long.MIN_VALUE);voice.clear();voiceGeneration=b.generation;}voice.add(b.pcm,b.at);}}catch(RuntimeException fault){voice=null;a.lyricMode.ear.broken=true;}
  }
  try{worker.execute(this::drain);}catch(RejectedExecutionException closed){}
 }

 private void tick(){
  h.removeCallbacks(tick);if(!open)return;
  if(Audio.live!=a||!LyricMode.on(a)){close();return;} // the player's service is gone, or it was switched off
  LyricTitles titles=a.lyricMode.titles;LyricEar ear=a.lyricMode.ear;
  LyricTitles.Timing g=a.item==null||a.item.k!=0?null:LyricTitles.timing(a.stream);
  LyricEar.Out want=g==null||ear.broken?null:tap;if(ear.out!=want)ear.out=want;
  // After a break in the sound nothing known about times holds any more.
  boolean broke=breaks!=ear.breaks;if(broke){breaks=ear.breaks;skew=null;titles.restart();}
  // Raw ICY/ID3 is not always delivered as a complete pair. Reuse the same merged
  // player metadata that drives the track and album cover on the ordinary UI.
  if(g!=null&&titles.now==null){titles.onMediaMetadataChanged(a.p.getMediaMetadata());titles.settle();}
  LyricTitles.Title t=g==null?null:titles.current();
  if(t!=song){
   if(call!=null)call.cancel();call=null;
   long end=broke||stale||song==null||t==null||g==null?Long.MIN_VALUE:t.at-g.late;worker.execute(()->store(end));
   song=t;rows=heard="";found=Collections.emptyList();sung=Collections.emptyList();failures=0;why="";cue=Long.MIN_VALUE;logged=false;edge=new LyricTitles.Edge();next=0;answer=ASKING;placed=null;lean.clear();picked=false;keep=t!=null&&t.song()&&t.began?LyricPlaces.key(a.stream,t.artist,t.title):"";kept=keep.isEmpty()?null:LyricPlaces.find(a,keep);doubt();gate=new LyricGate();
   if(t!=null&&t.song()&&!stale(t,found))ask(t,g.triton,0);
  }
  long wait=500,at=ear.heard(),clock=SystemClock.elapsedRealtime();if(clock-asked>=10000||asked==0){asked=clock;way=Guide.network(a);saving=Guide.saving(a);}
  final long late=g==null?0:g.late; // of what the pieces say, which goes for the next song as well
  if(g!=null)beside(g,at);if(song!=null&&song.exact&&g!=null)g=g.plain;
  stale=song!=null&&stale(song,found);
  over=g!=null&&edge.over(LyricTitles.change(a.p.getCurrentManifest(),a.p.getCurrentPosition(),song),late,SystemClock.elapsedRealtime())||stale;
  LyricLines l=null;int how=LyricSheet.FREE;long from=0;
  if(at==Long.MIN_VALUE||g==null||over||ear.broken)doubt();
  if(g!=null&&!over&&song!=null&&!found.isEmpty()){
   if(!found.get(0).untimed&&at!=Long.MIN_VALUE&&!ear.broken&&!busy&&SystemClock.elapsedRealtime()>=next&&at!=fittedAt){fittedAt=at;fit(g);} // nothing new is heard while paused
   l=found.get(0);
   if(at==Long.MIN_VALUE||l.untimed);
   else if(picked){l=placed;from=best;how=LyricSheet.EXACT;}
   else if(shown!=null){l=shown;from=start;how=LyricSheet.EXACT;}
   else if(placed!=null){l=placed;from=best;how=LyricSheet.ABOUT;}
   else if(kept!=null&&said(g)!=Long.MIN_VALUE&&LyricPlaces.row(kept,found)!=null){l=LyricPlaces.row(kept,found);from=said(g)+kept.off;how=LyricSheet.ABOUT;}
   else if(said(g)!=Long.MIN_VALUE&&(!l.rival||l.guess)){from=said(g);how=LyricSheet.ABOUT;}
   if(how!=LyricSheet.FREE&&at-from>LyricWords.of(l).last()+END)l=null;
  }
  put(l);
  if(l!=null){
   screen.place(how);if(how!=LyricSheet.FREE){long now=at-from;screen.line(l.indexAt(now));long then=l.nextAfter(now);if(then!=Long.MAX_VALUE&&a.p.isPlaying())wait=Math.max(30,Math.min(500,then-now));}
  }
  if(dev)screen.why(song==null?"no title":!song.song()?"not a song":(song.began?"from the start":"joined halfway")+(g!=null&&!known(song,g)?", no start time":"")+" · "+(over?"over":how==LyricSheet.FREE?l!=null&&l.untimed?"no times":l!=null&&l.rival&&!l.guess?"times differ":"time unknown":picked?"tapped":shown!=null?"heard":placed!=null?"heard before":kept!=null&&LyricPlaces.row(kept,found)!=null?"as last time":l!=null&&l.guess?"most releases":logged?"by the log":"by title")+" · "+rows+heard);
  if(g!=null&&song!=null&&song.song()&&!over&&(l!=null||found.isEmpty()))note(how);else LyricLog.flush(a); // not after the last line, when nothing is placed any more
  say(message(g!=null,song!=null&&song.song()&&!over,answer));
  h.postDelayed(tick,wait);
 }
 private LyricTitles.Title titled;
 private Long skew;                              // the station's clock less that of the sound, until the sound breaks off
 /** Keeps LyricSide going, and takes from it what it found out. */
 private void beside(LyricTitles.Timing g,long at){
  String plain=LyricSide.plain(a.stream);if(plain==null){if(side==null)side=new LyricSide();side.want(null);if(a.p.isPlaying())side.others(a.stream,SystemClock.elapsedRealtime());return;}
  if(side==null)side=new LyricSide();side.at(plain);
  long clock=SystemClock.elapsedRealtime();LyricHls.Now n=LyricHls.now(a.p.getCurrentManifest(),a.p.getCurrentPosition());
  if(n!=null){if(side.newest!=null&&!n.newest.equals(side.newest)&&LyricSide.clock(a.stream,n.newest)){looked=null;skew=null;}if(song!=null&&song==looked&&song.began&&!n.newest.equals(side.newest))LyricSide.still(a.stream,song,n.newest);side.newest=n.newest;} // it has just come
  boolean is=song!=null&&song.song();if(song!=null&&song!=titled){titled=song;LyricSide.on(a.stream,song);}
  if(is&&n!=null&&n.url!=null&&at!=Long.MIN_VALUE&&looked!=song){
   looked=song;long here=LyricHls.number(n.url)*LyricHls.PIECE+n.into-at; // from the clock of the sound to the station's own, ms
   if(song.began){
    // The player counts 10 s for what lasts 9.984, so after hours it is some pieces off. The last name that came says it better: it came with the start of a piece.
    long number=Math.round((song.at+(skew==null?here:skew))/(double)LyricHls.PIECE),first=LyricHls.first(a.p.getCurrentManifest(),song);if(first>=0)number=first;
    skew=number*LyricHls.PIECE-song.at;LyricSide.began(a.stream,song.artist,song.title,number,n.newest);
   }else{
    if(skew==null)skew=here;long now=at+skew,number=Math.floorDiv(now,(long)LyricHls.PIECE),piece=at-Math.floorMod(now,(long)LyricHls.PIECE),ago=LyricSide.since(a.stream,n.url,song,now);
    Long since=LyricSide.exact(a.stream,n.url,song,now);
    if(since!=null){LyricSide.found(a.stream,song,n.newest);from(song,at-since);if(song.began)song.exact=true;} // it was on before the sound broke off
    else if(ago>=0)from(song,at-ago);
    else{
     final LyricTitles.Title was=song;side.compare(plain,n.url,()->h.post(()->{if(open&&song==was&&!was.began)looked=null;})); // and then once more
     back(song,LyricHls.other(n.url,number),piece);
    }
   }
  }
  if(is&&song.began&&!song.exact&&song.at!=Long.MIN_VALUE&&skew!=null){Long late=side.late(song,song.at+skew);if(late!=null){song.at-=late;song.exact=true;}}
  if(is&&song.began)unknown=0;else if(unknown==0)unknown=clock;
  long ahead=Math.max(0,a.p.getTotalBufferedDuration()),since=is&&song.began&&at!=Long.MIN_VALUE&&song.at!=Long.MIN_VALUE?at-song.at+ahead:-1,length=found.isEmpty()?0:found.get(0).length;
  side.want(a.p.getPlayWhenReady()&&LyricSide.worth(saving,since,length,unknown==0?0:clock-unknown,side.caught(clock))?plain:null);
  if(a.p.isPlaying())side.others(a.stream,clock);
 }
 /** It was on already, but is now known to have begun here. */
 private void from(LyricTitles.Title t,long began){
  LyricTitles.Title n=a.lyricMode.titles.began(t,began);if(n==null||song!=t)return;
  song=looked=n;keep=LyricPlaces.key(a.stream,n.artist,n.title);kept=LyricPlaces.find(a,keep);
 }
 private void back(LyricTitles.Title t,String url,long piece){
  final int generation=a.lyricMode.ear.breaks,era=LyricSide.epoch();final LyricCall c=new LyricCall(()->open&&LyricMode.on(a));
  net.execute(()->{
   long by;try{by=LyricHls.back(url,t,c);}catch(IOException|RuntimeException e){return;}final long ago=by;
   h.post(()->{
    if(!open||song!=t||generation!=a.lyricMode.ear.breaks||era!=LyricSide.epoch())return;
    if(ago>=0){from(t,piece-ago);if(song.began&&skew!=null)LyricSide.began(a.stream,song.artist,song.title,Math.round((piece-ago+skew)/(double)LyricHls.PIECE),url);tick();}
    else{LyricTitles.Timing g=LyricTitles.timing(a.stream);if(g!=null)t.before=piece+ago+Math.max(0,-g.early)+3000;}
   });
  });
 }
 /**
  * A title that stays on after the song must have ended: the station stopped sending titles, so nobody knows what is on. The
  * time runs from when the title came, also through pauses, breaks and closing Ambient.
  */
 static boolean stale(LyricTitles.Title t,List<LyricLines> found){
  long last=0;for(LyricLines l:found)last=Math.max(last,LyricWords.of(l).last());
  return SystemClock.elapsedRealtime()-t.seen>(found.isEmpty()?LONGEST:Math.min(LONGEST,last+END+30000));
 }
 /** Whether the title came with the start of the song, give or take five seconds. So on all ten since 1 January 2027, see QA/lyrics. */
 static boolean known(LyricTitles.Title t,LyricTitles.Timing g){return t.began&&g.late-g.early<=10000;}
 /** True from shortly before the song until eight seconds into its last line. */
 static boolean during(LyricLines l,long now){
  return now>=-3000&&now<=LyricWords.of(l).last()+8000;
 }
 /** Where the song may have begun, in presentation milliseconds. */
 static LyricTracker.Range range(LyricTitles.Title t,LyricTitles.Timing g,long cue,long length){
  if(cue!=Long.MIN_VALUE)return new LyricTracker.Range(cue-45000,cue+30000,cue-17000,cue+3000,2000);
  if(!t.began)return LyricTracker.Range.flat(t.at-length,Math.max(t.at-length+10000,Math.min(t.at+10000,t.before)));
  return new LyricTracker.Range(t.at-g.late-25000,t.at-g.early+25000,t.at-g.late,t.at-g.early,g.spread);
 }
 private void fit(LyricTitles.Timing g){
  LyricTitles.Title t=song;List<LyricLines> lines=found;List<float[]> songs=sung;long longest=0;
  for(LyricLines l:lines)longest=Math.max(longest,l.time(l.size()-1)+30000);
  LyricTracker.Range r=range(t,g,cue,longest);final int generation=breaks;busy=true;
  final LyricTracker.Range near=kept!=null&&LyricPlaces.row(kept,found)!=null&&r.spread>0?LyricPlaces.around(r,kept.off):r; // the singing is looked for there; what is heard still begins with this song
  String key=LyricMemory.key(t.artist,t.title);
  worker.execute(()->{
   LyricTracker.Fit f=null;long began=SystemClock.elapsedRealtime(),listened=0;
   try{
    // Leave out the song before. A song that was on when we tuned in has none.
    int b=voice==null||voiceGeneration!=generation?0:voice.size(),from=b==0?0:voice.at((t.began||r.spread>0?Math.max(r.lo,r.a):t.at)*1000);
    listened=(b-from)/LyricVoice.RATE;
    if(b>from){
     note=new Note(key,voice.time(from),r.spread>0&&voice.time(0)/1000<=Math.max(r.lo,r.a)?r:null);memory.open(key);boolean moved=memory.hear(voice,from,b,lines);
     float[] now=voice.sung(from,b);
     LyricMemory.Heard all=memory.with(now,voice.time(from)/1000);
     if(!moved&&all.voice.length>=LEAST*LyricVoice.RATE)f=LyricTracker.fit(all.voice,all.at,songs,lines,r.spread<=0&&memory.known()?memory.began():near);
    }
   }catch(RuntimeException ignored){}
   LyricTracker.Fit fit=f;long seconds=listened;cost=SystemClock.elapsedRealtime()-began;
   h.post(()->{
    // At most a twentieth of one core, however slow the device.
    busy=false;next=SystemClock.elapsedRealtime()+Math.max(EVERY,20*cost);
    if(!open||!LyricMode.on(a)||song!=t||songs!=sung||generation!=a.lyricMode.ear.breaks||over)return;
    if(fit==null){doubt();return;}
    double sure=fit.sure();android.util.Log.d("Lyrics","heard "+seconds+" s, sure "+Math.round(100*sure)+"%, "+cost+" ms");if(dev)heard=" · "+seconds+" s "+Math.round(100*sure)+"%";LyricLines l=lines.get(fit.lyrics);long at=a.lyricMode.ear.heard();
    if(r.spread>0&&(!l.rival||l.guess))lean(fit,l,said(g),seconds);
    if(!gate.pass(fit,l))shown=null;
    else if(at==Long.MIN_VALUE||!during(l,at-fit.start))doubt();
    else{start=fit.start;shown=l;if(!picked){placed=l;best=start;}}
    tick();
   });
  });
 }
 private void ask(LyricTitles.Title t,String mount,int attempt){
  LyricCall c=call=new LyricCall(()->open&&LyricMode.on(a));
  net.execute(()->{
   List<LyricLines> l=Collections.emptyList();boolean error=false;String bad="";long began=0;
   try{l=LyricSource.find(t.artist,t.title,c);}catch(Exception e){error=true;bad=LyricSource.why(c.detail,e)+", "+Guide.network(a);c.detail=c.detail+" · "+e.getClass().getSimpleName();}
   if(!l.isEmpty()&&!l.get(0).untimed&&mount!=null)try{began=LyricCue.began(mount,t.artist,t.title,c);}catch(Exception none){}
   List<float[]> m=new ArrayList<>();for(LyricLines x:l)m.add(LyricTracker.sung(x,1200));
   List<LyricLines> got=l;boolean failed=error;long since=began;String reason=bad;
   h.post(()->{
    if(!open||call!=c)return;
    if(failed){failures++;why=reason;}
    if(failed&&attempt<TRIES){ // on the road the connection may be back later in the song
     h.postDelayed(()->{if(open&&call==c)ask(t,mount,attempt+1);},20000);if(attempt>=2){rows=c.detail;answer=FAILED;tick();}return;
    }
    cue(since);if(mount!=null&&!got.isEmpty()&&!got.get(0).untimed&&cue==Long.MIN_VALUE)again(t,mount,c,1);
    rows=c.detail;answer=!got.isEmpty()?FOUND:failed?FAILED:NONE;found=got;sung=m;tick();
   });
  });
 }
 /** The log can be 22 seconds behind the song, later than its title is heard. So it is asked again, while this song is on. */
 private void again(LyricTitles.Title t,String mount,LyricCall c,int attempt){
  if(attempt>ASKS)return;
  h.postDelayed(()->{
   if(!open||call!=c)return;
   net.execute(()->{
    long began=0;try{began=LyricCue.began(mount,t.artist,t.title,c);}catch(Exception none){}
    final long since=began;h.post(()->{if(!open||call!=c)return;cue(since);if(cue==Long.MIN_VALUE)again(t,mount,c,attempt+1);else tick();});
   });
  },WAIT);
 }
 private void cue(long since){
  long buffered=a.p.getTotalBufferedDuration();cue=cue(since,a.lyricMode.ear.heard(),a.p.getCurrentLiveOffset(),buffered,SystemClock.elapsedRealtime());
  logged=near(cue,buffered);
 }
 /** With this much in the buffer the player may have stopped loading, and then its end is no longer the present. */
 static boolean near(long cue,long buffered){return cue!=Long.MIN_VALUE&&buffered<30000;}
 /**
  * The log's time as a place in the sound. HLS says how far behind the present we are. A plain stream, such as Suria FM's,
  * is sent as it happens, so there the end of the buffer is about the present. The range around it is wide, and the singing must confirm it.
  */
 static long cue(long since,long speaker,long behind,long buffered,long now){
  if(behind==androidx.media3.common.C.TIME_UNSET)behind=buffered;long ago=now-since;
  return since==0||speaker==Long.MIN_VALUE||behind<0||behind>900000||ago<-30000||ago>1200000?Long.MIN_VALUE:speaker+behind-ago;
 }
 /** The history's ID of the song that the engine is at; empty while the two are not at the same one. */
 private String id(){return song==null||!song.song()?"":a.history.play(a,song.artist,song.title);}
 private LyricLog.Play play;private int had;private int failures;private String why="";
 /** What is noted of this play; null when the history has no row for it yet. */
 private LyricLog.Play play(){String i=id();if(i.isEmpty())return null;if(play==null||!play.id.equals(i)){play=LyricLog.play(a,i);had=a.reconnects;}return play;}
 /** A screen says that it got this line. */
 void sent(boolean car,int line){LyricLog.Play p=play();if(p!=null)p.sent(car,line);}
 private void note(int how){
  LyricLog.Play p=play();if(p==null)return;
  if(answer!=ASKING)p.state=answer==FAILED?"failed":answer==NONE||found.isEmpty()?"none":found.get(0).untimed?"untimed":how==LyricSheet.FREE?found.get(0).rival&&!found.get(0).guess?"differ":"start"
   :picked?"tapped":shown!=null?"sung":song.exact?"exact":"title";
  if(a.reconnects>had)p.drops+=a.reconnects-had;had=a.reconnects;p.failures+=failures;failures=0;if(!why.isEmpty())p.why=why;p.rows=answer==NONE?LyricSource.none(rows):"";
  p.link=LyricLog.Play.then(p.link,LyricSide.plain(a.stream)!=null?"HLS":"ICY");p.net=LyricLog.Play.then(p.net,way+(saving?" · Data Saver":""));p.car(a.lyricCar.connected!=0&&a.lyricCar.follow==this);LyricLog.note(a,p);
 }
 /** What to tell the listener while there are no lyrics; empty when there is nothing to tell. */
 static String message(boolean station,boolean song,int answer){
  boolean ms=Library.ms;
  if(!station)return ms?"Lirik belum tersedia untuk stesen ini":"Lyrics are not available for this station yet";
  if(!song||answer==FOUND)return "";              // talk, news or advertisements; or they are up
  if(answer==ASKING)return ms?"Mencari lirik…":"Looking for lyrics…";
  if(answer==NONE)return ms?"Maaf, kami belum ada lirik untuk lagu ini":"Sorry, we don't have lyrics for this song yet";
  return ms?"Maaf, lirik tidak dapat dimuatkan sekarang":"Sorry, lyrics can't be loaded right now";
 }
 /** Says it for a while, once for each song and station; after that Ambient looks as it always does. */
 private void say(String s){
  long now=SystemClock.elapsedRealtime();String of=(a.item==null?"":a.item.u)+"\n"+(song==null?"":song.artist+"\n"+song.title);
  if(!s.equals(said)||!of.equals(saidOf)){said=s;saidOf=of;saidAt=now;}
  screen.state(now-saidAt<SAY?s:"");
 }
 /** Milliseconds: a message stays up; a finger comes after the ear; lyrics stay after their last line. */
 static final int TRIES=14;                       // of a look-up that fails, 20 s apart
 static final int SAY=20000,LATER=800,END=15000,LONGEST=600000;
 /** On Suria FM a song is heard this long after the log says it began, see QA/lyrics; and how often and how far apart the log is asked again. */
 static final int LOGGED=1500,ASKS=6,WAIT=8000;
 private String said="",saidOf="";private long saidAt;
}
