package my.sonar.raya;
import android.content.Context;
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
 static final int EVERY=5000,LEAST=20;
 final Audio a;final Screen screen;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable tick=this::tick;
 private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"lyrics");t.setPriority(Thread.MIN_PRIORITY);return t;});
 private LyricVoice voice;                       // worker thread only
 private boolean busy;private long fitted,fittedAt;
 private boolean open;
 private LyricTitles.Title song;private List<LyricLines> found=Collections.emptyList();private List<float[]> sung=Collections.emptyList();
 private long cue=Long.MIN_VALUE;                // where Triton's log puts the start, when it has it
 private LyricLines shown;private long start;
 // For testers: what it is doing, and what it costs.
 private int answer;private double sure;private long heardFor;private volatile long cost;
 private static final int ASKING=0,NONE=1,FOUND=2,FAILED=3;
 private String state(){
  boolean ms=Library.ms;
  if(a.item==null||LyricTitles.timing(a.stream)==null)return ms?"Lirik: stesen ini tidak termasuk":"Lyrics: not for this station";
  if(song==null||!song.song())return ms?"Lirik: menunggu tajuk lagu":"Lyrics: waiting for a song title";
  if(answer!=FOUND)return answer==ASKING?(ms?"Lirik: mencari":"Lyrics: searching"):answer==NONE?(ms?"Lirik: tiada untuk lagu ini":"Lyrics: none for this song"):(ms?"Lirik: carian gagal":"Lyrics: search failed");
  return (ms?"Lirik: dengar ":"Lyrics: heard ")+heardFor+" s • "+(ms?"yakin ":"sure ")+Math.round(100*sure)+"% • "+cost+" ms";
 }

 Lyrics(Audio service,Screen s){a=service;screen=s;}
 static boolean dev(Context c){return c.getPackageName().endsWith(".dev");}
 /** Only the Dev build, and only once switched on: the source states no licence for the lyrics themselves. */
 static boolean on(Context c){return dev(c)&&c.getSharedPreferences("sona",0).getBoolean("lyrics",false);}

 void open(){
  if(open||!on(a))return;open=true;
  worker.execute(()->{try{if(model==null)model=Library.read(a.getAssets().open("voice.bin"),65536);voice=new LyricVoice(model);}catch(Exception e){voice=null;}});
  a.ear.out=(pcm,at,fresh)->{try{worker.execute(()->{if(voice!=null)voice.add(pcm,at,fresh);});}catch(RejectedExecutionException closed){}};
  tick();
 }
 void close(){if(!open)return;open=false;a.ear.out=null;h.removeCallbacksAndMessages(null);worker.shutdownNow();show(null);}
 private void show(LyricLines l){if(shown!=l){shown=l;screen.lyrics(l);}}

 private void tick(){
  h.removeCallbacks(tick);if(!open)return;
  LyricTitles.Title t=a.item==null||a.item.k!=0||LyricTitles.timing(a.stream)==null?null:a.titles.current();
  if(t!=song){
   song=t;found=Collections.emptyList();sung=Collections.emptyList();cue=Long.MIN_VALUE;fitted=0;answer=ASKING;sure=0;heardFor=0;show(null);
   if(t!=null&&t.song())ask(t,0);
  }
  long wait=500,at=a.heard();
  if(song!=null&&!sung.isEmpty()&&at!=Long.MIN_VALUE){
   if(!busy&&SystemClock.elapsedRealtime()-fitted>=EVERY&&at!=fittedAt){fittedAt=at;fit();} // nothing new is heard while paused
   if(shown!=null){
    long now=at-start;int i=shown.indexAt(now),end=shown.size()-1;while(end>0&&shown.text(end).isEmpty())end--;
    screen.line(i<0||shown.text(i).isEmpty()||i>=end&&now>shown.time(end)+8000?-1:i);
    long next=shown.nextAfter(now);if(next!=Long.MAX_VALUE&&a.p.isPlaying())wait=Math.max(30,Math.min(500,next-now));
   }
  }
  screen.state(state());h.postDelayed(tick,wait);
 }
 /** Where the song may have begun, in presentation milliseconds. */
 static LyricTracker.Range range(LyricTitles.Title t,LyricTitles.Timing g,long cue,long length){
  if(cue!=Long.MIN_VALUE)return new LyricTracker.Range(cue-45000,cue+30000,cue-17000,cue+3000,2000);
  if(!t.began)return LyricTracker.Range.flat(t.at-length,t.at+10000);
  return new LyricTracker.Range(t.at-g.late-25000,t.at-g.early+25000,t.at-g.late,t.at-g.early,g.spread);
 }
 private void fit(){
  LyricTitles.Title t=song;List<LyricLines> lines=found;List<float[]> songs=sung;long longest=0;
  for(LyricLines l:lines)longest=Math.max(longest,l.time(l.size()-1)+30000);
  LyricTitles.Timing g=LyricTitles.timing(a.stream);if(g==null)return; // the station is changing
  LyricTracker.Range r=range(t,g,cue,longest);
  busy=true;fitted=SystemClock.elapsedRealtime();
  worker.execute(()->{
   LyricTracker.Fit f=null;long began=SystemClock.elapsedRealtime(),listened=0;
   try{
    // Leave out the song before. A song that was on when we tuned in has none.
    int b=voice==null?0:voice.size(),from=voice==null?0:voice.at((t.began||r.spread>0?Math.max(r.lo,r.a):t.at)*1000);
    listened=(b-from)/LyricVoice.RATE;
    if(b-from>=LEAST*LyricVoice.RATE)f=LyricTracker.fit(voice.sung(from,b),voice.time(from)/1000,songs,r);
   }catch(RuntimeException ignored){}
   LyricTracker.Fit fit=f;long seconds=listened;cost=SystemClock.elapsedRealtime()-began;
   h.post(()->{
    busy=false;if(!open||song!=t||songs!=sung)return;heardFor=seconds;if(fit==null)return;sure=fit.sure;
    if(fit.sure>=SHOW||shown==lines.get(fit.lyrics)&&fit.sure>=KEEP){start=fit.start;show(lines.get(fit.lyrics));tick();}
    else if(fit.sure<KEEP)show(null);
   });
  });
 }
 private void ask(LyricTitles.Title t,int attempt){
  LyricTitles.Timing g=LyricTitles.timing(a.stream);String mount=g==null?null:g.triton;
  Library.io.execute(()->{
   List<LyricLines> l=Collections.emptyList();boolean again=false,error=false;long began=0;
   try{l=LyricSource.find(t.artist,t.title);}catch(Exception e){error=true;again=attempt<2;}
   if(!l.isEmpty()&&mount!=null)try{began=LyricCue.began(mount,t.artist,t.title);}catch(Exception none){}
   List<float[]> m=new ArrayList<>();for(LyricLines x:l)m.add(LyricTracker.sung(x,1200));
   List<LyricLines> got=l;boolean retry=again,failed=error;long since=began;
   h.post(()->{
    if(!open||song!=t)return;
    if(retry){h.postDelayed(()->{if(open&&song==t)ask(t,attempt+1);},20000);return;}
    // What the server sent last is what goes out now, so the end of the buffer is the present.
    if(since>0&&a.heard()!=Long.MIN_VALUE)cue=a.heard()+a.p.getTotalBufferedDuration()-since;
    answer=!got.isEmpty()?FOUND:failed?FAILED:NONE;found=got;sung=m;tick();
   });
  });
 }
}
