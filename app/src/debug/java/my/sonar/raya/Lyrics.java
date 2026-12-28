package my.sonar.raya;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
/**
 * Lyrics in time with the radio, for Ambient mode only. The title says which song and roughly when it began; how well the
 * lyric lines fit the singing heard since then says exactly when. Nothing is shown until that fit is clear.
 * It listens to the audio on its way to the speaker, never the microphone, and leaves the player alone.
 */
final class Lyrics {
 interface Screen {void lyrics(LyricLines l);void line(int i);void state(String s);}
 static volatile byte[] model;
 static final int EVERY=5000,LEAST=20,BLOCKS=200,TURN=40; // 200 blocks are ten seconds and 1.3 MB
 private static final class Block {final float[] pcm;final long at;Block(float[] p,long t){pcm=p;at=t;}}
 final Audio a;final Screen screen;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable tick=this::tick;
 private final ExecutorService worker=thread("lyrics"),net=thread("lyrics-net");
 final ArrayDeque<Block> queue=new ArrayDeque<>();private boolean draining; // both under the queue's lock
 private final LyricEar.Out tap=this::hear;
 private volatile boolean open;
 private LyricVoice voice;                       // worker thread only
 private boolean busy;private long next,fittedAt;
 private int breaks;
 private LyricTitles.Title song;private List<LyricLines> found=Collections.emptyList();private List<float[]> sung=Collections.emptyList();
 private LyricCall call;
 private long cue=Long.MIN_VALUE;                // where Triton's log puts the start, when it has it
 private LyricLines shown;private long start;
 private LyricGate gate=new LyricGate();
 private LyricTitles.Edge edge=new LyricTitles.Edge();private boolean over; // the next song may have begun
 private int answer;private long heardFor;private volatile long cost;
 static final int ASKING=0,NONE=1,FOUND=2,FAILED=3;

 Lyrics(Audio service,Screen s){a=service;screen=s;}
 private static ExecutorService thread(String name){return Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,name);t.setPriority(Thread.MIN_PRIORITY);return t;});}

 void open(){
  if(open||!Trial.on(a))return;open=true;breaks=a.trial.ear.breaks;a.trial.ear.broken=false;
  worker.execute(()->{try{if(model==null)model=Library.read(a.getAssets().open("voice.bin"),65536);voice=new LyricVoice(model);}catch(Exception e){voice=null;}});
  tick();
 }
 void close(){
  if(!open)return;open=false;if(a.trial.ear.out==tap)a.trial.ear.out=null;h.removeCallbacksAndMessages(null);
  if(call!=null)call.cancel();net.shutdownNow();worker.shutdownNow();synchronized(queue){queue.clear();}show(null);screen.state("");
 }
 private void show(LyricLines l){if(shown!=l){shown=l;screen.lyrics(l);}}
 /** Down, and two new fits must agree before they come back. */
 private void hide(){show(null);gate=new LyricGate();}

 /** On the player's thread: only puts the block in a queue of fixed length. When this device cannot keep up, the oldest go. */
 private void hear(float[] pcm,long at){
  synchronized(queue){if(queue.size()>=BLOCKS)queue.poll();queue.add(new Block(pcm,at));if(draining)return;draining=true;}
  try{worker.execute(this::drain);}catch(RejectedExecutionException closed){}
 }
 /** Two seconds of sound at a time, so that a fit gets its turn even when this device can hardly keep up. */
 private void drain(){
  for(int i=0;i<TURN&&open;i++){
   Block b;synchronized(queue){b=queue.poll();if(b==null){draining=false;return;}}
   try{if(voice!=null)voice.add(b.pcm,b.at);}catch(RuntimeException fault){voice=null;a.trial.ear.broken=true;}
  }
  try{worker.execute(this::drain);}catch(RejectedExecutionException closed){}
 }

 private void tick(){
  h.removeCallbacks(tick);if(!open)return;
  if(Audio.live!=a||!Trial.on(a)){close();return;} // the player's service is gone, or it was switched off
  LyricTitles titles=a.trial.titles;LyricEar ear=a.trial.ear;
  LyricTitles.Timing g=a.item==null||a.item.k!=0?null:LyricTitles.timing(a.stream);
  LyricEar.Out want=g==null||ear.broken?null:tap;if(ear.out!=want)ear.out=want;
  // After a break in the sound nothing known about times holds any more.
  if(breaks!=ear.breaks){breaks=ear.breaks;titles.restart();}
  LyricTitles.Title t=g==null?null:titles.current();
  if(t!=song){
   if(call!=null)call.cancel();call=null;
   song=t;found=Collections.emptyList();sung=Collections.emptyList();cue=Long.MIN_VALUE;edge=new LyricTitles.Edge();next=0;answer=ASKING;heardFor=0;hide();
   if(t!=null&&t.song())ask(t,g.triton,0);
  }
  long wait=500,at=ear.heard();
  over=g!=null&&edge.over(LyricTitles.change(a.p.getCurrentManifest(),a.p.getCurrentPosition(),song),g.late,SystemClock.elapsedRealtime());
  if(at==Long.MIN_VALUE||g==null||ear.broken||over)hide();
  else if(song!=null&&!sung.isEmpty()){
   if(!busy&&SystemClock.elapsedRealtime()>=next&&at!=fittedAt){fittedAt=at;fit(g);} // nothing new is heard while paused
   if(shown!=null&&!during(shown,at-start))hide();
   if(shown!=null){
    long now=at-start;screen.line(LyricWords.of(shown).at(now));
    long then=shown.nextAfter(now);if(then!=Long.MAX_VALUE&&a.p.isPlaying())wait=Math.max(30,Math.min(500,then-now));
   }
  }
  say(message(g!=null,a.trial.ear.broken,song!=null&&song.song()&&!over,answer,shown!=null,heardFor));h.postDelayed(tick,wait);
 }
 /** True from shortly before the song until eight seconds into its last line. */
 static boolean during(LyricLines l,long now){
  return now>=-3000&&now<=LyricWords.of(l).last()+8000;
 }
 /** Where the song may have begun, in presentation milliseconds. */
 static LyricTracker.Range range(LyricTitles.Title t,LyricTitles.Timing g,long cue,long length){
  if(cue!=Long.MIN_VALUE)return new LyricTracker.Range(cue-45000,cue+30000,cue-17000,cue+3000,2000);
  if(!t.began)return LyricTracker.Range.flat(t.at-length,t.at+10000);
  return new LyricTracker.Range(t.at-g.late-25000,t.at-g.early+25000,t.at-g.late,t.at-g.early,g.spread);
 }
 private void fit(LyricTitles.Timing g){
  LyricTitles.Title t=song;List<LyricLines> lines=found;List<float[]> songs=sung;long longest=0;
  for(LyricLines l:lines)longest=Math.max(longest,l.time(l.size()-1)+30000);
  LyricTracker.Range r=range(t,g,cue,longest);busy=true;
  worker.execute(()->{
   LyricTracker.Fit f=null;long began=SystemClock.elapsedRealtime(),listened=0;
   try{
    // Leave out the song before. A song that was on when we tuned in has none.
    int b=voice==null?0:voice.size(),from=voice==null?0:voice.at((t.began||r.spread>0?Math.max(r.lo,r.a):t.at)*1000);
    listened=(b-from)/LyricVoice.RATE;
    if(b-from>=LEAST*LyricVoice.RATE)f=LyricTracker.fit(voice.sung(from,b),voice.time(from)/1000,songs,lines,r);
   }catch(RuntimeException ignored){}
   LyricTracker.Fit fit=f;long seconds=listened;cost=SystemClock.elapsedRealtime()-began;
   h.post(()->{
    // At most a twentieth of one core, however slow the device.
    busy=false;next=SystemClock.elapsedRealtime()+Math.max(EVERY,20*cost);
    if(!open||!Trial.on(a)||song!=t||songs!=sung||breaks!=a.trial.ear.breaks||over)return;
    heardFor=seconds;if(fit==null){hide();return;}
    double sure=fit.sure();android.util.Log.d("Lyrics","heard "+seconds+" s, sure "+Math.round(100*sure)+"%, "+cost+" ms");LyricLines l=lines.get(fit.lyrics);long at=a.trial.ear.heard();
    if(!gate.pass(sure,l,fit.start))show(null);
    else if(at==Long.MIN_VALUE||!during(l,at-fit.start))hide();
    else{start=fit.start;show(l);tick();}
   });
  });
 }
 private void ask(LyricTitles.Title t,String mount,int attempt){
  LyricCall c=call=new LyricCall(()->open&&Trial.on(a));
  net.execute(()->{
   List<LyricLines> l=Collections.emptyList();boolean error=false;long began=0;
   try{l=LyricSource.find(t.artist,t.title,c);}catch(Exception e){error=true;}
   if(!l.isEmpty()&&mount!=null)try{began=LyricCue.began(mount,t.artist,t.title,c);}catch(Exception none){}
   List<float[]> m=new ArrayList<>();for(LyricLines x:l)m.add(LyricTracker.sung(x,1200));
   List<LyricLines> got=l;boolean failed=error;long since=began;
   h.post(()->{
    if(!open||call!=c)return;
    if(failed&&attempt<2){h.postDelayed(()->{if(open&&call==c)ask(t,mount,attempt+1);},20000);return;}
    // What the server sent last is about what goes out now, so the end of the buffer is about the present. The singing must confirm it.
    if(since!=0&&a.trial.ear.heard()!=Long.MIN_VALUE)cue=a.trial.ear.heard()+a.p.getTotalBufferedDuration()-(SystemClock.elapsedRealtime()-since);
    answer=!got.isEmpty()?FOUND:failed?FAILED:NONE;found=got;sung=m;tick();
   });
  });
 }
 /** What to tell the listener while no lyrics are up; empty when there is nothing to tell. */
 static String message(boolean station,boolean broken,boolean song,int answer,boolean up,long heard){
  boolean ms=Library.ms;
  if(up)return "";
  if(!station)return ms?"Lirik belum tersedia untuk stesen ini":"Lyrics are not available for this station yet";
  if(!song)return "";                             // talk, news or advertisements
  if(broken)return ms?"Lirik terganggu. Buka semula Ambien untuk cuba lagi":"Lyrics stopped working. Open Ambient again to retry";
  if(answer==ASKING)return ms?"Mencari lirik…":"Looking for lyrics…";
  if(answer==NONE)return ms?"Maaf, kami belum ada lirik untuk lagu ini":"Sorry, we don't have lyrics for this song yet";
  if(answer==FAILED)return ms?"Maaf, lirik tidak dapat dimuatkan sekarang":"Sorry, lyrics can't be loaded right now";
  if(heard<LATE)return ms?"Menyelaraskan lirik dengan lagu…":"Matching the lyrics to the song…";
  return ms?"Maaf, lirik lagu ini belum dapat diselaraskan":"Sorry, we couldn't match the lyrics to this song";
 }
 /** Says it for a while, once for each song and station; after that Ambient looks as it always does. */
 private void say(String s){
  long now=SystemClock.elapsedRealtime();String of=(a.item==null?"":a.item.u)+"\n"+(song==null?"":song.artist+"\n"+song.title);
  if(!s.equals(said)||!of.equals(saidOf)){said=s;saidOf=of;saidAt=now;}
  screen.state(now-saidAt<SAY?s:"");
 }
 static final int SAY=20000,LATE=150;             // milliseconds; seconds of the song
 private String said="",saidOf="";private long saidAt;
}
