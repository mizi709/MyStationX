package my.sonar.raya;
import static org.junit.Assert.*;
import android.app.Application;
import android.content.Context;
import android.os.Looper;
import android.view.*;
import androidx.media3.common.*;
import androidx.media3.extractor.metadata.icy.IcyInfo;
import androidx.media3.extractor.metadata.id3.TextInformationFrame;
import com.google.common.collect.ImmutableList;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
/** Lyrics in Ambient mode. All lyrics here are made up; real broadcasts are replayed by QA/lyrics outside the repository. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w960dp-h540dp-land-xhdpi",application=Application.class)
public class LyricsTest{
 // ---- what is said and when
 static LyricLines song(int seed,int n){
  Random r=new Random(seed);StringBuilder b=new StringBuilder();double t=12+r.nextInt(8);
  for(int i=0;i<n;i++){
   int c=(int)(t*100);b.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]",c/6000,c/100%60,c%100));int w=3+r.nextInt(6);
   for(int k=0;k<w;k++)b.append((char)('a'+r.nextInt(26))).append((char)('a'+r.nextInt(26))).append("a ");
   b.append('\n');t+=w*.35+.3+r.nextInt(5)+(i%8==7?9:0);
  }
  return LyricLines.parse(b.toString());
 }
 /** What a fair voice detector gives for this song: right on average, but noisy. */
 static float[] heard(LyricLines l,double from,double seconds,int seed){
  float[] m=LyricTracker.sung(l,3000),r=new float[(int)(seconds*20)];Random n=new Random(seed);double drift=0;
  for(int i=0;i<r.length;i++){int k=(int)Math.floor((from+i/20.)*10);drift=.9*drift+.35*n.nextGaussian();r[i]=(float)(((k<0||k>=m.length||m[k]<=.2?0:1)-.5)*1.6+drift);}
  return r;
 }
 @Test public void findsTheStartOfASongFromItsTitle(){
  int shown=0;
  for(int seed=0;seed<20;seed++){
   LyricLines l=song(seed,40);long start=5_000_000+seed*137;
   float[] h=heard(l,0,130,seed);
   LyricTracker.Range r=new LyricTracker.Range(start-40000,start+40000,start-4000,start+5000,1000);
   LyricTracker.Fit f=LyricTracker.fit(h,start,Collections.singletonList(LyricTracker.sung(l,1200)),r);
   if(f.sure>=Lyrics.SHOW){shown++;assertEquals("seed "+seed,start,f.start,400);}
  }
  assertTrue(shown+" of 20",shown>=18);
 }
 @Test public void findsTheStartAfterTuningInHalfway(){
  int shown=0;
  for(int seed=0;seed<20;seed++){
   LyricLines l=song(seed,40);long start=9_000_000;double in=70+seed*2;
   LyricTracker.Fit f=LyricTracker.fit(heard(l,in,140,seed),start+(long)(in*1000),Collections.singletonList(LyricTracker.sung(l,1200)),LyricTracker.Range.flat(start+(long)(in*1000)-300000,start+(long)(in*1000)+10000));
   if(f.sure>=Lyrics.SHOW){shown++;assertEquals("seed "+seed,start,f.start,400);}
  }
  assertTrue(shown+" of 20",shown>=15);
 }
 @Test public void noiseAndTheWordsOfAnotherSongStayHidden(){
  int shown=0;
  for(int seed=0;seed<60;seed++){
   LyricLines l=song(seed,40);float[] h=seed%2==0?heard(song(seed+500,40),0,130,seed):heard(LyricLines.parse("[00:00]"),0,130,seed);
   LyricTracker.Fit f=LyricTracker.fit(h,100000,Collections.singletonList(LyricTracker.sung(l,1200)),new LyricTracker.Range(60000,140000,96000,105000,1000));
   if(f.sure>=Lyrics.SHOW)shown++;
  }
  assertTrue(shown+" of 60",shown<=3);
 }
 @Test public void picksTheTimingThatFits(){
  LyricLines right=song(3,40),wrong=song(4,40);
  LyricTracker.Fit f=LyricTracker.fit(heard(right,0,130,1),50000,Arrays.asList(LyricTracker.sung(wrong,1200),LyricTracker.sung(right,1200)),new LyricTracker.Range(10000,90000,46000,55000,1000));
  assertEquals(1,f.lyrics);assertEquals(50000,f.start,400);
 }
 @Test public void tooLittleOrNothingGivesNoAnswer(){
  LyricTracker.Range r=LyricTracker.Range.flat(0,1000);
  assertNull(LyricTracker.fit(new float[100],0,Collections.singletonList(new float[2000]),r));
  assertNull(LyricTracker.fit(new float[2000],0,new ArrayList<>(),r));
  assertEquals(0,LyricTracker.sung(LyricLines.parse("[00:01]"),100).length);
 }
 @Test public void countsWordsInEveryScript(){
  assertEquals(4,LyricTracker.words("Don't stop, sayang ku"));assertEquals(5,LyricTracker.words("一二三 ab c"));assertEquals(0,LyricTracker.words(" ♪ - "));
 }

 // ---- the audio on its way to the speaker
 static ByteBuffer tone(double hz,int rate,int channels,int from,int frames,int lead){
  ByteBuffer b=ByteBuffer.allocateDirect(lead+frames*channels*2).order(ByteOrder.nativeOrder());b.position(lead);
  for(int i=0;i<frames;i++)for(int c=0;c<channels;c++)b.putShort((short)(12000*Math.sin(2*Math.PI*hz*(from+i)/rate)));
  b.position(lead);return b;
 }
 @Test public void hearsTheRightPitchAndTimeAtEveryRate(){
  for(int rate:new int[]{16000,22050,24000,32000,44100,48000})for(int channels:new int[]{1,2,6}){
   LyricEar e=new LyricEar();List<float[]> out=new ArrayList<>();List<Long> at=new ArrayList<>();List<Boolean> fresh=new ArrayList<>();
   e.out=(p,t,f)->{out.add(p);at.add(t);fresh.add(f);};e.configure(rate,channels);
   for(int i=0;i<rate*3;i+=1024){ByteBuffer b=tone(440,rate,channels,i,1024,8);int p=b.position(),l=b.limit();e.sample(b,1_000_000_000_000L+i*1000000L/rate);assertEquals(p,b.position());assertEquals(l,b.limit());}
   String name=rate+"/"+channels;assertTrue(name,out.size()>=59);
   int up=0;float last=0,top=0;
   for(int k=0;k<20;k++){assertEquals(1600,out.get(k).length);for(int i=0;i<800;i++){float x=out.get(k)[i];if(last<0&&x>=0)up++;last=x;top=Math.max(top,Math.abs(x));assertEquals(name,0,out.get(k)[800+i],1e-6f);}}
   assertEquals(name,440,up,2);assertEquals(name,12000/32768f,top,.03f);
   for(int k=0;k<59;k++){assertEquals(name,1_000_000_000_000L+k*50000L,at.get(k),100);assertEquals(name,k==0,fresh.get(k));}
  }
 }
 @Test public void aGapStartsAgainAndSilenceCostsNothing(){
  LyricEar e=new LyricEar();e.configure(48000,2);e.sample(tone(440,48000,2,0,4800,0),0);
  List<Long> at=new ArrayList<>();List<Boolean> fresh=new ArrayList<>();e.out=(p,t,f)->{at.add(t);fresh.add(f);};
  e.sample(tone(440,48000,2,0,4800,0),100000);e.sample(tone(440,48000,2,0,4800,0),900000);
  assertEquals(Arrays.asList(100000L,150000L,900000L,950000L),at);assertEquals(Arrays.asList(true,false,true,false),fresh);
  e.configure(0,2);e.sample(tone(440,48000,2,0,4800,0),1000000);assertEquals(4,at.size());
 }
 @Test public void measuresAPlainTone()throws Exception{
  LyricVoice v=new LyricVoice(null);LyricEar e=new LyricEar();e.out=v::add;e.configure(16000,1);e.sample(tone(1000,16000,1,0,32000,0),0);
  assertEquals(39,v.size());float[] r=v.row(10);int top=0;for(int i=0;i<LyricVoice.BANDS;i++)if(r[i]>r[top])top=i;
  double mel=2595*Math.log10(1+1000/700.),lo=2595*Math.log10(1+80/700.),hi=2595*Math.log10(1+7000/700.);
  assertEquals((mel-lo)/(hi-lo)*25-1,top,.51);assertEquals(500000,v.time(10));assertEquals(10,v.at(500000));assertEquals(11,v.at(500001));assertEquals(39,v.at(99999999));
 }
 @Test public void tellsTheMiddleFromTheSides(){
  // 1 kHz in the middle, 3 kHz only on the left: half of that is shared and half is not.
  LyricVoice v=new LyricVoice(null);LyricEar e=new LyricEar();e.out=v::add;e.configure(48000,2);
  ByteBuffer b=ByteBuffer.allocateDirect(48000*4).order(ByteOrder.nativeOrder());
  for(int i=0;i<48000;i++){double m=8000*Math.sin(2*Math.PI*1000*i/48000.),l=8000*Math.sin(2*Math.PI*3000*i/48000.);b.putShort((short)(m+l)).putShort((short)m);}
  b.flip();e.sample(b,0);float[] r=v.row(8);
  int w=LyricVoice.BANDS+4,mid=band(1000)*LyricVoice.WIDE/LyricVoice.BANDS,left=band(3000)*LyricVoice.WIDE/LyricVoice.BANDS;
  assertTrue(r[w+mid]+" "+r[w+left],r[w+mid]<r[w+left]-1);assertTrue(mid!=left);
 }
 static int band(double hz){double lo=2595*Math.log10(1+80/700.),hi=2595*Math.log10(1+7000/700.);return (int)Math.round((2595*Math.log10(1+hz/700)-lo)/(hi-lo)*25-1);}
 @Test public void theModelInTheAppWorks()throws Exception{
  byte[] m=Library.read(RuntimeEnvironment.getApplication().getAssets().open("voice.bin"),65536);LyricVoice v=new LyricVoice(m);
  Random r=new Random(1);for(int i=0;i<1300;i++){float[] p=new float[1600];for(int k=0;k<1600;k++)p[k]=(float)(.1*r.nextGaussian());v.add(p,i*50000L,i==0);}
  float[] s=v.sung(0,v.size());assertEquals(1299,s.length);for(float x:s)assertTrue(x>=-3.9&&x<=3.9);
  try{new LyricVoice(new byte[100]);fail();}catch(IllegalArgumentException expected){}
 }
 @Test public void aLongSessionForgetsTheOldestHalf(){
  LyricVoice v=new LyricVoice(null);float[] p=new float[1600];int n=LyricVoice.MAX+500;for(int i=0;i<n;i++)v.add(p,i*50000L,i==0);
  assertTrue(v.size()<LyricVoice.MAX);assertEquals((n-2)*50000L,v.time(v.size()-1));
 }

 // ---- titles
 static Metadata icy(String s){return new Metadata(new IcyInfo(new byte[0],s,null));}
 static Metadata hls(String artist,String title){return new Metadata(new TextInformationFrame("TIT2",null,ImmutableList.of(title)),new TextInformationFrame("TPE1",null,ImmutableList.of(artist)));}
 @Test public void notesWhereEachTitleBegins(){
  long[] now={Long.MIN_VALUE};LyricTitles t=new LyricTitles(()->now[0]);
  t.onMetadata(icy("A - One - Two"));assertNull("no sound yet",t.current());
  // A station says it once, before the sound starts. It must not be lost.
  now[0]=1000;assertNotNull(t.current());assertEquals(1000,t.now.at);now[0]=1500;assertEquals(1000,t.current().at);assertEquals("A",t.now.artist);assertEquals("One - Two",t.now.title);assertFalse(t.now.began);assertTrue(t.now.song());
  now[0]=5000;t.onMetadata(icy("A - One - Two"));assertEquals(1000,t.now.at);
  now[0]=9000;t.onMetadata(hls("B","Three"));assertEquals(9000,t.now.at);assertTrue(t.now.began);
  for(String s:new String[]{"","ADBREAK_LENGTH_30000"," - ","News at ten"}){now[0]++;t.onMetadata(icy(s));assertFalse(s,t.now.song());}
  t.onMediaItemTransition(null,0);assertNull(t.now);
  t.onMetadata(hls("B","Three"));assertFalse(t.now.began);t.onPlaybackStateChanged(Player.STATE_IDLE);assertNull(t.now);
  t.onMetadata(new Metadata());assertNull(t.now);
 }
 @Test public void knowsHowEachKindOfStationNamesSongs()throws Exception{
  LyricTitles.Timing era=LyricTitles.timing("https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"),hot=LyricTitles.timing("https://stream.rcs.revma.com/drakdf8mtd3vv/hls.m3u8"),suria=LyricTitles.timing("https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FM.mp3");
  assertTrue(era.late<10000);assertTrue(hot.early>10000);assertEquals("SURIA_FM",suria.triton);assertNull(era.triton);
  assertNull(LyricTitles.timing(null));
  // Exactly the eleven stations the owner chose, by the addresses in the app's own list.
  Set<String> on=new TreeSet<>();for(Library.Item x:Library.seed(RuntimeEnvironment.getApplication()))if(x.k==0&&LyricTitles.timing(x.u)!=null)on.add(x.t);
  assertEquals(new TreeSet<>(Arrays.asList("Suria FM","SINAR","ERA","Hot FM","Kool 101","GEGAR","ZAYAN","MIX","HITZ","LITE","Fly FM")),on);
  LyricTitles.Title t=new LyricTitles.Title("a","b",500000,true);LyricTracker.Range r=Lyrics.range(t,era,Long.MIN_VALUE,200000);
  assertTrue(r.a<500000&&r.b>=500000&&r.lo<r.a&&r.hi>r.b);
  r=Lyrics.range(new LyricTitles.Title("a","b",500000,false),era,Long.MIN_VALUE,200000);assertEquals(300000,r.lo);
  r=Lyrics.range(t,suria,400000,200000);assertTrue(r.a<400000&&r.b>=400000);
 }
 @Test public void readsTritonsLogByTheServersClock(){
  String x="<nowplaying-info-list><nowplaying-info mountName=\"SURIA_FM\" type=\"track\"><property name=\"cue_time_start\"><![CDATA[1000000]]></property><property name=\"cue_title\"><![CDATA[Lagu Satu]]></property></nowplaying-info></nowplaying-info-list>";
  assertEquals(60000,LyricCue.read(x,"LAGU SATU",1060000));assertEquals(0,LyricCue.read(x,"Lagu Dua",1060000));assertEquals(0,LyricCue.read(x,"Lagu Satu",99000000));assertEquals(0,LyricCue.read("",  "Lagu Satu",1));
 }

 // ---- the lyrics source
 static String lrc(int seed){LyricLines l=song(seed,12);StringBuilder b=new StringBuilder();for(int i=0;i<l.size();i++)b.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]%s\n",l.time(i)/60000,l.time(i)/1000%60,l.time(i)%1000/10,l.text(i)));return b.toString();}
 static String row(int id,String artist,String title,String album,String lrc){
  try{return new org.json.JSONObject().put("id",id).put("artistName",artist).put("trackName",title).put("albumName",album).put("duration",200).put("instrumental",false).put("syncedLyrics",lrc==null?org.json.JSONObject.NULL:lrc).toString();}catch(org.json.JSONException e){throw new AssertionError(e);}
 }
 @Test public void takesOnlyTheSameSongAndTheWordsMostRowsAgreeOn()throws Exception{
  String a=lrc(1),b=lrc(2);
  assertEquals(1,LyricSource.read("["+row(1,"Ana","Lagu","",a)+"]","ANA","lagu").size());
  assertEquals("same timing once",1,LyricSource.read("["+row(1,"Ana","Lagu","",a)+","+row(2,"Ana","Lagu","X",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals("a tie",0,LyricSource.read("["+row(1,"Ana","Lagu","",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals(0,LyricSource.read("["+row(1,"Ana","Lagu","Konsert Live",a)+","+row(2,"Ani","Lagu","",a)+","+row(3,"Ana","Lagu (Remix)","",a)+","+row(4,"Ana","Lagu","",null)+","+row(5,"Ana","Lagu","","[99:99]x")+"]","Ana","Lagu").size());
  assertEquals("AMAN RA",LyricSource.first("AMAN RA / AMIR MASDI"));assertEquals("Ana",LyricSource.first("Ana ft. Ani"));assertEquals("Lagu (Live)",LyricSource.plain("Lagu (feat. Ani) (Live)"));
 }
 @Test public void waitsWhenTheSourceAsksTo()throws Exception{
  try(ServerSocket s=new ServerSocket(0,5,InetAddress.getByName("127.0.0.1"))){
   AtomicInteger asked=new AtomicInteger();AtomicReference<String> seen=new AtomicReference<>("");
   Thread t=new Thread(()->{try{while(true)try(Socket c=s.accept()){asked.incrementAndGet();byte[] b=new byte[4096];int n=c.getInputStream().read(b);seen.set(new String(b,0,n,"UTF-8"));c.getOutputStream().write("HTTP/1.1 429 Slow\r\nRetry-After: 2\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes());}}catch(IOException end){}});t.setDaemon(true);t.start();
   LyricSource.base="http://127.0.0.1:"+s.getLocalPort();
   for(int i=0;i<3;i++)try{LyricSource.find("Ana","Lagu & dua");fail();}catch(IOException expected){}
   assertEquals(1,asked.get());assertTrue(seen.get(),seen.get().contains("track_name=Lagu+%26+dua&artist_name=Ana"));
  }finally{LyricSource.base="https://lrclib.net";LyricSource.blocked=Long.MIN_VALUE;}
 }

 // ---- on screen
 @Test public void onlyTheDevBuildAndOnlyWhenSwitchedOn(){
  Context c=RuntimeEnvironment.getApplication();assertTrue(c.getPackageName(),Lyrics.dev(c));assertFalse(Lyrics.on(c));
  Context release=new android.content.ContextWrapper(c){@Override public String getPackageName(){return "my.sonar.raya.direct.test";}};
  c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();assertTrue(Lyrics.on(c));assertFalse(Lyrics.on(release));
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void thePanelShowsTheLineAndTakesNoInput(){
  LyricPanel p=new LyricPanel(RuntimeEnvironment.getApplication(),40);p.layout(0,0,800,400);
  android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(800,400,android.graphics.Bitmap.Config.ARGB_8888);android.graphics.Canvas c=new android.graphics.Canvas(b);
  p.draw(c);assertTrue(blank(b));p.lines(song(1,20));p.line(4);shadowOf(1000);p.draw(c);assertFalse(blank(b));
  assertFalse(p.isFocusable());assertFalse(p.isClickable());assertFalse(p.onTouchEvent(MotionEvent.obtain(0,0,MotionEvent.ACTION_DOWN,5,5,0)));
  p.line(-1);p.line(99);p.lines(null);p.line(3);b.eraseColor(0);p.draw(c);assertTrue(blank(b));
 }
 @Test public void ambientIsUntouchedWhileSwitchedOff()throws Exception{
  Main m=Robolectric.buildActivity(Main.class).setup().get();Audio a=Robolectric.buildService(Audio.class).create().get();
  a.item=new Library.Item(new org.json.JSONObject().put("k",0).put("t","ERA").put("u","https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"));a.stream=a.item.u;a.desired=true;
  Ambient.open(m);assertNull(m.ambient.follow);assertNull(a.ear.out);assertEquals(View.GONE,m.ambient.lyrics.getVisibility());assertEquals(View.GONE,m.ambient.test.getVisibility());assertEquals(View.VISIBLE,m.ambient.spectrum.getVisibility());
  m.ambient.dismiss();a.onDestroy();
 }
 /** The whole way: a station names a song, the source has its words, singing is heard, Ambient shows the line; the next title clears it. */
 @Test public void fromRadioToAmbientAndBack()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  LyricLines l=song(7,30);StringBuilder t=new StringBuilder();for(int i=0;i<l.size();i++)t.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]%s\n",l.time(i)/60000,l.time(i)/1000%60,l.time(i)%1000/10,l.text(i)));
  byte[] body=("["+row(1,"Ana","Lagu Ujian","",t.toString())+"]").getBytes(StandardCharsets.UTF_8);
  // One node that hears clear tones as singing. The real model needs real voices, so it is tested on recordings.
  int in=LyricVoice.IN;ByteBuffer net=ByteBuffer.allocate(4*(in+3)).order(ByteOrder.LITTLE_ENDIAN);net.putFloat(4*LyricVoice.BANDS,-1).putFloat(4*(in+1),6).putFloat(4*(in+2),-3);Lyrics.model=net.array();
  Main m=Robolectric.buildActivity(Main.class).setup().get();Audio a=Robolectric.buildService(Audio.class).create().get();
  try(ServerSocket s=new ServerSocket(0,5,InetAddress.getByName("127.0.0.1"))){
   Thread w=new Thread(()->{try{while(true)try(Socket k=s.accept()){k.getInputStream().read(new byte[4096]);OutputStream o=k.getOutputStream();o.write(("HTTP/1.1 200 OK\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes());o.write(body);}}catch(IOException end){}});w.setDaemon(true);w.start();
   LyricSource.base="http://127.0.0.1:"+s.getLocalPort();
   a.item=new Library.Item(new org.json.JSONObject().put("k",0).put("t","ERA").put("u","https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"));a.stream=a.item.u;a.desired=true;
   Ambient.open(m);assertNotNull(m.ambient);Ambient v=m.ambient;assertNotNull(v.follow);
   assertEquals(View.VISIBLE,v.test.getVisibility());assertTrue(v.test.getText().toString(),v.test.getText().toString().contains("title")||v.test.getText().toString().contains("tajuk"));
   long zero=1_000_000_000_000L;a.meter.cursor=zero;a.titles.put("X","before");
   a.ear.configure(16000,1);float[] sung=LyricTracker.sung(l,1200);
   Random r=new Random(5);boolean seen=false;double ph=0;
   for(int k=0;k<20*160&&!seen;k++){
    long at=zero+k*50000L;a.meter.cursor=at;if(k==20*10)a.titles.put("Ana","Lagu Ujian"); // the title comes 2 s after the start
    ByteBuffer b=ByteBuffer.allocateDirect(1600).order(ByteOrder.nativeOrder());double song=k/20.-8;int q=(int)Math.floor(song*10);boolean voice=q>=0&&q<sung.length&&sung[q]>.2;
    for(int i=0;i<800;i++){
     double x=.05*r.nextGaussian(),z=k*.05+i/16000.;x+=.06*Math.sin(2*Math.PI*110*z)+.04*Math.sin(2*Math.PI*165*z);
     ph+=2*Math.PI*(260+60*Math.sin(2*Math.PI*.7*z)+8*Math.sin(2*Math.PI*5.5*z))/16000;
     if(voice)for(int n=1;n<14;n++)x+=.16/Math.sqrt(n)*Math.sin(n*ph);
     b.putShort((short)(Math.max(-1,Math.min(1,x))*20000));
    }
    b.flip();a.ear.sample(b,at);
    if(k%100==99){SystemClockStep.settle(v);seen=v.lyrics.getVisibility()==View.VISIBLE;}
   }
   assertTrue("lyrics never came",seen);assertEquals(View.GONE,v.spectrum.getVisibility());assertTrue(v.test.getText().toString(),v.test.getText().toString().contains("%"));
   long now=(a.meter.cursor-zero)/1000-8000;int line=l.indexAt(now);
   assertTrue("line "+v.lyrics.last+" for "+line,Math.abs(v.lyrics.last-line)<=1);
   a.titles.put("Y","next");SystemClockStep.settle(v);
   assertEquals(View.GONE,v.lyrics.getVisibility());assertEquals(View.VISIBLE,v.spectrum.getVisibility());assertEquals(View.VISIBLE,v.next.getVisibility());
   v.dismiss();shadowOf(100);assertNull(a.ear.out);assertNull(v.follow);
  }finally{LyricSource.base="https://lrclib.net";Lyrics.model=null;a.onDestroy();}
 }
 static final class SystemClockStep{
  static void settle(Ambient v)throws Exception{for(int i=0;i<12;i++){shadowOf(600);Thread.sleep(25);}}
 }
 static void shadowOf(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));}
 static boolean blank(android.graphics.Bitmap b){int[] x=new int[b.getWidth()*b.getHeight()];b.getPixels(x,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());for(int v:x)if(v!=0)return false;return true;}
}
