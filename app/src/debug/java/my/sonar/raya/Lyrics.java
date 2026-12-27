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
 static final double SHOW=.9,KEEP=.6;
 static volatile byte[] model;
 static final int EVERY=5000,LEAST=20,BLOCKS=200; // 200 blocks are ten seconds and 1.3 MB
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
 private Gate gate=new Gate();
 // For testers: what it is doing, and what it costs.
 private int answer;private double sure;private long heardFor;private volatile long cost;
 private static final int ASKING=0,NONE=1,FOUND=2,FAILED=3;

 Lyrics(Audio service,Screen s){a=service;screen=s;}
 private static ExecutorService thread(String name){return Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,name);t.setPriority(Thread.MIN_PRIORITY);return t;});}

 void open(){
  if(open||!Trial.on(a))return;open=true;breaks=a.trial.ear.breaks;
  worker.execute(()->{try{if(model==null)model=Library.read(a.getAssets().open("voice.bin"),65536);voice=new LyricVoice(model);}catch(Exception e){voice=null;}});
  tick();
 }
 void close(){
  if(!open)return;open=false;if(a.trial.ear.out==tap)a.trial.ear.out=null;h.removeCallbacksAndMessages(null);
  if(call!=null)call.cancel();net.shutdownNow();worker.shutdownNow();synchronized(queue){queue.clear();}show(null);
 }
 private void show(LyricLines l){if(shown!=l){shown=l;screen.lyrics(l);}}

 /** On the player's thread: only puts the block in a queue of fixed length. When this device cannot keep up, the oldest go. */
 private void hear(float[] pcm,long at){
  synchronized(queue){if(queue.size()>=BLOCKS)queue.poll();queue.add(new Block(pcm,at));if(draining)return;draining=true;}
  try{worker.execute(this::drain);}catch(RejectedExecutionException closed){}
 }
 private void drain(){
  while(open){
   Block b;synchronized(queue){b=queue.poll();if(b==null){draining=false;return;}}
   if(voice!=null)voice.add(b.pcm,b.at);
  }
 }

 private void tick(){
  h.removeCallbacks(tick);if(!open)return;
  if(Audio.live!=a){close();return;}             // the player's service is gone
  LyricTitles titles=a.trial.titles;LyricEar ear=a.trial.ear;
  LyricTitles.Timing g=a.item==null||a.item.k!=0?null:LyricTitles.timing(a.stream);
  LyricEar.Out want=g==null?null:tap;if(ear.out!=want)ear.out=want;
  // After a break in the sound nothing known about times holds any more.
  if(breaks!=ear.breaks){breaks=ear.breaks;titles.restart();}
  LyricTitles.Title t=g==null?null:titles.current();
  if(t!=song){
   if(call!=null)call.cancel();call=null;
   song=t;found=Collections.emptyList();sung=Collections.emptyList();cue=Long.MIN_VALUE;gate=new Gate();next=0;answer=ASKING;sure=0;heardFor=0;show(null);
   if(t!=null&&t.song())ask(t,g.triton,0);
  }
  long wait=500,at=ear.heard();
  if(at==Long.MIN_VALUE||g==null||over(g))show(null);
  else if(song!=null&&!sung.isEmpty()){
   if(!busy&&SystemClock.elapsedRealtime()>=next&&at!=fittedAt){fittedAt=at;fit(g);} // nothing new is heard while paused
   if(shown!=null&&!during(shown,at-start))show(null);
   if(shown!=null){
    long now=at-start;int i=shown.indexAt(now);screen.line(i<0||shown.text(i).isEmpty()?-1:i);
    long then=shown.nextAfter(now);if(then!=Long.MAX_VALUE&&a.p.isPlaying())wait=Math.max(30,Math.min(500,then-now));
   }
  }
  screen.state(state(g));h.postDelayed(tick,wait);
 }
 /** Lyrics come up once two sure fits in a row agree on the start, and stay while the fit is fair. */
 static final class Gate {
  private long before=Long.MIN_VALUE;
  boolean pass(double sure,long start,boolean up){
   boolean twice=sure>=SHOW&&before!=Long.MIN_VALUE&&Math.abs(before-start)<=500;before=sure>=SHOW?start:Long.MIN_VALUE;
   return up?sure>=KEEP:twice;
  }
 }
 /** True from shortly before the song until eight seconds into its last line. */
 static boolean during(LyricLines l,long now){
  int end=l.size()-1;while(end>0&&l.text(end).isEmpty())end--;
  return now>=-3000&&now<=l.time(end)+8000;
 }
 /** The next song may have begun, by a title that is downloaded but not heard yet. */
 private boolean over(LyricTitles.Timing g){
  long in=LyricTitles.change(a.p.getCurrentManifest(),a.p.getCurrentPosition(),song);return in>=0&&in<=g.late;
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
    if(!open||song!=t||songs!=sung||breaks!=a.trial.ear.breaks)return;
    heardFor=seconds;if(fit==null){gate=new Gate();show(null);return;}
    sure=fit.sure();LyricLines l=lines.get(fit.lyrics);long at=a.trial.ear.heard();
    boolean pass=gate.pass(sure,fit.start,shown!=null);
    if(at!=Long.MIN_VALUE&&during(l,at-fit.start)&&pass){start=fit.start;show(l);tick();}
    else if(sure<KEEP)show(null);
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
 private String state(LyricTitles.Timing g){
  boolean ms=Library.ms;
  if(g==null)return ms?"Lirik: stesen ini tidak termasuk":"Lyrics: not for this station";
  if(song==null||!song.song())return ms?"Lirik: menunggu tajuk lagu":"Lyrics: waiting for a song title";
  if(answer!=FOUND)return answer==ASKING?(ms?"Lirik: mencari":"Lyrics: searching"):answer==NONE?(ms?"Lirik: tiada untuk lagu ini":"Lyrics: none for this song"):(ms?"Lirik: carian gagal":"Lyrics: search failed");
  return (ms?"Lirik: dengar ":"Lyrics: heard ")+heardFor+" s • "+(ms?"yakin ":"sure ")+Math.round(100*sure)+"% • "+cost+" ms";
 }
}
