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
   LyricTracker.Fit f=LyricTracker.fit(h,start,Collections.singletonList(LyricTracker.sung(l,1200)),Collections.singletonList(l),r);
   if(f.sure()>=LyricGate.SHOW){shown++;assertEquals("seed "+seed,start,f.start,400);}
  }
  assertTrue(shown+" of 20",shown>=18);
 }
 @Test public void findsTheStartAfterTuningInHalfway(){
  int shown=0;
  for(int seed=0;seed<20;seed++){
   LyricLines l=song(seed,40);long start=9_000_000;double in=70+seed*2;
   LyricTracker.Fit f=LyricTracker.fit(heard(l,in,140,seed),start+(long)(in*1000),Collections.singletonList(LyricTracker.sung(l,1200)),Collections.singletonList(l),LyricTracker.Range.flat(start+(long)(in*1000)-300000,start+(long)(in*1000)+10000));
   if(f.sure()>=LyricGate.SHOW){shown++;assertEquals("seed "+seed,start,f.start,400);}
  }
  assertTrue(shown+" of 20",shown>=15);
 }
 @Test public void noiseAndTheWordsOfAnotherSongStayHidden(){
  int shown=0;
  for(int seed=0;seed<60;seed++){
   LyricLines l=song(seed,40);float[] h=seed%2==0?heard(song(seed+500,40),0,130,seed):heard(LyricLines.parse("[00:00]"),0,130,seed);
   LyricTracker.Fit f=LyricTracker.fit(h,100000,Collections.singletonList(LyricTracker.sung(l,1200)),Collections.singletonList(l),new LyricTracker.Range(60000,140000,96000,105000,1000));
   if(f.sure()>=LyricGate.SHOW)shown++;
  }
  assertTrue(shown+" of 60",shown<=1);
 }
 @Test public void picksTheTimingThatFits(){
  LyricLines right=song(3,40),wrong=song(4,40);
  LyricTracker.Fit f=LyricTracker.fit(heard(right,0,130,1),50000,Arrays.asList(LyricTracker.sung(wrong,1200),LyricTracker.sung(right,1200)),Arrays.asList(wrong,right),new LyricTracker.Range(10000,90000,46000,55000,1000));
  assertEquals(1,f.lyrics);assertEquals(50000,f.start,400);
 }
 /** Same rhythm, other words: the sound cannot tell them apart, so neither may be shown. */
 @Test public void twoTextsWithTheSameTimingCancelOut(){
  for(int seed=0;seed<20;seed++){
   LyricLines right=song(seed,40);StringBuilder b=new StringBuilder();
   for(int i=0;i<right.size();i++)b.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]%s\n",right.time(i)/60000,right.time(i)/1000%60,right.time(i)%1000/10,right.text(i).replaceAll("\\w","z")));
   LyricLines wrong=LyricLines.parse(b.toString());List<LyricLines> l=Arrays.asList(wrong,right);
   LyricTracker.Fit f=LyricTracker.fit(heard(right,0,130,seed),50000,Arrays.asList(LyricTracker.sung(wrong,1200),LyricTracker.sung(right,1200)),l,new LyricTracker.Range(10000,90000,46000,55000,1000));
   assertTrue(seed+" "+f.sure(),f.sure()<LyricGate.KEEP);
   f=LyricTracker.fit(heard(right,0,130,seed),50000,Arrays.asList(LyricTracker.sung(right,1200),LyricTracker.sung(right,1200)),Arrays.asList(right,right),new LyricTracker.Range(10000,90000,46000,55000,1000));
   assertTrue("the same words do not",f.sure>=LyricGate.KEEP);
  }
 }
 @Test public void aPoorFitIsNoAnswerHoweverPreciseItsPlace(){
  assertEquals(0,new LyricTracker.Fit(0,0,.99,LyricTracker.MATCH-.01,-1).sure(),0);assertEquals(.99,new LyricTracker.Fit(0,0,.99,LyricTracker.MATCH,-1).sure(),0);
 }
 @Test public void twoFitsMustAgreeBeforeLyricsComeUp(){
  LyricGate g=new LyricGate();LyricLines l=song(1,20);
  assertFalse("one is not enough",g.pass(.99,l,5000));assertFalse("another place",g.pass(.99,l,9000));assertTrue(g.pass(.95,l,9400));
  assertTrue(g.pass(.7,l,9400));assertFalse(g.pass(.5,l,9400));assertFalse("start over",g.pass(.99,l,9400));assertFalse(g.pass(.89,l,9400));assertFalse(g.pass(.99,l,9400));assertTrue(g.pass(.99,l,8900));
 }
 @Test public void lyricsThatAreUpDoNotJump(){
  LyricLines l=song(1,20),other=song(2,20);
  for(double sure:new double[]{.61,.99}){
   LyricGate g=new LyricGate();g.pass(.99,l,5000);assertTrue(g.pass(.99,l,5000));assertTrue("a small drift",g.pass(sure,l,5300));
   assertFalse("49 s away",g.pass(sure,l,54000));assertEquals("the new place needs two sure ones",sure>=.9,g.pass(sure,l,54000));
   g=new LyricGate();g.pass(.99,l,5000);assertTrue(g.pass(.99,l,5000));assertFalse("other words",g.pass(sure,other,5000));
   // Small steps do not add up.
   g=new LyricGate();g.pass(.99,l,5000);assertTrue(g.pass(.99,l,5000));int up=0;for(int i=1;i<=20;i++)if(sure<.9&&g.pass(sure,l,5000+i*500L))up++;assertEquals(sure<.9?1:0,up);
  }
  // Another row of the same words that starts two seconds later shows the same thing at the same time.
  StringBuilder b=new StringBuilder();for(int i=0;i<l.size();i++){long t=l.time(i)+2000;b.append(String.format(Locale.ROOT,"[%02d:%02d.%03d]%s\n",t/60000,t/1000%60,t%1000,l.text(i)));}
  LyricLines late=LyricLines.parse(b.toString());LyricGate g=new LyricGate();g.pass(.99,l,5000);assertTrue(g.pass(.99,late,3000));assertTrue(g.pass(.7,l,5000));assertFalse(g.pass(.99,late,5000));
 }
 /** The same times, and the same words but for the lines from a to b. */
 static LyricLines changed(LyricLines l,int a,int b){
  StringBuilder o=new StringBuilder();for(int i=0;i<l.size();i++)o.append(String.format(Locale.ROOT,"[%02d:%02d.%03d]%s\n",l.time(i)/60000,l.time(i)/1000%60,l.time(i)%1000,i>=a&&i<b?l.text(i).replaceAll("\\w","z"):l.text(i)));return LyricLines.parse(o.toString());
 }
 /** Half the song right and half wrong is wrong, for the gate, the tracker and the source, in either order. */
 @Test public void aTextThatIsOnlyPartlyTheSameIsARival(){
  for(int seed=0;seed<20;seed++){
   LyricLines right=song(seed,40);
   for(int[] at:new int[][]{{20,40},{0,20},{33,34}}){
    LyricLines wrong=changed(right,at[0],at[1]);assertFalse(LyricWords.agree(right,0,wrong,0));assertFalse(LyricWords.agree(wrong,0,right,0));
    LyricGate g=new LyricGate();g.pass(.99,right,5000);assertTrue(g.pass(.99,right,5000));assertFalse(g.pass(.7,wrong,5000));
    for(List<LyricLines> l:Arrays.asList(Arrays.asList(wrong,right),Arrays.asList(right,wrong))){
     LyricTracker.Fit f=LyricTracker.fit(heard(right,0,130,seed),50000,Arrays.asList(LyricTracker.sung(l.get(0),1200),LyricTracker.sung(l.get(1),1200)),l,new LyricTracker.Range(10000,90000,46000,55000,1000));
     assertTrue(seed+" "+f.sure(),f.sure()<LyricGate.KEEP);
    }
    if(at[1]-at[0]==20)assertEquals("half shared, one against one",0,LyricSource.agreed(Arrays.asList(wrong,right)).size());
   }
  }
 }
 private static LyricLines at(String... cues){return LyricLines.parse(String.join("\n",cues));}
 private static void both(boolean same,LyricLines a,LyricLines b){assertEquals(same,LyricWords.agree(a,0,b,0));assertEquals(same,LyricWords.agree(b,0,a,0));}
 @Test public void onlyCapitalsAndPunctuationArePassedOver(){
  LyricLines a=at("[00:10]Goin' to take you home tonight","[00:14]and never let you go, my love","[00:20]Señorita sayang ku");
  both(true,a,at("[00:10.5]GOIN’ TO TAKE YOU HOME TONIGHT!","[00:14]And never let you go (my love)","[00:20.9]\"Señorita\" - sayang ku"));
  assertTrue("another start",LyricWords.agree(a,5000,at("[00:15]Goin to take you home tonight","[00:19]and never let you go, my love","[00:25]Señorita sayang ku"),0));
  both(true,at("[00:10]caf\u00e9 d\u00e9j\u00e0 vu"),at("[00:10]cafe\u0301 de\u0301ja\u0300 vu"));
  both(true,at("[00:10]I’ll go"),at("[00:10]I'll go"));
  String[][] other={{"now here","nowhere"},{"x²","x2"},{"a part now","apart now"},{"say yeah now","say oh now"},{"woo her now","her now"},{"si","sí"},{"I'll go","ill go"},{"май","маи"},{"かき","がき"},{"想太多","想太少"},{"angin asin","anging asing"},{"satu dua tiga","satu dua"}};
  for(String[] o:other){
   both(false,at("[00:10]"+o[0]),at("[00:10]"+o[1]));
   LyricLines x=ten("satu dua tiga empat lima enam tujuh lapan sembilan sepuluh",0);StringBuilder p=new StringBuilder(),q=new StringBuilder();
   for(int i=0;i<x.size();i++){String t=String.format(Locale.ROOT,"[%02d:%02d]",x.time(i)/60000,x.time(i)/1000%60);p.append(t).append(i==3?o[0]:x.text(i)).append('\n');q.append(t).append(i==3?o[1]:x.text(i)).append('\n');}
   LyricLines l=LyricLines.parse(p.toString()),r=LyricLines.parse(q.toString());
   for(List<LyricLines> w:Arrays.asList(Arrays.asList(l,r),Arrays.asList(r,l)))assertEquals(o[0],2,LyricSource.agreed(w).size());
  }
  both(false,at("[00:10]oh"),at("[00:10]yeah"));both(false,at("[00:10]..."),at("[00:10]..."));
  both(false,at("[00:10]satu dua tiga empat"),at("[00:10]satu dua","[00:12]tiga empat"));
 }
 /** Pauses are written in some rows only. They are not shown, so rows that differ in them look the same all the time. */
 @Test public void whatIsComparedIsWhatIsShown(){
  LyricLines a=at("[00:10]one two three four","[00:30]five six"),b=at("[00:05]♪","[00:10]one two three four","[00:11]","[00:25]- ♪ -","[00:30]five six","[00:33]"),oh=at("[00:10]one two three four","[00:11]oh","[00:30]five six");
  both(true,a,b);both(false,a,oh);both(false,b,oh);
  for(long t=-1000;t<60000;t+=250){int x=LyricWords.of(a).at(t),y=LyricWords.of(b).at(t);assertEquals("at "+t,x<0?"":a.text(x),y<0?"":b.text(y));}
  assertEquals(-1,LyricWords.of(a).at(9999));assertEquals(0,LyricWords.of(a).at(10000));assertEquals("ten seconds",0,LyricWords.of(a).at(19999));assertEquals(-1,LyricWords.of(a).at(20000));assertEquals(1,LyricWords.of(a).at(30000));assertEquals("the cue, not the count",4,LyricWords.of(b).at(30000));
  assertEquals("",b.text(3));assertFalse("nothing to show",Lyrics.during(at("[00:10]♪"),10000));assertTrue(Lyrics.during(b,37999));assertFalse(Lyrics.during(b,38001));
 }

 /** One short line, one word or the order of the words is enough, wherever it is. */
 @Test public void anyOtherWordMakesARival(){
  String[][] pairs={{"go now","stay here"},{"never unlock the door","always unlock the door"},{"never unlock the door","door the unlock never"},{"I can stay","I can't stay"},{"go now",""}};
  for(String[] p:pairs)for(int line:new int[]{0,5,39})for(int seed=0;seed<4;seed++){
   LyricLines base=song(seed,40);LyricLines[] v=new LyricLines[2];
   for(int k=0;k<2;k++){StringBuilder b=new StringBuilder();for(int i=0;i<40;i++)b.append(String.format(Locale.ROOT,"[%02d:%02d.%03d]%s\n",base.time(i)/60000,base.time(i)/1000%60,base.time(i)%1000,i==line?p[k]:base.text(i)));v[k]=LyricLines.parse(b.toString());}
   both(false,v[0],v[1]);LyricGate g=new LyricGate();g.pass(.99,v[0],0);assertTrue(g.pass(.99,v[0],0));assertFalse(g.pass(.7,v[1],0));
   float[] m=LyricTracker.sung(v[0],1200),h=heard(v[0],0,130,seed);
   for(List<LyricLines> l:Arrays.asList(Arrays.asList(v[0],v[1]),Arrays.asList(v[1],v[0])))assertTrue(LyricTracker.fit(h,50000,Arrays.asList(m,m),l,new LyricTracker.Range(10000,90000,46000,55000,1000)).sure()<LyricGate.KEEP);
  }
 }
 /** The same chorus over and over: line one is line one, and not the next that says the same. */
 @Test public void aRepeatDoesNotStandInForAnother(){
  for(int gap:new int[]{5,32}){
   String[] a=new String[20],late=new String[20];for(int i=0;i<20;i++){int t=10+i*gap;a[i]=String.format(Locale.ROOT,"[%02d:%02d]sing it once again",t/60,t%60);t+=2;late[i]=String.format(Locale.ROOT,"[%02d:%02d]sing it once again",t/60,t%60);}
   LyricLines x=at(a),y=at(a),z=at(late);
   assertFalse(LyricWords.agree(x,0,y,gap*1000L));assertFalse(LyricWords.agree(y,gap*1000L,x,0));assertTrue(LyricWords.agree(x,0,y,900));assertTrue("written two seconds later",LyricWords.agree(x,2000,z,0));
   LyricGate g=new LyricGate();g.pass(.99,x,0);assertTrue(g.pass(.99,x,0));assertTrue(g.pass(.7,z,-2000));assertFalse(g.pass(.7,y,gap*1000L));
   both(false,x,at(Arrays.copyOf(a,19)));both(false,x,at(Arrays.copyOfRange(a,1,20)));
  }
 }
 /** What a server sends is counted before anything is done with it. In 64 MB and with the letter that grows eighteenfold. */
 @Test(timeout=20000)public void hostileRowsStayCheap()throws Exception{
  StringBuilder b=new StringBuilder();for(int i=0;i<60;i++)b.append(String.format(Locale.ROOT,"[%02d:%02d]",i/12,i%12*5));
  for(String letter:new String[]{"a","\ufdfa","İ"}){
   String lrc=b+new String(new char[4000]).replace("\0",letter);List<String> rows=new ArrayList<>();for(int i=0;i<40;i++)rows.add(row(i+1,"Ana","Lagu","",lrc));
   assertEquals(0,LyricSource.read("["+String.join(",",rows)+"]","Ana","Lagu").size());assertEquals(0,LyricSource.agreed(Arrays.asList(LyricLines.parse(lrc))).size());
   String name=new String(new char[200000]).replace("\0",letter);assertEquals(0,LyricSource.read("["+row(1,name,"Lagu","",lrc)+","+row(2,"Ana",name,"",lrc)+","+row(3,"Ana","Lagu",name,lrc)+"]","Ana","Lagu").size());
  }
  StringBuilder ok=new StringBuilder();LyricLines x=ten("satu dua tiga empat lima enam tujuh",0);for(int k=0;k<x.size();k++)ok.append(String.format(Locale.ROOT,"[00:%02d]%s\n",x.time(k)/1000,x.text(k)));
  assertEquals(1,LyricSource.read("["+row(1,"Ana / Budi","Lagu","",ok.toString())+"]","Ana","Lagu").size());
  assertEquals("such a name is not worked on",0,LyricSource.read("["+row(1,"Ana / "+new String(new char[300]).replace('\0','b'),"Lagu","",ok.toString())+"]","Ana","Lagu").size());
  for(int over=0;over<2;over++){ // exactly as many letters as allowed, and one more
   StringBuilder c=new StringBuilder();int each=LyricSource.LETTERS/100;for(int i=0;i<50;i++)c.append(String.format(Locale.ROOT,"[%02d:%02d]",i/12,i%12*5)).append(new String(new char[each+(i==0?over:0)]).replace('\0','a')).append('\n');
   assertEquals(1-over,LyricSource.agreed(Arrays.asList(LyricLines.parse(c.toString()),LyricLines.parse(c.toString()))).size()); // two rows of half as many
  }
 }
 /** Two texts at one time are kept as two lines, so a text can look like the next cue. It is not. */
 @Test public void onlyTrueCopiesAreDropped()throws Exception{
  String rest="[00:30]satu dua\n[00:40]tiga empat\n[00:50]lima enam\n[01:00]tujuh lapan\n[01:10]sembilan sepuluh\n[01:20]sebelas dua belas tiga belas empat belas\n";
  String a="[00:10]alpha\n[00:10]20000 beta\n"+rest,b="[00:10]alpha\n[00:20]beta\n"+rest;LyricLines x=LyricLines.parse(a),y=LyricLines.parse(b);
  both(false,x,y);assertTrue(LyricSource.compare(x,y)!=0);assertEquals(0,LyricSource.compare(x,LyricLines.parse(a)));
  assertTrue(LyricSource.compare(x,y)<0!=LyricSource.compare(y,x)<0);
  List<LyricLines> one=LyricSource.read("["+row(1,"Ana","Lagu","",a)+","+row(2,"Ana","Lagu","",b)+"]","Ana","Lagu"),two=LyricSource.read("["+row(1,"Ana","Lagu","",b)+","+row(2,"Ana","Lagu","",a)+"]","Ana","Lagu");
  assertEquals(2,one.size());assertEquals(2,two.size());for(int i=0;i<2;i++)assertEquals(0,LyricSource.compare(one.get(i),two.get(i)));
  for(int seed=0;seed<20;seed++){ // a line moved into the one before it, with its own time as text
   LyricLines base=song(seed,40);StringBuilder p=new StringBuilder(),q=new StringBuilder();
   for(int i=0;i<40;i++){String t=stamp(base.time(i)),w=base.text(i)+"\n";q.append(t).append(w);p.append(i==6?stamp(base.time(5))+base.time(6)+" ":t).append(w);}
   List<LyricLines> l=LyricSource.read(("["+row(1,"Ana","Lagu","",p.toString())+","+row(2,"Ana","Lagu","",q.toString())+"]").replace("\"duration\":200","\"duration\":900"),"Ana","Lagu");assertEquals(2,l.size());
   for(LyricLines z:l)for(int i=0;i<z.size();i++)if(!z.shown(i).isEmpty()){int k=0;while(k<40&&base.time(k)!=z.time(i))k++;assertTrue("nothing wrong may be shown",k<40&&base.text(k).equals(z.shown(i)));}
   // Were they rivals, the wrong one must not win.
   l=Arrays.asList(LyricLines.parse(p.toString()),LyricLines.parse(q.toString()));
   LyricTracker.Fit f=LyricTracker.fit(heard(base,0,130,seed),50000,Arrays.asList(LyricTracker.sung(l.get(0),1200),LyricTracker.sung(l.get(1),1200)),l,new LyricTracker.Range(10000,90000,46000,55000,1000));
   assertTrue("the wrong one is not sure",f.sure()<LyricGate.SHOW||f.lyrics==1);
  }
 }
 private static String stamp(long t){return String.format(Locale.ROOT,"[%02d:%02d.%03d]",t/60000,t/1000%60,t%1000);}
 /** An answer that names a row twice is refused, whatever the order and however the row reads. */
 @Test public void aRowNamedTwiceSpoilsTheAnswer()throws Exception{
  StringBuilder g=new StringBuilder(),o=new StringBuilder();LyricLines l=ten("satu dua tiga empat lima enam tujuh",0);for(int i=0;i<l.size();i++){g.append(stamp(l.time(i))).append(l.text(i)).append('\n');o.append(stamp(l.time(i)+500)).append(l.text(i)).append('\n');}
  String good=row(1,"Ana","Lagu","",g.toString());assertEquals(1,LyricSource.read("["+good+"]","Ana","Lagu").size());
  for(String bad:new String[]{row(1,"Ana","Lagu","",o.toString()),row(1,"Ana","Lagu","","[00:60]rosak"),row(1,"Lain","Lagu","",g.toString()),good})for(String two:new String[]{good+","+bad,bad+","+good})assertEquals(0,LyricSource.read("["+two+"]","Ana","Lagu").size());
 }
 /** Work grows with the length of a text, not with its square. Ten times what it takes here is still far below the square. */
 @Test(timeout=20000)public void longRunsOfMarksAreShortWork(){
  for(String fill:new String[]{"'","’"," ","-","\u0301"}){
   StringBuilder b=new StringBuilder();for(int i=0;i<25;i++)b.append(String.format(Locale.ROOT,"[%02d:%02d]",i/12,i%12*5));b.append('a').append(new String(new char[3998]).replace("\0",fill)).append('b');
   LyricLines l=LyricLines.parse(b.toString());long t=System.nanoTime();assertEquals(1,LyricSource.agreed(Arrays.asList(l)).size());assertTrue(fill,System.nanoTime()-t<1500000000L);
  }
  StringBuilder x=new StringBuilder("<nowplaying-info type=\"track\">");while(x.length()<65000)x.append("name=\"a\"><![CDATA[");
  long t=System.nanoTime();assertEquals(0,LyricCue.read(x.toString(),"Ana","Lagu",1));assertTrue(System.nanoTime()-t<1500000000L);
  both(true,at("[00:10]' - satu -"),at("[00:10]satu"));both(true,at("[00:10]rock 'n' roll's ''end''"),at("[00:10]rock n roll’s end"));both(false,at("[00:10]we're"),at("[00:10]were"));both(false,at("[00:10]we're"),at("[00:10]we re"));
 }
 private static String[] tenLines(int moved,long by,int changed,String to){
  String[] r=new String[10];for(int i=0;i<10;i++)r[i]=stamp(10000+i*6000+(i==moved?by:0))+(i==changed?to:"baris nombor "+(char)('a'+i)+" di sini");return r;
 }
 private static boolean same(LyricLines a,LyricLines b){return LyricSource.compare(a,b)==0&&hidden(a).equals(hidden(b));}
 private static void same(List<LyricLines> a,List<LyricLines> b){assertEquals(a.size(),b.size());for(int i=0;i<a.size();i++)assertTrue("row "+i,same(a.get(i),b.get(i)));}
 private static boolean has(List<LyricLines> l,LyricLines x){for(LyricLines y:l)if(LyricSource.compare(x,y)==0)return true;return false;}
 private static BitSet hidden(LyricLines l){BitSet b=new BitSet();for(int i=0;i<l.size();i++)if(l.shown(i).isEmpty()&&!l.text(i).isEmpty())b.set(i);return b;}
 /** A line that rows disagree on is hidden in all of them; the rest may be shown. */
 @Test public void onlyTheLinesInDispute(){
  LyricLines a=at(tenLines(-1,0,-1,""));
  for(LyricLines b:new LyricLines[]{at(tenLines(-1,0,4,"baris nombor lain di sini")),at(tenLines(4,701,-1,"")),at(tenLines(4,-701,-1,""))}){
   List<LyricLines> l=LyricWords.settle(Arrays.asList(a,b));assertEquals(2,l.size());
   for(LyricLines x:l){assertEquals(BitSet.valueOf(new long[]{1<<4}),hidden(x));assertEquals(3,LyricWords.of(x).at(33200));assertEquals(-1,LyricWords.of(x).at(35000));assertEquals("the hidden line is never the current one",-1,LyricWords.of(x).at(38500));assertEquals(5,LyricWords.of(x).at(40500));}
   assertTrue(LyricWords.agree(l.get(0),0,l.get(1),0));
  }
  for(long by:new long[]{700,-700})for(LyricLines x:LyricWords.settle(Arrays.asList(a,at(tenLines(4,by,-1,"")))))assertTrue(hidden(x).isEmpty());
  // One start for all lines is not a difference: each row's start is found on its own.
  String[] later=new String[10];for(int i=0;i<10;i++)later[i]=stamp(15000+i*6000)+(i==4?"baris lain":a.text(i));
  for(LyricLines x:LyricWords.settle(Arrays.asList(a,at(later))))assertEquals(BitSet.valueOf(new long[]{1<<4}),hidden(x));
  // A line that only one has, and one line split in two.
  String[] more=new String[11],t=tenLines(-1,0,-1,"");System.arraycopy(t,0,more,0,5);more[5]=stamp(37000)+"tambahan";System.arraycopy(t,5,more,6,5);
  List<LyricLines> l=LyricWords.settle(Arrays.asList(a,at(more)));assertTrue(hidden(l.get(0)).isEmpty());assertEquals(BitSet.valueOf(new long[]{1<<5}),hidden(l.get(1)));assertTrue(LyricWords.agree(l.get(0),0,l.get(1),0));
 }
 /** Rhythm never chooses between texts: when rows disagree on the words of more than a quarter of the lines, there are no lyrics. */
 @Test public void rowsWithOtherWordsMeanNoLyrics()throws Exception{
  String[] t=tenLines(-1,0,-1,"");LyricLines a=at(t);t[0]=stamp(10000)+"lain sama sekali p";t[1]=stamp(16000)+"lain sama sekali q";LyricLines two=at(t);t[2]=stamp(22000)+"lain sama sekali r";LyricLines three=at(t);
  assertEquals(2,LyricWords.settle(Arrays.asList(a,two)).size());assertEquals(0,LyricWords.settle(Arrays.asList(a,three)).size());assertEquals(0,LyricWords.settle(Arrays.asList(a,a,a,three)).size());
  List<LyricLines> many=new ArrayList<>();for(int i=0;i<3;i++)many.add(at(tenLines(-1,0,i,"lain sama sekali")));assertEquals("each differs in one line, together in three",0,LyricWords.settle(many).size());
  // The same phrase at two places is two lines: each row would show it where the other has something else.
  // Two more lines a second off keep the rows out of one group, so that the rhythm would choose.
  t=tenLines(-1,0,1,"lain sama sekali");for(int i=8;i<10;i++)t[i]=stamp(11000+i*6000)+a.text(i);
  List<LyricLines> l=LyricWords.settle(Arrays.asList(at(tenLines(-1,0,0,"lain sama sekali")),at(t)));assertEquals(2,l.size());for(LyricLines x:l)assertEquals(BitSet.valueOf(new long[]{3}),hidden(x));
  // Dot's case: the same times, and one word more in 26 of 40 lines. It once passed the gate as the wrong text.
  for(int seed=0;seed<20;seed++){
   LyricLines base=song(seed,40);StringBuilder p=new StringBuilder(),q=new StringBuilder();for(int i=0;i<40;i++){p.append(stamp(base.time(i))).append(base.text(i)).append('\n');q.append(stamp(base.time(i))).append(base.text(i).trim()).append(i%3!=0?" additional":"").append('\n');}
   String x=row(1,"Ana","Lagu","",p.toString()).replace(":200",":900"),y=row(2,"Ana","Lagu","",q.toString()).replace(":200",":900");
   assertEquals(1,LyricSource.read("["+x+"]","Ana","Lagu").size());assertEquals(1,LyricSource.read("["+y+"]","Ana","Lagu").size());
   // Since 2027 one of them is shown, always the same one and never a mixture: most of their words are the same.
   for(String both:new String[]{x+","+y,y+","+x}){List<LyricLines> r=LyricSource.read("["+both+"]","Ana","Lagu");assertEquals(1,r.size());for(int i=0;i<40;i++)assertEquals(seed+" "+i,(base.text(i).trim()+(i%3!=0?" additional":"")).trim(),r.get(0).shown(i));}
  }
 }
 /** Whatever the rows, a line that may be shown is in every one of them, word for word and at that place in the song. */
 @Test public void nothingShownIsEverInDispute(){
  int shown=0,none=0;
  for(int seed=0;seed<300;seed++){
   Random n=new Random(seed);LyricLines base=song(seed,30);List<LyricLines> l=new ArrayList<>();
   for(int k=2+n.nextInt(4);k>0;k--){StringBuilder b=new StringBuilder();for(int i=0;i<30;i++){int c=n.nextInt(40);if(c==0)continue;b.append(stamp(base.time(i)+(c==1?n.nextInt(1500):0))).append(c==2?"lain":i%8<2?"ulang "+i%8:base.text(i)).append('\n');if(c==3)b.append(stamp(base.time(i)+900)).append("tambah\n");}l.add(LyricLines.parse(b.toString()));}
   List<LyricLines> out=LyricWords.settle(l);if(out.isEmpty()){none++;continue;}assertEquals(l.size(),out.size());
   for(LyricLines x:out){assertTrue(hidden(x).cardinality()*4<=LyricWords.of(l.get(0)).lines.length+20);for(int i=0;i<x.size();i++)if(!x.shown(i).isEmpty()){shown++;for(LyricLines y:l){boolean in=false;for(int k=0;k<y.size();k++)in|=y.text(k).equals(x.shown(i))&&Math.abs(y.time(k)-x.time(i))<=LyricWords.PLACE+1500;assertTrue(seed+" "+x.shown(i),in);}}}
  }
  assertTrue(shown+" "+none,shown>1000&&none>20);
 }
 private static void whole(LyricLines a,LyricLines b){
  assertEquals(a.size(),b.size());for(int i=0;i<a.size();i++){assertEquals(a.time(i),b.time(i));assertEquals(a.text(i),b.text(i));assertEquals("nothing is hidden",a.text(i),b.shown(i));}
 }
 /** Same words at other times: that the rhythm may judge. No row is dropped, and they do not count as the same. */
 @Test public void rowsWithOtherTimesStayRivals(){
  String[] t=tenLines(-1,0,-1,"");LyricLines a=at(t);for(int i=0;i<3;i++)t[i]=stamp(8500+i*6000)+a.text(i);LyricLines b=at(t),c=at(tenLines(9,800,-1,""));
  List<LyricLines> l=LyricWords.settle(Arrays.asList(a,b));whole(a,l.get(0));whole(b,l.get(1));both(false,a,b);
  l=LyricWords.settle(Arrays.asList(a,b,c));assertEquals(3,l.size());assertTrue(LyricWords.agree(l.get(0),0,l.get(1),0));whole(b,l.get(2));assertFalse(LyricWords.agree(l.get(0),0,b,0));
 }
 @Test(timeout=20000)public void settlingTwentyLongRowsIsShortWork(){
  List<LyricLines> l=new ArrayList<>();for(int r=0;r<20;r++){StringBuilder b=new StringBuilder();for(int i=0;i<400;i++)b.append(stamp(i*2000L)).append(i%20==r&&i<80?"lain ":"kata ").append((char)('a'+i%7)).append('\n');l.add(LyricLines.parse(b.toString()));}
  long t=System.nanoTime();assertEquals(20,LyricWords.settle(l).size());assertTrue(System.nanoTime()-t<4000000000L);
 }
 /** Any order of the rows gives the same rows in the same order, also when times are close; too many are refused whole. */
 @Test public void theOrderOfRowsMakesNoDifference()throws Exception{
  String text="satu dua tiga empat lima enam tujuh lapan sembilan sepuluh";
  List<LyricLines> l=new ArrayList<>();for(int i=0;i<LyricSource.TIMINGS;i++){StringBuilder b=new StringBuilder();LyricLines x=ten(text,0);for(int k=0;k<x.size();k++){long t=x.time(k)+i*200;b.append(String.format(Locale.ROOT,"[%02d:%02d.%03d]%s\n",t/60000,t/1000%60,t%1000,x.text(k)));}l.add(LyricLines.parse(b.toString()));}
  l.add(l.get(3));l.add(ten(text.replace("tiga","merah"),1));l.remove(5);
  List<LyricLines> want=LyricSource.agreed(l);assertEquals(LyricSource.TIMINGS,want.size());
  for(int seed=0;seed<30;seed++){Collections.shuffle(l,new Random(seed));same(want,LyricSource.agreed(l));}
  l.add(ten(text,50));for(int seed=0;seed<30;seed++){Collections.shuffle(l,new Random(seed));assertEquals(0,LyricSource.agreed(l).size());}
  // Never a part of an answer: 41 rows are not read as 40.
  StringBuilder lrc=new StringBuilder();LyricLines x=ten(text,0);for(int k=0;k<x.size();k++)lrc.append(String.format(Locale.ROOT,"[%02d:%02d]%s\n",x.time(k)/60000,x.time(k)/1000%60,x.text(k)));
  List<String> rows=new ArrayList<>();for(int i=0;i<40;i++)rows.add(row(i+1,"Ana","Lagu","",lrc.toString()));
  assertEquals(1,LyricSource.read("["+String.join(",",rows)+"]","Ana","Lagu").size());rows.add(row(41,"Ana","Lain","",lrc.toString()));assertEquals(0,LyricSource.read("["+String.join(",",rows)+"]","Ana","Lagu").size());
 }




 @Test public void lyricsAreUpOnlyDuringTheSong(){
  LyricLines l=LyricLines.parse("[00:10]a\n[00:20]b\n[00:40]");
  assertFalse(Lyrics.during(l,-4000));assertTrue(Lyrics.during(l,0));assertTrue(Lyrics.during(l,27000));assertFalse(Lyrics.during(l,29000));
 }
 @Test public void tooLittleOrNothingGivesNoAnswer(){
  LyricTracker.Range r=LyricTracker.Range.flat(0,1000);
  assertNull(LyricTracker.fit(new float[100],0,Collections.singletonList(new float[2000]),Collections.singletonList(song(1,9)),r));
  assertNull(LyricTracker.fit(new float[2000],0,new ArrayList<>(),new ArrayList<>(),r));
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
   LyricEar e=new LyricEar();List<float[]> out=new ArrayList<>();List<Long> at=new ArrayList<>();
   e.out=(p,t)->{out.add(p);at.add(t);};e.configure(rate,channels);
   for(int i=0;i<rate*3;i+=1024){ByteBuffer b=tone(440,rate,channels,i,1024,8);int p=b.position(),l=b.limit();e.sample(b,1_000_000_000_000L+i*1000000L/rate);assertEquals(p,b.position());assertEquals(l,b.limit());}
   String name=rate+"/"+channels;assertTrue(name,out.size()>=59);
   int up=0;float last=0,top=0;
   for(int k=0;k<20;k++){assertEquals(1600,out.get(k).length);for(int i=0;i<800;i++){float x=out.get(k)[i];if(last<0&&x>=0)up++;last=x;top=Math.max(top,Math.abs(x));assertEquals(name,0,out.get(k)[800+i],1e-6f);}}
   assertEquals(name,440,up,2);assertEquals(name,12000/32768f,top,.03f);
   for(int k=0;k<59;k++)assertEquals(name,1_000_000_000_000L+k*50000L,at.get(k),100);
  }
 }
 @Test public void aGapStartsAgainAndSilenceCostsNothing(){
  LyricEar e=new LyricEar();e.configure(48000,2);e.sample(tone(440,48000,2,0,4800,0),0);
  List<Long> at=new ArrayList<>();int breaks=e.breaks;e.out=(p,t)->at.add(t);
  e.sample(tone(440,48000,2,0,4800,0),100000);e.sample(tone(440,48000,2,0,4800,0),900000);
  assertEquals(Arrays.asList(100000L,150000L,900000L,950000L),at);
  assertEquals("a small gap keeps the place",breaks,e.breaks);e.sample(tone(440,48000,2,0,4800,0),9900000);assertEquals("a jump loses it",breaks+1,e.breaks);at.clear();for(int i=0;i<4;i++)at.add(0L);
  e.configure(0,2);e.sample(tone(440,48000,2,0,4800,0),1000000);assertEquals(4,at.size());
 }
 @Test public void thePlayersSoundGoesThroughTheTap()throws Exception{
  Audio a=Robolectric.buildService(Audio.class).create().get();
  java.lang.reflect.Method m=androidx.media3.exoplayer.DefaultRenderersFactory.class.getDeclaredMethod("buildAudioSink",Context.class,boolean.class,boolean.class);m.setAccessible(true);
  LyricTap t=(LyricTap)m.invoke(MeterSink.factory(a,a.meter),a.getApplicationContext(),false,false);int b=a.lyricMode.ear.breaks;t.flush();assertEquals(b+1,a.lyricMode.ear.breaks);t.release();
  a.p.getCurrentPosition();a.onDestroy();
 }
 @Test public void telephoneSoundIsNotRead(){
  LyricEar nine=new LyricEar();int[] k={0};nine.out=(p,t)->k[0]++;nine.configure(16000,9);nine.sample(ByteBuffer.allocateDirect(16000*18),0);assertEquals("nine channels",0,k[0]);
  for(int rate:new int[]{0,8000,11025,15999}){LyricEar e=new LyricEar();int[] n={0};e.out=(p,t)->n[0]++;e.configure(rate,2);for(int i=0;i<9;i++)e.sample(tone(440,Math.max(1,rate),2,0,4800,0),i*1000L);assertEquals(rate+"",0,n[0]);}
 }
 @Test public void refusesLyricsOfAnImpossibleSize(){
  String line="[00:01.00]"+new String(new char[4000]).replace('\0','a')+"\n";StringBuilder b=new StringBuilder();while(b.length()+line.length()<=LyricLines.MAX_CHARS)b.append(line);
  assertEquals(1,LyricLines.parse(b.toString()).size());b.append(line);try{LyricLines.parse(b.toString());fail();}catch(IllegalArgumentException expected){}
  b=new StringBuilder();for(int i=0;i<=LyricLines.MAX_CUES;i++)b.append("[00:01]");try{LyricLines.parse(b.toString());fail();}catch(IllegalArgumentException expected){}
 }
 private static LyricLines ten(String text,int plus){StringBuilder b=new StringBuilder();int i=0;for(String x:text.split(" ")){int t=plus+5*i++;b.append(String.format(Locale.ROOT,"[%02d:%02d]%s baris\n",t/60,t%60,x));}return LyricLines.parse(b.toString());}
 /** Two texts that share a refrain and all their times: both must reach the tracker, whichever comes first. */
 @Test public void noRivalIsEverDropped(){
  String base="satu dua tiga empat lima enam tujuh lapan sembilan sepuluh sebelas belas puluh ratus ribu juta";
  LyricLines a=ten(base,0),b=ten(base.replace("satu","merah"),0);
  List<LyricLines> two=LyricSource.agreed(Arrays.asList(a,b));assertEquals(2,two.size());assertTrue(has(two,a)&&has(two,b));same(two,LyricSource.agreed(Arrays.asList(b,a)));
  assertEquals("a true copy",1,LyricSource.agreed(Arrays.asList(a,ten(base,0))).size());both(true,a,ten(base.replace("satu","SATU,"),0));assertEquals("two seconds apart",2,LyricSource.agreed(Arrays.asList(a,ten(base,2))).size());
  for(int at=0;at<9;at++){
   List<LyricLines> many=new ArrayList<>();for(int i=0;i<9;i++)many.add(ten(base,2*i));LyricLines rival=ten(base.replace("satu","merah"),2*at);
   many.add(rival);assertEquals(10,LyricSource.agreed(many).size());Collections.reverse(many);assertTrue(has(LyricSource.agreed(many),rival));
  }
  // Six against six, with a refrain in common: no telling, whichever comes first.
  String[] x={"satu dua tiga empat lima enam refrain refrain refrain refrain","merah hijau biru putih hitam jingga refrain refrain refrain refrain"};
  for(int first=0;first<2;first++){List<LyricLines> l=new ArrayList<>();for(int g=0;g<2;g++)for(int i=0;i<6;i++)l.add(ten(x[(g+first)%2],3*i+g));assertEquals(0,LyricSource.agreed(l).size());}
  List<LyricLines> all=new ArrayList<>();for(int i=0;i<13;i++)all.add(ten(x[0].replace("satu dua tiga empat lima enam",new String(new char[6]).replace("\0",(char)('a'+i)+""+(char)('b'+i)+(char)('c'+i)+" ").trim()),0));assertEquals(0,LyricSource.agreed(all).size());
 }

 @Test public void refusesTextThatGrowsTooLarge(){
  StringBuilder b=new StringBuilder();for(int i=0;i<100;i++)b.append(String.format(Locale.ROOT,"[%02d:%02d]",i/60,i%60));b.append(new String(new char[4000]).replace('\0','x'));
  try{LyricLines.parse(b.toString());fail();}catch(IllegalArgumentException expected){}
 }
 /** Rows have the same words when they share four fifths of their letters in threes. */
 @Test public void howMuchTwoTextsMustShare(){
  String abc="abcdefghijklmnopqrstuvwxyz0123456789",z="9z8y7x6w5v4u3t2s1r0q";
  LyricLines a=words(abc),most=words(abc.substring(0,31)+z.substring(0,5)),less=words(abc.substring(0,28)+z.substring(0,8)),half=words(abc.substring(0,18)+z.substring(0,18));
  assertEquals("29 of 34",2,LyricSource.most(Arrays.asList(a,most)).size());assertEquals("26 of 34",0,LyricSource.most(Arrays.asList(a,less)).size());assertEquals(0,LyricSource.most(Arrays.asList(half,a)).size());
  LyricLines left=words(z.substring(0,5)+abc.substring(5)),right=words(abc.substring(0,31)+"ZYXWV");
  assertEquals("both like the first, but not each other",0,LyricSource.most(Arrays.asList(a,left,right)).size());assertEquals(2,LyricSource.most(Arrays.asList(a,left)).size());assertEquals(2,LyricSource.most(Arrays.asList(a,right)).size());
  LyricLines other=words("zyxwvutsrqponmlkjihgfedcba");
  assertEquals("two of three",Arrays.asList(a,most),LyricSource.most(Arrays.asList(a,other,most)));assertEquals("two of four are not most",0,LyricSource.most(Arrays.asList(a,other,most,words("nothing at all like the others"))).size());
 }

 static LyricLines words(String s){return LyricLines.parse("[00:01]"+s);}
 @Test public void aFaultInTheLyricsNeverReachesTheSound()throws Exception{
  LyricEar e=new LyricEar();e.configure(16000,1);int[] calls={0};e.out=(p,t)->{calls[0]++;throw new IllegalStateException("fault");};
  AtomicInteger played=new AtomicInteger();
  androidx.media3.exoplayer.audio.AudioSink out=(androidx.media3.exoplayer.audio.AudioSink)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{androidx.media3.exoplayer.audio.AudioSink.class},(x,m,v)->{
   if(m.getName().equals("handleBuffer")){ByteBuffer b=(ByteBuffer)v[0];played.addAndGet(b.remaining());b.position(b.limit());return true;}
   Object r=null;Class<?> k=m.getReturnType();if(k==boolean.class)r=false;else if(k==long.class)r=7000000L;else if(k==int.class)r=0;return r;});
  LyricTap t=new LyricTap(out,e);
  for(int i=0;i<4;i++)assertTrue(t.handleBuffer(tone(440,16000,1,0,1600,0),i*100000L,1));
  assertEquals(4*3200,played.get());assertEquals("it stops listening",1,calls[0]);assertNull(e.out);assertTrue(e.broken);
  t.getCurrentPositionUs(false);assertEquals(7000,e.heard());int b=e.breaks;t.flush();assertEquals(Long.MIN_VALUE,e.heard());assertTrue(e.breaks>b);
  t.configure(new Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setPcmEncoding(C.ENCODING_PCM_FLOAT).setSampleRate(48000).setChannelCount(2).build(),0,null);
  List<Long> at=new ArrayList<>();e.out=(p,q)->at.add(q);ByteBuffer pcmFloat=ByteBuffer.allocateDirect(4800*8).order(ByteOrder.LITTLE_ENDIAN);for(int i=0;i<4800;i++)pcmFloat.putFloat(.2f).putFloat(.2f);pcmFloat.flip();t.handleBuffer(pcmFloat,0,1);assertEquals("float PCM also captured",2,at.size());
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
  Random r=new Random(1);for(int i=0;i<1300;i++){float[] p=new float[1600];for(int k=0;k<1600;k++)p[k]=(float)(.1*r.nextGaussian());v.add(p,i*50000L);}
  float[] s=v.sung(0,v.size());assertEquals(1299,s.length);for(float x:s)assertTrue(x>=-3.9&&x<=3.9);
  try{new LyricVoice(new byte[100]);fail();}catch(IllegalArgumentException expected){}
 }
 @Test public void aLongSessionForgetsTheOldestHalf(){
  LyricVoice v=new LyricVoice(null);float[] p=new float[1600];int n=LyricVoice.MAX+500;for(int i=0;i<n;i++)v.add(p,i*50000L);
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
  for(String s:new String[]{"","ADBREAK_LENGTH_30000","adbreak - x","A - B\u0007c"," - ","News at ten"}){now[0]++;t.onMetadata(icy(s));assertFalse(s,t.now.song());}
  t.onMediaItemTransition(null,0);assertNull(t.now);
  t.onMetadata(hls("B","Three"));assertFalse(t.now.began);t.onPlaybackStateChanged(Player.STATE_IDLE);assertNull(t.now);
  t.onMetadata(new Metadata());assertNull(t.now);
 }
 @Test public void aBreakInTheSoundKeepsTheSongButNotItsPlace(){
  long[] now={5000};LyricTitles t=new LyricTitles(()->now[0]);t.put("X","y");t.put("Ana","Lagu");LyricTitles.Title was=t.current();assertTrue(was.began);
  t.restart();now[0]=Long.MIN_VALUE;assertNull(t.current());now[0]=90000;assertNotSame(was,t.current());assertEquals("Lagu",t.current().title);assertEquals(90000,t.current().at);assertFalse(t.current().began);
  LyricTitles.Title one=t.current();t.put("X","y");t.put("Ana","Lagu");assertNotSame("played again",one,t.current());
 }
 @Test public void seesTheNextSongInWhatIsDownloaded()throws Exception{
  StringBuilder b=new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:10\n#EXT-X-MEDIA-SEQUENCE:7\n");
  for(String n:new String[]{"ALAHAI","ALAHAI","ALAHAI","Satu, \\\"Dua\\\"".replace("\\\"","'")})b.append("#EXTINF:10,title=\"").append(n).append("\",artist=\"EZRA KAIRO\"\nhttps://x.example/").append(n.hashCode()).append(".aac\n");
  androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist p=(androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist)new androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser().parse(android.net.Uri.parse("https://x.example/a.m3u8"),new ByteArrayInputStream(b.toString().getBytes("UTF-8")));
  java.lang.reflect.Constructor<?> make=androidx.media3.exoplayer.hls.HlsManifest.class.getDeclaredConstructors()[0];make.setAccessible(true);Object m=make.newInstance(androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist.createSingleVariantMultivariantPlaylist("https://x.example/a.m3u8"),p);
  LyricTitles.Title t=new LyricTitles.Title("EZRA KAIRO","ALAHAI",0,true);
  assertEquals(18000,LyricTitles.change(m,12000,t));assertEquals("already on, whatever the title still says",0,LyricTitles.change(m,31000,t));assertEquals(0,LyricTitles.change(m,30000,t));
  assertEquals("another artist",0,LyricTitles.change(m,0,new LyricTitles.Title("ANA","ALAHAI",0,true)));assertEquals("written otherwise",18000,LyricTitles.change(m,12000,new LyricTitles.Title("Ezra  Kairo","Alahai",0,true)));assertEquals(-1,LyricTitles.change(null,0,t));assertEquals(-1,LyricTitles.change(m,0,null));
 }
 /** An HLS playlist as the stations send it: every segment says 10 s, with the names of what is in it. */
 private static Object playlist(long first,String[]... songs)throws Exception{
  StringBuilder b=new StringBuilder("#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXT-X-MEDIA-SEQUENCE:"+first+"\n");
  for(String[] s:songs)if(s==null)b.append("#EXTINF:10,\nhttps://x.example/").append(first++).append(".aac\n");else b.append("#EXTINF:10,title=\"").append(s[1]).append("\",artist=\"").append(s[0]).append("\"\nhttps://x.example/").append(first++).append(".aac\n");
  Object p=new androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser().parse(android.net.Uri.parse("https://x.example/a.m3u8"),new ByteArrayInputStream(b.toString().getBytes("UTF-8")));
  java.lang.reflect.Constructor<?> make=androidx.media3.exoplayer.hls.HlsManifest.class.getDeclaredConstructors()[0];make.setAccessible(true);
  return make.newInstance(androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist.createSingleVariantMultivariantPlaylist("https://x.example/a.m3u8"),p);
 }
 /**
  * What the owner saw on a Mi Box with 0.9.1: after some songs the lyrics stayed away until Ambient was opened anew. The stations'
  * segments say 10 s and hold 9.985 s (measured 28 December 2026). The playlist runs ahead of the sound by a second in eleven
  * minutes, and the last segment of the song before then seemed to be on still when the new title came: over, and for good.
  */
 @Test public void threeHoursOnTheNextSongStillHasItsLyrics()throws Exception{
  final double real=9985;int songs=0;
  for(int behind=20000;behind<=38000;behind+=2000){               // how far the sound is behind the station
   LyricTitles.Edge e=null;LyricTitles.Title t=null;Object m=null;long first=-1,load=0;int on=-1;
   for(long x=0;x<3*3600000L;x+=500){                              // x: what is heard, in milliseconds
    if(x>=load){                                                   // the player asks again after ten seconds, or five when nothing was new
     long n=Math.max(0,(long)((x+behind)/real)-3);boolean anew=n!=first;load=x+(anew?10000:5000);
     if(anew){first=n;m=playlist(n,named(n),named(n+1),named(n+2));}
    }
    long k=(long)(x/real);int song=(int)(k/22);
    if(song!=on){on=song;songs++;String[] w=named(k);t=new LyricTitles.Title(w[0],w[1],x,true);e=new LyricTitles.Edge();}
    boolean over=e.over(LyricTitles.change(m,x-first*10000,t),6500,x);long left=(long)((song+1)*22*real)-x;
    if(left>7000)assertFalse("behind "+behind+" ms, after "+x/60000+" min, "+left/1000+" s before the end",over);
   }
  }
  assertTrue(songs>400);
 }
 private static String[] named(long segment){return new String[]{"Ana","Lagu "+(char)('A'+segment/22%26)};}
 /** What comes before a segment of this song is past, a jingle in between too; names are read as the title was. */
 @Test public void onlyWhatFollowsTheSongEndsIt()throws Exception{
  LyricTitles.Title t=new LyricTitles.Title("Ana","Lagu B",0,true);String[] a={"Ana","Lagu A"},b={"Ana","Lagu B"},c={"Ana","Lagu C"},none={" ",""},one={"","Ana - Lagu B"};
  assertEquals(-1,LyricTitles.change(playlist(0,a,b,b),2000,t));assertEquals(-1,LyricTitles.change(playlist(0,b,none,b),2000,t));assertEquals(18000,LyricTitles.change(playlist(0,a,b,c),2000,t));
  assertEquals(8000,LyricTitles.change(playlist(0,b,none,c),2000,t));assertEquals(0,LyricTitles.change(playlist(0,c,c,c),2000,t));assertEquals(0,LyricTitles.change(playlist(0,b,c,c),12000,t));assertEquals(-1,LyricTitles.change(playlist(0,one,one,one),2000,t));
 }
 @Test public void onceTheNextSongIsOnTheOldOneStaysOver(){
  LyricTitles.Edge e=new LyricTitles.Edge();
  assertFalse(e.over(-1,6500,0));assertFalse(e.over(7000,6500,100));assertTrue(e.over(6400,6500,200));assertFalse("a moment only",e.over(-1,6500,700));assertTrue(e.over(6400,6500,1300));assertFalse("another moment",e.over(-1,6500,1400));
  assertTrue(e.over(6000,6500,1500));assertTrue(e.over(5000,6500,2500));assertTrue("however late the title",e.over(-1,6500,3000));assertTrue(e.over(20000,6500,90000));
 }
 @Test public void knowsHowEachKindOfStationNamesSongs()throws Exception{
  LyricTitles.Timing era=LyricTitles.timing("https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"),hot=LyricTitles.timing("https://stream.rcs.revma.com/drakdf8mtd3vv/hls.m3u8"),suria=LyricTitles.timing("https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FM.mp3");
  assertTrue(era.late<10000);assertTrue(hot.early>10000);assertEquals("SURIA_FM",suria.triton);assertNull(era.triton);
  assertNull(LyricTitles.timing(null));
  // The second address the app falls back to is the same station.
  assertNotNull(LyricTitles.timing("https://stream.rcs.revma.com/gs7xxfmbv4uvv"));assertEquals("SURIA_FM",LyricTitles.timing("https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FMAAC.aac").triton);
  for(String u:new String[]{"","https://stream.rcs.revma.com/7ww2a4tbv4uvv/hls.m3u8","https://stream.rcs.revma.com/other/hls.m3u8","https://stream.rcs.revma.com.evil.example/gs7xxfmbv4uvv","https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FMX.mp3"})assertNull(u,LyricTitles.timing(u));
  // Exactly the ten stations the owner chose, by the addresses in the app's own list.
  Set<String> on=new TreeSet<>();for(Library.Item x:Library.seed(RuntimeEnvironment.getApplication()))if(x.k==0&&LyricTitles.timing(x.u)!=null)on.add(x.t);
  assertEquals(new TreeSet<>(Arrays.asList("Suria FM","SINAR","ERA","Hot FM","Kool 101","GEGAR","MIX","HITZ","LITE","Fly FM")),on);
  LyricTitles.Title t=new LyricTitles.Title("a","b",500000,true);LyricTracker.Range r=Lyrics.range(t,era,Long.MIN_VALUE,200000);
  assertTrue(r.a<500000&&r.b>=500000&&r.lo<r.a&&r.hi>r.b);
  r=Lyrics.range(new LyricTitles.Title("a","b",500000,false),era,Long.MIN_VALUE,200000);assertEquals(300000,r.lo);
  r=Lyrics.range(t,suria,400000,200000);assertTrue(r.a<400000&&r.b>=400000);
 }
 static String cue(String artist,String title,long at,String seconds,String type){
  return "<nowplaying-info mountName=\"SURIA_FM\" type=\""+type+"\"><property name=\"cue_time_duration\"><![CDATA["+seconds+"]]></property><property name=\"cue_time_start\"><![CDATA["+at+"]]></property><property name=\"cue_title\"><![CDATA["+title+"]]></property><property name=\"track_artist_name\"><![CDATA["+artist+"]]></property></nowplaying-info>";
 }
 @Test public void readsTritonsLogByTheServersClock(){
  String x=cue("ANA & ANI","Lagu Satu",1000000,"200.5","track");
  assertEquals(60000,LyricCue.read(x,"Ana, Ani","LAGU SATU",1060000));assertEquals("not up yet",-5000,LyricCue.read(x,"Ana, Ani","Lagu Satu",995000));
  assertEquals(0,LyricCue.read(x,"Ana, Ani","Lagu",1060000));assertEquals(0,LyricCue.read(x,"Ana, Ani","Lagu Satu Lagi",1060000));assertEquals(0,LyricCue.read(x,"Budi","Lagu Satu",1060000));assertEquals("long over",0,LyricCue.read(x,"Ana, Ani","Lagu Satu",1240000));
  assertEquals("a jingle",0,LyricCue.read(cue("Ana","Lagu",1000000,"10","track"),"Ana","Lagu",1005000));assertEquals(0,LyricCue.read(cue("Ana","Lagu",1000000,"200","ad"),"Ana","Lagu",1005000));
  assertEquals("two times",0,LyricCue.read(cue("Ana","Lagu",1000000,"200","track")+cue("Ana","Lagu",1049000,"200","track"),"Ana","Lagu",1060000));
  assertEquals(0,LyricCue.read("","Ana","Lagu",1));assertEquals(0,LyricCue.read(cue("Ana","Lagu",1000000,"x","track"),"Ana","Lagu",1005000));
 }

 // ---- the lyrics source
 static String lrc(int seed){LyricLines l=song(seed,12);StringBuilder b=new StringBuilder();for(int i=0;i<l.size();i++)b.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]%s\n",l.time(i)/60000,l.time(i)/1000%60,l.time(i)%1000/10,l.text(i)));return b.toString();}
 static String row(int id,String artist,String title,String album,String lrc){
  try{return new org.json.JSONObject().put("id",id).put("artistName",artist).put("trackName",title).put("albumName",album).put("duration",200).put("instrumental",false).put("syncedLyrics",lrc==null?org.json.JSONObject.NULL:lrc).toString();}catch(org.json.JSONException e){throw new AssertionError(e);}
 }
 @Test @Config(sdk={21,35}) public void takesOnlyTheSameSongAndTheWordsMostRowsAgreeOn()throws Exception{
  String a=lrc(1),b=lrc(2);
  assertEquals(1,LyricSource.read("["+row(1,"Ana","Lagu","",a)+"]","ANA","lagu").size());
  assertEquals("a row without an album adds nothing to one with (CAR-38)",0,LyricSource.read("["+row(1,"Ana","Lagu","",a)+","+row(2,"Ana","Lagu","X",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals("same timing once",1,LyricSource.read("["+row(1,"Ana","Lagu","Y",a)+","+row(2,"Ana","Lagu","X",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals("copies have one vote (CAR-28)",0,LyricSource.read("["+row(1,"Ana","Lagu","X",a)+","+row(2,"Ana","Lagu","X",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals("a tie",0,LyricSource.read("["+row(1,"Ana","Lagu","",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals(0,LyricSource.read("["+row(1,"Ana","Lagu","Konsert Live",a)+","+row(2,"Ani","Lagu","",a)+","+row(3,"Ana","Lagu (Remix)","",a)+","+row(4,"Ana","Lagu","",null)+","+row(5,"Ana","Lagu","","[99:99]x")+"]","Ana","Lagu").size());
  // One row sent twice is one voice; rows without a number or with an impossible length have none.
  assertEquals(0,LyricSource.read("["+row(9,"Ana","Lagu","",a)+","+row(9,"Ana","Lagu","",a)+","+row(3,"Ana","Lagu","",b)+"]","Ana","Lagu").size());
  assertEquals(0,LyricSource.read("["+row(0,"Ana","Lagu","",a)+"]","Ana","Lagu").size());
  for(double d:new double[]{0,1,20,1000,Double.MAX_VALUE})assertEquals(""+d,0,LyricSource.read("["+row(1,"Ana","Lagu","",a).replace("\"duration\":200","\"duration\":"+d)+"]","Ana","Lagu").size());
  assertEquals(1,LyricSource.read("["+row(1,"Ana","Señorita","",a)+"]","Ana","SENORITA").size());assertEquals(0,LyricSource.read("["+row(1,"","Lagu","",a)+"]","","Lagu").size());
  assertEquals(0,LyricSource.read("["+row(1,"Ana","Lagu (Cover)","",a)+"]","Ana","Lagu").size());
  // Guests may be left out, but two different ones are two recordings.
  assertEquals(1,LyricSource.read("["+row(1,"Ana feat. Budi","Lagu","",a)+"]","Ana","Lagu").size());assertEquals(1,LyricSource.read("["+row(1,"Ana","Lagu","",a)+"]","Ana / Budi","Lagu").size());
  assertEquals(1,LyricSource.read("["+row(1,"Ana & Cici, Budi Bin X","Lagu","",a)+"]","Ana / BUDI B","Lagu").size());assertEquals(0,LyricSource.read("["+row(1,"Ana & Alice","Lagu","",a)+"]","Ana / Al","Lagu").size());assertEquals(0,LyricSource.read("["+row(1,"Ana & Aminah","Lagu","",a)+"]","Ana / Amina","Lagu").size());assertEquals(0,LyricSource.read("["+row(1,"Ana & Cici","Lagu","",a)+"]","Ana / Budi","Lagu").size());
  assertEquals("AMAN RA",LyricSource.first("AMAN RA / AMIR MASDI"));assertEquals("Ana",LyricSource.first("Ana ft. Ani"));assertEquals("Lagu (Live)",LyricSource.plain("Lagu (feat. Ani) (Live)"));
 }
/** A small web server for one answer; it counts what it is asked. */
 /**
  * No test may reach the real services or stations. On GitHub the player did connect: what ERA was playing at that moment took
  * the place of the song in the test. Now they are behind a proxy that never answers, so the player goes on waiting. Only what Robolectric
  * downloads for itself goes its usual way.
  */
 static final String NOBODY="http://127.0.0.1:1";private static ServerSocket silent;private static ProxySelector usual;
 @org.junit.Before public void alone()throws IOException{
  LyricShelf.dir=null;LyricSide.forget();LyricSource.base=LyricCue.base=NOBODY;LyricSource.blocked=0;if(usual==null)usual=ProxySelector.getDefault();if(silent==null)silent=new ServerSocket(0,4000,InetAddress.getByName("127.0.0.1"));
  final Proxy away=new Proxy(Proxy.Type.HTTP,new InetSocketAddress("127.0.0.1",silent.getLocalPort()));
  ProxySelector.setDefault(new ProxySelector(){
   @Override public List<Proxy> select(URI u){String h=String.valueOf(u.getHost());return h.endsWith(".googleapis.com")||h.endsWith(".maven.org")||h.endsWith(".apache.org")?usual.select(u):Collections.singletonList(h.equals("127.0.0.1")?Proxy.NO_PROXY:away);}
   @Override public void connectFailed(URI u,SocketAddress a,IOException e){}
  });
 }
 @org.junit.After public void together(){ProxySelector.setDefault(usual);} // the other classes run in the same process
 static final class Web implements Closeable {
  final ServerSocket s=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"));final AtomicInteger asked=new AtomicInteger();final AtomicReference<String> seen=new AtomicReference<>("");volatile java.util.concurrent.CountDownLatch hold;
  Web(String head,byte[] body)throws IOException{
   Thread t=new Thread(()->{try{while(true){Socket k=s.accept();new Thread(()->{try(Socket c=k){
    int n=0;byte[] b=new byte[4096];n=c.getInputStream().read(b);asked.incrementAndGet();seen.set(new String(b,0,Math.max(0,n),"UTF-8"));if(hold!=null)hold.await();
    OutputStream o=c.getOutputStream();o.write(("HTTP/1.1 "+head+"\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes());o.write(body);
   }catch(Exception gone){}}).start();}}catch(IOException end){}});t.setDaemon(true);t.start();LyricSource.base="http://127.0.0.1:"+s.getLocalPort();LyricSource.blocked=0;
  }
  public void close()throws IOException{s.close();LyricSource.base=NOBODY;LyricSource.blocked=0;}
 }
 static LyricCall yes(){return new LyricCall(()->true);}
 @Test public void waitsWhenTheSourceAsksTo()throws Exception{
  try(Web w=new Web("429 Slow\r\nRetry-After: 7200",new byte[0])){
   for(int i=0;i<3;i++)try{LyricSource.find("Ana","Lagu & dua",yes());fail();}catch(IOException expected){}
   assertEquals(1,w.asked.get());assertTrue(w.seen.get(),w.seen.get().contains("track_name=Lagu+%26+dua&artist_name=Ana"));
   assertTrue(LyricSource.blocked-android.os.SystemClock.elapsedRealtime()>=7199000);
  }
  long now=1798243200000L;
  for(int i=0;i<50;i++){
   long p=LyricSource.pause("7200",0,now);assertTrue(p>=7200000&&p<=7200000*1.3);p=LyricSource.pause("Wed, 30 Dec",now+300000000L,now);assertTrue(p>=300000000L&&p<=390000000L);
   p=LyricSource.pause(null,0,now);assertTrue(p>=60000&&p<=78000);assertTrue(LyricSource.pause("-5",0,now)>=60000);assertTrue(LyricSource.pause("0",0,now)>=1000);
  }
 }
 @Test public void aBusySourceIsLeftAloneAndARedirectIsNotFollowed()throws Exception{
  try(Web w=new Web("503 Busy\r\nRetry-After: 7200",new byte[0])){for(int i=0;i<3;i++)try{LyricSource.find("Ana","Lagu V",yes());fail();}catch(IOException expected){}assertEquals(1,w.asked.get());}
  try(Web to=new Web("200 OK\r\nContent-Type: application/json","[]".getBytes());Web w=new Web("302 Found\r\nLocation: http://127.0.0.1:"+to.s.getLocalPort()+"/x",new byte[0])){
   try{LyricSource.find("Ana","Lagu W",yes());fail();}catch(IOException expected){}assertEquals(1,w.asked.get());assertEquals(0,to.asked.get());
  }
 }
 /** Called off between the connection and the request, and tried again on the same connection afterwards. */
 @Test public void nothingLeavesOnceCalledOff()throws Exception{
  try(Web w=new Web("200 OK","x".getBytes())){
   for(int i=0;i<10;i++){int[] n={0};LyricCall[] c={null};c[0]=new LyricCall(()->{if(++n[0]==2)c[0].cancel();return n[0]<2;});try{c[0].get(LyricSource.base+"/",2000);fail();}catch(IOException expected){}assertEquals("asked again after connecting",2,n[0]);}
   Thread.sleep(200);assertEquals("",w.seen.get());
  }
 }


 @Test public void takesNothingButGoodAnswers()throws Exception{
  byte[] body=("["+row(1,"Ana","Lagu P","",lrc(1))+"]").getBytes("UTF-8");
  for(String head:new String[]{"200 OK\r\nContent-Type: text/html","200 OK","302 Found\r\nLocation: http://127.0.0.1:1/\r\nContent-Type: application/json","500 No\r\nContent-Type: application/json"})
   try(Web w=new Web(head,body)){try{LyricSource.find("Ana","Lagu P",yes());fail(head);}catch(IOException expected){}}
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+new String(new char[LyricSource.MAX]).replace('\0',' ')+"]").getBytes())){try{LyricSource.find("Ana","Lagu P",yes());fail();}catch(IOException tooLarge){}}
  try(Web w=new Web("200 OK\r\nContent-Type: application/json; charset=utf-8",body)){for(int i=0;i<3;i++)assertEquals(1,LyricSource.find("Ana","Lagu P",yes()).size());assertEquals("kept",1,w.asked.get());}
 }
 /** What the owner saw with "The Reason" on MIX: every row had the first line, two of them three seconds earlier, and so nobody saw it. */
 @Test @Config(sdk={21,35}) public void oneOddRowHidesNoLine()throws Exception{
  String[] w=new String[20];for(int i=0;i<20;i++)w[i]="baris nombor "+(char)('a'+i)+" lagu ini";List<String> r=new ArrayList<>();
  for(int k=0;k<8;k++){StringBuilder b=new StringBuilder();if(k==7)b.append("[00:01.00]Lirik oleh seseorang\n");
   for(int i=0;i<20;i++){int at=14+i*5-(i==0&&k>5?3:0);b.append(String.format(Locale.ROOT,"[%02d:%02d.00]%s\n",at/60,at%60,k==i-9?"baris no "+(char)('a'+i)+" lagu ini":w[i]));}r.add(row(k+1,"Ana","Lagu Penuh","Album "+k,b.toString()));}
  for(int seed=0;seed<6;seed++){
   Collections.shuffle(r,new Random(seed));List<LyricLines> l=LyricSource.read("["+String.join(",",r)+"]","Ana","Lagu Penuh");assertFalse(l.isEmpty());
   for(LyricLines x:l){List<String> seen=new ArrayList<>();for(int i=0;i<x.size();i++)if(!x.shown(i).isEmpty())seen.add(x.shown(i));assertEquals("no gap, and nobody's credits: "+seen,20,seen.size());assertEquals(w[0],seen.get(0));}
  }
  // A line that one row alone has, where nobody else sings, stays away.
  r.clear();for(int k=0;k<5;k++){StringBuilder b=new StringBuilder();for(int i=0;i<20;i++){int at=14+i*5+(i>9?40:0);b.append(String.format(Locale.ROOT,"[%02d:%02d.00]%s\n",at/60,at%60,w[i]));if(i==9&&k==0)b.append("[01:20.00]www.contoh.com\n");}r.add(row(k+1,"Ana","Lagu Penuh","Album "+k,b.toString()));}
  for(LyricLines x:LyricSource.read("["+String.join(",",r)+"]","Ana","Lagu Penuh"))for(int i=0;i<x.size();i++)assertFalse(x.shown(i).contains("www"));
 }
 /** What the owner saw with "Good Life" on MIX: twenty rows, and each brought the time of every word, which nobody here reads. The answer was 939 kB, more than was allowed, so there were no lyrics. */
 @Test @Config(sdk={21,35}) public void aLongAnswerIsReadToo()throws Exception{
  String words=new String(new char[46000]).replace('\0','w');StringBuilder b=new StringBuilder("[");
  for(int i=0;i<20;i++)b.append(i==0?"":",").append(new org.json.JSONObject(row(i+1,"Ana","Lagu Panjang","Album "+i,lrc(1))).put("lyricsfile",words));
  byte[] body=b.append("]").toString().getBytes(StandardCharsets.UTF_8);assertTrue(body.length>900000);
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",body)){assertFalse(LyricSource.find("Ana","Lagu Panjang",yes()).isEmpty());assertEquals(1,w.asked.get());}
  // And twenty rows of a song with as many words as the longest known.
  b=new StringBuilder("[");StringBuilder l=new StringBuilder();for(int i=0;i<160;i++)l.append(String.format(Locale.ROOT,"[%02d:%02d.00]baris nombor %d dengan banyak perkataan di dalamnya\n",i/60,i%60,i));
  for(int i=0;i<20;i++)b.append(i==0?"":",").append(row(i+1,"Ana","Lagu Laju","Album "+i,l.toString()));assertFalse(LyricSource.read(b.append("]").toString(),"Ana","Lagu Laju").isEmpty());
 }
 @Test public void asksOnceForTheSameSongAndAgainLaterWhenThereWasNone()throws Exception{
  try(Web w=new Web("200 OK\r\nContent-Type: application/json","[]".getBytes())){
   List<Thread> all=new ArrayList<>();for(int i=0;i<4;i++){Thread t=new Thread(()->{try{LyricSource.find("Ana","Lagu Q",yes());}catch(Exception e){}});all.add(t);t.start();}for(Thread t:all)t.join();
   // Once as it is, once without the artist, and twice with one word of the title: all four, whoever asks, and no more for ten minutes.
   assertEquals(4,w.asked.get());org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMinutes(11));LyricSource.find("Ana","Lagu Q",yes());assertEquals(8,w.asked.get());
  }
 }
 @Test public void aCallThatIsOffAsksNothingAndOneUnderWayIsCut()throws Exception{
  try(Web w=new Web("200 OK\r\nContent-Type: application/json","[]".getBytes())){
   LyricCall c=yes();c.cancel();try{LyricSource.find("Ana","Lagu R",c);fail();}catch(IOException expected){}
   try{LyricSource.find("Ana","Lagu R",new LyricCall(()->false));fail();}catch(IOException expected){}
   try{LyricCue.began("SURIA_FM","Ana","Lagu R",c);fail();}catch(IOException expected){}
   assertEquals(0,w.asked.get());
   w.hold=new java.util.concurrent.CountDownLatch(1);LyricCall d=yes();AtomicReference<Exception> end=new AtomicReference<>();Thread t=new Thread(()->{try{LyricSource.find("Ana","Lagu S",d);}catch(Exception e){end.set(e);}});t.start();
   for(int i=0;i<200&&w.asked.get()==0;i++)Thread.sleep(10);assertEquals(1,w.asked.get());d.cancel();t.join(4000);assertFalse("still waiting",t.isAlive());assertNotNull(end.get());w.hold.countDown();
  }
 }

 // ---- songs heard before
 private static final int IN=LyricVoice.IN;
 private static byte[] toneModel(){ByteBuffer net=ByteBuffer.allocate(4*(IN+3)).order(ByteOrder.LITTLE_ENDIAN);net.putFloat(4*LyricVoice.BANDS,-1).putFloat(4*(IN+1),6).putFloat(4*(IN+2),-3);return net.array();}
 /** Made-up music: three notes that change four times a second, as the seed of each bar says. seeds[i] is the i-th ten seconds. */
 private static LyricVoice play(int[] seeds,double from,double to,long at,double gain){
  LyricVoice v=new LyricVoice(toneModel());Random noise=new Random((long)(from*7+gain*100));
  for(int k=(int)(from*20);k<(int)(to*20);k++){
   float[] p=new float[1600];int note=k/5;Random r=new Random(seeds[k/200]*1000L+note%40);double f1=100+r.nextInt(500),f2=600+r.nextInt(1500),f3=2200+r.nextInt(4000),l1=r.nextDouble(),l2=r.nextDouble(),l3=r.nextDouble();
   for(int i=0;i<800;i++){double z=2*Math.PI*(k*800L+i)/16000;p[i]=p[i+800]=(float)(gain*(l1*Math.sin(f1*z)+l2*Math.sin(f2*z)+l3*Math.sin(f3*z)+.02*noise.nextGaussian())/4);}
   v.add(p,at+(k-(long)(from*20))*50000L);
  }
  return v;
 }
 private static int[] seeds(int... s){return s;}
 private static final LyricTracker.Range BEGAN=new LyricTracker.Range(-20000,20000,0,2000,1000);
 private static List<LyricLines> until(int seconds){return Collections.singletonList(at("[00:05]satu dua",String.format(Locale.ROOT,"[%02d:%02d]tiga empat",seconds/60,seconds%60)));}
 private static File folder()throws IOException{File f=File.createTempFile("songs","");assertTrue(f.delete());return f;}
 /** Another day, louder and with other noise, tuned in halfway: the place is known after twenty seconds, and the rest of the song counts as heard. */
 @Test public void aSongHeardOnceIsRecognisedHalfway()throws Exception{
  int[] song=seeds(1,2,3,4,5,6,7,8,9,10,11,12);File dir=folder();LyricMemory m=new LyricMemory(dir);m.open("a");
  LyricVoice v=play(song,0,120,0,.5);m.keep(v,0,v.size(),BEGAN);
  m=new LyricMemory(dir);m.open("a");assertEquals(1,m.kinds());v=play(song,43,90,5_000_000_000L,.8);
  assertFalse(m.hear(v,0,v.at(5_000_000_000L+19_000_000L),until(110)));assertFalse("one window is not enough",m.known());
  m.hear(v,0,v.at(5_000_000_000L+22_000_000L),until(110));assertTrue(m.known());
  assertEquals(5_000_000-43_000,m.began().a,200);
  float[] now=v.sung(0,440);LyricMemory.Heard h=m.with(now,v.time(0)/1000);assertEquals(5_000_000-43_000,h.at,200);assertEquals(120*20,h.voice.length,20);
  int o=(int)((v.time(0)/1000-h.at)/50);for(int i=0;i<440;i++)assertEquals("what is heard now goes first",now[i],h.voice[o+i],0);
  m.restart();assertFalse(m.known());assertSame(now,m.with(now,0).voice);
  m.open("b");assertEquals("another song",0,m.kinds());
 }
 @Test public void anotherSongOrVersionIsNotRecognised()throws Exception{
  File dir=folder();LyricMemory m=new LyricMemory(dir);m.open("a");LyricVoice v=play(seeds(1,2,3,4,5,6,7,8,9,10,11,12),0,120,0,.5);m.keep(v,0,v.size(),BEGAN);
  v=play(seeds(21,22,23,24,25,26,27,28),0,80,0,.5);m.hear(v,0,v.size(),until(110));assertFalse(m.known());
  // It begins the same and goes on otherwise: believed at first, and given up twenty seconds later.
  m.restart();v=play(seeds(1,2,3,31,32,33,34,35),0,80,0,.5);m.hear(v,0,v.at(30_000_000),until(110));assertTrue(m.known());assertTrue(m.hear(v,0,v.at(51_000_000),until(110)));assertFalse(m.known());
 }
 /** Twenty seconds that match are not enough when the half minute before them does not. */
 @Test public void whatWasHeardBeforeMustAgreeToo()throws Exception{
  LyricMemory m=new LyricMemory(folder());m.open("a");LyricVoice v=play(seeds(1,2,3,4,5,6,7,8,9,10,11,12),0,120,0,.5);m.keep(v,0,v.size(),BEGAN);
  v=play(seeds(0,31,32,33,5,6,7),10,62,0,.5);m.hear(v,0,v.size(),until(110));assertFalse(m.known());
  v=play(seeds(0,2,3,4,5,6,7),10,62,0,.5);m.restart();m.hear(v,0,v.size(),until(110));assertTrue(m.known());
 }
 @Test public void aPrintIsFoundInOnePlaceOrNone(){
  Random r=new Random(8);int[] up=new int[900],known=new int[900];for(int i=0;i<900;i++){up[i]=r.nextInt(1<<24);known[i]=0xFFFFFF;}
  LyricPrint p=new LyricPrint(up,known);assertEquals(300,p.find(p.part(300,400)));
  int[] q=Arrays.copyOfRange(up,300,400);for(int i=0;i<100;i++)q[i]^=r.nextInt(1<<24)&r.nextInt(1<<24);assertEquals("a quarter of it wrong",300,p.find(new LyricPrint(q,Arrays.copyOf(known,100))));
  for(int i=0;i<100;i++)q[i]=r.nextInt(1<<24);assertEquals(-1,p.find(new LyricPrint(q,Arrays.copyOf(known,100))));
  System.arraycopy(up,300,up,700,100);up[720]^=1;assertEquals("in two places",-1,p.find(p.part(300,400)));
  assertEquals("nothing to compare",-1,p.find(new LyricPrint(new int[100],new int[100])));assertEquals("longer than the song",-1,p.part(0,50).find(p.part(0,100)));
 }
 /** A refrain copied within the song is in two places, and in a song cut short the second place is missing. */
 @Test public void aRefrainInTwoPlacesIsNoPlace()throws Exception{
  int[] song=seeds(1,2,3,4,5,6,7,8,2,3,4,12);File dir=folder();LyricMemory m=new LyricMemory(dir);m.open("a");LyricVoice v=play(song,0,120,0,.5);m.keep(v,0,v.size(),BEGAN);
  v=play(song,80,110,0,.5);m.hear(v,0,v.size(),until(110));assertFalse(m.known());
  dir=folder();m=new LyricMemory(dir);m.open("a");v=play(song,0,101,0,.5);m.keep(v,0,v.at(101_000_000),BEGAN);assertEquals(1,m.kinds());
  v=play(song,10,60,0,.5);m.hear(v,0,v.size(),until(180));assertFalse("cut short long before the lyrics end",m.known());
  m.restart();m.hear(v,0,v.size(),until(115));assertTrue(m.known());
 }
 @Test public void onlyWholeSongsAreKeptAndBadFilesGo()throws Exception{
  File dir=folder();LyricMemory m=new LyricMemory(dir);m.open("a");LyricVoice v=play(seeds(1,2,3,4,5,6,7,8,9,10,11,12),0,120,0,.5);
  m.keep(v,0,v.at(60_000_000),BEGAN);assertEquals("a minute of it",0,m.kinds());m.keep(v,0,v.size(),BEGAN);assertEquals(1,m.kinds());
  File f=dir.listFiles()[0];assertEquals(1,dir.listFiles().length);assertTrue(""+f.length(),f.length()<12*1000);assertTrue("no title in the name",f.getName().matches("[0-9a-f]{32}-0"));
  byte[] all=java.nio.file.Files.readAllBytes(f.toPath());
  for(int cut:new int[]{0,3,30,all.length/2,all.length-1}){java.nio.file.Files.write(f.toPath(),Arrays.copyOf(all,cut));m=new LyricMemory(dir);m.open("a");assertEquals(""+cut,0,m.kinds());assertFalse(f.exists());}
  java.nio.file.Files.write(f.toPath(),all);m=new LyricMemory(dir);m.open("a");assertEquals(1,m.kinds());
 }
 /** Switched off before, or while, a song is written: nothing is left. Switched on again, songs are noted again. */
 @Test public void nothingIsWrittenOnceErased()throws Exception{
  File dir=folder();LyricVoice v=play(seeds(1,2,3,4,5,6,7,8,9,10,11,12),0,120,0,.5);LyricMemory old=new LyricMemory(dir);old.open("a");
  LyricMemory.erase(dir);old.keep(v,0,v.size(),BEGAN);assertFalse("it was waiting",dir.exists());
  // The writer stops just before it makes its file, for as long as it takes to erase, or half a second when erasing has to wait for it.
  java.util.concurrent.CountDownLatch writing=new java.util.concurrent.CountDownLatch(1),gone=new java.util.concurrent.CountDownLatch(1);
  File slow=new File(dir.getPath()){@Override public boolean isDirectory(){boolean is=super.isDirectory();if(!is)mkdirs();writing.countDown();try{gone.await(500,java.util.concurrent.TimeUnit.MILLISECONDS);}catch(InterruptedException e){}mkdirs();return true;}};
  LyricMemory under=new LyricMemory(slow);under.open("a");Thread t=new Thread(()->under.keep(v,0,v.size(),BEGAN));t.start();
  assertTrue(writing.await(5,java.util.concurrent.TimeUnit.SECONDS));LyricMemory.erase(dir);gone.countDown();t.join();assertFalse("it was under way",dir.exists());
  LyricMemory m=new LyricMemory(dir);m.open("a");m.keep(v,0,v.size(),BEGAN);assertEquals(1,dir.list().length);
 }
 @Test public void theMemoryNeverPassesFourMegabytes()throws Exception{
  File dir=folder();assertTrue(dir.mkdirs());for(int i=0;i<150;i++){File f=new File(dir,"old"+i);java.nio.file.Files.write(f.toPath(),new byte[38000]);assertTrue(f.setLastModified(1000000L+i*1000));}
  LyricMemory m=new LyricMemory(dir);m.open("a");LyricVoice v=play(seeds(1,2,3,4,5,6,7,8,9,10,11,12),0,120,0,.5);m.keep(v,0,v.size(),BEGAN);
  long size=0;for(File f:dir.listFiles())size+=f.length();assertTrue(""+size,size<=4000000&&size>3900000);assertFalse(new File(dir,"old0").exists());m=new LyricMemory(dir);m.open("a");assertEquals("the newest stays",1,m.kinds());
 }
 @Test public void theMemoryStaysSmall()throws Exception{
  File dir=folder();assertTrue(dir.mkdirs());for(int i=0;i<230;i++){File f=new File(dir,"old"+i);assertTrue(f.createNewFile());assertTrue(f.setLastModified(1000000L+i*1000));}
  LyricMemory m=new LyricMemory(dir);m.open("a");LyricVoice v=play(seeds(1,2,3,4,5,6,7,8,9,10,11,12),0,120,0,.5);m.keep(v,0,v.size(),BEGAN);
  assertEquals(200,dir.list().length);assertFalse("the oldest go first",new File(dir,"old0").exists());assertTrue(new File(dir,"old229").exists());m=new LyricMemory(dir);m.open("a");assertEquals(1,m.kinds());
  for(int k=1;k<5;k++){v=play(seeds(k*20+1,k*20+2,k*20+3,k*20+4,k*20+5,k*20+6,k*20+7,k*20+8,k*20+9,k*20+10,k*20+11,k*20+12),0,120,0,.5);m.hear(v,0,v.size(),until(110));assertFalse(m.known());m.keep(v,0,v.size(),BEGAN);m.restart();}
  assertEquals("versions of one song",3,m.kinds());
 }
 /** The second verse has the rhythm of the first. Tuned in there the singing fits both; also later the wrong one is not believed. */
 @Test public void aVerseWithATwinIsNotBelieved(){
  StringBuilder b=new StringBuilder();Random r=new Random(3);double t=10;List<Integer> gap=new ArrayList<>(),n=new ArrayList<>();for(int i=0;i<12;i++){gap.add(3+r.nextInt(6));n.add(2+r.nextInt(6));}
  for(int verse=0;verse<2;verse++)for(int i=0;i<12;i++){int c=(int)(t*100);b.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]",c/6000,c/100%60,c%100));for(int k=0;k<n.get(i);k++)b.append("v").append(verse).append("w").append(i).append((char)('a'+k)).append(' ');b.append('\n');t+=gap.get(i);}
  LyricLines l=LyricLines.parse(b.toString());double length=(t-10)/2;long start=9_000_000;float[] h=heard(l,10+length,length-2,4);
  LyricTracker.Range far=LyricTracker.Range.flat(start+(long)(1000*(10+length))-250000,start+(long)(1000*(10+length))+10000),near=new LyricTracker.Range(start-20000,start+20000,start-2000,start+2000,1000);
  LyricTracker.Fit f=LyricTracker.fit(h,start+(long)(1000*(10+length)),Collections.singletonList(LyricTracker.sung(l,1200)),Collections.singletonList(l),far),g=LyricTracker.fit(h,start+(long)(1000*(10+length)),Collections.singletonList(LyricTracker.sung(l,1200)),Collections.singletonList(l),near);
  assertTrue(""+f.twin,f.twin>LyricGate.TWIN);assertTrue("known from the title",g.twin<0);
  LyricLines x=song(1,20);LyricGate gate=new LyricGate();LyricTracker.Fit doubt=new LyricTracker.Fit(0,5000,.99,.5,.8),later=new LyricTracker.Fit(0,5100,.99,.5,.3),other=new LyricTracker.Fit(0,60000,.99,.5,.3),known=new LyricTracker.Fit(0,5000,.99,.5,-1);
  for(int i=0;i<3;i++)assertFalse(gate.pass(doubt,x));for(int i=0;i<3;i++)assertFalse("later",gate.pass(later,x));gate.down();for(int i=0;i<3;i++)assertFalse("after a break",gate.pass(later,x));
  assertFalse(gate.pass(other,x));assertTrue(gate.pass(other,x));gate.down();assertFalse(gate.pass(known,x));assertTrue("recognised after all",gate.pass(known,x));
 }

 // ---- on screen
 /** On without a visit to Settings. Off stays off, also for who chose that before 0.9.1, and what was noted about songs goes. */
 @Test public void onUntilTurnedOff()throws Exception{
  Context c=RuntimeEnvironment.getApplication();assertTrue(LyricMode.on(c));
  File dir=LyricMode.folder(c);assertTrue(dir.mkdirs());assertTrue(new File(dir,"x-0").createNewFile());Main m=Robolectric.buildActivity(Main.class).setup().get();Options o=new Options(m);
  LyricMode.ask(o);android.app.AlertDialog d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();
  assertTrue(((android.widget.TextView)d.findViewById(android.R.id.message)).getText().toString().contains("lrclib.net"));
  d.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();shadowOf(10);assertTrue("only told",LyricMode.on(c));assertTrue(dir.exists());
  LyricMode.ask(o);d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();shadowOf(10);assertFalse(LyricMode.on(c));assertFalse(dir.exists());
  LyricMode.ask(o);d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();assertFalse(LyricMode.on(c));d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();shadowOf(10);assertTrue(LyricMode.on(c));m.finish();
 }
 /** The first Ambient says what is sent where, once, and not at all when lyrics are off. */
 @Test public void theFirstAmbientSaysSo()throws Exception{
  Context c=RuntimeEnvironment.getApplication();Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Main m=Robolectric.buildActivity(Main.class).setup().get();
  for(int i=0;i<3;i++){
   c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",i>0).commit();org.robolectric.shadows.ShadowToast.reset();Ambient v=new Ambient(m,false);v.show();shadowOf(50);
   String said=org.robolectric.shadows.ShadowToast.getTextOfLatestToast();if(i==1)assertTrue(said,said.contains("lrclib.net"));else assertNull(said);v.dismiss();shadowOf(50);
  }
  m.finish();a.onDestroy();
 }
 private static LyricSheet sheet(LyricLines l,LyricSheet.Pick p){
  LyricSheet v=new LyricSheet(RuntimeEnvironment.getApplication(),20,20,p);v.lines(l);v.measure(View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY));v.layout(0,0,1200,400);return v;
 }
 private static String bright(LyricSheet v){StringBuilder b=new StringBuilder();for(int i=0;i<v.rows.length;i++)if(v.rows[i].getAlpha()>.5f)b.append(v.rows[i].getText()).append(' ');return b.toString().trim();}
 /** Four lines are bright, one before the one that should be sung and two after it, and they are in view. */
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void fourLinesAtATime(){
  LyricLines l=at("[00:10]a","[00:20]b","[00:30]c","[00:40]d","[00:50]e","[01:00]f","[01:10]g","[01:20]h");LyricSheet v=sheet(l,null);
  v.at(-1,LyricSheet.ABOUT);assertEquals("a b c d",bright(v));v.at(0,LyricSheet.ABOUT);assertEquals("a b c d",bright(v));v.at(1,LyricSheet.ABOUT);assertEquals("a b c d",bright(v));
  v.at(3,LyricSheet.ABOUT);assertEquals("c d e f",bright(v));v.at(7,LyricSheet.ABOUT);assertEquals("e f g h",bright(v));
  v.at(3,LyricSheet.EXACT);assertEquals("only now the line itself stands out",1,v.rows[3].getAlpha(),0);assertTrue(v.rows[2].getAlpha()<.7);
  shadowOf(1000);v.computeScroll();LyricSheet w=sheet(l,null);w.at(4,LyricSheet.ABOUT);w.layout(0,0,1200,399);assertTrue(w.rows[3].getTop()>=w.getScrollY()&&w.rows[3].getBottom()<=w.getScrollY()+399);
  v.at(-1,LyricSheet.FREE);assertEquals("a b c d e f g h",bright(v));v.lines(at("[00:10]a"));v.at(0,LyricSheet.ABOUT);assertEquals("a",bright(v));v.lines(null);v.at(3,LyricSheet.ABOUT);assertEquals(0,v.rows.length);
 }
 @Test public void aLineInDoubtIsNeverShown(){
  LyricLines l=at("[00:10]satu","[00:20]dua","[00:30]tiga").doubting(BitSet.valueOf(new long[]{2}));LyricSheet v=sheet(l,null);
  assertEquals(2,v.rows.length);v.at(1,LyricSheet.EXACT);assertEquals(1,v.rows[0].getAlpha(),0);v.at(2,LyricSheet.EXACT);assertEquals(1,v.rows[1].getAlpha(),0);
 }
 /** A tap or OK names the line, also past a line in doubt. Where a touch closes Ambient it takes none. */
 @Test public void aLineCanBePicked(){
  LyricLines l=at("[00:10]satu","[00:20]dua","[00:30]tiga").doubting(BitSet.valueOf(new long[]{2}));int[] got={-1};LyricSheet v=sheet(l,(x,i)->{assertSame(l,x);got[0]=i;});
  assertTrue(v.rows[1].isFocusable());v.rows[1].performClick();assertEquals(2,got[0]);
  ArrayList<View> f=new ArrayList<>();v.at(2,LyricSheet.ABOUT);v.addFocusables(f,View.FOCUS_UP,View.FOCUSABLES_ALL);assertEquals("one way in",Collections.<View>singletonList(v.rows[1]),f);
  v=sheet(l,null);f.clear();v.addFocusables(f,View.FOCUS_UP,View.FOCUSABLES_ALL);assertTrue(f.isEmpty());assertFalse(v.rows[0].isClickable());assertFalse(v.rows[0].isFocusable());
 }
 @Test public void ambientIsUntouchedWhileSwitchedOff()throws Exception{
  RuntimeEnvironment.getApplication().getSharedPreferences("sona",0).edit().putBoolean("lyrics",false).commit();
  Main m=Robolectric.buildActivity(Main.class).setup().get();Audio a=Robolectric.buildService(Audio.class).create().get();
  a.item=new Library.Item(new org.json.JSONObject().put("k",0).put("t","ERA").put("u","https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"));a.stream=a.item.u;a.desired=true;
  Ambient.open(m);assertNull(m.ambient.lyricMode.follow);assertNull(a.lyricMode.ear.out);assertEquals(View.GONE,m.ambient.lyricMode.lyrics.getVisibility());assertEquals(View.GONE,m.ambient.lyricMode.test.getVisibility());assertEquals(View.VISIBLE,m.ambient.spectrum.getVisibility());
  m.ambient.dismiss();a.onDestroy();
 }
 /** The panel keeps inside its room and the buttons stay on screen, on every kind of screen and with large type. */
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void fitsEveryScreen()throws Exception{
  for(String q:new String[]{"w960dp-h540dp-land-television-xhdpi","w360dp-h640dp-port-xhdpi","w320dp-h568dp-port-xhdpi","w411dp-h891dp-port-xxhdpi","w568dp-h320dp-land-xhdpi","w640dp-h360dp-land-xhdpi","w400dp-h800dp-port-xxhdpi","w800dp-h1280dp-port-hdpi","w1280dp-h800dp-land-hdpi"})for(float type:new float[]{1,1.3f,2}){
   RuntimeEnvironment.setQualifiers(q);RuntimeEnvironment.setFontScale(type);
   Main m=Robolectric.buildActivity(Main.class).setup().get();Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");
   Ambient.open(m);Ambient v=m.ambient;View root=v.getWindow().getDecorView();int cover=v.art.getLayoutParams().width;
   int w=m.getResources().getDisplayMetrics().widthPixels,h=m.getResources().getDisplayMetrics().heightPixels;Runnable lay=()->{root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));root.layout(0,0,w,h);};
   boolean was=Library.ms;String name=q+" "+type;int[] p=new int[2];
   v.lyricMode.state(Lyrics.message(true,true,Lyrics.NONE));lay.run();
   v.lyricMode.test.getLocationInWindow(p);assertTrue(name+" message",v.lyricMode.test.getHeight()>=v.lyricMode.test.getLayout().getHeight()&&p[1]>=0&&p[1]+v.lyricMode.test.getHeight()<=h);v.toggle.getLocationInWindow(p);assertTrue(name+" button under message",p[1]+v.toggle.getHeight()<=h);
   String[] cues=new String[20];for(int i=0;i<20;i++)cues[i]=String.format(Locale.ROOT,"[%02d:%02d]Baris rekaan untuk ujian",i/10,i%10*6);
   v.lyricMode.state("");v.lyricMode.lyrics(at(cues));v.lyricMode.place(LyricSheet.ABOUT);v.lyricMode.line(12);lay.run();v.toggle.getLocationInWindow(p);assertTrue(name+" button",p[1]+v.toggle.getHeight()<=h);
   LyricSheet x=v.lyricMode.lyrics;x.getLocationInWindow(p);assertTrue(name+" lyrics "+x.getHeight(),p[1]>=0&&p[1]+x.getHeight()<=h);
   assertEquals(11,x.first);int seen=0;for(int i=11;i<15;i++)if(x.rows[i].getTop()>=x.getScrollY()&&x.rows[i].getBottom()<=x.getScrollY()+x.getHeight())seen++;assertTrue(name+" lines in view: "+seen+" "+x.getHeight(),seen>=(type==1?4:1));
   assertEquals(View.VISIBLE,v.lyricMode.test.getVisibility());for(boolean ms:new boolean[]{false,true})for(int how:new int[]{LyricSheet.FREE,LyricSheet.ABOUT}){
    Library.ms=ms;v.lyricMode.place(-1);v.lyricMode.place(how);v.lyricMode.line(12);lay.run();android.text.Layout t=v.lyricMode.test.getLayout();assertTrue(name+" label",v.lyricMode.test.getHeight()>=t.getHeight());for(int i=0;i<t.getLineCount();i++){assertEquals(name+" cut: "+v.lyricMode.test.getText(),0,t.getEllipsisCount(i));assertTrue(name+" too wide: "+v.lyricMode.test.getText(),t.getLineWidth(i)<=v.lyricMode.test.getWidth());}
    seen=0;for(int i=x.first;i<x.first+4;i++)if(x.rows[i].getTop()>=x.getScrollY()&&x.rows[i].getBottom()<=x.getScrollY()+x.getHeight())seen++;assertTrue(name+" lines under the label "+seen,type>1||seen==4);
   }
   Library.ms=was;v.lyricMode.place(LyricSheet.EXACT);assertEquals("nothing to add",View.GONE,v.lyricMode.test.getVisibility());
   v.lyricMode.lyrics(null);lay.run();assertEquals(View.VISIBLE,v.spectrum.getVisibility());assertEquals(View.VISIBLE,v.next.getVisibility());assertEquals(name,cover,v.art.getLayoutParams().width);
   v.dismiss();a.onDestroy();m.finish();
  }
 }
 /** With a remote: up goes to the line being sung, OK picks it and gives the focus back, and left leaves without picking. */
 @Test public void theRemoteReachesTheLines()throws Exception{
  RuntimeEnvironment.setQualifiers("w960dp-h540dp-land-television-xhdpi");Main m=Robolectric.buildActivity(Main.class).setup().get();Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");
  Ambient.open(m);Ambient v=m.ambient;View root=v.getWindow().getDecorView();v.lyricMode.lyrics.back=v.toggle;v.lyricMode.lyrics(song(2,40));v.lyricMode.place(LyricSheet.ABOUT);v.lyricMode.line(12);
  root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));root.layout(0,0,1920,1080);
  android.app.Instrumentation in=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();in.setInTouchMode(false);shadowOf(100);assertTrue("toggle",v.toggle.requestFocus());assertSame(v.lyricMode.lyrics.rows[12],v.toggle.focusSearch(View.FOCUS_UP));
  for(int key:new int[]{KeyEvent.KEYCODE_DPAD_LEFT,0}){
   assertTrue(v.lyricMode.lyrics.rows[12].requestFocus());if(key!=0)v.lyricMode.lyrics.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));else v.lyricMode.lyrics.rows[12].performClick();
   assertTrue(v.toggle.hasFocus());
  }
  assertTrue(v.lyricMode.lyrics.rows[12].requestFocus());v.lyricMode.lyrics(null);assertTrue("the lyrics go, the focus stays on screen",v.toggle.hasFocus());v.dismiss();a.onDestroy();
 }
 /** The whole way (Robolectric cannot measure MyStationX's own Ambient on API 21, with or without lyrics): a station names a song, the source has its words, singing is heard, Ambient shows the line; the next title clears it. */
 @Test @Config(sdk={23,24,26,31,35}) public void fromRadioToAmbientAndBack()throws Exception{show("next");}
 @Test @Config(sdk={23,35}) public void afterABreakTheTimeIsUnknown()throws Exception{show("break");}
 @Test @Config(sdk={23,35}) public void switchingOffTakesTheLyricsDown()throws Exception{show("off");}
 @Test public void aFaultInListeningLeavesTheLyrics()throws Exception{show("fault");}
 private void show(String how)throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  LyricLines l=song(7,30);StringBuilder t=new StringBuilder();for(int i=0;i<l.size();i++)t.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]%s\n",l.time(i)/60000,l.time(i)/1000%60,l.time(i)%1000/10,l.text(i)));
  byte[] body=("["+row(1,"Ana","Lagu Ujian","",t.toString())+"]").getBytes(StandardCharsets.UTF_8);
  // One node that hears clear tones as singing. The real model needs real voices, so it is tested on recordings.
  int in=LyricVoice.IN;ByteBuffer net=ByteBuffer.allocate(4*(in+3)).order(ByteOrder.LITTLE_ENDIAN);net.putFloat(4*LyricVoice.BANDS,-1).putFloat(4*(in+1),6).putFloat(4*(in+2),-3);Lyrics.model=net.array();
  Main m=Robolectric.buildActivity(Main.class).setup().get();Audio a=Robolectric.buildService(Audio.class).create().get();
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",body)){
   a.item=new Library.Item(new org.json.JSONObject().put("k",0).put("t","ERA").put("u","https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"));a.stream=a.item.u;a.desired=true;
   Ambient.open(m);assertNotNull(m.ambient);Ambient v=m.ambient;assertNotNull(v.lyricMode.follow);
   assertEquals("nothing to say before a song",View.GONE,v.lyricMode.test.getVisibility());
   long zero=1_000_000_000_000L;a.lyricMode.ear.cursor=zero;a.lyricMode.titles.put("X","before");
   a.lyricMode.ear.configure(16000,1);float[] sung=LyricTracker.sung(l,1200);
   Random r=new Random(5);boolean seen=false;double ph=0;int first=-1;
   for(int k=0;k<20*160&&!seen;k++){
    long at=zero+k*50000L;a.lyricMode.ear.cursor=at;if(k==20*10)a.lyricMode.titles.put("Ana","Lagu Ujian"); // the title comes 2 s after the start
    ByteBuffer b=ByteBuffer.allocateDirect(1600).order(ByteOrder.nativeOrder());double song=k/20.-8;int q=(int)Math.floor(song*10);boolean voice=q>=0&&q<sung.length&&sung[q]>.2;
    for(int i=0;i<800;i++){
     double x=.05*r.nextGaussian(),z=k*.05+i/16000.;x+=.06*Math.sin(2*Math.PI*110*z)+.04*Math.sin(2*Math.PI*165*z);
     ph+=2*Math.PI*(260+60*Math.sin(2*Math.PI*.7*z)+8*Math.sin(2*Math.PI*5.5*z))/16000;
     if(voice)for(int n=1;n<14;n++)x+=.16/Math.sqrt(n)*Math.sin(n*ph);
     b.putShort((short)(Math.max(-1,Math.min(1,x))*20000));
    }
    b.flip();a.lyricMode.ear.sample(b,at);
    if(k%100==99){SystemClockStep.settle(v);if(first<0&&v.lyricMode.lyrics.getVisibility()==View.VISIBLE){first=k;assertEquals("a time from the title at first",View.VISIBLE,v.lyricMode.test.getVisibility());}seen=first>=0&&v.lyricMode.test.getVisibility()==View.GONE;}
   }
   assertTrue("never confirmed",seen);assertTrue("up within seconds of the title: "+first/20,first<=20*20);assertEquals(View.GONE,v.spectrum.getVisibility());assertEquals("the lyrics speak for themselves",View.GONE,v.lyricMode.test.getVisibility());
   long now=(a.lyricMode.ear.cursor-zero)/1000-8000;int line=l.indexAt(now);
   int top=v.lyricMode.lyrics.first;assertTrue("line "+top+" for "+line,top<=line&&line<top+4);
   LyricEar e=a.lyricMode.ear;
   if(how.equals("next")){a.lyricMode.titles.put("Y","next");SystemClockStep.settle(v);}
   if(how.equals("break")){e.clear();e.cursor+=1000;shadowOf(1200);assertNotNull(e.out);}
   if(how.equals("fault")){e.out=(p,z)->{throw new IllegalStateException();};e.sample(tone(440,16000,1,0,1600,0),e.cursor);shadowOf(2000);assertNull("not tapped again",e.out);}
   if(how.equals("off")){c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",false).commit();shadowOf(600);assertNull(e.out);assertEquals("",v.lyricMode.test.getText().toString());}
   if(how.equals("fault"))assertEquals(View.VISIBLE,v.lyricMode.lyrics.getVisibility());
   else if(how.equals("break")){SystemClockStep.settle(v);assertEquals("all of them, to choose from",View.VISIBLE,v.lyricMode.lyrics.getVisibility());assertTrue(v.lyricMode.lyrics.bright(0)&&v.lyricMode.lyrics.bright(l.size()-1));}
   else{assertEquals(View.GONE,v.lyricMode.lyrics.getVisibility());assertEquals(View.VISIBLE,v.spectrum.getVisibility());assertEquals(View.VISIBLE,v.next.getVisibility());}
   v.dismiss();shadowOf(100);assertNull(e.out);assertNull(v.lyricMode.follow);
   if(how.equals("fault")){Ambient.open(m);assertNotNull(e.out);m.ambient.dismiss();}
  }finally{Lyrics.model=null;a.onDestroy();}
 }
 /** Only a song that began and ended while we listened is noted: not one that broke off, was left, or was on already. */
 @Test @Config(sdk={21,35}) public void notesOnlySongsHeardToTheEnd()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();Lyrics.model=toneModel();
  File dir=new File(c.getNoBackupFilesDir(),"songs");byte[] body=("["+row(1,"Ana","Lagu Ingat","",lrc(3))+"]").getBytes(StandardCharsets.UTF_8);
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",body)){
   for(String how:new String[]{"break","close","joined","off","next"}){
    Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Lyrics l=new Lyrics(a,blind());l.open();java.lang.reflect.Field f=Lyrics.class.getDeclaredField("worker");f.setAccessible(true);java.util.concurrent.ExecutorService worker=(java.util.concurrent.ExecutorService)f.get(l);
    LyricEar.Out out=a.lyricMode.ear.out;long zero=1_000_000_000_000L;a.lyricMode.ear.cursor=zero;if(!how.equals("joined"))a.lyricMode.titles.put("X","before");shadowOf(600);
    float[] p=new float[1600];
    for(int k=0;k<20*150;k++){
     if(k==20*20)a.lyricMode.titles.put("Ana","Lagu Ingat");a.lyricMode.ear.cursor=zero+k*50000L;out.block(p,a.lyricMode.ear.cursor);
     if(k%100==99){worker.submit(()->{}).get();worker.submit(()->{}).get();worker.submit(()->{}).get();shadowOf(600);if(k<900)Thread.sleep(20);}
    }
    for(int i=0;i<12;i++){shadowOf(600);Thread.sleep(20);}
    if(how.equals("joined")){a.lyricMode.titles.clear();a.lyricMode.titles.put("Ana","Lagu Ingat");shadowOf(6000);worker.submit(()->{}).get();shadowOf(600);}
    if(how.equals("break")){a.lyricMode.ear.clear();shadowOf(1200);}
    if(how.equals("off")){
     // The song is over and its note waits for its turn when the listener leaves and switches lyrics off.
     java.util.concurrent.CountDownLatch turn=new java.util.concurrent.CountDownLatch(1);worker.execute(()->{try{turn.await();}catch(InterruptedException e){}});
     a.lyricMode.titles.put("Y","next");shadowOf(1200);l.close();LyricMemory.erase(dir);turn.countDown();
    }else if(how.equals("close"))l.close();else{a.lyricMode.titles.put("Y","next");shadowOf(1200);worker.submit(()->{}).get();l.close();}
    assertTrue(worker.awaitTermination(5,java.util.concurrent.TimeUnit.SECONDS));a.onDestroy();
    String[] files=dir.list();assertEquals(how,how.equals("next")?1:0,files==null?0:files.length);
   }
  }finally{Lyrics.model=null;}
 }
 /** The station stops sending titles: the lyrics go once the song must be over, also after a break, a pause or closing Ambient, and the next title brings its own. */
 @Test @Config(sdk={21,35}) public void anOldTitleDoesNotKeepItsLyrics()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  LyricLines words=LyricLines.parse(lrc(3));long limit=LyricWords.of(words).last()+Lyrics.END+30000;
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Lagu Lama","",lrc(3))+","+row(2,"Ana","Lagu Baru","",lrc(3))+"]").getBytes(StandardCharsets.UTF_8))){
   for(String how:new String[]{"free","break","closed","picked"}){
    Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");LyricLines[] up={null};
    Lyrics.Screen s=new Lyrics.Screen(){public void lyrics(LyricLines x){up[0]=x;}public void line(int i){}public void state(String x){}};
    Lyrics f=new Lyrics(a,s);a.lyricMode.ear.cursor=1_000_000_000L;f.open();a.lyricMode.titles.put("Ana","Lagu Lama");long since=android.os.SystemClock.elapsedRealtime();
    for(int i=0;i<40&&up[0]==null;i++){shadowOf(100);Thread.sleep(25);}assertNotNull(how,up[0]);
    if(how.equals("break")){a.lyricMode.ear.clear();a.lyricMode.ear.cursor+=1000;for(int i=0;i<40;i++){shadowOf(100);Thread.sleep(10);}assertNotNull(up[0]);}
    if(how.equals("closed")){f.close();f=new Lyrics(a,s);f.open();for(int i=0;i<40&&up[0]==null;i++){shadowOf(100);Thread.sleep(25);}assertNotNull(up[0]);}
    if(how.equals("picked"))f.pick(up[0],0);
    shadowOf(limit-2000-(android.os.SystemClock.elapsedRealtime()-since));assertNotNull(how+" not too soon",up[0]);
    shadowOf(3000);assertNull(how,up[0]);shadowOf(3600000);assertNull(how,up[0]);
    a.lyricMode.titles.put("Ana","Lagu Baru");for(int i=0;i<40&&up[0]==null;i++){shadowOf(100);Thread.sleep(25);}assertNotNull("the next one",up[0]);f.close();a.onDestroy();
   }
  }
 }
 /** What the owner saw: a song that is on already. All lyrics at once, and after a tap they follow. A song that begins later follows by itself, on every one of the ten (on Kool 101 the title comes four seconds before the song). */
 @Test @Config(sdk={21,35}) public void lyricsAreUpAtOnceAndFollowATap()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();LyricLines l=song(9,30);StringBuilder b=new StringBuilder();for(int i=0;i<l.size();i++)b.append(String.format(Locale.ROOT,"[%02d:%02d.%02d]%s\n",l.time(i)/60000,l.time(i)/1000%60,l.time(i)%1000/10,l.text(i)));
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Lagu Tekan","",b.toString())+"]").getBytes(StandardCharsets.UTF_8))){
   for(String url:new String[]{"https://stream.rcs.revma.com/gs7xxfmbv4uvv","https://stream.rcs.revma.com/3930238mtd3vv"}){
    boolean era=url.contains("gs7");Audio a=radio("X",url);LyricLines[] up={null};int[] line={-9},how={-9};
    Lyrics f=new Lyrics(a,new Lyrics.Screen(){public void lyrics(LyricLines x){up[0]=x;line[0]=-9;}public void line(int i){line[0]=i;}public void state(String s){}public void place(int h){how[0]=h;}});
    long zero=1_000_000_000_000L;a.lyricMode.ear.cursor=zero;f.open();a.lyricMode.titles.put("Ana","Lagu Tekan");
    for(int i=0;i<40&&up[0]==null;i++){shadowOf(600);Thread.sleep(25);}
    assertNotNull("up without any listening",up[0]);assertEquals(LyricSheet.FREE,how[0]);assertEquals(-9,line[0]);
    f.pick(up[0],10);assertEquals(LyricSheet.EXACT,how[0]);assertEquals(10,line[0]);
    a.lyricMode.ear.cursor=zero+(l.time(14)-l.time(10))*1000;shadowOf(600);assertEquals("it goes on from there",14,line[0]);
    f.pick(up[0],12);assertEquals("corrected",12,line[0]);
    a.lyricMode.titles.put("Y","");shadowOf(600);assertNull(up[0]);
    a.lyricMode.ear.cursor=zero+600_000_000L;a.lyricMode.titles.put("Ana","Lagu Tekan");for(int i=0;i<40&&up[0]==null;i++){shadowOf(600);Thread.sleep(25);}
    assertNotNull(up[0]);assertEquals(LyricSheet.ABOUT,how[0]);long late=era?0:-4000;
    {a.lyricMode.ear.cursor+=(l.time(5)+100-late)*1000;shadowOf(600);assertEquals(5,line[0]);a.lyricMode.ear.cursor=zero+600_000_000L+(l.time(l.size()-1)+Lyrics.END+2000-late)*1000;shadowOf(600);assertNull("the song is over",up[0]);}
    f.close();a.onDestroy();
   }
  }
 }
 private static final String SURIA="https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FM.mp3";
 /** Suria FM's log says when the song began, so its lyrics follow by themselves, tuned in halfway too, and also when the log is late. No other station asks it or is timed by it. */
 @Test @Config(sdk={21,35}) public void suriasLogMovesTheLyrics()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();LyricLines l=LyricLines.parse(lines("log"));
  byte[] words=("["+row(1,"Ana","Lagu Log","",lines("log"))+"]").getBytes(StandardCharsets.UTF_8);
  long server=1_798_732_800_000L;java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'",Locale.US);f.setTimeZone(TimeZone.getTimeZone("GMT"));String head="200 OK\r\nContent-Type: text/xml\r\nDate: "+f.format(new Date(server));
  byte[] on=cue("Ana","Lagu Log",server-60000,"200","track").getBytes(StandardCharsets.UTF_8),old=cue("Budi","Lagu Lain",server-300000,"200","track").getBytes(StandardCharsets.UTF_8);
  String[] all={SURIA,SURIA.replace("SURIA_FM.mp3","SURIA_FMAAC.aac"),SURIA+"#late",
   "https://stream.rcs.revma.com/gs7xxfmbv4uvv","https://stream.rcs.revma.com/azatk0tbv4uvv","https://stream.rcs.revma.com/5k0z5ssbv4uvv","https://stream.rcs.revma.com/v5pq3htbv4uvv","https://stream.rcs.revma.com/488kt4sbv4uvv",
   "https://stream.rcs.revma.com/bn4ex8sbv4uvv","https://stream.rcs.revma.com/drakdf8mtd3vv","https://stream.rcs.revma.com/3930238mtd3vv","https://stream.rcs.revma.com/q17aka9mtd3vv"};
  try(Web late=new Web(head,old);Web log=new Web(head,on);Web w=new Web("200 OK\r\nContent-Type: application/json",words)){
   String now="http://127.0.0.1:"+log.s.getLocalPort(),before="http://127.0.0.1:"+late.s.getLocalPort();
   for(String u:all){
    boolean suria=u.startsWith(SURIA.substring(0,60)),behind=u.endsWith("#late");LyricCue.base=behind?before:now;int asked=log.asked.get();
    Audio a=radio("X",u.replace("#late",""));LyricLines[] up={null};int[] line={-9},how={-9};
    Lyrics x=new Lyrics(a,new Lyrics.Screen(){public void lyrics(LyricLines y){up[0]=y;line[0]=-9;}public void line(int i){line[0]=i;}public void state(String s){}public void place(int h){how[0]=h;}});
    long zero=1_000_000_000_000L;a.lyricMode.ear.cursor=zero;x.open();a.lyricMode.titles.put("Ana","Lagu Log"); // on already when we tuned in
    until(()->up[0]!=null);
    if(behind){assertEquals("the log does not know yet",LyricSheet.FREE,how[0]);LyricCue.base=now;for(int i=0;i<60&&how[0]!=LyricSheet.ABOUT;i++){shadowOf(500);Thread.sleep(20);}}
    if(!suria){shadowOf(60000);assertEquals(u,LyricSheet.FREE,how[0]);assertEquals(u,-9,line[0]);assertEquals("only Suria asks",asked,log.asked.get());x.close();a.onDestroy();continue;}
    until(()->how[0]==LyricSheet.ABOUT);
    int first=line[0];assertTrue(u+" "+first,first>=(behind?10:14)&&first<=15); // 58.5 s into the song, a line every four seconds; the clock of this test moves on while the log is awaited
    a.lyricMode.ear.cursor=zero+20_000_000L;shadowOf(600);assertEquals("it moves along",first+5,line[0]);
    x.pick(up[0],30);assertEquals("the listener knows better",LyricSheet.EXACT,how[0]);assertEquals(30,line[0]);
    a.lyricMode.titles.put("Y","");shadowOf(600);assertNull("the next song",up[0]);x.close();a.onDestroy();
   }
   // A log that never knows is not asked for ever.
   LyricCue.base=before;int n=late.asked.get();Audio a=radio("X",SURIA);Lyrics x=new Lyrics(a,blind());a.lyricMode.ear.cursor=1_000_000_000_000L;x.open();a.lyricMode.titles.put("Ana","Lagu Log");
   for(int i=0;i<200;i++){shadowOf(1000);Thread.sleep(5);}assertEquals(1+Lyrics.ASKS,late.asked.get()-n);x.close();a.onDestroy();
  }finally{LyricCue.base=NOBODY;}
 }
 /** A buffer so full that loading may have stopped does not end in the present. */
 @Test public void aFullBufferSaysNothingAboutThePresent(){
  assertTrue(Lyrics.near(5,10000));assertFalse(Lyrics.near(5,30000));assertFalse(Lyrics.near(Long.MIN_VALUE,10000));
 }
 private static final String ERA="https://stream.rcs.revma.com/gs7xxfmbv4uvv",HITZ="https://stream.rcs.revma.com/488kt4sbv4uvv",NONE="https://stream.example/lain";
 private static android.content.SharedPreferences prefs(){return RuntimeEnvironment.getApplication().getSharedPreferences("sona",0);}
 private static Audio inCar(String url)throws Exception{
  prefs().edit().putBoolean("lyrics",true).putBoolean("ms",true).putBoolean(LyricCar.CHOICE,true).commit();Library.ms=true;
  Audio a=radio("ERA",url);a.metadata();
  java.lang.reflect.Field q=LyricCar.class.getDeclaredField("asks");q.setAccessible(true);q.set(a.lyricCar,false); // the test says whether there is a car; nobody is asked
  a.lyricCar.connection(2);shadowOf(1);return a;
 }
 private static String artist(Audio a){return a.shown().getString("android.media.metadata.ARTIST");}
 private static void name(Audio a,String artist,String title){ // as the player tells both of its listeners, the radio first
  androidx.media3.common.MediaMetadata m=new androidx.media3.common.MediaMetadata.Builder().setArtist(artist).setTitle(title).build();a.onMediaMetadataChanged(m);a.lyricMode.titles.onMediaMetadataChanged(m);
 }

 // ---- the clock of the HLS pieces

 private static void tag(ByteArrayOutputStream o,String id,byte[] b)throws IOException{o.write(id.getBytes("UTF-8"));o.write(new byte[]{0,0,(byte)(b.length>>7),(byte)(b.length&127),0,0});o.write(b);}
 /** A piece as the stations send it: the clock, the names, then coded frames, each of its own. */
 private static byte[] piece(long n,String artist,String title,int frames)throws IOException{
  ByteArrayOutputStream all=new ByteArrayOutputStream(),a=new ByteArrayOutputStream(),b=new ByteArrayOutputStream();
  a.write("com.apple.streaming.transportStreamTimestamp\0".getBytes("UTF-8"));for(int k=7;k>=0;k--)a.write((int)(n*898560>>8*k));tag(b,"PRIV",a.toByteArray());id3(all,b);
  b.reset();tag(b,"TIT2",("\3"+title).getBytes("UTF-8"));tag(b,"TPE1",("\3"+artist).getBytes("UTF-8"));id3(all,b);
  for(int i=0;i<frames;i++)all.write(frame(n*1000+i));return all.toByteArray();
 }
 private static void id3(ByteArrayOutputStream all,ByteArrayOutputStream b)throws IOException{all.write(new byte[]{'I','D','3',4,0,0,0,0,(byte)(b.size()>>7),(byte)(b.size()&127)});all.write(b.toByteArray());}
 private static byte[] frame(long id){int n=120+(int)(id%7);byte[] f=new byte[n];f[0]=(byte)0xFF;f[1]=(byte)0xF1;f[2]=0x4C;f[3]=(byte)(0x80|n>>11);f[4]=(byte)(n>>3);f[5]=(byte)(n<<5|0x1F);f[6]=(byte)0xFC;for(int k=7;k<15;k++)f[k]=(byte)(id>>8*(k-7)&0x7F);return f;}
 /** Answers by path; what is not there is a 404. */
 private static final class Paths implements Closeable {
  final ServerSocket s=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"));final Map<String,byte[]> has=new java.util.concurrent.ConcurrentHashMap<>();final String at="http://127.0.0.1:"+s.getLocalPort();final AtomicInteger asked=new AtomicInteger();
  Paths()throws IOException{Thread t=new Thread(()->{try{while(true){Socket k=s.accept();new Thread(()->{try(Socket c=k){byte[] b=new byte[4096];int n=c.getInputStream().read(b);asked.incrementAndGet();String path=new String(b,0,Math.max(0,n),"UTF-8").split(" ")[1];byte[] x=has.get(path);OutputStream o=c.getOutputStream();o.write(("HTTP/1.1 "+(x==null?"404 Gone":"200 OK")+"\r\nContent-Length: "+(x==null?0:x.length)+"\r\nConnection: close\r\n\r\n").getBytes());if(x!=null)o.write(x);}catch(Exception gone){}}).start();}}catch(IOException end){}});t.setDaemon(true);t.start();}
  public void close()throws IOException{s.close();}
 }
 @Test public void aPieceTellsItsSong()throws Exception{
  LyricHls.Head h=LyricHls.head(piece(7,"Dato' Sri Siti","Kau Kekasihku – ñ",3));assertEquals("Dato' Sri Siti",h.artist);assertEquals("Kau Kekasihku – ñ",h.title);assertEquals(7*898560,h.clock);
  assertNull(LyricHls.head(new byte[0]));assertNull(LyricHls.head(new byte[]{(byte)0xFF,(byte)0xF1,0,0,0,0,0,0,0,0,0,0}));byte[] whole=piece(7,"Ana","Lagu",0);for(int n=0;n<whole.length;n++)LyricHls.head(Arrays.copyOf(whole,n)); // never throws
  assertEquals(180158675,LyricHls.number("https://n05.x/gs7/5_1i/main/180158675.aac?a=1"));assertEquals("https://x/main/12.aac",LyricHls.other("https://x/main/13.aac",12));assertEquals(-1,LyricHls.number("https://x/a.m3u8"));
  List<LyricHls.Item> l=LyricHls.items("#EXTM3U\n#EXTINF:10,title=\"Satu, Dua\",artist=\"Ana\"\nhttps://x/5.aac\n#EXTINF:10,title=\"\",artist=\" \"\n6.aac\n","https://y/m/p.m3u8");assertEquals(2,l.size());assertEquals("Satu, Dua",l.get(0).title);assertEquals("Ana",l.get(0).artist);assertEquals("https://y/m/6.aac",l.get(1).url);assertEquals("",l.get(1).artist);
  Object m=playlist(40,new String[]{"","" },new String[]{"Ana","Lagu"},new String[]{"Ana","Lagu"});LyricHls.Now n=LyricHls.now(m,12500);assertEquals(41,LyricHls.number(n.url));assertEquals(2500,n.into);assertEquals(42,LyricHls.number(n.newest));assertNull(LyricHls.now(null,0));
  assertEquals(41,LyricHls.first(m,new LyricTitles.Title("ANA","Lagu",0,true)));assertEquals("it may have been on before",-1,LyricHls.first(playlist(41,new String[]{"Ana","Lagu"}),new LyricTitles.Title("Ana","Lagu",0,true)));
 }
 /** Tuned in halfway: back through the pieces to where the name changed, or as far as they go. */
 @Test public void followsASongBackToItsStart()throws Exception{
  try(Paths w=new Paths()){
   for(int n=10;n<=20;n++)w.has.put("/main/"+n+".aac",n<16?piece(n,"Budi","Lain",2):piece(n,"Ana","Lagu",2));
   assertEquals(4*LyricHls.PIECE,LyricHls.back(w.at+"/main/20.aac",yes()));assertEquals("just begun",0,LyricHls.back(w.at+"/main/16.aac",yes()));
   assertEquals("older than what is left",-5*LyricHls.PIECE-1,LyricHls.back(w.at+"/main/15.aac",yes()));
   w.has.put("/main/20.aac",piece(20,"","",2));try{LyricHls.back(w.at+"/main/20.aac",yes());fail();}catch(IOException none){}
  }
 }
 /** The name in the plain stream, its frames in the piece: the piece that first says it comes so much later. */
 @Test public void findsWhereInThePieceTheNameChanged()throws Exception{
  byte[] p=piece(31,"Budi","Lain",100);List<String> m=LyricHls.frames(Arrays.copyOfRange(p,p.length-4100,p.length));assertEquals(.68,LyricHls.place(p,m),.03);assertTrue(Double.isNaN(LyricHls.place(piece(32,"Budi","Lain",100),m)));assertTrue(LyricHls.frames(new byte[500]).isEmpty());
  // Silence before it, all alike: only the frames after it tell the place. And nothing but silence tells nothing.
  ByteArrayOutputStream q=new ByteArrayOutputStream();List<String> heard=new ArrayList<>();for(int i=0;i<100;i++){byte[] f=frame(i<20?900+i:i<60?7:900+i);q.write(f);if(i>=50&&i<80)heard.add(new String(f,StandardCharsets.ISO_8859_1));}assertEquals(.5,LyricHls.place(q.toByteArray(),heard),0);assertTrue(Double.isNaN(LyricHls.place(q.toByteArray(),heard.subList(0,10))));
  List<String> before=new ArrayList<>();for(int i=95;i<100;i++)before.add(new String(frame(30_000+i),StandardCharsets.ISO_8859_1));for(int i=0;i<12;i++)before.add(new String(frame(31_000+i),StandardCharsets.ISO_8859_1));assertEquals("it began at the end of the piece before",-.05,LyricHls.place(p,before),1e-9);
  ByteArrayOutputStream sound=new ByteArrayOutputStream();int every=8000,index=-1;for(int i=0;i<400;i++){if(index<0&&sound.size()>=2*every)index=i-100;sound.write(frame(i<100?31_000+i:32_000+i-100));}byte[] s=sound.toByteArray();
  for(boolean named:new boolean[]{false,true})try(Paths w=new Paths()){
   LyricSide.forget();LyricSide x=new LyricSide();x.newest=w.at+"/main/30.aac";w.has.put("/main/30.aac",piece(30,"Budi","Lain",100));w.has.put("/main/31.aac",piece(31,"Budi","Lain",100));w.has.put("/main/32.aac",named?piece(32,"Ana","Lagu",200):piece(32,"Budi","Lain",200));
   ByteArrayOutputStream o=new ByteArrayOutputStream();String[] says={"StreamTitle='Budi - Lain';","StreamTitle='Ana - Lagu';","",""};for(int k=0;k<4;k++){o.write(s,k*every,every);byte[] t=says[k].getBytes("UTF-8");int n=(t.length+15)/16;o.write(n);o.write(Arrays.copyOf(t,n*16));}
   LyricTitles.Title t=new LyricTitles.Title("ANA","Lagu",0,true);assertNull(x.late(t));try{x.read(new DataInputStream(new ByteArrayInputStream(o.toByteArray())),every,()->true);fail();}catch(EOFException end){}
   for(int i=0;i<200&&x.late(t)==null;i++)Thread.sleep(20);double in=index/200.;assertEquals((named?-in:1-in)*LyricHls.PIECE,x.late(t),1);assertNull("what was on before says nothing",x.late(new LyricTitles.Title("Budi","Lain",0,true)));x.close();
   LyricSide y=new LyricSide();y.newest=x.newest;assertEquals("the next engine knows it too",x.late(t),y.late(t));y.newest="https://n01-us2.x/main/1.aac";assertNull("other servers cut elsewhere",y.late(t));assertEquals((32+in)*LyricHls.PIECE,LyricSide.place("",w.at,t),1);assertNull("of this station only",LyricSide.place("https://other",w.at,t));
   shadowOf(LyricSide.PLAY+1000);assertNull("the next time it is played is another",x.late(t));
  }
  LyricSide.forget();
 }
 /**
  * The owner's drive of 2 January 2027: on mobile data no song was ever placed exactly. A name that came ended the listening
  * at once, before its frames were kept, and a jingle did so for a whole minute, in which the song came.
  */
 @Test public void onlyASongThatWasKeptEndsTheListening()throws Exception{
  ByteArrayOutputStream sound=new ByteArrayOutputStream();for(int i=0;i<800;i++)sound.write(frame(31_000+i));byte[] s=sound.toByteArray();int every=8000;
  for(String[] says:new String[][]{{"Budi - Lain","Ana - Lagu"},{"Budi - Lain","Kool FM - Malaysia Dah Kool","",""},{"Budi - Lain","ADBREAK - 30","",""},{"Budi - Lain","Kool FM - Malaysia Dah Kool","Ana - Lagu","",""}}){
   LyricSide x=new LyricSide();x.newest="http://127.0.0.1:1/main/30.aac";ByteArrayOutputStream o=new ByteArrayOutputStream();
   for(int k=0;k<says.length;k++){o.write(s,k*every,every);byte[] t=says[k].isEmpty()?new byte[0]:("StreamTitle='"+says[k]+"';").getBytes("UTF-8");int n=(t.length+15)/16;o.write(n);o.write(Arrays.copyOf(t,n*16));}
   try{x.read(new DataInputStream(new ByteArrayInputStream(o.toByteArray())),every,()->true);fail();}catch(EOFException end){}
   assertEquals(Arrays.toString(says),says.length==5,x.caught(android.os.SystemClock.elapsedRealtime())<60000);x.close();
  }
 }
 private static String play(Audio a,String artist,String title){name(a,artist,title);a.history.heard(a);return a.history.id;} // nothing plays in a test, so the history is told
 /** What other tests looked up is kept for the whole process. */
 private static void forgotten()throws Exception{java.lang.reflect.Field f=LyricSource.class.getDeclaredField("cache");f.setAccessible(true);((Map<?,?>)f.get(null)).clear();}
 private static String told(Audio a,String id){return LyricLog.of(a,id,"ERA",System.currentTimeMillis());}
 /** Another reviewer's finding: a song that failed on one station and came on another minutes later told of the second in both rows. */
 @Test @Config(sdk={28,35}) public void everyPlayHasItsOwnRecord()throws Exception{
  forgotten();Audio a;String one,two;
  try(Web w=new Web("500 Down",new byte[0])){a=inCar(ERA);LyricLog.erase(a);singing(a,0);one=play(a,"Ana","Lagu Dua");final Audio b=a;final String k=one;for(int i=1;i<=3;i++){final String n="gagal "+i+"x (HTTP 500";until(()->told(b,k).contains(n));}until(()->told(b,k).contains("carian LRCLIB gagal"));}
  String before=told(a,one);assertTrue(before,before.contains("carian LRCLIB gagal")&&before.contains("kereta 0, "));
  try(Web w=songs()){
   station(a,"Kool 101","https://stream.rcs.revma.com/3930238mtd3vv");a.desired=true;a.changed();shadowOf(1);singing(a,0);two=play(a,"Ana","Lagu Dua");assertNotEquals(one,two);
   final Audio b=a;final String k=two;until(()->told(b,k).contains("jumpa"));
   assertEquals("the first play failed, whatever came after",before,told(a,one));assertFalse(told(a,two).contains("gagal"));
   assertEquals("a row without a record says so","Lirik: tiada rekod",told(a,"another"));assertEquals("",LyricLog.of(a,"another","Nasional FM",System.currentTimeMillis()));assertEquals("from before the log","",LyricLog.of(a,"another","ERA",1));
  }a.onDestroy();
 }
 /** Found is not yet shown: the lines that went to the car are counted, and only those. */
 @Test @Config(sdk={28,35}) public void theRecordCountsTheLinesThatWentOut()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricLog.erase(a);singing(a,0);final String id=play(a,"Ana","Lagu Satu");until(()->a.lyricCar.line.contains("satu"));
   Set<String> seen=new HashSet<>();for(int i=0;i<12;i++){a.lyricMode.ear.cursor=1_000_000_000_000L+(8+i*4)*1_000_000L;shadowOf(2000);String l=a.lyricCar.line;if(l.contains("satu"))seen.add(l);}
   shadowOf(6000);java.util.regex.Matcher m=java.util.regex.Pattern.compile("kereta (\\d+), Ambient (\\d+)").matcher(told(a,id));assertTrue(told(a,id),m.find());
   int n=Integer.parseInt(m.group(1));assertTrue(seen.size()+" seen, "+told(a,id),seen.size()>5&&n>=seen.size()&&n<=seen.size()+2);assertEquals("Ambient was not open","0",m.group(2));
   assertTrue(told(a,id).contains("masa mula anggaran"));a.lyricCar.follow.song.exact=true;until(()->told(a,id).contains("masa mula tepat"));a.onDestroy();
  }
 }
 /** The whole record can be read in the list, and Ambient's lines are counted apart from the car's. */
 @Test @Config(sdk=35) public void theHistoryShowsTheWholeRecord()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricLog.erase(a);prefs().edit().putBoolean("daily",false).putInt("ambientMinutes",0).commit();a.lyricCar.connection(0);singing(a,0);
   Main m=Robolectric.buildActivity(Main.class).setup().get();Ambient.open(m);shadowOf(600);final String id=play(a,"Ana","Lagu Satu");until(()->m.ambient.lyricMode.follow.found().size()==1);
   for(int i=0;i<5;i++){a.lyricMode.ear.cursor+=4_000_000L;shadowOf(2000);}shadowOf(6000);
   String all=told(a,id);java.util.regex.Matcher x=java.util.regex.Pattern.compile("Baris dihantar: Ambient (\\d+)").matcher(all);assertTrue(all,x.find());assertTrue(all,Integer.parseInt(x.group(1))>=4);m.ambient.dismiss();
   prefs().edit().putString(SongLog.KEY,new org.json.JSONArray().put(new org.json.JSONObject().put("id",id).put("track","Ana  •  Lagu Satu").put("station","ERA").put("time",System.currentTimeMillis())).toString()).commit();
   SongLog.show(m);android.widget.ListView l=((android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog()).getListView();android.widget.LinearLayout row=(android.widget.LinearLayout)l.getAdapter().getView(0,null,l);android.widget.TextView t=(android.widget.TextView)((android.widget.LinearLayout)row.getChildAt(2)).getChildAt(1);
   assertTrue(t.getText().toString(),t.getText().toString().endsWith(all));assertTrue("not cut",t.getMaxLines()>=8&&t.getEllipsize()==null);a.onDestroy();m.finish();
  }
 }
 /** No match, no times, and a start that nobody knows are three things, and none of them is a failure. */
 @Test @Config(sdk=35) public void theRecordTellsTheReasonsApart()throws Exception{
  String words="satu dua\ntiga empat\nlima enam\ntujuh lapan\nsembilan\nsepuluh\nsebelas";
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+plain(1,"Ana","Tanpa Masa","",words)+","+row(2,"Ana","Lagu Dua","",lines("dua"))+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);LyricLog.erase(a);singing(a,0);
   final String x=play(a,"Ana","Tanpa Masa");until(()->told(a,x).contains("jumpa, tanpa masa"));shadowOf(6000);assertTrue("a note is not a line",told(a,x).contains("kereta 0, "));
   final String y=play(a,"Budi","Entah Apa");until(()->told(a,y).contains("tiada padanan yang boleh diguna di LRCLIB"));
   final String z=play(a,"Ana","Lagu Dua");until(()->told(a,z).contains("masa mula anggaran"));a.lyricMode.titles.restart();a.lyricMode.ear.breaks++;until(()->told(a,z).contains("masa mula lagu belum diketahui"));
   for(String k:new String[]{x,y,z})assertFalse(told(a,k),told(a,k).contains("gagal"));a.onDestroy();
  }
  Library.ms=false;assertEquals("HTTP 502",LyricSource.why("HTTP 502",new IOException("HTTP 502 null")));assertEquals("server asked to wait",LyricSource.why("Rate limited",new IOException("asked to wait")));
  assertEquals("timeout",LyricSource.why("Connecting",new SocketTimeoutException()));assertEquals("no connection",LyricSource.why("Connecting",new UnknownHostException("lrclib.net")));assertEquals("JSONException",LyricSource.why("HTTP 200",new org.json.JSONException("x")));
 }
 @Test public void theLogStaysSmall()throws Exception{
  android.content.Context c=RuntimeEnvironment.getApplication();LyricLog.erase(c);Library.ms=false;
  for(int i=0;i<LyricLog.MOST+20;i++)LyricLog.note(c,new LyricLog.Play("p"+i));assertTrue(c.getSharedPreferences("lyric-log",0).getAll().size()<=LyricLog.MOST+2);
  LyricLog.Play p=new LyricLog.Play("q");LyricLog.note(c,p);p.state="none";LyricLog.note(c,p);assertTrue("not written at every look",LyricLog.of(c,"q","ERA",0).contains("still looking"));
  LyricLog.note(c,new LyricLog.Play("r"));assertTrue("but nothing is lost when the next begins",LyricLog.of(c,"q","ERA",0).contains("nothing usable"));LyricLog.erase(c);assertTrue(c.getSharedPreferences("lyric-log",0).getAll().isEmpty());
 }
 /** Wi-Fi or mobile is one thing, metered or not another. */
 @Test @Config(sdk={23,35}) public void whatCarriesIsNotWhatItCosts()throws Exception{
  android.content.Context c=RuntimeEnvironment.getApplication();Library.ms=false;android.net.ConnectivityManager m=(android.net.ConnectivityManager)c.getSystemService("connectivity");org.robolectric.shadows.ShadowConnectivityManager s=Shadows.shadowOf(m);
  int wifi=android.net.NetworkCapabilities.TRANSPORT_WIFI,cell=android.net.NetworkCapabilities.TRANSPORT_CELLULAR;
  for(int by:new int[]{wifi,cell})for(boolean metered:new boolean[]{false,true}){
   android.net.NetworkCapabilities n=org.robolectric.shadows.ShadowNetworkCapabilities.newInstance();Shadows.shadowOf(n).addTransportType(by);s.setNetworkCapabilities(m.getActiveNetwork(),n);if(metered)Shadows.shadowOf(n).removeCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED);else Shadows.shadowOf(n).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
   assertEquals((by==wifi?"Wi-Fi":"mobile data")+(metered?" (metered)":" (not metered)"),Guide.network(c));
  }
  s.setActiveNetworkInfo(null);assertEquals("no network",Guide.network(c));
 }
 /** Three failures used to be the end of it. In a car the connection comes back. */
 @Test @Config(sdk=35) public void aLookUpThatFailsIsTriedThroughTheSong()throws Exception{
  forgotten();Audio a;final String id;try(Web w=new Web("500 Down",new byte[0])){a=inCar(ERA);singing(a,0);id=play(a,"Ana","Lagu Dua");for(int i=2;i<=4;i++){final int n=i;until(()->w.asked.get()>=n);}final Audio b=a;until(()->told(b,id).contains("carian LRCLIB gagal"));}
  try(Web w=songs()){final Audio b=a;until(()->b.lyricCar.follow.found().size()==1);assertTrue(b.lyricCar.line.contains("dua"));until(()->told(b,id).contains("jumpa"));assertTrue("that it failed before is not forgotten",told(b,id).matches("(?s).*gagal \\d+x \\(HTTP 500, .*"));}a.onDestroy();
 }
 /** Kool 101 writes those who sing together with a plus sign. */
 @Test public void namesWithAPlusBetweenThem()throws Exception{
  for(String k:new String[]{"NAJWA LATIF [+] SLEEQ [+] SYAMKAMARUL","NAJWA LATIF + SLEEQ","NAJWA LATIF[+]SLEEQ"}){assertEquals("NAJWA LATIF",LyricSource.first(k));assertEquals(k,1,rows(k,"SAHABAT","Najwa Latif","Sahabat"));}
  assertEquals(1,rows("NAJWA LATIF [+] SLEEQ [+] SYAMKAMARUL","SAHABAT","Najwa Latif Ft Syam Kamarul & Sleeq","Sahabat"));assertEquals(0,rows("NAJWA LATIF [+] SLEEQ","SAHABAT","Budi","Sahabat"));
 }
 /** Two groups of servers cut the same sound in different places. Who starts anew may get the other one. */
 @Test public void thePlaceIsKnownForBothGroupsOfServers()throws Exception{
  LyricSide.forget();long rest=LyricSide.rest;LyricSide.rest=30;ByteArrayOutputStream all=new ByteArrayOutputStream();for(int i=0;i<1000;i++)all.write(frame(50_000+i));
  try(Paths w=new Paths()){
   // one song after 430 frames; us1 cuts every 200 frames from 0, us2 every 200 from 130
   for(int k=0;k<4;k++){w.has.put("/a-us1./main/"+(30+k)+".aac",sound(30+k,k*200,k*200>=430));w.has.put("/b-us2./main/"+(30+k)+".aac",sound(30+k,130+k*200,130+k*200>=430));}
   w.has.put("/s/hls.m3u8",(w.at+"/b-us2./p.m3u8\n").getBytes());w.has.put("/b-us2./p.m3u8","#EXTINF:10,title=\"Lagu\",artist=\"Ana\"\nmain/33.aac\n".getBytes());
   ByteArrayOutputStream o=new ByteArrayOutputStream(),b=new ByteArrayOutputStream();for(int i=430;i<700;i++)b.write(frame(50_000+i));byte[] s=b.toByteArray();int every=8000;
   String[] says={"StreamTitle='Budi - Lain';","StreamTitle='Ana - Lagu';"};
   for(int k=0;k<3;k++){if(k==0)o.write(new byte[every]);else o.write(s,(k-1)*every,every);if(k==0){byte[] t=says[0].getBytes("UTF-8");int n=(t.length+15)/16;o.write(n);o.write(Arrays.copyOf(t,n*16));o.write(new byte[every]);t=says[1].getBytes("UTF-8");n=(t.length+15)/16;o.write(n);o.write(Arrays.copyOf(t,n*16));}else o.write(0);}
   LyricSide x=new LyricSide();x.of=w.at+"/s";x.newest=w.at+"/a-us1./main/32.aac";LyricTitles.Title t=new LyricTitles.Title("Ana","Lagu",0,true);
   try{x.read(new DataInputStream(new ByteArrayInputStream(o.toByteArray())),every,()->true);fail();}catch(EOFException end){}
   for(int i=0;i<300&&LyricSide.place(x.of,"/b-us2.",t)==null;i++)Thread.sleep(20);
   assertEquals((32+30/200.)*LyricHls.PIECE,LyricSide.place(x.of,"/a-us1.",t),60);assertEquals((31+100/200.)*LyricHls.PIECE,LyricSide.place(x.of,"/b-us2.",t),60);
   assertEquals("named in the next piece",.85*LyricHls.PIECE,x.late(t),60);x.newest=w.at+"/b-us2./main/33.aac";assertEquals(.5*LyricHls.PIECE,x.late(t),60);x.close();
  }finally{LyricSide.rest=rest;LyricSide.forget();}
 }
 /** Asked about in one group, heard from the other, which numbers its pieces otherwise: not known, until the same sound was found in both. */
 @Test public void aSongOnAnotherStationIsPlacedInEitherGroup()throws Exception{
  LyricSide.forget();String plain="https://stream.rcs.revma.com/5k0z5ssbv4uvv",station=plain+"/hls.m3u8";LyricTitles.Title t=new LyricTitles.Title("Ana","Lagu",0,false);
  try(Paths w=new Paths()){
   for(int k=0;k<4;k++)w.has.put("/a-us1./main/"+(70+k)+".aac",sound(70+k,k*200,true));for(int k=0;k<4;k++)w.has.put("/b-us2./main/"+(30+k)+".aac",sound(30+k,130+k*200,true)); // number 30 of us2 begins 0.65 pieces into 70 of us1
   String here=w.at+"/b-us2./main/31.aac";LyricSide.began(station,"Ana","Lagu",60,w.at+"/a-us1./main/72.aac");
   assertEquals(12*LyricHls.PIECE,LyricSide.since(station,w.at+"/a-us1./main/72.aac",t,72*LyricHls.PIECE));assertEquals("the numbers say nothing here",-1,LyricSide.since(station,here,t,31*LyricHls.PIECE));
   LyricSide x=new LyricSide();AtomicInteger done=new AtomicInteger();x.compare(plain,here,done::incrementAndGet);for(int i=0;i<200&&done.get()==0;i++)Thread.sleep(20);
   assertEquals(1,done.get());assertEquals("70.65 less 60, and a piece",11.65*LyricHls.PIECE,LyricSide.since(station,here,t,31*LyricHls.PIECE),60);
   x.compare(plain,here,done::incrementAndGet);Thread.sleep(100);assertEquals("once is enough",1,done.get());x.close();
  }finally{LyricSide.forget();}
 }
 private static byte[] sound(long number,int from,boolean named)throws Exception{byte[] p=piece(number,named?"Ana":"Budi",named?"Lagu":"Lain",0);ByteArrayOutputStream o=new ByteArrayOutputStream();o.write(p);for(int i=from;i<from+200&&i<1000;i++)o.write(frame(50_000+i));return o.toByteArray();}
 /** Dot's audit, PR14-02: stopped and started again for the same station while it waited to try again, the old one went on for ever with a connection that was called off. */
 @Test public void listeningBeginsAnewForTheSameStation()throws Exception{
  long rest=LyricSide.rest;LyricSide.rest=3000;LyricSide s=new LyricSide();
  try(Web w=new Web("500 Down",new byte[0])){
   String a=LyricSource.base+"/a",b=LyricSource.base+"/b";s.want(a);real(w.asked,1);Thread.sleep(150); // now it waits, six seconds
   s.want(null);s.want(a);real(w.asked,2);assertTrue(w.seen.get().startsWith("GET /a"));Thread.sleep(150);
   s.want(b);real(w.asked,3);assertTrue(w.seen.get().startsWith("GET /b"));s.want(a);real(w.asked,4);assertTrue(w.seen.get().startsWith("GET /a"));Thread.sleep(150);
   for(int i=0;i<20;i++){s.want(null);s.want(a);}real(w.asked,5);Thread.sleep(300);int n=w.asked.get();assertTrue(""+n,n<=6);s.want(null);Thread.sleep(300);assertEquals("nobody listens",n,w.asked.get());
   LyricSide.rest=5;s.want(a);real(w.asked,n+5); // and the next one is not given up either
  }finally{s.close();LyricSide.rest=rest;}
 }
 private static void real(AtomicInteger n,int least)throws Exception{for(int i=0;i<100&&n.get()<least;i++)Thread.sleep(20);assertTrue(n.get()+" of "+least,n.get()>=least);} // two seconds at most, by the real clock
 /** PR14-07: a call that is used again keeps nothing of the requests before. */
 @Test public void aCallKeepsNoOldConnections()throws Exception{
  LyricCall c=new LyricCall(()->true);java.lang.reflect.Method m=LyricCall.class.getDeclaredMethod("keep",Socket.class);m.setAccessible(true);
  for(int i=0;i<1000;i++){Socket k=new Socket();m.invoke(c,k);assertEquals(1,c.kept());c.done();assertTrue(k.isClosed());assertEquals(0,c.kept());}
 }
 /** PR14-03: the same song twice within minutes. What was known of the first time is not true of the second. */
 @Test public void theSameSongAgainIsAnotherPlay()throws Exception{
  String plain="https://stream.rcs.revma.com/3930238mtd3vv",station=plain+"/hls.m3u8";LyricTitles.Title ana=new LyricTitles.Title("Ana","Lagu",0,true),budi=new LyricTitles.Title("Budi","Lain",0,true),jingle=new LyricTitles.Title("Kool FM","Malaysia Dah Kool",0,true);assertFalse(jingle.song());
  for(String g:new String[]{"us1","us2"}){
   String u="https://n01-"+g+".x/main/";LyricSide x=new LyricSide();x.of=plain;x.newest=u+"104.aac";
   LyricSide.forget();begun(plain,g,ana,7000,100*LyricHls.PIECE+2984);assertEquals((Long)7000L,x.late(ana,101*LyricHls.PIECE));
   assertNull("42 pieces later, 419 s: another play",x.late(ana,142*LyricHls.PIECE));
   LyricSide.on(station,ana);assertNotNull("it is this song",LyricSide.place(plain,u,ana));
   shadowOf(200000);begun(plain,g,budi,1000,120*LyricHls.PIECE);LyricSide.on(station,ana);assertNotNull("the next one is known before it is heard",LyricSide.place(plain,u,budi));
   LyricSide.on(station,budi);assertNull("Ana is over",LyricSide.place(plain,u,ana));assertNotNull(LyricSide.place(plain,u,budi));
   shadowOf(200000);LyricSide.on(station,jingle);assertNull("and Budi with the jingle",LyricSide.place(plain,u,budi));
   LyricSide.began(station,"Ana","Lagu",100,u+"104.aac");assertEquals(5*LyricHls.PIECE,LyricSide.since(station,u+"105.aac",ana,105*LyricHls.PIECE));LyricSide.on(station,jingle);assertEquals(-1,LyricSide.since(station,u+"105.aac",ana,105*LyricHls.PIECE));x.close();
  }LyricSide.forget();
 }
 private static void begun(String plain,String group,LyricTitles.Title t,long late,long place)throws Exception{
  java.lang.reflect.Field f=LyricSide.class.getDeclaredField("places");f.setAccessible(true);java.lang.reflect.Method k=LyricSide.class.getDeclaredMethod("key",String.class,String.class);k.setAccessible(true);
  java.lang.reflect.Constructor<?> c=Class.forName("my.sonar.raya.LyricSide$Begun").getDeclaredConstructor(long.class,long.class);c.setAccessible(true);@SuppressWarnings("unchecked") Map<String,Object> m=(Map<String,Object>)f.get(null);m.put(plain+"\n"+group+"\n"+k.invoke(null,t.artist,t.title),c.newInstance(late,place));
 }
 /** The second audit: left during the first play, back in the middle of the second. The place of the first went before the fresh start. */
 @Test public void backAtAStationWhereTheSongIsPlayedAgain()throws Exception{
  String plain="https://stream.rcs.revma.com/3930238mtd3vv",station=plain+"/hls.m3u8";LyricTitles.Title ana=new LyricTitles.Title("Ana","Lagu",0,false);
  for(String g:new String[]{"us1","us2"})for(boolean seen:new boolean[]{true,false}){
   String u="https://n01-"+g+".x/";LyricSide.forget();begun(plain,g,ana,3000,100*LyricHls.PIECE-3000);LyricSide.began(station,"Ana","Lagu",100,u+"100.aac");LyricSide.Watch w=new LyricSide.Watch();
   assertEquals("the sound broke off in it",(Long)(10*LyricHls.PIECE+3000L),LyricSide.exact(station,u+"110.aac",ana,110*LyricHls.PIECE));
   shadowOf(100000);LyricSide.look(station,w,list(g,109,"Lagu","Ana","Lagu","Ana"));assertEquals("another station is on, this one is asked about",(Long)(10*LyricHls.PIECE+3000L),LyricSide.exact(station,u+"110.aac",ana,110*LyricHls.PIECE));
   if(seen){shadowOf(100000);LyricSide.look(station,w,list(g,119,"Lagu","Ana","Lain","Budi"));shadowOf(215000);LyricSide.look(station,w,list(g,141,"Lain","Budi","Lagu","Ana"));}
   else{shadowOf(315000);LyricSide.look(station,w,list(g,142,"Lagu","Ana"));} // nobody saw Budi
   shadowOf(10000);assertNull("the first play says nothing of the second",LyricSide.exact(station,u+"143.aac",ana,143*LyricHls.PIECE));assertEquals(seen?LyricHls.PIECE:-1,LyricSide.since(station,u+"143.aac",ana,143*LyricHls.PIECE));
   // Even when the old place is still there, the fresh start decides.
   begun(plain,g,ana,3000,100*LyricHls.PIECE-3000);LyricSide.began(station,"Ana","Lagu",142,u+"143.aac");assertNull(LyricSide.exact(station,u+"143.aac",ana,143*LyricHls.PIECE));
   begun(plain,g,ana,3000,142*LyricHls.PIECE-3000);assertEquals("and the new place agrees with it",(Long)(LyricHls.PIECE+3000L),LyricSide.exact(station,u+"143.aac",ana,143*LyricHls.PIECE));
  }
  LyricSide.forget();begun(plain,"us1",ana,3000,100*LyricHls.PIECE);assertNotNull("just found, the name not heard yet",LyricSide.exact(station,"https://n01-us1.x/101.aac",ana,101*LyricHls.PIECE));shadowOf(120000);assertNull(LyricSide.exact(station,"https://n01-us1.x/113.aac",ana,113*LyricHls.PIECE));
  // Broken off before the name was heard, found, heard for three minutes, and broken off again.
  LyricSide.forget();begun(plain,"us1",ana,3000,100*LyricHls.PIECE-3000);assertNotNull(LyricSide.exact(station,"https://n01-us1.x/101.aac",ana,101*LyricHls.PIECE));LyricSide.found(station,ana,"https://n01-us1.x/103.aac");
  for(int i=0;i<18;i++){shadowOf(10000);LyricSide.still(station,ana,"https://n01-us1.x/"+(104+i)+".aac");}assertEquals((Long)(18*LyricHls.PIECE+3000L),LyricSide.exact(station,"https://n01-us1.x/118.aac",ana,118*LyricHls.PIECE));
  shadowOf(LyricSide.LOST+1000);assertNull("nobody knew for too long",LyricSide.exact(station,"https://n01-us1.x/133.aac",ana,133*LyricHls.PIECE));LyricSide.forget();
 }
 /** The second audit: an answer that was asked for before all was thrown away came after, and brought the old place back. */
 @Test public void aLateAnswerBringsNothingBack()throws Exception{
  String plain="https://stream.rcs.revma.com/5k0z5ssbv4uvv",station=plain+"/hls.m3u8";LyricTitles.Title t=new LyricTitles.Title("Ana","Lagu",0,true);int every=8000;
  for(String why:new String[]{"nothing","erased","clock","station","song","closed"}){
   LyricSide.forget();byte[] p=sound(100,0,true);ByteArrayOutputStream o=new ByteArrayOutputStream(),b=new ByteArrayOutputStream();for(int i=50;i<250;i++)b.write(frame(50_000+i));
   for(String s:new String[]{"Budi - Lain","Ana - Lagu"}){o.write(new byte[every]);byte[] n=("StreamTitle='"+s+"';").getBytes("UTF-8");int k=(n.length+15)/16;o.write(k);o.write(Arrays.copyOf(n,k*16));}for(int k=0;k<2;k++){o.write(b.toByteArray(),k*every,every);o.write(0);}
   try(Web w=new Web("200 OK",p)){
    w.hold=new java.util.concurrent.CountDownLatch(1);LyricSide x=new LyricSide();x.at(plain);x.newest=LyricSource.base+"/main/100.aac";LyricSide.clock(station,"https://h/100.aac");
    try{x.read(new DataInputStream(new ByteArrayInputStream(o.toByteArray())),every,()->true);fail();}catch(EOFException end){}real(w.asked,1);
    if(why.equals("erased"))LyricSide.forget();if(why.equals("clock"))assertTrue(LyricSide.clock(station,"https://h/9000.aac"));if(why.equals("station"))x.at("https://stream.rcs.revma.com/other");if(why.equals("closed"))x.close();
    if(why.equals("song")){byte[] a=new String(o.toByteArray(),StandardCharsets.ISO_8859_1).replace("Ana - Lagu","Cik - Lagu").getBytes(StandardCharsets.ISO_8859_1);try{x.read(new DataInputStream(new ByteArrayInputStream(a)),every,()->true);fail();}catch(EOFException end){}}
    w.hold.countDown();Thread.sleep(400);assertEquals(why,why.equals("nothing"),LyricSide.place(plain,LyricSource.base,t)!=null);x.close();
   }
  }
  // the same for the offset between two groups, and for what other stations play
  LyricSide.forget();try(Web w=new Web("200 OK",sound(70,0,true))){
   w.hold=new java.util.concurrent.CountDownLatch(1);LyricSide.began(station,"Ana","Lagu",60,LyricSource.base+"/a-us1./main/70.aac");LyricSide x=new LyricSide();AtomicInteger done=new AtomicInteger();x.compare(plain,LyricSource.base+"/b-us2./main/70.aac",done::incrementAndGet);real(w.asked,1);
   LyricSide.forget();w.hold.countDown();Thread.sleep(500);assertEquals("nobody is called",0,done.get());LyricSide.began(station,"Ana","Lagu",60,LyricSource.base+"/a-us1./main/70.aac");assertEquals("nor is an offset kept",-1,LyricSide.since(station,LyricSource.base+"/b-us2./main/70.aac",t,70*LyricHls.PIECE));x.close();
  }
  LyricSide.forget();try(Web w=new Web("200 OK","#EXTINF:10,title=\"Lain\",artist=\"Budi\"\nhttps://h/41.aac\n#EXTINF:10,title=\"Lagu\",artist=\"Ana\"\nhttps://h/42.aac\n".getBytes())){
   for(boolean erased:new boolean[]{true,false}){
    w.hold=new java.util.concurrent.CountDownLatch(1);int n=w.asked.get();LyricSide x=new LyricSide();java.lang.reflect.Field f=LyricSide.class.getDeclaredField("watched");f.setAccessible(true);LyricSide.Watch v=new LyricSide.Watch();v.list=LyricSource.base+"/p.m3u8";@SuppressWarnings("unchecked") Map<String,LyricSide.Watch> m=(Map<String,LyricSide.Watch>)f.get(x);m.put(station,v);
    Thread q=new Thread(()->{try{x.ask(station);}catch(IOException e){}});q.start();real(w.asked,n+1);if(erased)LyricSide.forget();w.hold.countDown();q.join(3000);assertEquals(erased?-1:0,LyricSide.since(station,"https://h/42.aac",t,42*LyricHls.PIECE));x.close();
   }
  }LyricSide.forget();
 }
 /** PR14-04: the other servers count otherwise, and lower. Their list was thrown away as old. */
 @Test public void theOtherServersListIsReadToo()throws Exception{
  String plain="https://stream.rcs.revma.com/5k0z5ssbv4uvv",station=plain+"/hls.m3u8";LyricTitles.Title ana=new LyricTitles.Title("Ana","Lagu",0,false),budi=new LyricTitles.Title("Budi","Lain",0,false);LyricSide.forget();LyricSide.Watch w=new LyricSide.Watch();
  LyricSide.look(station,w,list("us1",99,"Lain","Budi","Lagu","Ana"));assertEquals(100,w.number);assertEquals(LyricHls.PIECE,LyricSide.since(station,"https://n01-us1.x/1.aac",ana,101*LyricHls.PIECE));
  LyricSide.look(station,w,list("us2",30,"Lagu","Ana","Lagu","Ana"));assertEquals("read",31,w.number);assertEquals("what was known stays",LyricHls.PIECE,LyricSide.since(station,"https://n01-us1.x/1.aac",ana,101*LyricHls.PIECE));
  LyricSide.look(station,w,list("us2",32,"Lagu","Ana","Lain","Budi"));assertEquals(0,LyricSide.since(station,"https://n02-us2.x/1.aac",budi,33*LyricHls.PIECE));assertEquals(-1,LyricSide.since(station,"https://n01-us1.x/1.aac",ana,103*LyricHls.PIECE));
  LyricSide.look(station,w,list("us1",104,"Lain","Budi","Lain","Budi"));assertEquals("and back",105,w.number);
  // The same servers began to count anew: nothing from before holds.
  begun(plain,"us1",budi,0,104*LyricHls.PIECE);LyricSide.look(station,w,list("us1",5000,"Lain","Budi","Lain","Budi"));assertEquals(5001,w.number);assertNull(LyricSide.place(plain,"https://n01-us1.x/1.aac",budi));assertEquals(-1,LyricSide.since(station,"https://n01-us1.x/1.aac",budi,5001*LyricHls.PIECE));
  LyricSide.look(station,w,list("us1",40,"Lain","Budi","Lagu","Ana"));assertEquals("lower too",41,w.number);assertEquals(0,LyricSide.since(station,"https://n01-us1.x/1.aac",ana,41*LyricHls.PIECE));
  LyricSide.forget();assertFalse(LyricSide.clock(station,"https://n01-us1.x/100.aac"));shadowOf(3*3600000);assertFalse("three hours of 9.984 s",LyricSide.clock(station,"https://n01-us1.x/"+(100+3*3600000/LyricHls.PIECE)+".aac"));assertTrue(LyricSide.clock(station,"https://n01-us1.x/100.aac"));LyricSide.forget();
 }
 private static List<LyricHls.Item> list(String group,long n,String... names){StringBuilder b=new StringBuilder();for(int i=0;i<names.length;i+=2)b.append("#EXTINF:10,title=\"").append(names[i]).append("\",artist=\"").append(names[i+1]).append("\"\nhttps://n01-").append(group).append(".x/").append(n++).append(".aac\n");return LyricHls.items(b.toString(),"https://x/");}
 /** Going back through the pieces begins at the song that is meant, or not at all. */
 @Test public void goingBackBeginsAtTheSongThatIsMeant()throws Exception{
  try(Paths w=new Paths()){
   for(int n=10;n<=20;n++)w.has.put("/main/"+n+".aac",n<16?piece(n,"Budi","Lain",2):piece(n,"Ana","Lagu",2));
   assertEquals(4*LyricHls.PIECE,LyricHls.back(w.at+"/main/20.aac",new LyricTitles.Title("ANA","Lagu",0,false),yes()));
   try{LyricHls.back(w.at+"/main/20.aac",new LyricTitles.Title("Budi","Lain",0,false),yes());fail();}catch(IOException other){assertEquals("another song",other.getMessage());}
  }
 }
 /** PR14-05: Ambient closed and opened in the same song is the same play, and what happened before is not forgotten. */
 @Test public void theRecordGoesOnWithANewEngine()throws Exception{
  Context c=RuntimeEnvironment.getApplication();LyricLog.erase(c);Library.ms=false;LyricLog.Play p=LyricLog.play(c,"one");p.failures=3;p.why="HTTP 500";p.drops=2;p.car(true);p.sent(true,70);p.net="mobile data (metered)";p.state="failed";LyricLog.note(c,p);
  assertSame(p,LyricLog.play(c,"one"));LyricLog.note(c,LyricLog.play(c,"two"));LyricLog.Play q=LyricLog.play(c,"one");assertNotSame(p,q);assertEquals("another one meanwhile",LyricLog.of(c,"one","ERA",0),tellOf(c,q));
  q.state="exact";q.sent(true,70);q.sent(true,71);q.sent(false,1);q.net=LyricLog.Play.then(q.net,"Wi-Fi (not metered)");shadowOf(6000);LyricLog.note(c,q);String s=LyricLog.of(c,"one","ERA",0);
  assertTrue(s,s.contains("start exact")&&s.contains("failed 3x (HTTP 500)")&&s.contains("car 2, Ambient 1")&&s.contains("mobile data (metered) → Wi-Fi (not metered)")&&s.contains("started anew 2x"));
  assertEquals("a",LyricLog.Play.then("a","a"));assertEquals("b → a → b",LyricLog.Play.then(LyricLog.Play.then(LyricLog.Play.then("a","b"),"a"),"b"));LyricLog.erase(c);
  // and through the engine
  forgotten();try(Web w=songs()){
   Audio a=inCar(ERA);LyricLog.erase(a);singing(a,0);final String id=play(a,"Ana","Lagu Satu");until(()->a.lyricCar.line.contains("satu"));for(int i=0;i<4;i++){a.lyricMode.ear.cursor+=4_000_000L;shadowOf(2000);}shadowOf(6000);int n=toCar(told(a,id));assertTrue(told(a,id),n>=4);
   Lyrics old=a.lyricCar.follow;a.lyricCar.connection(0);shadowOf(600);assertFalse(old.runs());assertTrue(told(a,id).contains("jumpa"));a.lyricCar.connection(2);shadowOf(600);assertNotSame(old,a.lyricCar.follow);until(()->!told(a,id).contains("mencari"));shadowOf(6000);assertTrue(told(a,id),toCar(told(a,id))>=n);a.onDestroy();
  }
 }
 private static String tellOf(Context c,LyricLog.Play p){LyricLog.note(c,p);return LyricLog.of(c,p.id,"ERA",0);}
 private static int toCar(String told){java.util.regex.Matcher m=java.util.regex.Pattern.compile("kereta (\\d+)").matcher(told);return m.find()?Integer.parseInt(m.group(1)):-1;}
 /** PR14-01: all cleared while the lyrics run. It was done on another thread, which could end the app; and the next look wrote the record again. */
 @Test @Config(sdk=35) public void clearingTheHistoryWhileLyricsRun()throws Exception{
  forgotten();try(Web w=songs()){
   Audio a=inCar(ERA);LyricLog.erase(a);singing(a,0);final String id=play(a,"Ana","Lagu Satu");until(()->told(a,id).contains("jumpa"));
   Main m=Robolectric.buildActivity(Main.class).setup().get();prefs().edit().putString(SongLog.KEY,new org.json.JSONArray().put(new org.json.JSONObject().put("id",id).put("track","Ana  •  Lagu Satu").put("station","ERA").put("time",System.currentTimeMillis())).toString()).commit();
   SongLog.show(m);android.app.AlertDialog d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();d.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick();shadowOf(1);
   d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(1);
   android.content.SharedPreferences log=a.getSharedPreferences("lyric-log",0);assertTrue("at once, on this thread",log.getAll().isEmpty());
   for(int i=0;i<10;i++){a.lyricMode.ear.cursor+=4_000_000L;shadowOf(2000);}assertTrue("and it does not come back: "+log.getAll(),log.getAll().isEmpty());assertTrue("the lyrics go on",a.lyricCar.line.contains("satu"));
   final String next=play(a,"Ana","Lagu Dua");assertNotEquals("",next);until(()->told(a,next).contains("jumpa"));
   prefs().edit().putBoolean("lyrics",false).commit();LyricLog.erase(a);shadowOf(1000);assertTrue("switched off",log.getAll().isEmpty());prefs().edit().putBoolean("lyrics",true).commit();shadowOf(600);until(()->told(a,next).contains("jumpa"));
   a.onDestroy();m.finish();
  }
 }
 /** One lost connection used to send a station to its plain stream, for good, where nothing is known of its pieces. */
 @Test public void aLostConnectionKeepsThePieces()throws Exception{
  String hls="https://stream.rcs.revma.com/3930238mtd3vv/hls.m3u8",plain="https://stream.rcs.revma.com/3930238mtd3vv";Library.Item kool=new Library.Item(new org.json.JSONObject().put("k",0).put("t","Kool 101").put("u",hls));
  Context c=RuntimeEnvironment.getApplication();Daily.success(c,kool,plain);List<String> l=Routes.links(kool,Collections.emptyList(),Daily.best(c,kool));assertEquals("whatever played last",hls,l.get(0));c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",false).commit();assertEquals("without lyrics as it was",plain,Daily.best(c,kool));c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();assertEquals(hls,Daily.routes(c,kool,false).get(0));assertTrue(l.contains(plain));
  assertEquals(hls,Routes.next(l,hls,true,1));assertEquals(hls,Routes.next(l,hls,true,2));assertNotEquals("it does not get better",hls,Routes.next(l,hls,true,3));assertNotEquals("it never played",hls,Routes.next(l,hls,false,1));assertEquals("and back at the next failure",hls,Routes.next(Arrays.asList(hls,plain),plain,true,1));
  String mp3="https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FM.mp3",aac="https://playerservices.streamtheworld.com/api/livestream-redirect/SURIA_FMAAC.aac";Library.Item suria=new Library.Item(new org.json.JSONObject().put("k",0).put("t","Suria FM").put("u",mp3));
  Daily.success(c,suria,aac);l=Routes.links(suria,Collections.emptyList(),Daily.best(c,suria));assertEquals("others as before",aac,l.get(0));assertEquals(mp3,Routes.next(l,aac,true,1));
 }
 /** A list that was not asked for a minute has no names at first. That is no news of a song, and its return no beginning. */
 @Test public void aListWithoutNamesSaysNothing()throws Exception{
  String u=LyricSide.STATIONS.get(7),on=",title=\"Kekasih\",artist=\"Ana\"\nhttps://x/";LyricSide.forget();LyricTitles.Title t=new LyricTitles.Title("Ana","Kekasih",0,false);LyricSide.Watch w=new LyricSide.Watch();
  LyricSide.look(u,w,LyricHls.items("#EXTINF:10,title=\"\",artist=\" \"\nhttps://x/40.aac\n#EXTINF:10"+on+"41.aac\n",u));assertEquals("talk, then the song",1,LyricSide.ago(u,t,42));
  LyricSide.look(u,w,LyricHls.items("#EXTINF:10,\nhttps://x/52.aac\n#EXTINF:10,\nhttps://x/53.aac\n",u));LyricSide.look(u,w,LyricHls.items("#EXTINF:10"+on+"54.aac\n",u));assertEquals(13,LyricSide.ago(u,t,54));
  LyricSide.forget();w=new LyricSide.Watch();LyricSide.look(u,w,LyricHls.items("#EXTINF:10,\nhttps://x/52.aac\n#EXTINF:10"+on+"53.aac\n",u));assertEquals("nobody knows when",-1,LyricSide.ago(u,t,53));
  assertEquals(-1,LyricHls.first(playlist(40,null,new String[]{"Ana","Kekasih"}),t));assertEquals(41,LyricHls.first(playlist(40,new String[]{"",""},new String[]{"Ana","Kekasih"}),t));LyricSide.forget();
 }
 /** Hot FM, Fly FM and Kool 101 list half a minute. Who hears them later is before the list, not nowhere. */
 @Test public void aPieceThatTheListHasDroppedIsStillKnown()throws Exception{
  Object m=playlist(40,new String[]{"Ana","Lagu"},new String[]{"Ana","Lagu"});
  for(int[] x:new int[][]{{-1,39,9983},{-9984,39,0},{-9985,38,9983},{-25000,37,4952}}){LyricHls.Now n=LyricHls.now(m,x[0]);assertEquals(x[1],LyricHls.number(n.url));assertEquals(x[2],n.into);assertEquals(41,LyricHls.number(n.newest));}
 }
 /** Words without times cannot follow. The car says so for a while, in place of a screen that looks broken. */
 @Test @Config(sdk={28,35}) public void theCarSaysWhenThereAreNoTimes()throws Exception{
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+plain(1,"Ana","Tanpa Masa","","satu dua\ntiga empat\nlima enam\ntujuh lapan\nsembilan\nsepuluh\nsebelas")+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,0);name(a,"Ana","Tanpa Masa");until(()->c.line.equals("Lirik lagu ini belum ada masa"));shadowOf(Lyrics.SAY+1000);assertEquals("","",c.line);a.onDestroy();
  }
 }
 /** In the car as at home: only Android's Data Saver makes it listen less. */
 @Test @Config(sdk=35) public void mobileDataIsNotSpared()throws Exception{
  android.content.Context c=RuntimeEnvironment.getApplication();android.net.ConnectivityManager m=(android.net.ConnectivityManager)c.getSystemService("connectivity");
  assertTrue("the test runs as on mobile data",Guide.metered(c));Shadows.shadowOf(m).setRestrictBackgroundStatus(android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED);assertFalse(Guide.saving(c));
  Shadows.shadowOf(m).setRestrictBackgroundStatus(android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED);assertTrue(Guide.saving(c));
 }
 /** Four failures in a row used to end the listening for as long as the station was on. */
 @Test public void aRoadWithoutAConnectionDoesNotEndTheListening()throws Exception{
  long rest=LyricSide.rest;LyricSide.rest=5;LyricSide s=new LyricSide();try(Web w=new Web("500 Down",new byte[0])){s.want(LyricSource.base+"/plain");until(()->w.asked.get()>=9);}finally{s.close();LyricSide.rest=rest;}
 }
 /** With Data Saver the plain stream is heard only when the song may soon be over, or for a while when nobody knows what is on. */
 @Test public void listensBesideOnlyWhenItIsWorthIt(){
  assertTrue(LyricSide.worth(false,-1,0,9999999,0));assertFalse(LyricSide.worth(true,100000,200000,0,9999999));assertTrue(LyricSide.worth(true,140000,200000,0,9999999));assertTrue("length not known",LyricSide.worth(true,147000,0,0,9999999));assertFalse(LyricSide.worth(true,146000,0,0,9999999));
  assertFalse("the next one was just caught",LyricSide.worth(true,190000,200000,0,30000));assertTrue(LyricSide.worth(true,-1,0,179000,9999999));assertFalse("talk all night",LyricSide.worth(true,-1,0,181000,9999999));assertFalse("a title that never ends",LyricSide.worth(true,700000,200000,0,9999999));
  assertEquals("https://stream.rcs.revma.com/gs7xxfmbv4uvv",LyricSide.plain("https://stream.rcs.revma.com/gs7xxfmbv4uvv/hls.m3u8"));assertNull(LyricSide.plain("https://stream.rcs.revma.com/gs7xxfmbv4uvv"));assertNull(LyricSide.plain("https://x.example/hls.m3u8"));assertNull(LyricSide.plain(null));
 }
 /** Another station was asked now and then: whoever changes to it knows when its song began, unless something was missed. */
 @Test public void knowsWhenASongBeganOnAnotherStation(){
  LyricSide.forget();String u="https://x/hls.m3u8";LyricSide.Watch w=new LyricSide.Watch();LyricTitles.Title t=new LyricTitles.Title("Ana","Lagu",0,false);
  LyricSide.look(u,w,LyricHls.items("#EXTINF:10,title=\"Lagu\",artist=\"Ana\"\nhttps://x/5.aac\n",u));assertEquals("it was on already",-1,LyricSide.ago(u,t,6));
  LyricSide.look(u,w,LyricHls.items("#EXTINF:10,title=\"\",artist=\" \"\nhttps://x/6.aac\n#EXTINF:10,title=\"Lagu\",artist=\"Ana\"\nhttps://x/7.aac\n",u));assertEquals(3,LyricSide.ago(u,t,10));assertEquals("another song",-1,LyricSide.ago(u,new LyricTitles.Title("Ana","Dua",0,false),10));assertEquals("too long ago",-1,LyricSide.ago(u,t,120));assertEquals(-1,LyricSide.ago("https://y/hls.m3u8",t,10));
  LyricSide.look(u,w,LyricHls.items("#EXTINF:10,title=\"Dua\",artist=\"Ana\"\nhttps://x/12.aac\n",u));assertEquals("pieces were missed",-1,LyricSide.ago(u,new LyricTitles.Title("Ana","Dua",0,false),13));LyricSide.forget();
 }
 /** All stations in pieces are asked, each has lyrics, and leaving one does not forget when its song began. */
 @Test public void theOtherStationsAreAllAsked(){
  assertEquals(9,new HashSet<>(LyricSide.STATIONS).size());for(String u:LyricSide.STATIONS){assertNotNull(LyricSide.plain(u));assertNotNull(LyricTitles.timing(u));assertNull(LyricTitles.timing(u).triton);}
  String u=LyricSide.STATIONS.get(0);LyricSide.forget();LyricSide.began(u,"Ana","Lagu",40);LyricTitles.Title t=new LyricTitles.Title("Ana","Lagu",0,false);
  LyricSide.look(u,new LyricSide.Watch(),LyricHls.items("#EXTINF:10,title=\"Lagu\",artist=\"Ana\"\nhttps://x/45.aac\n",u));assertEquals("known from listening to it",6,LyricSide.ago(u,t,46));
  LyricSide.look(u,new LyricSide.Watch(),LyricHls.items("#EXTINF:10,title=\"Lain\",artist=\"Ana\"\nhttps://x/50.aac\n",u));assertEquals("another song since",-1,LyricSide.ago(u,t,51));LyricSide.forget();
 }
 /** The song that was on already is placed once its start is known, and then counts as heard from its beginning. */
 @Test @Config(sdk={28,35}) public void tunedInHalfwayItFollowsOnceTheStartIsKnown()throws Exception{
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Sudah Mula","",lines("satu"))+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;a.lyricMode.ear.cursor=1_000_000_000_000L;name(a,"Ana","Sudah Mula");until(()->c.follow!=null&&c.follow.found().size()==1);shadowOf(1500);assertEquals("nobody knows when it began","",c.line);
   LyricTitles.Timing g=LyricTitles.timing(ERA);java.lang.reflect.Method m=Lyrics.class.getDeclaredMethod("from",LyricTitles.Title.class,long.class);m.setAccessible(true);m.invoke(c.follow,c.follow.song,1_000_000_000L-40_200+(g.early+g.late)/2);
   until(()->c.line.equals("≈ satu 10"));assertTrue(c.follow.song.began);assertEquals(1,c.follow.found().size());a.onDestroy();
  }
 }
 /** Kept as it was found, for the day without a connection; asked for again after a month or by another version; gone when told. */
 @Test public void lyricsFoundOnceAreKept()throws Exception{
  File d=new File(RuntimeEnvironment.getApplication().getFilesDir(),"shelf");LyricShelf.dir=d;LyricShelf.version=32;
  try{
   String body="["+row(1,"Ana","Simpan","Album",lines("satu"))+","+row(2,"Ana","Simpan","",lines("satu"))+"]";List<LyricLines> l;
   try(Web w=new Web("200 OK\r\nContent-Type: application/json",body.getBytes(StandardCharsets.UTF_8))){l=LyricSource.find("Ana","Simpan",yes());assertEquals(1,w.asked.get());}
   List<LyricLines> k=LyricShelf.take("Ana|Simpan",false);assertEquals(l.size(),k.size());for(int i=0;i<k.size();i++){LyricLines x=l.get(i),y=k.get(i);assertEquals(x.size(),y.size());assertEquals(x.length,y.length);assertEquals(x.album,y.album);assertEquals(x.rival,y.rival);assertArrayEquals(x.places,y.places);assertEquals(x.showing,y.showing);for(int n=0;n<x.size();n++){assertEquals(x.time(n),y.time(n));assertEquals(x.text(n),y.text(n));assertEquals(x.hidden(n),y.hidden(n));}}
   for(File f:d.listFiles())assertFalse(f.getName().toLowerCase(Locale.ROOT).contains("ana"));
   LyricShelf.version=33;assertNull("another version chooses anew",LyricShelf.take("Ana|Simpan",false));assertNotNull("better than nothing",LyricShelf.take("Ana|Simpan",true));
   java.lang.reflect.Field f=LyricSource.class.getDeclaredField("cache");f.setAccessible(true);((Map<?,?>)f.get(null)).clear();
   try(Web w=new Web("500 Down",new byte[0])){assertEquals(l.size(),LyricSource.find("Ana","Simpan",yes()).size());assertEquals("it was asked first",1,w.asked.get());}
   for(File x:d.listFiles())java.nio.file.Files.write(x.toPath(),new byte[]{1,2,3});assertNull(LyricShelf.take("Ana|Simpan",true));assertEquals("what cannot be read goes",0,d.listFiles().length);
   LyricShelf.keep("x",l);assertEquals(1,d.listFiles().length);LyricShelf.erase(d);assertFalse(d.exists());
   for(int i=0;i<405;i++)LyricShelf.keep("y"+i,l);assertEquals(400,d.listFiles().length);
  }finally{LyricShelf.dir=null;}
 }
 /** The next station, the way the listener's choice goes. */
 private static void station(Audio a,String name,String url)throws Exception{
  a.select(new Library.Item(new org.json.JSONObject().put("k",0).put("t",name).put("u",url)));assertEquals(url,a.stream);
 }
 private static String lines(String word){StringBuilder b=new StringBuilder();for(int i=0;i<48;i++)b.append(String.format(Locale.ROOT,"[%02d:%02d.00]%s %d\n",i*4/60,i*4%60,word,i));return b.toString();}
 private static void until(java.util.concurrent.Callable<Boolean> done)throws Exception{for(int i=0;i<80&&!done.call();i++){shadowOf(100);Thread.sleep(20);}for(int i=0;i<200&&!done.call();i++){shadowOf(150);Thread.sleep(50);}assertTrue(done.call());} // the rest for a slow machine, and for a look-up that failed: it is tried again after twenty seconds
 private static Web songs()throws IOException{return new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Lagu Satu","",lines("satu"))+","+row(2,"Ana","Lagu Dua","",lines("dua"))+"]").getBytes(StandardCharsets.UTF_8));}
 private static void singing(Audio a,int from)throws Exception{ // the line of that second is on
  final long zero=1_000_000_000_000L+from*1_000_000_000L;a.lyricMode.ear.cursor=zero;if(a.lyricMode.titles.now==null){a.lyricMode.titles.put("X","before");shadowOf(600);}
 }

 /** The choice, the car and the radio are three things; only all of them together start the engine, and none changes another. */
 @Test @Config(sdk={28,35}) public void theCarNeedsChoiceConnectionAndRadio()throws Exception{
  Audio a=radio("ERA",ERA);LyricCar c=a.lyricCar;a.metadata();prefs().edit().remove("lyrics").remove(LyricCar.CHOICE).commit();shadowOf(1);assertNull("no car",c.follow);c.press();assertFalse("a stray press chooses nothing",prefs().contains(LyricCar.CHOICE));c.connection(2);shadowOf(1);
  assertTrue("on without a visit to Settings",LyricCar.on(a));assertNotNull(c.follow);assertTrue(c.offered());assertFalse(prefs().contains(LyricCar.CHOICE));
  c.press();assertFalse(LyricCar.on(a));assertNull("off at once",c.follow);assertNull(a.lyricMode.ear.out);assertTrue("and back by the same button",c.offered());c.press();shadowOf(1);assertNotNull(c.follow);
  c.connection(0);assertNull(c.follow);assertNull(a.lyricMode.ear.out);assertFalse(c.offered());assertTrue("the choice stays",LyricCar.on(a));c.connection(1);shadowOf(1);assertNotNull(c.follow);
  a.pause();assertNull(c.follow);assertTrue(LyricCar.on(a));a.desired=true;a.changed();shadowOf(1);assertNotNull(c.follow);
  prefs().edit().putBoolean("lyrics",false).commit();assertNull("lyrics off altogether",c.follow);assertFalse(c.offered());prefs().edit().putBoolean("lyrics",true).commit();shadowOf(1);assertNotNull(c.follow);
  a.end();assertNull(c.follow);assertTrue(LyricCar.on(a));a.onDestroy();assertNull(a.lyricMode.ear.out);
 }
 /** Whoever asks for the station list, and however often, says nothing about the car. */
 @Test @Config(sdk={21,35}) public void theStationListSaysNothingAboutTheCar()throws Exception{
  Audio a=inCar(ERA);Lyrics one=a.lyricCar.follow;assertNotNull(one);
  for(int i=0;i<50;i++){assertNotNull(a.onGetRoot(i%2==0?"com.google.android.projection.gearhead":"com.google.android.googlequicksearchbox",10000+i,null));a.changed();shadowOf(50);assertSame(one,a.lyricCar.follow);}
  a.onUnbind(new android.content.Intent());shadowOf(3000);assertSame(one,a.lyricCar.follow);assertTrue(LyricCar.on(a));a.onDestroy();
  prefs().edit().putBoolean(LyricCar.CHOICE,true).commit();a=radio("ERA",ERA);a.onGetRoot("com.google.android.projection.gearhead",10000,null);a.changed();shadowOf(3000);assertNull("a list without a car",a.lyricCar.follow);a.onDestroy();
 }
 private static android.content.pm.Signature key(String s){return new android.content.pm.Signature(s.getBytes(StandardCharsets.UTF_8));}
 private static String sha(String s)throws Exception{StringBuilder b=new StringBuilder();for(byte x:java.security.MessageDigest.getInstance("SHA-256").digest(key(s).toByteArray()))b.append(String.format("%02x",x));return b.toString();}
 private static String[] before;
 private static void host(String app,boolean system,String... keys){
  org.robolectric.shadows.ShadowPackageManager m=org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager());for(String x:new String[]{LyricCar.AUTO,"app.lain","com.android.car"})m.removePackage(x);
  android.content.pm.PackageInfo k=new android.content.pm.PackageInfo();k.packageName=app;k.applicationInfo=new android.content.pm.ApplicationInfo();k.applicationInfo.packageName=app;k.applicationInfo.flags=android.content.pm.ApplicationInfo.FLAG_INSTALLED|(system?android.content.pm.ApplicationInfo.FLAG_SYSTEM:0);
  android.content.pm.ProviderInfo v=new android.content.pm.ProviderInfo();v.packageName=app;v.name="Host";v.authority=LyricCar.HOST;v.applicationInfo=k.applicationInfo;k.providers=new android.content.pm.ProviderInfo[]{v};k.signatures=new android.content.pm.Signature[keys.length];for(int i=0;i<keys.length;i++)k.signatures[i]=key(keys[i]);
  if(android.os.Build.VERSION.SDK_INT>=28){k.signingInfo=new android.content.pm.SigningInfo();org.robolectric.shadow.api.Shadow.<org.robolectric.shadows.ShadowSigningInfo>extract(k.signingInfo).setSignatures(k.signatures);
   if(before!=null){android.content.pm.Signature[] q=new android.content.pm.Signature[before.length];for(int i=0;i<q.length;i++)q[i]=key(before[i]);org.robolectric.shadow.api.Shadow.<org.robolectric.shadows.ShadowSigningInfo>extract(k.signingInfo).setPastSigningCertificates(q);}}m.installPackage(k);
 }
 /** Numbers that mean nothing are no car. */
 @Test public void onlyOneAndTwoAreCars()throws Exception{
  Audio a=inCar(ERA);for(int x:new int[]{-1,3,9,Integer.MAX_VALUE,Integer.MIN_VALUE}){a.lyricCar.connection(2);shadowOf(1);assertNotNull(a.lyricCar.follow);a.lyricCar.connection(x);shadowOf(1);assertEquals(0,a.lyricCar.connected);assertNull(""+x,a.lyricCar.follow);assertNull(a.lyricMode.ear.out);assertFalse(a.lyricCar.offered());}a.onDestroy();
 }
 /** Before Android 9 nobody can tell who pressed: no button, and whoever sends its action changes nothing. */
 @Test @Config(sdk={21,27}) public void whoCannotBeKnownChangesNothing()throws Exception{
  Audio a=inCar(ERA);assertNotNull("lyrics do work",a.lyricCar.follow);assertFalse(a.lyricCar.offered());assertFalse(a.lyricCar.allowed());a.lyricCar.press();assertTrue(LyricCar.on(a));
  prefs().edit().putBoolean(LyricCar.CHOICE,false).commit();a.lyricCar.press();assertFalse(LyricCar.on(a));assertNull(a.lyricCar.follow);a.onDestroy();
 }
 /** Android Auto's own word is asked for when the service begins and whenever it says that something changed. */
 @Test @Config(sdk={21,28,33,35}) public void theHostSaysWhetherACarIsThere()throws Exception{
  final int[] state={2};class Host extends android.content.ContentProvider{
   public boolean onCreate(){return true;}public String getType(android.net.Uri u){return null;}public android.net.Uri insert(android.net.Uri u,android.content.ContentValues v){return null;}
   public int delete(android.net.Uri u,String w,String[] x){return 0;}public int update(android.net.Uri u,android.content.ContentValues v,String w,String[] x){return 0;}
   public android.database.Cursor query(android.net.Uri u,String[] p,String w,String[] x,String o){if(state[0]==-1)return null;android.database.MatrixCursor c=new android.database.MatrixCursor(new String[]{state[0]==-7?"other":LyricCar.STATE});c.addRow(new Object[]{state[0]});return c;}
  }
  org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,new Host());prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).commit();
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");try{
  final Audio a=radio("ERA",ERA);until(()->a.lyricCar.connected==2);
  for(int[] x:new int[][]{{0,0},{1,1},{0,0},{2,2},{9,0},{2,2},{3,0},{1,1},{2,2}}){state[0]=x[0];a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));final int want=x[1];until(()->a.lyricCar.connected==want);}
  for(int i=0;i<30;i++){state[0]=i%2==0?2:0;a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));}until(()->a.lyricCar.connected==0);for(int i=0;i<10;i++){shadowOf(50);Thread.sleep(10);assertEquals("the last word counts",0,a.lyricCar.connected);}
  state[0]=2;host("app.lain",false,"google");a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));for(int i=0;i<10;i++){shadowOf(50);Thread.sleep(10);}assertEquals("another app took the name",0,a.lyricCar.connected);
  for(String[] k:new String[][]{{"lain"},{},{"google","lain"}}){host(LyricCar.AUTO,false,k);a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));for(int i=0;i<10;i++){shadowOf(50);Thread.sleep(10);}assertEquals("the package name with another key",0,a.lyricCar.connected);}
  host(LyricCar.AUTO,false,"google");a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));until(()->a.lyricCar.connected==2);state[0]=0;a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));until(()->a.lyricCar.connected==0);state[0]=2;
  if(android.os.Build.VERSION.SDK_INT>=28){ // Android Auto has a new key since Android 13; the old one is in its history
   state[0]=2;before=new String[]{"google","baharu"};host(LyricCar.AUTO,false,"baharu");before=null;
   a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));until(()->a.lyricCar.connected==2);state[0]=0;a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));until(()->a.lyricCar.connected==0);state[0]=2;
  }
  host("com.android.car",true,"lain");a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));until(()->a.lyricCar.connected==2);
  a.onDestroy();state[0]=2;RuntimeEnvironment.getApplication().sendBroadcast(new android.content.Intent(LyricCar.UPDATED));shadowOf(500);assertEquals("nobody listens any more",0,a.lyricCar.connected);
  }finally{LyricCar.KEYS[0]=google;}
 }
 private static final class Host extends android.content.ContentProvider{
  volatile int state,asked,slow;volatile java.util.concurrent.CountDownLatch hang;
  public boolean onCreate(){return true;}public String getType(android.net.Uri u){return null;}public android.net.Uri insert(android.net.Uri u,android.content.ContentValues v){return null;}
  public int delete(android.net.Uri u,String w,String[] x){return 0;}public int update(android.net.Uri u,android.content.ContentValues v,String w,String[] x){return 0;}
  public android.database.Cursor query(android.net.Uri u,String[] p,String w,String[] x,String o){asked++;int state=this.state;java.util.concurrent.CountDownLatch x0=hang;if(x0!=null)try{x0.await(60,java.util.concurrent.TimeUnit.SECONDS);}catch(InterruptedException e){}if(slow>0)try{Thread.sleep(slow);}catch(InterruptedException e){}if(state==-1)return null;
   if(state==-2)return new android.database.MatrixCursor(new String[]{LyricCar.STATE});if(state==-3){android.database.MatrixCursor c=new android.database.MatrixCursor(new String[]{"other"});c.addRow(new Object[]{0});return c;}
   if(state==-4){android.database.MatrixCursor c=new android.database.MatrixCursor(new String[]{LyricCar.STATE});c.addRow(new Object[]{null});return c;}android.database.MatrixCursor c=new android.database.MatrixCursor(new String[]{LyricCar.STATE});c.addRow(new Object[]{state});return c;}
 }
 private static void pass(long ms)throws Exception{for(long i=0;i<ms;i+=250){shadowOf(250);Thread.sleep(4);}}
 /** What the owner saw in the Civic: lyrics on the phone, and in the car no line and no button, although it was connected. One late or missing answer must not cost the whole drive. */
 @Test @Config(sdk={21,28,35}) public void oneBadAnswerDoesNotCostTheDrive()throws Exception{
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");Host w=new Host();org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,w);
  prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).commit();
  try{
   for(int first:new int[]{0,-1}){ // it answers no, or nothing at all, and never says that this changed
    w.state=first;Audio a=radio("ERA",ERA);a.metadata();pass(3500);assertEquals(0,a.lyricCar.connected);w.state=2;pass(5000);assertEquals("asked again by itself, first "+first,2,a.lyricCar.connected);assertNotNull(a.lyricCar.follow);
    w.state=-1;a.lyricCar.nudge();pass(20000);assertEquals("no answer is not a no",2,a.lyricCar.connected);pass(20000);assertEquals("but it does not stay for ever",0,a.lyricCar.connected);
    int n=w.asked;pass(60000);assertEquals("then it is quiet",n,w.asked);w.state=2;
    if(first==0)a.onGetRoot(LyricCar.AUTO,10000,null);else name(a,"Ana","Lagu "+first);pass(1000);assertEquals("the list or the next song asks anew",2,a.lyricCar.connected);
    w.state=0;a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));pass(2500);assertEquals(0,a.lyricCar.connected);
    n=w.asked;a.onDestroy();pass(40000);assertEquals("nobody asks any more",n,w.asked);
   }
  }finally{LyricCar.KEYS[0]=google;}
 }
 /** Android Auto stays, its provider goes. */
 private static void away()throws Exception{host(LyricCar.AUTO,false,"google");android.content.pm.PackageInfo k=org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).getInternalMutablePackageInfo(LyricCar.AUTO);
  org.robolectric.shadows.ShadowPackageManager m=org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager());k.providers=null;m.removePackage(LyricCar.AUTO);m.installPackage(k);assertNull(RuntimeEnvironment.getApplication().getPackageManager().resolveContentProvider(LyricCar.HOST,0));}
 /** Dot's cases: a slow host while the list is read and titles come every moment, and answers with nothing in them. The answers count, and the host is not asked without end. */
 @Test @Config(sdk={21,28,35}) public void manyRequestsLeaveTheAnswerAlone()throws Exception{
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");Host w=new Host();org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,w);
  prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).commit();
  try{
   w.state=0;Audio a=radio("ERA",ERA);a.metadata();pass(1000);w.state=2;w.slow=100;int n=w.asked;boolean seen=false;
   for(int i=0;i<60;i++){a.onGetRoot(LyricCar.AUTO,10000,null);if(i%5==0)name(a,"Ana","Lagu Laju "+i);shadowOf(800);Thread.sleep(30);seen|=a.lyricCar.connected==2;} // an answer takes three requests
   assertTrue("an answer got through between requests",seen);assertTrue("once a second at most: "+(w.asked-n),w.asked-n<=50);w.slow=0;pass(40000);
   for(int bad:new int[]{-1,-2,-3,-4}){
    w.state=2;a.lyricCar.nudge();pass(2000);assertEquals(2,a.lyricCar.connected);w.state=bad;a.lyricCar.nudge();pass(20000);assertEquals("nothing in it, "+bad,2,a.lyricCar.connected);
    assertTrue(a.lyricCar.word(),a.lyricCar.word().contains(bad==-1?"no answer":bad==-3?"no column":"empty"));pass(20000);assertEquals("for good "+bad,0,a.lyricCar.connected);
   }
   w.state=2;pass(2000);w.slow=600;n=w.asked;a.lyricCar.nudge();shadowOf(1);for(int i=0;i<80&&w.asked==n;i++)Thread.sleep(5);for(int i=0;i<3;i++){a.lyricCar.nudge();shadowOf(1200);}w.slow=0;Thread.sleep(900);assertEquals("one question waits, no others behind it",n+1,w.asked);
   w.state=0;a.lyricCar.nudge();pass(40000);n=w.asked;name(a,"Ana","Lagu Biasa");pass(40000);assertEquals("a song without a car: one question",n+1,w.asked);a.onDestroy();
  }finally{LyricCar.KEYS[0]=google;}
 }
 /** Dot's case: the host never answers. It is given up and asked again, twice at most; what it says in the end is about a time that is over. */
 @Test @Config(sdk={21,28,35}) public void aHostThatHangsIsGivenUp()throws Exception{
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");Host w=new Host();org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,w);
  prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).commit();
  try{
   w.state=2;Audio a=radio("ERA",ERA);a.metadata();pass(40000);assertEquals(2,a.lyricCar.connected);int n=w.asked;
   java.util.concurrent.CountDownLatch gate=w.hang=new java.util.concurrent.CountDownLatch(1);name(a,"Ana","Lagu Tersangkut"); // one question, for the song
   pass(20000);assertEquals("not yet",2,a.lyricCar.connected);assertTrue(a.lyricCar.word(),a.lyricCar.word().matches(".*(slow|stuck).*"));pass(25000);assertEquals("nobody knows any more",0,a.lyricCar.connected);
   for(int i=0;i<20;i++){a.lyricCar.nudge();pass(3000);}assertEquals("two may hang",n+2,w.asked);
   pass(40000);w.state=0;w.hang=null;gate.countDown();for(int i=0;i<200;i++){Thread.sleep(3);shadowOf(250);assertEquals("they say 2, of then",0,a.lyricCar.connected);}
   assertEquals("the host is back and asked once",n+3,w.asked);w.state=2;a.lyricCar.nudge();pass(2000);assertEquals(2,a.lyricCar.connected);
   // One hangs and the host is well at once: the next answer counts.
   pass(40000);gate=w.hang=new java.util.concurrent.CountDownLatch(1);n=w.asked;name(a,"Ana","Lagu Pulih");shadowOf(1);for(int i=0;i<200&&w.asked==n;i++)Thread.sleep(5);w.hang=null;w.state=0;pass(12000);assertEquals("the car went while one hung",0,a.lyricCar.connected);gate.countDown();
   for(int i=0;i<60;i++){Thread.sleep(3);shadowOf(250);assertEquals(0,a.lyricCar.connected);}a.onDestroy();
  }finally{LyricCar.KEYS[0]=google;}
 }
 private static void asked(Host w,int n)throws Exception{for(int i=0;i<300&&w.asked<n;i++)Thread.sleep(5);assertEquals(n,w.asked);}
 /** Dot's cases: an answer from before the word of a change turns nothing on, a host that comes back says that the car is gone, and those that hang are two in all, whatever becomes of the service. */
 @Test @Config(sdk={28,35},shadows=By.class) public void whatWasTrueBeforeIsOver()throws Exception{
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");Host w=new Host();org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,w);
  prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).putInt("pauseMinutes",5).commit();By.who=null;android.content.Intent word=new android.content.Intent(LyricCar.UPDATED);
  try{
   for(int before:new int[]{2,0}){
    int after=2-before;w.state=after;Audio a=radio("ERA",ERA);a.metadata();pass(40000);assertEquals(after,a.lyricCar.connected);
    int n=w.asked;w.state=before;java.util.concurrent.CountDownLatch gate=w.hang=new java.util.concurrent.CountDownLatch(1);name(a,"Ana","Lagu Sebelum "+before);shadowOf(1);asked(w,n+1); // it has seen how things were
    w.hang=null;w.state=after;a.sendBroadcast(word);shadowOf(1);gate.countDown();for(int i=0;i<60;i++){Thread.sleep(4);shadowOf(100);assertEquals("said "+before+" of then",after,a.lyricCar.connected);}assertTrue(w.asked>n+1);
    // Word after word without end does not keep every answer out.
    w.state=before;w.slow=20;boolean seen=false;for(int i=0;i<120&&!seen;i++){a.sendBroadcast(word);shadowOf(200);Thread.sleep(6);seen=a.lyricCar.connected==before;}assertTrue("in the end one counts",seen);w.slow=0;a.onDestroy();Thread.sleep(60);
   }
   // 2, then nothing for long, then 0: the car is gone, and what was pressed in it is over.
   for(boolean prayer:new boolean[]{false,true}){
    w.state=2;Audio a=radio("ERA",ERA);a.metadata();a.desired=true;pass(40000);By.who=LyricCar.AUTO;By.back.onSkipToNext();shadowOf(1);By.who=null;w.state=-1;pass(45000);assertEquals("pressed",2,a.lyricCar.connected);assertTrue(a.lyricCar.word(),a.lyricCar.word().startsWith("car 2 says 2 pressed no answer"));
    if(prayer)a.tools.prayer.rest(5,"Asar");w.state=0;a.lyricCar.nudge();pass(2000);assertEquals(0,a.lyricCar.connected);
    if(prayer){for(int i=0;i<70&&!a.desired;i++){shadowOf(5000);Thread.sleep(2);}assertTrue(a.desired);pass(500);assertEquals("not after the prayer either",0,a.lyricCar.connected);}a.onDestroy();
   }
   // The service comes and goes while the host hangs.
   int n=w.asked;w.state=2;java.util.concurrent.CountDownLatch gate=w.hang=new java.util.concurrent.CountDownLatch(1);
   for(int i=0;i<4;i++){Audio a=radio("ERA",ERA);a.metadata();pass(15000);a.onDestroy();}assertEquals("two in the whole process",n+2,w.asked);
   Audio a=radio("ERA",ERA);a.metadata();pass(60000);assertEquals(0,a.lyricCar.connected);assertTrue(a.lyricCar.word().contains("stuck"));w.hang=null;gate.countDown();for(int i=0;i<40;i++){Thread.sleep(4);shadowOf(250);}
   assertEquals("the host is back, for the service that lives now",2,a.lyricCar.connected);a.onDestroy();
  }finally{By.who=null;LyricCar.KEYS[0]=google;prefs().edit().remove("pauseMinutes").commit();}
 }
 /** Dot's case: the radio rests for a prayer and goes on by itself. What a press said holds, unless Android Auto had something to say meanwhile, the listener stopped or the press is old. */
 @Test @Config(sdk={28,35},shadows=By.class) public void aPrayerDoesNotEndThePress()throws Exception{
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");Host w=new Host();org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,w);
  prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).putInt("pauseMinutes",5).commit();By.who=null;
  try{for(String how:new String[]{"rest","broadcast","told","listener","old","none"}){
   w.state=0;Audio a=radio("ERA",ERA);a.metadata();a.desired=true;pass(500);if(!how.equals("none")){By.who=LyricCar.AUTO;By.back.onSkipToNext();shadowOf(1);By.who=null;assertEquals(2,a.lyricCar.connected);}
   if(how.equals("told")){w.state=2;pass(2000);}if(how.equals("old"))shadowOf(LyricCar.PRESS-60000);
   a.tools.prayer.rest(5,"Asar");assertFalse(a.desired);if(!how.equals("told"))assertEquals(0,a.lyricCar.connected);pass(2000);w.state=0;
   if(how.equals("broadcast"))a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));if(how.equals("told"))a.lyricCar.nudge();if(how.equals("listener")){a.resume();a.pause();a.resume();}
   for(int i=0;i<70&&(i<65||!a.desired);i++){shadowOf(5000);Thread.sleep(2);}assertTrue(how+": the radio is back",a.desired);pass(500);assertEquals(how,how.equals("rest")?2:0,a.lyricCar.connected);a.onDestroy();
  }}finally{By.who=null;LyricCar.KEYS[0]=google;prefs().edit().remove("pauseMinutes").commit();}
 }
 @org.robolectric.annotation.Implements(android.media.session.MediaSession.class) public static class By extends org.robolectric.shadows.ShadowMediaSession {
  static String who;static android.media.session.MediaSession.Callback back;
  @org.robolectric.annotation.Implementation protected void setCallback(android.media.session.MediaSession.Callback c){back=c;}
  @org.robolectric.annotation.Implementation(minSdk=28) protected android.media.session.MediaSessionManager.RemoteUserInfo getCurrentControllerInfo(){if(who==null)throw new IllegalStateException();return new android.media.session.MediaSessionManager.RemoteUserInfo(who,1,1);}
 }
 /** Whoever presses a button on the car's screen is in a car, even when Android Auto says there is none. Nobody else counts, and neither does another app with its name. */
 @Test @Config(sdk={28,35},shadows=By.class) public void aButtonOnTheCarsScreenIsACar()throws Exception{
  final String google=LyricCar.KEYS[0];LyricCar.KEYS[0]=sha("google");host(LyricCar.AUTO,false,"google");Host w=new Host();org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LyricCar.HOST,w);
  prefs().edit().putBoolean("lyrics",true).putBoolean(LyricCar.CHOICE,true).commit();By.who=null;
  try{
   Audio a=radio("ERA",ERA);a.metadata();pass(1000);
   for(String x:new String[]{null,"com.android.systemui","com.google.android.googlequicksearchbox"}){By.who=x;By.back.onSkipToNext();pass(500);assertEquals(""+x,0,a.lyricCar.connected);}
   By.who=LyricCar.AUTO;By.back.onSkipToNext();shadowOf(1);assertEquals(2,a.lyricCar.connected);assertTrue(a.lyricCar.offered());assertNotNull(a.lyricCar.follow);pass(40000);assertEquals("the answers do not take it away",2,a.lyricCar.connected);
   a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));pass(40000);assertEquals("anyone can send a broadcast",2,a.lyricCar.connected);
   // Every way in which the radio stops ends it, and playing on from the phone does not bring it back.
   for(int i=0;i<3;i++){
    By.who=LyricCar.AUTO;a.desired=true;By.back.onSkipToPrevious();shadowOf(1);assertEquals(""+i,2,a.lyricCar.connected);
    if(i==0)a.pause();else if(i==1)a.onPlayWhenReadyChanged(false,androidx.media3.common.Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY);else{a.desired=false;a.changed();}
    assertEquals("stopped "+i,0,a.lyricCar.connected);By.who=null;a.desired=true;a.changed();pass(500);assertEquals("on again "+i,0,a.lyricCar.connected);
   }
   // Nothing plays, or there is no such station: no press.
   By.who=LyricCar.AUTO;a.desired=false;By.back.onSkipToNext();pass(500);assertEquals(0,a.lyricCar.connected);a.desired=true;By.back.onPlayFromMediaId("radio/tiada",null);pass(500);assertEquals(0,a.lyricCar.connected);
   // The word of the host that the car it told of is gone ends it too, and so do two hours without a press.
   By.back.onSkipToNext();w.state=2;pass(2000);w.state=0;a.sendBroadcast(new android.content.Intent(LyricCar.UPDATED));pass(2000);assertEquals(0,a.lyricCar.connected);
   By.back.onSkipToNext();pass(1000);assertEquals(2,a.lyricCar.connected);shadowOf(LyricCar.PRESS);assertEquals(0,a.lyricCar.connected);
   // Its provider may be away: the app itself is still known by its key.
   away();By.back.onSkipToNext();pass(500);assertEquals("no provider",2,a.lyricCar.connected);pass(40000);assertEquals(2,a.lyricCar.connected);a.pause();a.desired=true;
   host(LyricCar.AUTO,false,"lain");By.back.onSkipToNext();pass(500);assertEquals("another app with its name",0,a.lyricCar.connected);
   host("com.android.car",true,"lain");By.back.onSkipToNext();pass(500);assertEquals("a provider of the system is not that app",0,a.lyricCar.connected);a.onDestroy();
  }finally{By.who=null;LyricCar.KEYS[0]=google;}
 }
 /** The line being sung, on the beat of the lyrics; between songs the artist is back. */
 @Test @Config(sdk={21,35}) public void theLineTakesTheArtistsPlace()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,0);name(a,"Ana","Lagu Satu");assertEquals("Ana  •  Lagu Satu",artist(a));
   LyricTitles.Timing g=LyricTitles.timing(ERA);long begin=1_000_000_000_000L-(g.early+g.late)*500L;until(()->!c.line.isEmpty()&&!c.line.startsWith("Mencari"));
   for(int i=3;i<20;i+=4){a.lyricMode.ear.cursor=begin+(i*4000+200)*1000L;shadowOf(LyricCar.REST+600);String want="≈ satu "+i;assertEquals(want,c.line);
    android.media.MediaMetadata d=a.shown();assertEquals(want,artist(a));assertEquals("the song above its line","Ana  •  Lagu Satu",d.getString("android.media.metadata.TITLE"));assertEquals("ERA",d.getString("android.media.metadata.ALBUM"));assertEquals(a.described().getString("android.media.metadata.MEDIA_ID"),d.getString("android.media.metadata.MEDIA_ID"));}
   String first=c.line;a.lyricMode.ear.cursor+=4_000_000;shadowOf(600);String second=c.line;a.lyricMode.ear.cursor+=4_000_000;shadowOf(300);assertNotEquals(first,second);assertEquals("too soon for another",second,c.line);shadowOf(LyricCar.REST);assertNotEquals(second,c.line);
   prefs().edit().putBoolean(LyricCar.CHOICE,false).commit();assertEquals("the ordinary words are back at once","Ana  •  Lagu Satu",artist(a));assertEquals("ERA",a.shown().getString("android.media.metadata.TITLE"));assertNull(a.shown().getString("android.media.metadata.ALBUM"));a.onDestroy();
  }
 }
 /** What the owner saw in the car: a notice instead of the song when tuning in, and a line without the name of its song. */
 @Test @Config(sdk={21,35},shadows=Sent.class) public void theSongIsAlwaysNamed()throws Exception{
  try(Web w=only("Ana","Lagu Satu","satu","Ana","Lagu Dua","dua")){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;a.lyricMode.ear.cursor=1_000_000_000_000L;Sent.all.clear();name(a,"Ana","Lagu Satu");
   until(()->c.follow!=null&&c.follow.song!=null);for(int i=0;i<60;i++){shadowOf(300);Thread.sleep(10);}
   assertEquals("on already when tuning in, so its time is not known","Ana  •  Lagu Satu",artist(a));assertFalse(Sent.all.isEmpty());for(String x:Sent.all)assertTrue(x,x.startsWith("ERA|")&&x.endsWith("|null")&&!x.contains("irik"));
   Sent.all.clear();a.lyricMode.ear.cursor+=5_000_000;name(a,"Ana","Lagu Dua");until(()->c.line.contains("dua"));
   for(String x:Sent.all)assertTrue(x,x.equals("Ana  •  Lagu Dua|"+c.line+"|ERA")||x.equals("ERA|Ana  •  Lagu Dua|null")||x.equals("ERA|Ana  •  Lagu Satu|null"));
   name(a,"Ana","Tiada");until(()->!c.line.isEmpty());assertEquals(Lyrics.message(true,true,Lyrics.NONE),artist(a));assertEquals("Ana  •  Tiada",a.shown().getString("android.media.metadata.TITLE"));
   shadowOf(Lyrics.SAY+1500);assertEquals("said once, then as always","Ana  •  Tiada",artist(a));assertEquals("ERA",a.shown().getString("android.media.metadata.TITLE"));a.onDestroy();
  }
 }
 /** What Dot found: the player kept the artist of some song before, and the line of the right song stood below the wrong name. The name comes from where the line comes from. */
 @Test @Config(sdk={21,35},shadows=Sent.class) public void theNameAndTheLineAreOfOneSong()throws Exception{
  Object[][] all={{merged("Budi","Ana - M1"),icy("Ana - M1"),"Ana  •  M1"},{merged("Budi","Ana - M1"),id3("Budi","Ana - M1"),"Budi  •  Ana - M1"},{merged(null,"Ana - M1"),icy("Ana - M1"),"Ana  •  M1"},{merged("Budi","Tiada"),id3("Budi","Tiada"),"Budi  •  Tiada"}};
  for(Object[] x:all)try(Web w=only("Ana","M1","satu","Budi","Ana - M1","dua")){
   String want=(String)x[2];Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);Sent.all.clear();round(a,(androidx.media3.common.MediaMetadata)x[0],(androidx.media3.common.Metadata)x[1]);until(()->!c.line.isEmpty());
   for(int i=0;i<5;i++){a.lyricMode.ear.cursor+=4_000_000;shadowOf(LyricCar.REST+600);round(a,((androidx.media3.common.MediaMetadata)x[0]).buildUpon().setArtworkData(new byte[]{(byte)i},3).build(),i%2==0?null:(androidx.media3.common.Metadata)x[1]);a.metadata();}
   int seen=0;for(String y:Sent.all)if(y.endsWith("|ERA")){seen++;assertTrue(want+" sent "+y,y.startsWith(want+"|"));}assertTrue(want,seen>2);assertTrue(c.line,c.line.contains(want.endsWith("Tiada")?"Maaf":want.startsWith("Ana")?"satu":"dua"));
   prefs().edit().putBoolean(LyricCar.CHOICE,false).commit();assertEquals("",c.name);assertEquals("ERA",a.shown().getString("android.media.metadata.TITLE"));a.onDestroy();
  }
 }
 /** The phone says once what is on and what is sent. Without an Android Auto, on a TV or after a choice it says nothing, and nothing waits for it. */
 @Test @Config(sdk={28,35}) public void thePhoneTellsOnce()throws Exception{
  prefs().edit().putBoolean("ms",true).putBoolean("daily",false).putInt("ambientMinutes",0).commit();
  Main m=Robolectric.buildActivity(Main.class).setup().get();assertNull("no Android Auto here",told());m.finish();
  host(LyricCar.AUTO,true,"x");org.robolectric.android.controller.ActivityController<Main> k=Robolectric.buildActivity(Main.class).setup();android.app.AlertDialog d=told();assertNotNull(d);assertTrue(LyricCar.on(k.get()));
  String s=org.robolectric.Shadows.shadowOf(d).getMessage().toString();for(String x:new String[]{"lrclib.net","np.tritondigital.com","alamat IP","skrin kunci","penumpang","Tetapan"})assertTrue(x,s.contains(x));
  k.pause().resume();assertSame("one only",d,told());k.pause().stop().destroy();assertFalse(d.isShowing());assertFalse("not answered",prefs().getBoolean(LyricCar.TOLD,false));
  k=Robolectric.buildActivity(Main.class).setup();d=told();assertNotNull("asked again",d);d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(50);assertTrue(LyricCar.on(k.get()));assertFalse(prefs().contains(LyricCar.CHOICE));
  k.pause().resume();assertNull("once",told());k.pause().stop().destroy();
  prefs().edit().remove(LyricCar.TOLD).commit();k=Robolectric.buildActivity(Main.class).setup();told().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();shadowOf(50);assertFalse(LyricCar.on(k.get()));k.pause().stop().destroy();
  prefs().edit().remove(LyricCar.TOLD).commit();k=Robolectric.buildActivity(Main.class).setup();assertNull("chosen already",told());assertFalse("off stays off",LyricCar.on(k.get()));k.pause().stop().destroy();
  prefs().edit().putBoolean(LyricCar.CHOICE,true).commit();k=Robolectric.buildActivity(Main.class).setup();assertNull("who turned it on has read it in Settings",told());k.pause().stop().destroy();
 }
 private static android.app.AlertDialog told()throws Exception{shadowOf(50);java.lang.reflect.Field f=LyricCar.class.getDeclaredField("told");f.setAccessible(true);return (android.app.AlertDialog)f.get(null);}
 /** Before the first line and where nothing is sung, the name of the song does not jump. */
 @Test @Config(sdk={21,35}) public void whereNothingIsSungTheNameStays()throws Exception{
  Audio a=inCar(ERA);LyricCar c=a.lyricCar;name(a,"Ana","Lagu Satu");a.lyricMode.titles.current();
  java.lang.reflect.Field f=LyricCar.class.getDeclaredField("side");f.setAccessible(true);Lyrics.Screen side=(Lyrics.Screen)f.get(c);c.follow.song=a.lyricMode.titles.now;
  side.lyrics(LyricLines.parse(lrc(3)));assertEquals("no line named yet","",c.line);side.place(LyricSheet.EXACT);assertEquals("",c.line);
  side.line(-1);assertEquals("what is to come does not stand below",LyricCar.PAUSE,c.line);assertEquals("Ana  •  Lagu Satu",a.shown().getString("android.media.metadata.TITLE"));
  side.line(0);assertNotEquals("the first line does not wait",LyricCar.PAUSE,first(c));assertFalse(c.line.isEmpty());
  side.place(LyricSheet.FREE);assertEquals("",c.line);assertEquals("Ana  •  Lagu Satu",artist(a));org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(2*LyricCar.REST));side.place(LyricSheet.ABOUT);assertEquals("an old place is forgotten","",c.line);a.onDestroy();
 }
 /** Words in doubt and cues without words are a note, lines at one time are one, and only what is sung is there. */
 @Test @Config(sdk={21,35}) public void onlyWhatIsSungIsThere()throws Exception{
  Audio a=inCar(ERA);LyricCar c=a.lyricCar;name(a,"Ana","Lagu Satu");a.lyricMode.titles.current();c.follow.song=a.lyricMode.titles.now;
  java.lang.reflect.Field f=LyricCar.class.getDeclaredField("side");f.setAccessible(true);Lyrics.Screen side=(Lyrics.Screen)f.get(c);
  side.lyrics(LyricLines.parse("[00:01]a\n[00:02]b\n[00:03]\n[00:04]ragu\n[00:05]c\n[00:05]d\n[00:06]e\n[00:07]f").doubting(BitSet.valueOf(new long[]{1<<3})));side.place(LyricSheet.EXACT);
  String[] want={"♪","a","b","♪","♪","c d","e","f"};
  for(int i=0;i<want.length;i++){org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(LyricCar.REST+10));side.line(i-1);assertEquals("at "+(i-1),want[i],c.line);assertEquals(want[i],artist(a));}
  a.onDestroy();
 }
 /** What the owner saw: a long line was cut. All of it is shown, in parts when two rows are not enough, each in its share of the time. */
 @Test @Config(sdk={21,35}) public void aLongLineIsShownToItsEnd()throws Exception{
  String two="perkataan yang muat dalam dua baris di skrin kereta tanpa dipotong",long_="satu dua tiga empat lima enam tujuh lapan sembilan sepuluh sebelas dua belas tiga belas empat belas lima belas";
  assertEquals(Arrays.asList(two),LyricCar.parts(two));assertTrue(LyricCar.parts("").isEmpty());
  for(String s:new String[]{long_,long_+" "+long_+" "+long_,"a".repeat(200),"pendek "+"b".repeat(90)+" akhir"}){List<String> p=LyricCar.parts(s);assertTrue(p.size()>1);for(String x:p)assertTrue(x,!x.isEmpty()&&x.length()<=LyricCar.PART);assertEquals("nothing is lost",s.replace(" ",""),String.join("",p).replace(" ",""));}
  for(String x:LyricCar.parts(long_))assertTrue("no word is broken",(" "+long_+" ").contains(" "+x+" "));
  List<String> p=LyricCar.parts(long_);assertEquals(2,p.size());String lrc="[00:04]"+two+"\n[00:12]"+long_+"\n[00:20]akhir\n"+sheet(new String[]{"selepas itu","masih ada","beberapa baris","yang pendek","sebelum lagu","ini habis"},40,5);
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Baris Panjang","",lrc)+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,0);name(a,"Ana","Baris Panjang");until(()->c.line.equals(LyricCar.PAUSE));
   LyricTitles.Timing g=LyricTitles.timing(ERA);long begin=1_000_000_000_000L-(g.early+g.late)*500L;a.lyricMode.ear.cursor=begin+5_000_000;shadowOf(LyricCar.REST+600);assertEquals("≈ "+two,c.line);shadowOf(LyricCar.REST);
   a.lyricMode.ear.cursor=begin+12_200_000;shadowOf(600);assertEquals("≈ "+p.get(0),c.line);assertEquals(c.line,artist(a));shadowOf(2800);assertEquals("not half of its 8 s","≈ "+p.get(0),c.line);shadowOf(1200);assertEquals("≈ "+p.get(1),c.line);assertEquals(c.line,artist(a));
   shadowOf(3000);assertEquals("and stays","≈ "+p.get(1),c.line);a.lyricMode.ear.cursor=begin+20_200_000;shadowOf(600);assertEquals("≈ akhir",c.line);shadowOf(5000);assertEquals("the line before does not come back","≈ akhir",c.line);a.onDestroy();
  }
 }
 private static String first(LyricCar c){return c.line.split("\n")[0];}
 public static final class Playing extends Main{@Override boolean canIdle(){return Audio.live!=null&&Audio.live.item!=null;}}
 /** What the owner saw: a phone lying in the car never turned its screen off and grew hot. A TV has nobody to touch it and stays on. */
 /** The button says what is behind it, in both languages, and the whole name fits on the narrowest phone. */
 @Test @Config(sdk=35,qualifiers="w320dp-h569dp-hdpi") @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) public void theButtonNamesTheLyrics()throws Exception{
  for(boolean ms:new boolean[]{false,true}){
   prefs().edit().putBoolean("ms",ms).putBoolean("daily",false).commit();Main m=Robolectric.buildActivity(Main.class).setup().get();
   String name=ms?"Lirik & Ambien":"Lyrics & Ambient";
   java.util.ArrayList<android.view.View> found=new java.util.ArrayList<>();m.getWindow().getDecorView().findViewsWithText(found,name,android.view.View.FIND_VIEWS_WITH_TEXT);assertEquals(name,1,found.size());
   android.widget.TextView v=(android.widget.TextView)found.get(0);int room=v.getWidth()-v.getPaddingLeft()-v.getPaddingRight();float need=v.getPaint().measureText(name);System.out.println("ROOM "+name+" "+need+" of "+room);assertTrue(name+" "+need+" of "+room,need<=room);
   Audio a=Robolectric.buildService(Audio.class).create().get();station(a,"ERA",ERA);a.desired=true;v.performClick();assertNotNull(m.ambient);assertTrue(m.ambient.isShowing());m.ambient.dismiss();a.onDestroy();m.finish();Library.ms=false;
  }
 }
 @Test @Config(sdk={23,35}) public void aPhoneMayTurnItsScreenOff()throws Exception{
  int on=WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
  for(boolean tv:new boolean[]{false,true}){
   if(tv)RuntimeEnvironment.setQualifiers("+television");prefs().edit().putBoolean("daily",false).putInt("ambientMinutes",5).commit();
   Main m=Robolectric.buildActivity(Main.class).setup().get();assertEquals(tv,m.tv);Audio a=Robolectric.buildService(Audio.class).create().get();station(a,"ERA",ERA);a.desired=true;
   m.awake=false;Ambient.open(m);assertEquals("Ambient, tv "+tv,tv,(m.ambient.getWindow().getAttributes().flags&on)!=0);m.ambient.dismiss();
   a.onDestroy();m.finish();
   // The list of stations as well, while the radio plays and Auto Ambient waits.
   Main k=Robolectric.buildActivity(Playing.class).setup().get();Audio b=Robolectric.buildService(Audio.class).create().get();station(b,"ERA",ERA);b.desired=true;
   k.syncIdle(true);assertEquals("stations, tv "+tv,tv,(k.getWindow().getAttributes().flags&on)!=0);assertTrue("Auto Ambient still waits",k.idle.deadline>0);b.onDestroy();k.finish();
  }
 }
 /** What the owner saw: Dhuhr on the screen while Fajr was not over. The same minute by minute as the widget, for a day and the night after. */
 @Test public void fajrEndsAtSyuruk()throws Exception{
  String raw=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");Calendar k=Times.now();k.clear();k.set(2026,11,26,0,0,20);long from=k.getTimeInMillis();
  boolean was=Library.ms;Set<String> seen=new LinkedHashSet<>();
  try{for(boolean ms:new boolean[]{false,true}){Library.ms=ms;for(int i=0;i<1440;i++){long now=from+i*60000L;WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);String s=Ambient.coming(raw,"KDH04",now);
   assertEquals("minute "+i,(ms?WidgetPlan.bm:WidgetPlan.en)[p.next]+"  ·  "+PrayerMath.display(p.nextTime),s);assertEquals("only until the very minute",p.fajr,s.startsWith(ms?"Syuruk":"Sunrise"));if(p.fajr)seen.add(s.split("  ·  ")[0]);}}}finally{Library.ms=was;}
  assertEquals("[Sunrise, Syuruk]",seen.toString());assertNull(Ambient.coming("{}","KDH04",from));
  org.json.JSONObject gone=new org.json.JSONObject(raw);org.json.JSONArray rows=gone.getJSONArray("prayerTime"),rest=new org.json.JSONArray();for(int i=0;i<rows.length();i++)if(!rows.getJSONObject(i).getString("date").startsWith("26-"))rest.put(rows.get(i));assertEquals(rows.length()-1,rest.length());gone.put("prayerTime",rest);
  for(boolean ms:new boolean[]{false,true})try{Library.ms=ms;String e=Ambient.coming(gone.toString(),"KDH04",from+13*3600000L),day=ms?"esok":"tomorrow";assertTrue("without the row of today: "+e,e.endsWith("  ·  "+day)); // CAR-40
   assertFalse(Ambient.coming(gone.toString(),"KDH04",from+30*3600000L).contains(day));}finally{Library.ms=was;}
 }
 /** Every metadata that goes out, also those that are replaced a moment later. */
 @org.robolectric.annotation.Implements(android.media.session.MediaSession.class) public static class Sent extends org.robolectric.shadows.ShadowMediaSession {
  static final List<String> all=Collections.synchronizedList(new ArrayList<>());
  @org.robolectric.annotation.Implementation protected void setMetadata(android.media.MediaMetadata m){all.add(m==null?"null":m.getString("android.media.metadata.TITLE")+"|"+m.getString("android.media.metadata.ARTIST")+"|"+m.getString("android.media.metadata.ALBUM"));}
 }
 /** What Dot found: nothing of the song or station before may go out with the name of the next, not even for a moment. */
 @Test @Config(sdk={21,35},shadows=Sent.class) public void nothingOfTheSongBeforeIsLeft()throws Exception{
  try(Web w=songs()){
   for(String how:new String[]{"song","station","plain","reconnect","stop","talk"}){
    Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);name(a,"Ana","Lagu Satu");until(()->c.line.contains("satu"));
    for(int gap:new int[]{0,30,700}){ // since the last line went out
     a.lyricMode.ear.cursor+=4_000_000;shadowOf(LyricCar.REST+600);a.lyricMode.ear.cursor+=4_000_000;shadowOf(600+gap);assertTrue(how,c.line.contains("satu"));assertTrue("recorded",Sent.all.get(Sent.all.size()-1).contains("≈ satu"));Sent.all.clear();
     if(how.equals("song")){androidx.media3.common.MediaMetadata m=new androidx.media3.common.MediaMetadata.Builder().setArtist("Ana").setTitle("Lagu Dua").build();a.onMediaMetadataChanged(m);assertEquals("Ana  •  Lagu Dua",artist(a));a.lyricMode.titles.onMediaMetadataChanged(m);}
     else if(how.equals("station"))station(a,"HITZ",HITZ);else if(how.equals("plain"))station(a,"Lain",NONE);
     else if(how.equals("reconnect")){a.prepare();}else if(how.equals("stop"))a.end();
     else name(a,"","DJ bercakap");
     for(int i=0;i<200;i++){assertFalse(how+" "+gap+" after "+i*10+" ms: "+c.line,c.line.contains("satu"));if(a.item!=null)assertFalse(how,String.valueOf(artist(a)).contains("≈ satu"));shadowOf(10);}
     assertFalse(how,Sent.all.isEmpty());for(String x:Sent.all)assertFalse(how+" sent "+x,x.contains("≈ satu"));
     if(how.equals("plain")){assertNull(c.follow);assertFalse(c.offered());}
     if(how.equals("stop"))a.desired=true;
     station(a,"ERA",ERA);a.desired=true;a.changed();shadowOf(1);assertNotNull(how+" the choice stays",c.follow);singing(a,2+gap);name(a,"Ana","Lagu Satu");until(()->c.line.contains("satu"));
    }
    a.onDestroy();
   }
  }
 }
 /** Half a name says that something changed but not what: nothing of the song before may come back, until the station names it again. */
 @Test @Config(sdk={21,35},shadows=Sent.class) public void halfANameShowsNothing()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);
   for(String[] half:new String[][]{{"Budi",null},{"Ana",null},{null,null},{"Budi",""},{null,""},{null,"Lagu Satu"},{"","Lagu Satu"},{null,"Lagu Lain"},{"Budi","Lagu Satu"}}){
    String how=Arrays.toString(half);name(a,"Ana","Lagu Satu");until(()->c.line.contains("satu"));shadowOf(LyricCar.REST);Sent.all.clear();
    name(a,half[0],half[1]);assertEquals(how,"",c.line);
    for(int i=0;i<600;i++){if(i%40==0){a.lyricMode.ear.cursor+=400_000;name(a,half[0],half[1]);}shadowOf(10);assertFalse(how+" after "+i*10+" ms: "+c.line,c.line.contains("satu"));}
    assertFalse(Sent.all.isEmpty());for(String x:Sent.all)assertFalse(how+" sent "+x,x.contains("≈ satu"));
    a.lyricMode.ear.cursor+=1_000_000;name(a,"Ana","Lagu Dua");until(()->c.line.contains("dua"));for(String x:Sent.all)assertFalse(how+" sent "+x,x.contains("≈ satu"));
   }
   a.onDestroy();
  }
 }
 /** Another cover, or the same names written with other capitals, is no other song: the line stays. */
 @Test @Config(sdk={21,35}) public void theSameSongKeepsItsLine()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);name(a,"Ana","Lagu Satu");until(()->c.line.contains("satu"));String line=c.line;
   androidx.media3.common.MediaMetadata m=new androidx.media3.common.MediaMetadata.Builder().setArtist("Ana").setTitle("Lagu Satu").setArtworkData(new byte[]{1,2,3},3).build();a.onMediaMetadataChanged(m);a.lyricMode.titles.onMediaMetadataChanged(m);assertEquals(line,c.line);shadowOf(600);assertEquals(line,c.line);
   prefs().edit().putBoolean(LyricCar.CHOICE,false).commit();assertEquals("",c.line);prefs().edit().putBoolean(LyricCar.CHOICE,true).commit();until(()->c.line.contains("satu"));a.onDestroy();
  }
 }
 /** The answer for the song before comes when the next one is on already. */
 @Test @Config(sdk={21,35}) public void aLateAnswerIsForNobody()throws Exception{
  for(String how:new String[]{"song","station","off","car","stop"})try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Lagu "+how,"",lines("satu"))+"]").getBytes(StandardCharsets.UTF_8))){
   w.hold=new java.util.concurrent.CountDownLatch(1);Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,3);name(a,"Ana","Lagu "+how);for(int i=0;i<80&&!w.seen.get().contains("Lagu+"+how);i++){shadowOf(50);Thread.sleep(20);}assertTrue(w.seen.get(),w.seen.get().contains("Lagu+"+how));Thread.sleep(150);int n=w.asked.get(); // the title before it may or may not have got as far as asking
   if(how.equals("song"))name(a,"","Iklan");if(how.equals("station"))station(a,"Lain",NONE);if(how.equals("off"))prefs().edit().putBoolean(LyricCar.CHOICE,false).commit();if(how.equals("car"))c.connection(0);if(how.equals("stop"))a.end();
   w.hold.countDown();for(int i=0;i<60;i++){shadowOf(500);Thread.sleep(5);assertEquals(how,"",c.line);}assertEquals(how+": nothing is asked again",n,w.asked.get());
   if(how.equals("off")){assertNull(a.lyricMode.ear.out);assertEquals("Ana  •  Lagu "+how,artist(a));}a.onDestroy();
  }
 }
 /** What an engine that was let go still says is not heard. */
 @Test public void anOldEngineSpeaksToNobody()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;Lyrics old=c.follow;Lyrics.Screen side=old.screen;station(a,"HITZ",HITZ);shadowOf(1);assertNotSame(old,c.follow);
   singing(a,1);name(a,"Ana","Lagu Satu");until(()->c.line.contains("satu")); // the new one shows a line, so only who speaks makes the difference
   for(int i=0;i<3;i++){shadowOf(LyricCar.REST);side.lyrics(LyricLines.parse(lrc(3)));side.place(LyricSheet.EXACT);side.line(i);side.state("lama");assertTrue(c.line,c.line.startsWith("≈ satu"));shadowOf(LyricCar.REST);assertTrue(c.line,c.line.startsWith("≈ satu"));}
   a.onDestroy();side.lyrics(LyricLines.parse(lrc(3)));side.line(1);assertEquals("",c.line);
  }
 }
 private static androidx.media3.common.MediaMetadata merged(String artist,String title){return new androidx.media3.common.MediaMetadata.Builder().setArtist(artist).setTitle(title).build();}
 private static Web only(String... names)throws IOException{StringBuilder b=new StringBuilder("[");for(int i=0;i<names.length;i+=3)b.append(i==0?"":",").append(row(i+1,names[i],names[i+1],"",lines(names[i+2])));return new Web("200 OK\r\nContent-Type: application/json",b.append("]").toString().getBytes(StandardCharsets.UTF_8));}
 /** Names that look alike once the spaces and marks are gone are still two songs. Not one metadata may carry the line of the first with the name of the second. */
 @Test @Config(sdk={21,35},shadows=Sent.class) public void namesThatLookAlikeAreTwoSongs()throws Exception{
  String[][] all={{"Artist","Now Here","Artist","Nowhere"},{"Ana Is","Lagu","Anais","Lagu"},{"Artist","Lagu Kita","Artist","Lagu Kita (Live)"},{"Penyanyi","Lagu Kita (Live)","Penyanyi","Lagu Kita (Akustik)"},{"Artist","Re-Cover","Artist","Recover"},{"Artist","Lagu 1 1","Artist","Lagu 11"},{"A B","Sama","AB","Sama"}};
  for(String[] x:all)try(Web w=only(x[0],x[1],"satu",x[2],x[3],"dua")){
   String how=Arrays.toString(x);Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);name(a,x[0],x[1]);until(()->c.line.contains("satu"));shadowOf(LyricCar.REST);Sent.all.clear();
   name(a,x[2],x[3]);assertFalse(how,Sent.all.isEmpty());assertEquals(how,"",c.line);a.lyricMode.ear.cursor+=1_000_000;until(()->c.line.contains("dua"));for(String y:Sent.all)assertFalse(how+" sent "+y,y.contains("≈ satu"));
   a.onDestroy();
  }
 }
 /** The other way round: one song that the player and the plain stream write differently keeps its lyrics, and its place. In the order of ExoPlayer: merged first, raw after. */
 @Test @Config(sdk={21,35}) public void oneSongInTwoSpellingsIsOneSong()throws Exception{
  Object[][] all={{"Ana","Caf\u00e9",icy("Ana - Cafe\u0301")},{"Ana","Cafe\u0301",icy("Ana - Caf\u00e9")},{"UK'S","Lagu",icy("Ukays - Lagu")},{"Ukays","Lagu",icy("U.K.'s - Lagu")},{"Ana","Budi - Lagu Baru",icy("Budi - Lagu Baru")},{null,"Ana - Lagu Biasa",icy("Ana - Lagu Biasa")},{"ANA","LAGU, KITA!",icy("Ana - Lagu Kita")}};
  for(Object[] x:all)try(Web w=only("Ana","Café","satu","Ukays","Lagu","satu","Budi","Lagu Baru","satu","Ana","Lagu Biasa","satu","Ana","Lagu Kita","satu")){
   String how=x[0]+" / "+x[1];Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);
   androidx.media3.common.MediaMetadata m=merged((String)x[0],(String)x[1]);round(a,m,(androidx.media3.common.Metadata)x[2]);
   until(()->c.line.contains("satu"));LyricTitles.Title one=a.lyricMode.titles.now;String line=c.line;
   for(int i=0;i<5;i++){ // both again, as when a cover comes or the stream repeats itself
    round(a,m,i%2==0?null:(androidx.media3.common.Metadata)x[2]);assertSame(how,one,a.lyricMode.titles.now);assertEquals(how,line,c.line);shadowOf(700);assertEquals(how,line,c.line);
   }
   a.onDestroy();
  }
 }
 /** As ExoPlayer does it: merged names first if they changed, then what came in the stream, then the end of the round. raw is null when only the names changed. */
 private static void round(Audio a,androidx.media3.common.MediaMetadata m,androidx.media3.common.Metadata raw){
  androidx.media3.common.util.ListenerSet<Player.Listener> all=new androidx.media3.common.util.ListenerSet<>(android.os.Looper.getMainLooper(),androidx.media3.common.util.Clock.DEFAULT,(l,flags)->l.onEvents(a.p,new Player.Events(flags)));
  all.add(a);all.add(a.lyricMode.titles);
  if(m!=null)all.queueEvent(Player.EVENT_MEDIA_METADATA_CHANGED,l->l.onMediaMetadataChanged(m));if(raw!=null)all.queueEvent(Player.EVENT_METADATA,l->l.onMetadata(raw));all.flushEvents();
 }
 private static androidx.media3.common.Metadata id3(String artist,String title){
  List<androidx.media3.common.Metadata.Entry> l=new ArrayList<>();if(title!=null)l.add(new TextInformationFrame("TIT2",null,com.google.common.collect.ImmutableList.of(title)));if(artist!=null)l.add(new TextInformationFrame("TPE1",null,com.google.common.collect.ImmutableList.of(artist)));return new androidx.media3.common.Metadata(l);
 }
 /** What Dot found: the title of the new song is, letter by letter, what the plain stream called the song before. In every order and with nothing in the stream after it. */
 @Test @Config(sdk={21,35},shadows=Sent.class) public void whatTheStreamSaidBeforeProvesNothing()throws Exception{
  for(int way=0;way<5;way++)try(Web w=only("Ana","Song","satu","Budi","Ana - Song","dua","Budi","Lagu Lain","tiga")){
   String how="way "+way;Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,1);
   round(a,merged(null,"Ana - Song"),icy("Ana - Song"));until(()->c.line.contains("satu"));shadowOf(LyricCar.REST);LyricTitles.Title one=a.lyricMode.titles.now;Sent.all.clear();
   String word="dua";
   if(way==0)round(a,merged("Budi","Ana - Song"),id3("Budi","Ana - Song"));
   else if(way==1)round(a,merged("Budi","Ana - Song"),null);                               // nothing in the stream after it
   else if(way==2){a.onMediaMetadataChanged(merged("Budi","Ana - Song"));assertEquals(how,"",c.line);assertFalse(a.lyricMode.titles.whole);shadowOf(5000);assertEquals("held for as long as it is not known","",c.line);round(a,merged("Budi","Ana - Song"),id3("Budi","Ana - Song"));}
   else if(way==3){round(a,merged("Budi","Ana - Song"),null);round(a,merged("Ana","Budi - Lagu Lain"),icy("Budi - Lagu Lain"));word="tiga";} // and back to the plain stream, with an artist left over
   else{round(a,merged("Budi","Ana - Song"),id3("Budi","Ana - Song"));for(int i=0;i<4;i++)round(a,new androidx.media3.common.MediaMetadata.Builder().setArtist("Budi").setTitle("Ana - Song").setArtworkData(new byte[]{(byte)i},3).build(),null);}
   for(String x:Sent.all)assertFalse(how+" sent "+x,x.contains("≈ satu"));a.lyricMode.ear.cursor+=1_000_000;final String want=word;until(()->c.line.contains(want));assertNotSame(one,a.lyricMode.titles.now);
   assertEquals(how,"Budi",a.lyricMode.titles.now.artist);assertEquals(how,way==3?"Lagu Lain":"Ana - Song",a.lyricMode.titles.now.title);for(String x:Sent.all)assertFalse(how+" sent "+x,x.contains("≈ satu"));
   a.onDestroy();
  }
 }
 /** What one pair of names turned out to be says nothing of another pair. */
 @Test public void eachPairOfNamesIsJudgedAnew(){
  LyricTitles t=new LyricTitles(()->1000);t.onMediaMetadataChanged(merged("Ana","Budi - Lagu"));assertFalse(t.whole);t.onMetadata(icy("Budi - Lagu"));assertTrue(t.whole);assertEquals("Budi",t.now.artist);assertEquals("Lagu",t.now.title);
  for(String[] x:new String[][]{{"Cici","Budi - Lagu"},{"Cici","Dedi - Lain"},{"Ana","Budi - Lagu"}}){t.onMediaMetadataChanged(merged(x[0],x[1]));assertFalse("known only at the end of the round",t.whole);t.settle();assertTrue(t.whole);assertEquals(x[0],t.now.artist);assertEquals(x[1],t.now.title);t.settle();assertEquals(x[0],t.now.artist);}
  t.onMediaMetadataChanged(merged("Ana","Budi - Lagu"));t.clear();assertNull(t.now);t.settle();assertNull("nothing is left of it",t.now);
 }
 /** Ambient reads the same titles: the lyrics of the song before go, and those of the next come without opening it again. */
 @Test @Config(sdk={21,35}) public void ambientFollowsTheSameTitles()throws Exception{
  try(Web w=only("Ana","Song","satu","Budi","Ana - Song","dua","Budi","New Song","tiga")){
   prefs().edit().putBoolean("lyrics",true).commit();Audio a=radio("ERA",ERA);LyricLines[] up={null};Lyrics f=new Lyrics(a,new Lyrics.Screen(){public void lyrics(LyricLines l){up[0]=l;}public void line(int i){}public void state(String s){}});
   a.lyricMode.ear.cursor=1_000_000_000_000L;f.open();
   round(a,merged(null,"Ana - Song"),icy("Ana - Song"));until(()->up[0]!=null&&up[0].text(0).contains("satu"));
   round(a,merged("Budi","Ana - Song"),id3("Budi","Ana - Song"));shadowOf(600);assertTrue(up[0]==null||!up[0].text(0).contains("satu"));until(()->up[0]!=null&&up[0].text(0).contains("dua"));
   round(a,merged("Ana","Budi - New Song"),icy("Budi - New Song"));shadowOf(600);assertTrue(up[0]==null||!up[0].text(0).contains("dua"));until(()->up[0]!=null&&up[0].text(0).contains("tiga"));
   round(a,merged(null,"Ana - Song"),icy("Ana - Song"));until(()->up[0]!=null&&up[0].text(0).contains("satu"));f.close();a.onDestroy();
  }
 }
 /** The plain stream alone says that the song is over, before the player's merged names do. */
 @Test public void thePlainStreamAloneTakesTheLineAway()throws Exception{
  try(Web w=songs()){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;for(String next:new String[]{"","Iklan","Budi - Lain"}){
    singing(a,1);name(a,"Ana","Lagu Satu");until(()->c.line.contains("satu"));a.lyricMode.titles.onMetadata(icy(next));assertEquals(next,"",c.line);for(int i=0;i<200;i++){shadowOf(10);assertFalse(c.line,c.line.contains("satu"));}
   }
   a.onDestroy();
  }
 }
 /** A pause in the singing takes the line away at once; only a new line waits its turn. And there is never a second engine. */
 @Test public void onlyANewLineWaits()throws Exception{
  Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,0);name(a,"Ana","Lagu Tunggu");shadowOf(600);Lyrics.Screen s=c.follow.screen;s.lyrics(LyricLines.parse(lrc(3)));s.place(LyricSheet.EXACT);shadowOf(LyricCar.REST);s.line(0);shadowOf(LyricCar.REST);String one=c.line;assertFalse(one.isEmpty());
  s.line(1);shadowOf(1);String two=c.line;assertNotEquals(one,two);s.line(2);shadowOf(1);assertEquals("not yet its turn",two,c.line);s.line(-1);assertEquals("at once",LyricCar.PAUSE,first(c));assertEquals("Ana  •  Lagu Tunggu",a.shown().getString("android.media.metadata.TITLE"));
  s.line(3);assertEquals("and a line after it still waits",LyricCar.PAUSE,first(c));s.line(-1);shadowOf(LyricCar.REST);assertEquals("nothing put off comes after",LyricCar.PAUSE,first(c));
  Lyrics first=c.follow;LyricEar.Out ear=a.lyricMode.ear.out;Lyrics.Screen more=blind();assertSame("never a second engine",first,a.lyricMode.take(a,more));assertSame(ear,a.lyricMode.ear.out);a.lyricMode.drop(first,more);assertSame("the car still looks",ear,a.lyricMode.ear.out);c.drop();assertNull(a.lyricMode.ear.out);a.onDestroy();
 }
 /** Stopped and started again within a tenth of a second. */
 @Test @Config(sdk={21,35}) public void stoppedAndStartedAgain()throws Exception{
  Audio a=inCar(ERA);for(int i=0;i<20;i++){Lyrics old=a.lyricCar.follow;Library.Item x=a.item;a.end();assertNull(a.lyricCar.follow);assertNull(a.lyricMode.ear.out);assertEquals("",a.lyricCar.line);shadowOf(100);a.item=x;a.desired=true;a.metadata();a.changed();shadowOf(1);assertNotNull(a.lyricCar.follow);assertNotSame(old,a.lyricCar.follow);assertTrue(LyricCar.on(a));}
  a.onDestroy();
 }
 private static int engines(){int n=0;for(Thread t:Thread.getAllStackTraces().keySet())if(t.getName().equals("lyrics")&&t.isAlive())n++;return n;}
 /** Ambient on the phone and the car show the same at the same time, from one engine, however often either comes and goes. */
 @Test @Config(sdk={23,35}) public void ambientAndTheCarShareOne()throws Exception{
  for(int i=0;i<100&&engines()>0;i++)Thread.sleep(20);final int before=engines();
  Audio a=inCar(ERA);prefs().edit().putBoolean("daily",false).putInt("ambientMinutes",0).commit();a.lyricCar.connection(0);
  Main m=Robolectric.buildActivity(Main.class).setup().get();Ambient.open(m);Ambient v=m.ambient;shadowOf(600);LyricEar.Out phone=a.lyricMode.ear.out;assertNotNull(phone);assertSame(v.lyricMode,a.lyricMode.page);assertNull(a.lyricCar.follow);
  for(int i=0;i<25;i++){
   a.lyricCar.connection(2);shadowOf(30);assertSame("nothing starts anew",phone,a.lyricMode.ear.out);assertNotNull(v.lyricMode.follow);assertSame(v.lyricMode.follow,a.lyricCar.follow);assertEquals(before+1,engines());
   if(i%2==0)a.lyricCar.connection(0);else{prefs().edit().putBoolean(LyricCar.CHOICE,false).commit();a.lyricCar.connection(0);prefs().edit().putBoolean(LyricCar.CHOICE,true).commit();}
   shadowOf(30);assertSame(phone,a.lyricMode.ear.out);assertNotNull(v.lyricMode.follow);assertNull(a.lyricCar.follow);
  }
  v.dismiss();shadowOf(600);assertNull(a.lyricMode.page);assertNull("nobody looks",a.lyricMode.ear.out);until(()->engines()<=before);
  a.lyricCar.connection(2);shadowOf(30);Lyrics car=a.lyricCar.follow;assertNotNull(car);Ambient.open(m);shadowOf(600);assertSame("Ambient opened in the car has them too",car,m.ambient.lyricMode.follow);
  m.ambient.dismiss();shadowOf(600);assertSame("and closing it leaves the car alone",car,a.lyricCar.follow);assertNotNull(a.lyricMode.ear.out);a.onDestroy();m.finish();until(()->engines()<=before);
 }
 /** What the owner saw in the Civic: tuned in halfway, Ambient has the whole text and the car no line. The line tapped on the phone is then the car's too. */
 @Test @Config(sdk={28,35}) public void aTapOnThePhoneIsRightInTheCar()throws Exception{
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Phoenix","1901","",lines("satu"))+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);prefs().edit().putBoolean("daily",false).putInt("ambientMinutes",0).commit();a.lyricMode.ear.cursor=1_000_000_000_000L;name(a,"Phoenix","1901");
   Main m=Robolectric.buildActivity(Main.class).setup().get();until(()->a.lyricCar.follow!=null&&w.asked.get()==1);shadowOf(1000);Ambient.open(m);until(()->m.ambient.lyricMode.lyrics.lines!=null);
   assertEquals("one question for both",1,w.asked.get());assertEquals("",a.lyricCar.line);
   LyricLines l=m.ambient.lyricMode.lyrics.lines;m.ambient.lyricMode.follow.pick(l,7);until(()->!a.lyricCar.line.isEmpty());
   assertEquals("satu 7",a.lyricCar.line);assertEquals("Phoenix  •  1901",a.shown().getString("android.media.metadata.TITLE"));
   m.ambient.dismiss();shadowOf(600);assertEquals("and it stays there without Ambient","satu 7",first(a.lyricCar));
   // Ambient opened again is told at once what is known.
   Ambient.open(m);shadowOf(30);assertSame(l,m.ambient.lyricMode.lyrics.lines);m.ambient.dismiss();a.onDestroy();m.finish();
  }
 }
 /** Real answers: a word written in another way, a line broken elsewhere, or one live recording took away more than half of the songs that LRCLIB has. */
 @Test public void oneStrangeRowDoesNotTakeTheSongAway()throws Exception{
  String[] w=new String[20];for(int i=0;i<20;i++)w[i]="baris nombor "+(char)('a'+i)+" lagu ini";
  String good=sheet(w,0,5);String[] odd=w.clone();for(int i=0;i<8;i++)odd[i*2]="baris no "+(char)('a'+i*2)+" lagu ini";
  for(int[] n:new int[][]{{1,1,0},{2,1,0},{3,2,0},{14,2,0},{2,14,0}}){ // good, odd, usable
   List<String> r=new ArrayList<>();for(int i=0;i<n[0]+n[1];i++)r.add(row(i+1,"Ana","Lagu","",i<n[0]?good:sheet(odd,0,5)));
   for(int seed=0;seed<5;seed++){Collections.shuffle(r,new Random(seed));List<LyricLines> l=LyricSource.read("["+String.join(",",r)+"]","Ana","Lagu");assertFalse(Arrays.toString(n),l.isEmpty());Set<String> one=new HashSet<>();for(int i=0;i<20;i++)if(!l.get(0).shown(i).isEmpty()&&!w[i].equals(odd[i]))one.add(l.get(0).shown(i).equals(w[i])?"good":"odd");assertEquals("never a mixture",1,one.size());if(n[0]>n[1]||n[1]>n[0]&&n[2]>0)assertEquals(n[0]>n[1]?"good":"odd",one.iterator().next());}
  }
  // Two more who write each another line their own way: the text that the others bear out, but for nothing.
  String[] p=w.clone(),q=w.clone(),z=w.clone();p[3]="lain satu";q[7]="lain dua";for(int i=0;i<8;i++)z[i*2]=odd[i*2];
  for(int seed=0;seed<5;seed++){List<LyricLines> r=new ArrayList<>();for(String[] x:new String[][]{w,p,q,z,z,z})r.add(LyricLines.parse(sheet(x,0,5)));Collections.shuffle(r,new Random(seed));List<LyricLines> l=LyricSource.agreed(r);assertEquals(1,l.size());for(int i=0;i<20;i++)assertEquals(w[i],l.get(0).shown(i));}
  // Two lines on one: the same words, so they count.
  StringBuilder joined=new StringBuilder();for(int i=0;i<20;i+=2)joined.append(String.format(Locale.ROOT,"[%02d:%02d]%s %s\n",i*5/60,i*5%60,w[i],w[i+1]));
  List<LyricLines> l=LyricSource.read("["+row(1,"Ana","Lagu","",good)+","+row(2,"Ana","Lagu","",good)+","+row(3,"Ana","Lagu","",joined.toString())+","+row(4,"Ana","Lagu","",joined.toString())+"]","Ana","Lagu");assertFalse(l.isEmpty());
  // A line that only half of the rows have is hidden, and with too many of those there is nothing.
  String[] one=w.clone();one[4]="kata lain sama sekali";List<LyricLines> h=LyricSource.vote(Arrays.asList(LyricLines.parse(good),LyricLines.parse(good),LyricLines.parse(sheet(one,0,5)),LyricLines.parse(sheet(one,0,5))));assertFalse(h.isEmpty());for(LyricLines x:h){assertEquals("",x.shown(4));assertEquals(w[5],x.shown(5));}
  assertTrue(LyricSource.vote(Arrays.asList(LyricLines.parse(good),LyricLines.parse(good),LyricLines.parse(sheet(odd,0,5)),LyricLines.parse(sheet(odd,0,5)))).isEmpty());
  // A word between the others makes it another line, though all its words are there.
  List<LyricLines> five=new ArrayList<>(Arrays.asList(LyricLines.parse(good),LyricLines.parse(good)));for(String x:new String[]{"satu","dua","tiga"}){String[] in=w.clone();in[4]=in[4].replace("nombor","nombor "+x);five.add(LyricLines.parse(sheet(in,0,5)));}
  for(LyricLines x:LyricSource.vote(five)){assertEquals("",x.shown(4));assertEquals(w[3],x.shown(3));}assertFalse(LyricSource.vote(five).isEmpty());
  // The live recording is sung faster: only the singing may say which it is.
  String live=sheet(w,0,4);List<LyricLines> t=LyricSource.read("["+row(1,"Ana","Lagu","",live)+","+row(2,"Ana","Lagu","",good)+","+row(3,"Ana","Lagu","",good)+"]","Ana","Lagu");
  assertEquals("other times stay rivals",2,t.size());
  // Three that agree but for where the song starts: the one in the middle is on screen first.
  List<LyricLines> c=LyricSource.read("["+row(1,"Ana","Lagu","",sheet(w,0,5))+","+row(2,"Ana","Lagu","",sheet(w,12,5))+","+row(3,"Ana","Lagu","",sheet(w,13,5))+"]","Ana","Lagu");assertEquals(3,c.size());assertEquals(12000,c.get(0).time(0));
 }
 private static String sheet(String[] w,int from,int every){StringBuilder b=new StringBuilder();for(int i=0;i<w.length;i++)b.append(String.format(Locale.ROOT,"[%02d:%02d]%s\n",(from+i*every)/60,(from+i*every)%60,w[i]));return b.toString();}
 /** MIX says "Last Friday Nite (TGIF)". Spelling only: other words are another song. */
 @Test public void aTitleSpelledByTheStation()throws Exception{
  assertEquals(LyricMatch.titleKey("Last Friday Night (T.G.I.F.)"),LyricMatch.titleKey("Last Friday Nite (TGIF)"));
  for(String[] x:new String[][]{{"Last Friday Night","Last Friday Nite (TGIF)"},{"U & I","UI"},{"A & B & C","ABC"},{"A B C","ABC"},{"A.B & C","ABC"},{"Vitamin C","Vitamin"},{"Night","Nites"}})assertNotEquals(LyricMatch.titleKey(x[0]),LyricMatch.titleKey(x[1]));
  AtomicInteger n=new AtomicInteger();byte[] none="[]".getBytes(),some=("["+row(1,"Katy Perry","Last Friday Night (T.G.I.F.)","",lrc(1))+","+row(2,"Katy Perry","Last Friday Nights","",lrc(2))+"]").getBytes(StandardCharsets.UTF_8);
  try(ServerSocket s=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"))){
   List<String> asked=Collections.synchronizedList(new ArrayList<>());Thread t=new Thread(()->{try{while(true)try(Socket c=s.accept()){byte[] b=new byte[4096];int k=c.getInputStream().read(b);String q=new String(b,0,Math.max(0,k),"UTF-8").split("\r")[0];asked.add(q);byte[] o=q.contains("track_name=last+friday+night+tgif&")?some:none;OutputStream out=c.getOutputStream();out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "+o.length+"\r\nConnection: close\r\n\r\n").getBytes());out.write(o);}}catch(IOException end){}});t.setDaemon(true);t.start();
   LyricSource.base="http://127.0.0.1:"+s.getLocalPort();LyricSource.blocked=0;
   try{assertEquals(asked.toString(),1,LyricSource.find("Katy Perry","Last Friday Nite (TGIF)",yes()).size());assertEquals(2,asked.size());}finally{LyricSource.base=NOBODY;}
  }
 }
 /** Dot's case: a wrong version sent in twice, under two IDs, against one right row. Copies have one say, also a little shifted. */
 @Test public void copiesHaveOneVote()throws Exception{
  String[] w=new String[8],bad;for(int i=0;i<8;i++)w[i]="baris nombor "+(char)('a'+i)+" lagu yang betul ini";bad=w.clone();for(int i=0;i<3;i++)bad[i]="baris nombor "+(char)('a'+i)+" lagu yang salah ini";
  for(int copies:new int[]{1,2,5,18})for(int shift=0;shift<2;shift++){
   List<String> r=new ArrayList<>();r.add(row(1,"Ana","Lagu","",sheet(w,0,5)));for(int i=0;i<copies;i++)r.add(row(i+2,"Ana","Lagu","",sheet(bad,i*shift,5)));
   for(int seed=0;seed<6;seed++){Collections.shuffle(r,new Random(seed));for(LyricLines l:LyricSource.read("["+String.join(",",r)+"]","Ana","Lagu"))for(int i=0;i<l.size();i++)assertFalse(copies+" "+l.shown(i),l.shown(i).contains("salah"));}
  }
  // With one line in dispute the rest is what both say.
  bad=w.clone();bad[4]="kata yang salah";List<LyricLines> l=LyricSource.vote(Arrays.asList(LyricLines.parse(sheet(w,0,5)),LyricLines.parse(sheet(bad,0,5)),LyricLines.parse(sheet(bad,0,5))));
  assertEquals(1,l.size());for(int i=0;i<8;i++)assertEquals(i==4?"":w[i],l.get(0).shown(i));
 }
 /** Dot's cases: copies of a wholly other text, a word more at the end of a line whose neighbours differ too, and copies of other times. */
 @Test public void copiesOfAnotherSongHaveOneVoteToo()throws Exception{
  String[] w=new String[8],other=new String[8];for(int i=0;i<8;i++){w[i]="baris nombor "+(char)('a'+i)+" lagu yang betul ini";other[i]="something else entirely "+(char)('p'+i)+" wrong";}
  for(int copies:new int[]{2,5,18})for(int shift=0;shift<2;shift++){
   List<String> r=new ArrayList<>();r.add(row(1,"Ana","Lagu","",sheet(w,0,5)));for(int i=0;i<copies;i++)r.add(row(i+2,"Ana","Lagu","",sheet(other,i*shift,5)));
   for(int seed=0;seed<10;seed++){Collections.shuffle(r,new Random(seed));assertEquals(0,LyricSource.read("["+String.join(",",r)+"]","Ana","Lagu").size());}
  }
 }
 @Test public void withTwoTextsALineIsTheSameToItsEnd(){
  String[] w=new String[12];for(int i=0;i<12;i++)w[i]=i==5||i==9?"korus yang sama":"baris nombor "+(char)('a'+i)+" ini";
  for(int at=0;at<12;at++)for(int side=0;side<3;side++){ // one word more, at the end, at the start; the line beside it differs as well
   String[] b=w.clone();int beside=at==11?10:at+1;b[at]=side==1?"extra "+w[at]:w[at]+" extra";if(side<2)b[beside]="kata lain sama sekali";
   for(List<LyricLines> r:Arrays.asList(Arrays.asList(LyricLines.parse(sheet(w,0,5)),LyricLines.parse(sheet(b,0,5))),Arrays.asList(LyricLines.parse(sheet(b,0,5)),LyricLines.parse(sheet(w,0,5))))){
    List<LyricLines> l=LyricSource.vote(r);assertFalse(l.isEmpty());for(LyricLines x:l){assertEquals(at+" "+side,"",x.shown(at));for(int i=0;i<12;i++)if(Math.abs(i-at)>1)assertEquals(at+" "+side,w[i],x.shown(i));}
   }
  }
 }
 /** Which of two timings is right only the singing knows; how often one was sent in says nothing. */
 @Test @Config(sdk={28,35}) public void copiesDoNotSetTheTime()throws Exception{
  String[] w=new String[8];for(int i=0;i<8;i++)w[i]="baris nombor "+(char)('a'+i)+" lagu yang betul ini";String five=sheet(w,0,5),eight=sheet(w,0,8);
  String both="["+row(1,"Ana","Lagu","",five)+","+row(2,"Ana","Lagu","",eight)+","+row(3,"Ana","Lagu","",eight)+"]";
  List<LyricLines> l=LyricSource.read(both,"Ana","Lagu");assertEquals(2,l.size());for(LyricLines x:l)assertTrue(x.rival);
  l=LyricSource.read("["+row(1,"Ana","Lagu","",five)+","+row(2,"Ana","Lagu","",sheet(w,3,5))+","+row(3,"Ana","Lagu","",eight)+"]","Ana","Lagu");assertEquals(3,l.size());assertEquals(35000,l.get(0).time(7)-l.get(0).time(0));for(LyricLines x:l)assertFalse(x.rival);
  l=LyricSource.read("["+row(1,"Ana","Lagu","",sheet(w,0,4))+","+row(2,"Ana","Lagu","",five)+","+row(3,"Ana","Lagu","",sheet(w,3,5))+"]","Ana","Lagu");assertEquals("the kind that most are of, whatever the order",35000,l.get(0).time(7)-l.get(0).time(0));assertFalse(l.get(0).rival);
  for(String title:new String[]{"Dua Masa","Satu Masa"}){String rows=(title.equals("Dua Masa")?both:"["+row(1,"Ana","Lagu","",five)+"]").replace("\"Lagu\"","\""+title+"\"");try(Web web=new Web("200 OK\r\nContent-Type: application/json",rows.getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);singing(a,1);name(a,"Ana",title);until(()->a.lyricCar.follow!=null&&!a.lyricCar.follow.found().isEmpty());if(title.equals("Dua Masa")){for(int i=0;i<60;i++){shadowOf(100);assertEquals("two timings: the name only","",a.lyricCar.line);}}else until(()->a.lyricCar.line.contains("nombor"));a.onDestroy();
  }}
 }
 /** What the owner saw with "It's My Life": ten releases at one time, five of the video with its long intro, and the car stayed empty. */
 @Test @Config(sdk={28,35}) public void whatMostReleasesHaveIsGoodEnoughToBeginWith()throws Exception{
  String[] w=new String[8];for(int i=0;i<8;i++)w[i]="baris nombor "+(char)('a'+i)+" lagu yang betul ini";String album=sheet(w,8,5),video=sheet(w,34,5),live=sheet(w,0,8);
  String most=row(1,"Ana","Banyak Masa","",video)+","+row(2,"Ana","Banyak Masa","",album)+","+row(3,"Ana","Banyak Masa","",live)+","+row(4,"Ana","Banyak Masa","",album)+","+row(5,"Ana","Banyak Masa","",video)+","+row(6,"Ana","Banyak Masa","",album);
  List<LyricLines> l=LyricSource.read("["+most+"]","Ana","Banyak Masa");assertEquals(8000,l.get(0).time(0));assertEquals("the others are still there for the singing",3,l.stream().map(x->x.time(0)).distinct().count());for(LyricLines x:l)assertTrue(x.rival&&x.guess);
  // As many of each, or only two: nobody knows.
  l=LyricSource.read("["+most+","+row(7,"Ana","Banyak Masa","",video)+"]","Ana","Banyak Masa");for(LyricLines x:l)assertTrue(x.rival&&!x.guess);
  l=LyricSource.read("["+row(1,"Ana","Banyak Masa","",video)+","+row(2,"Ana","Banyak Masa","",album)+","+row(3,"Ana","Banyak Masa","",album)+"]","Ana","Banyak Masa");for(LyricLines x:l)assertTrue(x.rival&&!x.guess);
  // Another concert is another performance, however many have it.
  l=LyricSource.read("["+most.replace("\"Banyak Masa\"","\"Banyak Masa (Live)\"")+"]","Ana","BANYAK MASA (LIVE AT DEWAN FILHARMONIK)");for(LyricLines x:l)assertTrue(x.rival&&!x.guess);
  try(Web web=new Web("200 OK\r\nContent-Type: application/json",("["+most+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);singing(a,0);name(a,"Ana","Banyak Masa");until(()->a.lyricCar.line.equals(LyricCar.PAUSE));a.lyricMode.ear.cursor+=20_000_000;until(()->a.lyricCar.line.contains("nombor"));assertTrue("and says that it is not sure",a.lyricCar.line.startsWith("≈ "));a.onDestroy();
  }
 }
 /** Money For Nothing: eight and a half minutes on the album, four on the radio. */
 @Test public void stationsPlayTheSingle()throws Exception{
  String[] w=new String[8];for(int i=0;i<8;i++)w[i]="baris nombor "+(char)('a'+i)+" lagu yang betul ini";String album=sheet(w,120,5),single=sheet(w,8,5);
  java.util.function.BiFunction<String,Integer,String> of=(r,s)->r.replace("\"duration\":200","\"duration\":"+s);
  String three=of.apply(row(1,"Ana","Singel","",album)+","+row(2,"Ana","Singel","",sheet(w,121,5))+","+row(3,"Ana","Singel","",sheet(w,122,5)),500),one=of.apply(row(4,"Ana","Singel","",single),250),two=one+","+of.apply(row(5,"Ana","Singel","",single),250);
  List<LyricLines> l=LyricSource.read("["+three+","+two+"]","Ana","Singel");assertEquals(8000,l.get(0).time(0));assertEquals(4,l.size()-(l.size()>4?1:0));assertTrue("good enough to begin with",l.get(0).guess);
  assertTrue("one person's upload is not enough",LyricSource.read("["+three+","+one+"]","Ana","Singel").get(0).time(0)>100000);
  assertTrue("about as long",LyricSource.read("["+three+","+two.replace(":250",":490")+"]","Ana","Singel").get(0).time(0)>100000);
  assertTrue("an excerpt",LyricSource.read("["+three+","+two.replace(":250",":100")+"]","Ana","Singel").get(0).time(0)>100000);
  assertTrue("a song of ordinary length",LyricSource.read("["+three.replace(":500",":290")+","+two+"]","Ana","Singel").get(0).time(0)>100000);
 }
 /** Three weak fits that agree move what is approximate; two do not, nor three that wander, or with a doubtful one between. */
 @Test public void whatTheSingingSaysThreeTimesCounts(){
  LyricLines a=LyricLines.parse(lrc(1)),b=LyricLines.parse(lrc(2));LyricLean n=new LyricLean();
  assertFalse(n.says(new LyricTracker.Fit(0,5000,.75,.2,-1),a));assertFalse(n.says(new LyricTracker.Fit(0,5400,.75,.2,-1),a));assertTrue(n.says(new LyricTracker.Fit(0,5000,.75,.2,-1),a));assertTrue(n.says(new LyricTracker.Fit(0,5000,.75,.2,-1),a));
  assertFalse("elsewhere",n.says(new LyricTracker.Fit(0,9000,.9,.2,-1),a));assertFalse(n.says(new LyricTracker.Fit(0,9000,.9,.2,-1),a));assertFalse("other words",n.says(new LyricTracker.Fit(1,9000,.9,.2,-1),b));
  assertFalse(n.says(new LyricTracker.Fit(1,9000,.9,.2,-1),b));assertFalse("unsure",n.says(new LyricTracker.Fit(1,9000,.65,.2,-1),b));assertFalse(n.says(new LyricTracker.Fit(1,9000,.9,.2,-1),b));
  assertFalse(n.says(new LyricTracker.Fit(1,9000,.9,.2,-1),b));assertFalse("fits nothing",n.says(new LyricTracker.Fit(1,9000,.9,.1,-1),b));
 }
 /** Where a station starts a song: what the listener said stands, the singing may mend only itself, and nothing readable is kept. */
 @Test public void aStationsOwnStartIsKept(){
  android.content.Context c=RuntimeEnvironment.getApplication();LyricPlaces.erase(c);String k=LyricPlaces.key(ERA,"Ana","Lagu Satu");LyricLines l=LyricLines.parse(lrc(1));
  assertFalse(k.toLowerCase(Locale.ROOT).contains("ana"));assertNotEquals("each station has its own",k,LyricPlaces.key("https://stream.rcs.revma.com/azatk0tbv4uvv","Ana","Lagu Satu"));assertEquals(k,LyricPlaces.key(ERA,"ANA","LAGU SATU"));assertNull(LyricPlaces.find(c,k));
  LyricPlaces.keep(c,k,-1000,l,true);assertNull("the title is right",LyricPlaces.find(c,k));
  LyricPlaces.keep(c,k,-18000,l,false);assertEquals(-18000,LyricPlaces.find(c,k).off);LyricPlaces.keep(c,k,-17000,l,true);assertEquals(-17000,LyricPlaces.find(c,k).off);
  LyricPlaces.keep(c,k,-9000,l,false);LyricPlaces.keep(c,k,0,l,false);assertEquals("not for the singing to say",-17000,LyricPlaces.find(c,k).off);
  assertSame(l,LyricPlaces.row(LyricPlaces.find(c,k),Arrays.asList(LyricLines.parse("[00:59]lain"),l)));assertNull(LyricPlaces.row(LyricPlaces.find(c,k),Arrays.asList(LyricLines.parse("[00:59]lain"))));
  LyricPlaces.keep(c,k,500,l,true);assertNull("right again",LyricPlaces.find(c,k));
  c.getSharedPreferences("lyric-places",0).edit().putString(k,"rosak").putString("lama","1 2 0 1").commit();assertNull(LyricPlaces.find(c,k));
  for(int i=0;i<LyricPlaces.MOST+5;i++)LyricPlaces.keep(c,"k"+i,-9000,l,true);assertTrue(c.getSharedPreferences("lyric-places",0).getAll().size()<=LyricPlaces.MOST);assertFalse("the oldest goes",c.getSharedPreferences("lyric-places",0).contains("lama"));assertNotNull(LyricPlaces.find(c,"k"+(LyricPlaces.MOST+4)));
  LyricPlaces.erase(c);assertTrue(c.getSharedPreferences("lyric-places",0).getAll().isEmpty());
 }
 /** The singing says it three times: the lyrics move and stay approximate. Nearly sure and long enough, it is kept; never against a tap. */
 @Test @Config(sdk={28,35}) public void theSingingMovesWhatIsApproximate()throws Exception{
  LyricPlaces.erase(RuntimeEnvironment.getApplication());
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Potong Lagi","",lines("satu"))+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,0);name(a,"Ana","Potong Lagi");until(()->c.follow!=null&&c.follow.found().size()==1&&c.line.startsWith("≈ satu"));
   LyricTitles.Timing g=LyricTitles.timing(ERA);long by=(1_000_000_000_000L-(g.early+g.late)*500L)/1000;a.lyricMode.ear.cursor=by*1000+8_200_000;until(()->c.line.equals("≈ satu 2"));
   java.lang.reflect.Method m=Lyrics.class.getDeclaredMethod("lean",LyricTracker.Fit.class,LyricLines.class,long.class,long.class);m.setAccessible(true);LyricLines l=c.follow.found().get(0);String k=LyricPlaces.key(a.stream,"Ana","Potong Lagi");
   LyricTracker.Fit weak=new LyricTracker.Fit(0,by-20000,.75,.2,-1),good=new LyricTracker.Fit(0,by-20000,.85,.2,-1);
   m.invoke(c.follow,weak,l,by,40L);m.invoke(c.follow,weak,l,by,45L);shadowOf(2500);assertEquals("twice is not enough","≈ satu 2",c.line);m.invoke(c.follow,weak,l,by,50L);until(()->c.line.equals("≈ satu 7"));assertNull("not sure enough to keep",LyricPlaces.find(a,k));
   m.invoke(c.follow,good,l,by,60L);assertNull("too early to keep",LyricPlaces.find(a,k));m.invoke(c.follow,good,l,by,95L);assertEquals(-20000,LyricPlaces.find(a,k).off);assertFalse(LyricPlaces.find(a,k).tapped);
   c.follow.pick(l,3);until(()->c.line.equals("satu 3"));long off=LyricPlaces.find(a,k).off;assertTrue(LyricPlaces.find(a,k).tapped);for(int i=0;i<4;i++)m.invoke(c.follow,good,l,by,100L);shadowOf(2500);assertEquals("satu 3",c.line);assertEquals(off,LyricPlaces.find(a,k).off);a.onDestroy();
  }
 }
 /** What the owner asked: one tap, and the next time the station plays it the lyrics are right from the first line, in the car too. */
 @Test @Config(sdk={28,35}) public void oneTapIsEnoughForNextTime()throws Exception{
  LyricPlaces.erase(RuntimeEnvironment.getApplication());
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+row(1,"Ana","Potong Mula","",lines("satu"))+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=inCar(ERA);LyricCar c=a.lyricCar;singing(a,0);name(a,"Ana","Potong Mula");until(()->c.follow!=null&&c.follow.found().size()==1&&c.line.startsWith("≈ satu"));
   LyricTitles.Timing g=LyricTitles.timing(ERA);long begin=1_000_000_000_000L-(g.early+g.late)*500L;a.lyricMode.ear.cursor=begin+8_200_000;until(()->c.line.equals("≈ satu 2"));
   c.follow.pick(c.follow.found().get(0),7);until(()->c.line.equals("satu 7"));assertNotNull(LyricPlaces.find(a,LyricPlaces.key(a.stream,"Ana","Potong Mula")));
   name(a,"Budi","Lain");shadowOf(3000);long again=a.lyricMode.ear.cursor+=200_000_000;name(a,"Ana","Potong Mula");until(()->c.follow.found().size()==1&&c.line.startsWith("≈ satu"));
   a.lyricMode.ear.cursor=again-(g.early+g.late)*500L+8_200_000;until(()->c.line.equals("≈ satu 7"));a.lyricMode.ear.cursor+=8_000_000;until(()->c.line.equals("≈ satu 9"));a.onDestroy();
  }
 }
 /** Dot's cases: a copy with the words in capitals is no second witness to its times, and a long intro is another time. */
 @Test public void aWitnessIsATiming()throws Exception{
  String[] w=new String[8],big=new String[8];for(int i=0;i<8;i++){w[i]="baris nombor "+(char)('a'+i)+" lagu yang betul ini";big[i]=w[i].toUpperCase(Locale.ROOT);}
  List<LyricLines> l=LyricSource.read("["+row(1,"Ana","Lagu","",sheet(w,0,5))+","+row(2,"Ana","Lagu","",sheet(w,0,8))+","+row(3,"Ana","Lagu","",sheet(big,0,8))+"]","Ana","Lagu");assertFalse(l.isEmpty());for(LyricLines x:l)assertTrue(x.rival);
  l=LyricSource.read("["+row(1,"Ana","Lagu","",sheet(w,2,5))+","+row(2,"Ana","Lagu","",sheet(w,45,5))+"]","Ana","Lagu");assertEquals(2,l.size());for(LyricLines x:l)assertTrue("43 s of intro",x.rival);
  l=LyricSource.read("["+row(1,"Ana","Lagu","",sheet(w,2,5))+","+row(2,"Ana","Lagu","",sheet(w,4,5))+","+row(3,"Ana","Lagu","",sheet(w,45,5))+"]","Ana","Lagu");assertEquals(3,l.size());assertTrue(l.get(0).time(0)<5000);for(LyricLines x:l)assertFalse(x.rival);
  // Dot's case: which of two starts comes first is not for a copy to say.
  String two=row(1,"Ana","Lagu","",sheet(w,2,5))+","+row(2,"Ana","Lagu","",sheet(w,6,5));for(String more:new String[]{"",","+row(3,"Ana","Lagu","",sheet(big,6,5)),","+row(3,"Ana","Lagu","",sheet(big,2,5))})assertEquals(2000,LyricSource.read("["+two+more+"]","Ana","Lagu").get(0).time(0));
  StringBuilder mute=new StringBuilder();for(int i=0;i<8;i++)mute.append(String.format(Locale.ROOT,"[00:%02d]\n",i*5));assertEquals("times and no words",0,LyricSource.read("["+row(1,"Ana","Lagu","",mute.toString())+","+row(2,"Ana","Lagu","",mute+"[00:50]\n")+"]","Ana","Lagu").size());
  // A row that names no album adds nothing to those that do.
  String[] far=new String[8];for(int i=0;i<8;i++)far[i]="kata lain sama sekali "+(char)('p'+i);
  assertEquals(0,LyricSource.read("["+row(1,"Ana","Lagu","Satu",sheet(w,0,5))+","+row(2,"Ana","Lagu","",sheet(w,0,5))+","+row(3,"Ana","Lagu","Dua",sheet(far,0,5))+"]","Ana","Lagu").size());
 }
 /** What the owner saw during advertisements: the station's own name as the artist is no song. Nothing is asked and nothing is said; the song after it begins with its title. */
 @Test @Config(sdk={28,35}) public void theStationItselfIsNoSong()throws Exception{
  for(String s:new String[]{"HOT-FM","Hot FM","Kool FM","KOOL 101","Kool 101 FM","FLY-FM","ERA FM","THR GEGAR","Suria FM","hitz.fm","LITE FM","ERA","Sinar","MIX","HITZ","Lite","GEGAR"})assertFalse(s,new LyricTitles.Title(s,"Masih Nombor 1",0,true).song());
  for(String s:new String[]{"Hot Chip","Kool & The Gang","Mix Master Mike","FM Static","Flyleaf","Hot FM All Stars","Little Mix","Suria","Kool","Thr"})assertTrue(s,new LyricTitles.Title(s,"Lagu",0,true).song());
  try(Web w=songs()){
   Audio a=inCar("https://stream.rcs.revma.com/drakdf8mtd3vv/hls.m3u8");LyricCar c=a.lyricCar;a.lyricMode.ear.cursor=1_000_000_000_000L;a.lyricMode.titles.put("X","Sebelum Iklan "+android.os.Build.VERSION.SDK_INT);shadowOf(600);singing(a,1);until(()->w.asked.get()>=1);for(int i=0;i<30;i++){shadowOf(50);Thread.sleep(20);}int before=w.asked.get();name(a,"HOT-FM","Masih Nombor 1"); // the one before was asked for
   for(int i=0;i<50;i++){shadowOf(100);assertEquals("",c.line);}assertEquals("nobody is asked",before,w.asked.get());assertEquals("HOT-FM  •  Masih Nombor 1",artist(a));
   name(a,"Ana","Lagu Satu");assertTrue(a.lyricMode.titles.now.began);until(()->!c.follow.found().isEmpty());int n=w.asked.get();
   name(a,"HOT-FM","Masih Nombor 1");shadowOf(600);assertEquals("",c.line);assertTrue(c.follow.found().isEmpty());assertEquals(n,w.asked.get());a.onDestroy();
  }
 }
 /** What the owner saw with "Back to December": eighteen rows and no lyrics. Albums that agree are not outvoted by an odd row, and copies without an album of their own still are one. */
 @Test public void albumsThatAgreeAreHeard()throws Exception{
  String[] w=new String[12],odd=new String[12],far=new String[12];for(int i=0;i<12;i++){w[i]="I was standing there "+(char)('a'+i)+" waiting";odd[i]=i%2==0?"kata lain "+(char)('a'+i):w[i];far[i]="something else entirely "+(char)('p'+i);}
  String[] full=w.clone();for(int i=0;i<12;i++)full[i]=i==5?w[i]+" for you":w[i];
  for(String[] other:new String[][]{odd,far})for(int seed=0;seed<6;seed++){
   List<String> r=new ArrayList<>();r.add(row(1,"Ana","Lagu","Pelik",sheet(other,0,5)));for(int i=0;i<4;i++)r.add(row(i+2,"Ana","Lagu","Album "+(char)('a'+i),sheet(i%2==0?w:full,0,5)));Collections.shuffle(r,new Random(seed));
   List<LyricLines> l=LyricSource.read("["+String.join(",",r)+"]","Ana","Lagu");assertFalse(l.isEmpty());for(LyricLines x:l)for(int i=0;i<12;i++)assertTrue(i+x.shown(i),x.shown(i).equals(w[i])||i==5&&x.shown(i).equals(full[i])); // "for you" is on two albums of five: either way there is a line
   // Each of the two ways weighs albums by itself.
   List<LyricLines> all=new ArrayList<>();for(String x:r){org.json.JSONObject o=new org.json.JSONObject(x);LyricLines y=LyricLines.parse(o.getString("syncedLyrics"));y.album=o.getString("albumName");all.add(y);}
   if(other==far)assertFalse("most",LyricSource.most(all).isEmpty());l=LyricSource.vote(all);assertFalse("vote",l.isEmpty());for(LyricLines x:l)for(int i=0;i<12;i++)assertTrue(i==5||x.shown(i).equals(w[i]));
   // The same album again and again, in other letters, is one.
   List<String> same=new ArrayList<>();same.add(row(1,"Ana","Lagu","Betul",sheet(w,0,5)));for(int i=0;i<18;i++)same.add(row(i+2,"Ana","Lagu",i%2==0?"Pelik":"PELIK!",sheet(other,0,5)));Collections.shuffle(same,new Random(seed));
   assertEquals(0,LyricSource.read("["+String.join(",",same)+"]","Ana","Lagu").size());
  }
 }
 /** Dot's case: the car joins while the time is lost. The line from before that must not come back when the time does. */
 @Test @Config(sdk={28,35}) public void noOldLineWhenTheTimeComesBack()throws Exception{
  Audio a=inCar(ERA);singing(a,0);name(a,"Ana","Lagu Lama");shadowOf(600);Lyrics.Screen more=blind();Lyrics e=a.lyricMode.take(a,more);a.lyricCar.connection(0);shadowOf(600);
  LyricLines l=LyricLines.parse(lrc(3));e.screen.lyrics(l);e.screen.place(LyricSheet.ABOUT);e.screen.line(0);e.screen.place(LyricSheet.FREE);
  a.lyricCar.connection(2);shadowOf(1);LyricCar c=a.lyricCar;assertSame(e,c.follow);
  e.screen.lyrics(l);e.screen.place(LyricSheet.ABOUT);e.screen.line(0);e.screen.place(LyricSheet.FREE);assertEquals("",c.line);
  e.screen.place(LyricSheet.ABOUT);shadowOf(LyricCar.REST);assertEquals("not before a new line is told","",c.line);e.screen.line(2);assertEquals("\u2248 "+l.shown(2),first(c));
  // The same for whoever joins between the two.
  c.drop();e.screen.place(LyricSheet.FREE);List<Integer> told=new ArrayList<>();Lyrics.Screen late=new Lyrics.Screen(){public void lyrics(LyricLines x){}public void line(int i){told.add(i);}public void state(String s){}};
  a.lyricMode.take(a,late);e.screen.place(LyricSheet.ABOUT);assertTrue(told.toString(),told.isEmpty());e.screen.line(4);assertEquals(Arrays.asList(4),told);
  // Joined when the time is known again but no line was told since: nothing to repeat. After that, the present one is.
  a.lyricMode.drop(e,late);told.clear();e.screen.place(LyricSheet.FREE);e.screen.place(LyricSheet.ABOUT);a.lyricMode.take(a,late);assertTrue(told.toString(),told.isEmpty());
  a.lyricMode.drop(e,late);e.screen.line(5);a.lyricMode.take(a,late);assertEquals(Arrays.asList(5),told);
  a.lyricMode.drop(e,late);a.lyricMode.drop(e,more);a.onDestroy();
 }
 /** The engine stopped by itself: Ambient, still open, and the car get the next one, and it is one. */
 @Test @Config(sdk={28,35}) public void anEngineThatStoppedIsReplaced()throws Exception{
  Audio a=inCar(ERA);prefs().edit().putBoolean("daily",false).putInt("ambientMinutes",0).commit();Main m=Robolectric.buildActivity(Main.class).setup().get();Ambient.open(m);shadowOf(600);
  for(int i=0;i<3;i++){
   Lyrics old=m.ambient.lyricMode.follow;assertNotNull(old);assertSame(old,a.lyricCar.follow);old.close();assertNull(a.lyricMode.ear.out);
   if(i%2==0){m.ambient.update();a.lyricCar.sync();}else{a.lyricCar.sync();shadowOf(1);m.ambient.update();}shadowOf(30);
   Lyrics now=m.ambient.lyricMode.follow;assertNotSame(old,now);assertTrue(now.runs());assertSame(now,a.lyricCar.follow);assertNotNull(a.lyricMode.ear.out);
  }
  m.ambient.dismiss();shadowOf(600);assertTrue(a.lyricCar.follow.runs());a.lyricCar.connection(0);assertNull(a.lyricMode.ear.out);a.onDestroy();m.finish();
 }
 /** The row in Settings says who it is for, and turns it off and on. */
 @Test @Config(sdk=35) public void settingsSayWhoItIsFor()throws Exception{
  prefs().edit().putBoolean("lyrics",true).putBoolean("ms",true).putBoolean("daily",false).putInt("ambientMinutes",0).commit();Main m=Robolectric.buildActivity(Main.class).setup().get();m.switchTab(3);
  LyricCar.ask(m.options);android.app.AlertDialog d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();String s=org.robolectric.Shadows.shadowOf(d).getMessage().toString();
  for(String x:new String[]{"penumpang","Pemandu tidak boleh membacanya","skrin kunci","lrclib.net","≈"})assertTrue(x,s.contains(x));assertTrue("on from the start",LyricCar.on(m));d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(50);assertFalse("off stays off",LyricCar.on(m));
  LyricCar.ask(m.options);((android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog()).getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(50);assertTrue(LyricCar.on(m));m.finish();
 }
 static Audio radio(String name,String url)throws Exception{
  Audio a=Robolectric.buildService(Audio.class).create().get();a.item=new Library.Item(new org.json.JSONObject().put("k",0).put("t",name).put("u",url));a.stream=url;a.desired=true;return a;
 }
 static Lyrics.Screen blind(){return new Lyrics.Screen(){public void lyrics(LyricLines l){}public void line(int i){}public void state(String s){}};}
 @Test @Config(sdk={21,23,35}) public void listensOnlyToTheTenAndStopsWithTheService()throws Exception{
  RuntimeEnvironment.getApplication().getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  Audio a=radio("Lain","https://stream.example/lain");Lyrics l=new Lyrics(a,blind());l.open();assertNull(a.lyricMode.ear.out);
  a.stream="https://stream.rcs.revma.com/gs7xxfmbv4uvv";shadowOf(600);assertNotNull(a.lyricMode.ear.out);
  a.stream="https://stream.example/lain";shadowOf(600);assertNull(a.lyricMode.ear.out);
  a.stream="https://stream.rcs.revma.com/gs7xxfmbv4uvv";shadowOf(600);assertNotNull(a.lyricMode.ear.out);a.onDestroy();shadowOf(600);assertNull("the service is gone",a.lyricMode.ear.out);
 }
 @Test public void aSlowDeviceDropsTheOldestSound()throws Exception{
  RuntimeEnvironment.getApplication().getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Lyrics l=new Lyrics(a,blind());l.open();LyricEar.Out o=a.lyricMode.ear.out;
  java.util.concurrent.CountDownLatch stuck=new java.util.concurrent.CountDownLatch(1);
  java.lang.reflect.Field f=Lyrics.class.getDeclaredField("worker");f.setAccessible(true);((java.util.concurrent.ExecutorService)f.get(l)).execute(()->{try{stuck.await();}catch(InterruptedException e){}});
  float[] p=new float[1600];for(int i=0;i<1200;i++)o.block(p,i*50000L);
  assertEquals(Lyrics.BLOCKS,l.queue.size());l.close();assertEquals(0,l.queue.size());stuck.countDown();a.onDestroy();
 }
 /** Sound that comes faster than it is dealt with must not keep a fit waiting for ever. */
 @Test public void aFitGetsItsTurnOnASlowDevice()throws Exception{
  RuntimeEnvironment.getApplication().getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Lyrics l=new Lyrics(a,blind());l.open();LyricEar.Out o=a.lyricMode.ear.out;
  java.lang.reflect.Field f=Lyrics.class.getDeclaredField("worker");f.setAccessible(true);java.util.concurrent.ExecutorService w=(java.util.concurrent.ExecutorService)f.get(l);
  java.util.concurrent.CountDownLatch stuck=new java.util.concurrent.CountDownLatch(1);w.execute(()->{try{stuck.await();}catch(InterruptedException e){}});
  float[] p=new float[1600];for(int i=0;i<Lyrics.BLOCKS;i++)o.block(p,i*50000L);
  AtomicInteger left=new AtomicInteger(-1);java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);w.execute(()->{left.set(l.queue.size());done.countDown();});
  stuck.countDown();assertTrue(done.await(5,java.util.concurrent.TimeUnit.SECONDS));assertEquals(Lyrics.BLOCKS-Lyrics.TURN,left.get());l.close();a.onDestroy();
 }
 /** Switched off or closed while a look-up is waiting for its turn: nothing goes out any more. */
 @Test @Config(sdk={21,35}) public void nothingIsAskedAfterItIsSwitchedOffOrClosed()throws Exception{
  Context c=RuntimeEnvironment.getApplication();
  for(boolean off:new boolean[]{true,false})try(Web w=new Web("200 OK\r\nContent-Type: application/json","[]".getBytes())){
   c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
   Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Lyrics l=new Lyrics(a,blind());l.open();
   java.util.concurrent.CountDownLatch turn=new java.util.concurrent.CountDownLatch(1);java.lang.reflect.Field f=Lyrics.class.getDeclaredField("net");f.setAccessible(true);
   java.util.concurrent.ExecutorService net=(java.util.concurrent.ExecutorService)f.get(l);net.execute(()->{while(turn.getCount()>0)try{turn.await();}catch(InterruptedException again){}});
   a.lyricMode.ear.cursor=1000000;a.lyricMode.titles.put("Ana","Lagu T"+off);shadowOf(600);
   if(off)c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",false).commit();else l.close();
   turn.countDown();Thread.sleep(300);assertEquals(0,w.asked.get());l.close();assertTrue(net.awaitTermination(2,java.util.concurrent.TimeUnit.SECONDS));a.onDestroy();
  }
 }
 /** A song without lyrics gets a kind word for twenty seconds, and then Ambient as it always was. The next song gets its own. */
 @Test @Config(sdk={23,35}) public void saysSoWhenThereAreNoLyrics()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  Main m=Robolectric.buildActivity(Main.class).setup().get();
  try(Web w=new Web("200 OK\r\nContent-Type: application/json","[]".getBytes())){
   Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Ambient.open(m);Ambient v=m.ambient;String none=Lyrics.message(true,true,Lyrics.NONE);
   a.lyricMode.ear.cursor=1000000;
   for(String song:new String[]{"Tiada Satu","Tiada Dua"}){
    a.lyricMode.titles.put("Ana",song);SystemClockStep.settle(v);
    assertEquals(song,none,v.lyricMode.test.getText().toString());assertEquals(View.VISIBLE,v.lyricMode.test.getVisibility());assertEquals(View.VISIBLE,v.spectrum.getVisibility());assertEquals(View.VISIBLE,v.next.getVisibility());
    shadowOf(Lyrics.SAY);assertEquals(View.GONE,v.lyricMode.test.getVisibility());shadowOf(60000);assertEquals(View.GONE,v.lyricMode.test.getVisibility());
   }
   a.lyricMode.titles.put("","ERA");SystemClockStep.settle(v);assertEquals("talk",View.GONE,v.lyricMode.test.getVisibility());
   a.stream="https://stream.example/lain";shadowOf(600);assertEquals(Lyrics.message(false,false,0),v.lyricMode.test.getText().toString());
   v.dismiss();a.onDestroy();
  }
 }
 /** Each song has its own twenty seconds, also when the words stay the same. */
 @Test @Config(sdk={23,35}) public void theNextSongIsToldAnew()throws Exception{
  RuntimeEnvironment.getApplication().getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");String[] said={""};a.lyricMode.ear.cursor=1000000;
  Lyrics l=new Lyrics(a,new Lyrics.Screen(){public void lyrics(LyricLines x){}public void line(int i){}public void state(String x){said[0]=x;}});
  java.lang.reflect.Field f=Lyrics.class.getDeclaredField("net");f.setAccessible(true);((java.util.concurrent.ExecutorService)f.get(l)).execute(()->{try{Thread.sleep(60000);}catch(InterruptedException closed){}}); // the answer never comes
  String asking=Lyrics.message(true,true,Lyrics.ASKING);l.open();
  a.lyricMode.titles.put("Ana","Satu");shadowOf(600);assertEquals(asking,said[0]);shadowOf(10000);
  a.lyricMode.titles.put("Ana","Dua");shadowOf(12000);assertEquals("the second song is only 12 s old",asking,said[0]);shadowOf(9000);assertEquals("",said[0]);
  shadowOf(5000);a.lyricMode.titles.put("Ana","Tiga");shadowOf(600);assertEquals(asking,said[0]);
  // When the playlist says that the next song may have begun, the old title says nothing more.
  f=Lyrics.class.getDeclaredField("edge");f.setAccessible(true);LyricTitles.Edge e=(LyricTitles.Edge)f.get(l);e.over(0,17000,0);assertTrue(e.over(0,17000,1000));shadowOf(600);assertEquals("",said[0]);
  shadowOf(25000);assertEquals("",said[0]);a.lyricMode.titles.put("","ERA");shadowOf(600);assertEquals("",said[0]);l.close();a.onDestroy();
 }
 @Test public void everyMessageIsItsOwnInBothLanguages(){
  boolean was=Library.ms;try{
   Set<String> all=new HashSet<>();
   for(boolean ms:new boolean[]{true,false}){
    Library.ms=ms;assertEquals("they are up","",Lyrics.message(true,true,Lyrics.FOUND));assertEquals("talk","",Lyrics.message(true,false,Lyrics.NONE));
    all.add(Lyrics.message(false,false,0));for(int k:new int[]{Lyrics.ASKING,Lyrics.NONE,Lyrics.FAILED})all.add(Lyrics.message(true,true,k));
   }
   assertEquals(8,all.size());assertFalse(all.contains(""));
  }finally{Library.ms=was;}
 }

 @Test public void mergedPlayerMetadataAlsoStartsLyrics(){
  LyricTitles t=new LyricTitles(()->10000);
  t.onMediaMetadataChanged(new MediaMetadata.Builder().setArtist("Synthetic Artist").setTitle("Synthetic Song").build());
  assertNotNull(t.current());assertEquals("Synthetic Artist",t.current().artist);assertEquals("Synthetic Song",t.current().title);
  LyricTitles.Title prior=t.current();
  t.onMetadata(new Metadata(new TextInformationFrame("TIT2",null,ImmutableList.of("Partial next title"))));
  assertSame("partial raw ID3 must not erase a complete merged pair",prior,t.current());
  t.onMediaMetadataChanged(new MediaMetadata.Builder().setTitle("Synthetic Artist • Next Title").build());
  assertEquals("Next Title",t.current().title);
  t.onMetadata(icy("ADBREAK_LENGTH_30000"));assertFalse(t.current().song());
 }
 @Test public void diagnosticsSeparateCatalogueFromConsensus()throws Exception{
  LyricSource.Stats stat=new LyricSource.Stats();
  String a=lrc(3),b=lrc(4);
  assertEquals(0,LyricSource.read("["+row(1,"Ana","Song","",a)+","+row(2,"Ana","Song","",b)+"]","Ana","Song",stat).size());
  assertEquals(2,stat.raw);assertEquals(2,stat.eligible);assertEquals(0,stat.majority);assertEquals("majority rejected",stat.reason);
  stat=new LyricSource.Stats();assertEquals(1,LyricSource.read("["+row(1,"Ana","Song","",a)+"]","Ana","Song",stat).size());
  assertEquals(1,stat.eligible);assertEquals(1,stat.majority);assertEquals("",stat.reason);
 }
 @Test public void normalizedLookupRetriesOnlyWithoutEligibleRows()throws Exception{
  String name="Synthetic punctuation test",title="Movin’ around";
  byte[] body=("["+row(101,name,title,"",lrc(54))+"]").getBytes(StandardCharsets.UTF_8);
  AtomicInteger count=new AtomicInteger();
  try(ServerSocket server=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"))){
   Thread thread=new Thread(()->{try{for(int i=0;i<2;i++)try(Socket sock=server.accept()){
    sock.getInputStream().read(new byte[4096]);byte[] response=count.incrementAndGet()==1?"[]".getBytes(StandardCharsets.UTF_8):body;
    OutputStream out=sock.getOutputStream();out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "+response.length+"\r\nConnection: close\r\n\r\n").getBytes());out.write(response);
   }}catch(Exception e){}});thread.setDaemon(true);thread.start();
   LyricSource.base="http://127.0.0.1:"+server.getLocalPort();LyricSource.blocked=0;
   LyricCall c=yes();assertEquals(1,LyricSource.find(name,title,c).size());
   assertEquals(2,count.get());assertTrue(c.detail,c.detail.contains("Normalized"));assertTrue(c.detail,c.detail.contains("usable 1"));
  }finally{LyricSource.base=NOBODY;LyricSource.blocked=0;}
 }
 static final class SystemClockStep{
  static void settle(Ambient v)throws Exception{for(int i=0;i<12;i++){shadowOf(600);Thread.sleep(25);}}
 }
 static void shadowOf(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));}
 static boolean blank(android.graphics.Bitmap b){int[] x=new int[b.getWidth()*b.getHeight()];b.getPixels(x,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());for(int v:x)if(v!=0)return false;return true;}

 private static String plain(int id,String artist,String title,String album,String words){try{return new org.json.JSONObject(row(id,artist,title,album,null)).put("plainLyrics",words).toString();}catch(org.json.JSONException e){throw new AssertionError(e);}}
 private static int rows(String artist,String title,String a,String t)throws Exception{return LyricSource.read("["+row(1,a,t,"",lrc(1))+"]",artist,title).size();}
 /** Names as ten stations wrote them on 1 January 2027, and as LRCLIB has the song. Each of these had lyrics there and none in the app. */
 @Test @Config(sdk={21,35}) public void aNameWrittenOtherwiseIsFound()throws Exception{
  for(String[] x:new String[][]{{"WALI BAND","BAIK BAIK SAYANG","Wali","Baik-Baik Sayang"},{"HAZAMA","AKU BUKAN NARSISIS","Hazama","Aku Bukan Narsisis (From \"Dia Bukan Syurga\")"},{"DEN MANJO & EDA EZRIN","ADIK SAYE ABE SORE","Eda Ezrin, Den Manjo","Adek Saye Abe Sore"},
   {"OKAY","KU RELAKAN DIKAU PERGI","Okay","Kurelakan Dikau Pergi"},{"WAYS","WARKAH BUAT KEKASIH","Way's","Warkah Untuk Kekasih"},{"DATO' SRI SITI NURHALIZA","KISAH","Siti Nurhaliza","Kisah"},{"X RAY","MEKAR","X-Ray","Mekar"},{"XRAY","MEKAR","X-Ray","Mekar"},
   {"Siti Nordiana","Hatiku","Siti Nordianna","Hatiku"},{"BUNKFACE","EXTRAVAGANZA","Bunkface","Ekstravaganza"},{"Tan Sri S.M. Salim","Kalau Ku Tahu","SM Salim","Kalau Ku Tahu"},{"Rem","Semua Orang Tahu","Rem","S.O.T (Semua Orang Tahu)"},{"Ana","Can't Stop","Ana","Cant Stop (2011 Remaster)"},{"Ana","Rock & Roll","Ana","Rock and Roll - Official Video"},{"ANDRA & THE BACKBONE","Musnah","Andra And The Backbone","Musnah"}})
   assertEquals(Arrays.toString(x),1,rows(x[0],x[1],x[2],x[3]));
  for(String[] x:new String[][]{{"Eda Ezrin","Hati Luko","Eda Ezrin","Hati Luko 2"},{"Ana","Lagu Kita","Ana","Lagu Kata"},{"Ana","Lagu","Ana","Lagu (Official Live Video)"},{"Ana","Lagu (Remix)","Ana","Lagu"},{"CASEY","JANGAN ADA BENCI","Echa Harahap","Jangan Ada Benci"},
   {"Ana","Lagu (Karaoke)","Ana","Lagu"},{"Ana","Lagu","Ana","Lagu (Part 2)"},{"Ana","Live","Ana","Lagu (Live)"},{"Dato","Lagu","Sri","Lagu"},{"Penyanyi Satu","Lagu Panjang Kita","Penyanyi Satv","Lagu Panjang Kata"},{"The Band","Lagu","Ana","Lagu"},{"Ana","(From X)","Ana","(From Y)"}})
   assertEquals(Arrays.toString(x),0,rows(x[0],x[1],x[2],x[3]));
  LyricLines l=LyricSource.read("["+row(1,"Ana","Nowhere","",lrc(1))+","+row(2,"Ana","Now Here","",lrc(2))+"]","Ana","Now Here").get(0);assertEquals(LyricLines.parse(lrc(2)).text(3),l.text(3));
  // Another concert: the words, but not the times.
  l=LyricSource.read("["+row(1,"Ana","Lagu (Live)","",lrc(1))+"]","Ana","LAGU (LIVE AT DEWAN FILHARMONIK)").get(0);assertTrue(l.rival);assertFalse(LyricSource.read("["+row(1,"Ana","Lagu (Live)","",lrc(1))+"]","Ana","LAGU (LIVE)").get(0).rival);
 }
 /** Words that nobody has timed are shown to read, and never move. With times there are also words, and then those with times are taken. */
 @Test @Config(sdk={21,35}) public void wordsWithoutTimesAreShownAndStandStill()throws Exception{
  String words="[Verse]\nsatu kata\ndua kata\n\ntiga kata\nempat kata\nlima kata\nenam kata\n[Chorus] tujuh kata";
  LyricSource.Stats s=new LyricSource.Stats();assertEquals(0,LyricSource.read("["+plain(1,"Ana","Lagu","",words)+"]","Ana","Lagu",s).size());assertEquals(7,s.words.size());assertTrue(s.words.untimed);assertEquals("tujuh kata",s.words.text(6));
  s=new LyricSource.Stats();assertEquals(1,LyricSource.read("["+plain(1,"Ana","Lagu","",words)+","+row(2,"Ana","Lagu","",lrc(1))+"]","Ana","Lagu",s).size());assertNull(s.words);
  s=new LyricSource.Stats();LyricSource.read("["+plain(1,"Budi","Lagu","",words)+"]","Ana","Lagu",s);assertNull("somebody else's",s.words);
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  try(Web w=new Web("200 OK\r\nContent-Type: application/json",("["+plain(1,"Ana","Lagu Tanpa Masa","",words)+"]").getBytes(StandardCharsets.UTF_8))){
   Audio a=radio("ERA",ERA);LyricLines[] up={null};int[] line={-9},how={-9};Lyrics x=new Lyrics(a,new Lyrics.Screen(){public void lyrics(LyricLines y){up[0]=y;}public void line(int i){line[0]=i;}public void state(String t){}public void place(int h){how[0]=h;}});
   a.lyricMode.ear.cursor=1_000_000_000_000L;x.open();a.lyricMode.titles.put("X","before");shadowOf(600);a.lyricMode.titles.put("Ana","Lagu Tanpa Masa");until(()->up[0]!=null);assertTrue(up[0].untimed);
   x.pick(up[0],3);for(int i=0;i<20;i++){a.lyricMode.ear.cursor+=1_000_000L;shadowOf(1000);}assertEquals(LyricSheet.FREE,how[0]);assertEquals(-9,line[0]);assertNotNull(up[0]);
   a.lyricMode.titles.put("Y","");shadowOf(600);assertNull(up[0]);x.close();a.onDestroy();
  }
 }
 @Test public void verifiedArtistAliasDoesNotRelaxVersionOrOtherNames(){
  LyricMatch.Summary s=new LyricMatch.Summary(1,"Ukays","Test title","",180000,true,false);
  for(String a:Arrays.asList("UK'S","U.K's","UKS","Ukays"))assertTrue(LyricMatch.same(a,"Test title",s));
  assertFalse(LyricMatch.same("UKS cover band","Test title",s));
  assertFalse(LyricMatch.same("UKS","Test title (Live)",s));
 }
 @Test public void floatPcmKeepsBufferAndMatchesPcm16Clock(){
  LyricEar e=new LyricEar();List<float[]> got=new ArrayList<>();List<Long> at=new ArrayList<>();
  e.out=(p,t)->{got.add(p);at.add(t);};e.configure(48000,2,4);
  ByteBuffer b=ByteBuffer.allocateDirect(4800*8+4).order(ByteOrder.LITTLE_ENDIAN);b.position(4);
  for(int i=0;i<4800;i++)b.putFloat(.25f).putFloat(-.125f);b.flip();b.position(4);
  e.sample(b,4000000);assertEquals(4,b.position());assertEquals(2,got.size());assertEquals(Arrays.asList(4000000L,4050000L),at);
  for(float[] frame:got)for(int i=0;i<800;i++){assertEquals(.0625f,frame[i],1e-6f);assertEquals(.1875f,frame[800+i],1e-6f);}
  assertTrue(e.supported());e.configure(48000,2,0);assertFalse(e.supported());e.sample(b,4100000);assertEquals(2,got.size());
 }

 /** HLS says how far behind it is; that counts, not the buffer. A plain stream does not say, and there the end of the buffer is about the present. */
 @Test public void theLogsTimeBecomesAPlaceInTheSound(){
  assertEquals(900000L,Lyrics.cue(300000,1000000,20000,5000,420000));
  assertEquals(885000L,Lyrics.cue(300000,1000000,C.TIME_UNSET,5000,420000));
  assertEquals(Long.MIN_VALUE,Lyrics.cue(300000,Long.MIN_VALUE,20000,5000,420000));
  assertEquals(Long.MIN_VALUE,Lyrics.cue(0,1000000,20000,5000,420000));
  assertEquals(Long.MIN_VALUE,Lyrics.cue(300000,1000000,20000,5000,300000+1200001));
 }
 @Test @Config(sdk=35) public void contiguousPtsFromDifferentEpochNeverMix()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("sona",0).edit().putBoolean("lyrics",true).commit();
  Audio a=radio("ERA","https://stream.rcs.revma.com/gs7xxfmbv4uvv");Lyrics l=new Lyrics(a,blind());l.open();
  java.lang.reflect.Field wf=Lyrics.class.getDeclaredField("worker"),vf=Lyrics.class.getDeclaredField("voice");
  wf.setAccessible(true);vf.setAccessible(true);java.util.concurrent.ExecutorService w=(java.util.concurrent.ExecutorService)wf.get(l);
  try{
   LyricEar.Out out=a.lyricMode.ear.out;float[] p=new float[1600];for(int i=0;i<20;i++)out.block(p,i*50000L);
   assertEquals(19,(int)w.submit(()->((LyricVoice)vf.get(l)).size()).get(10,java.util.concurrent.TimeUnit.SECONDS));
   a.lyricMode.ear.clear(); // clock can remain numerically continuous after a flush
   for(int i=20;i<40;i++)out.block(p,i*50000L);
   assertEquals(19,(int)w.submit(()->((LyricVoice)vf.get(l)).size()).get(10,java.util.concurrent.TimeUnit.SECONDS));
  }finally{l.close();a.onDestroy();}
 }
}
