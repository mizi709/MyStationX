package my.sonar.raya;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import static my.sonar.raya.Library.*;

public class SmartTest {
 public static void main(String[] args)throws Exception{
  int[][] screens={{360,800,0,164},{800,360,0,72},{320,480,0,106},{600,960,0,164},{1024,768,0,160},{960,540,1,104},{1280,720,1,160},{640,360,1,72},{440,460,0,104},{439,639,0,106},{755,640,0,160}};
  for(int[] screen:screens){
   int w=screen[0],h=screen[1];boolean tv=screen[2]==1;
   int banner=Smart.paneHeight(w,h,tv);
   assert banner==screen[3];
   int list=h-banner-9-(tv?21:0)-(tv||w>=755?61:58)-(w>=880?0:65)-(h<460?0:tv?54:60);
   assert list>=100;
  }
  System.out.println("PASS pinned radio height and station viewport budget for 11 phone, tablet, TV and boundary profiles");
  String main=Files.readString(Path.of("app/src/main/java/my/sonar/raya/Main.java"));
  JSONArray heard=new JSONArray();
  JSONObject yuna=new JSONObject().put("id","suria1").put("station","Suria FM").put("track","YUNA • DAN SEBENARNYA").put("time",1000000L);
  JSONObject replay=new JSONObject(yuna.toString()).put("id","suria2").put("track","Yuna  •  Dan Sebenarnya").put("time",1180000L);
  JSONArray legacy=new JSONArray().put(replay).put(yuna);
  JSONArray compact=Smart.recentSongs(legacy,null);
  assert compact.length()==1&&compact.getJSONObject(0).getString("id").equals("suria2");
  assert Smart.recentSongs(new JSONArray().put(yuna),replay).length()==1;
  System.out.println("PASS Suria FM Yuna duplicates after restart and existing 3 minute history pair");
  assert Smart.recentSongs(legacy,new JSONObject(replay.toString()).put("id","other").put("station","ERA")).length()==2;
  assert Smart.recentSongs(legacy,new JSONObject(replay.toString()).put("id","later").put("time",1780001L)).length()==2;
  assert Smart.recentSongs(legacy,new JSONObject(replay.toString()).put("id","edge").put("time",1780000L)).length()==1;
  assert Smart.recentSongs(legacy,new JSONObject(replay.toString()).put("id","song").put("track","Yuna • Other")).length()==2;
  System.out.println("PASS station boundaries, ten minute cutoff and different song retention");
  for(int i=0;i<150;i++){
   heard=Smart.recentSongs(heard,new JSONObject().put("id","track"+i).put("time",i));
   assert heard.length()==Math.min(i+1,50);
   assert heard.getJSONObject(0).getInt("time")==i;
  }
  assert heard.getJSONObject(49).getInt("time")==100;
  heard=Smart.recentSongs(heard,new JSONObject().put("id","track149").put("time",149));
  assert heard.length()==50&&heard.getJSONObject(1).getInt("time")==148;
  System.out.println("PASS newest first, 150 song transitions, 50 record cap and repeated cover delivery");
  for(int m:new int[]{5,10,15,20,30,45,60}){
   assert Smart.shouldPause(m,0,0,true,false);
   assert Smart.shouldPause(m,59999,0,true,false);
   assert !Smart.shouldPause(m,60000,0,true,false);
   assert !Smart.shouldPause(m,-1,0,true,false);
   assert !Smart.shouldPause(m,0,1,true,false);
   assert !Smart.shouldPause(m,0,0,false,false);
   assert !Smart.shouldPause(m,0,0,true,true);
  }
  assert !Smart.shouldPause(0,0,0,true,false);
  System.out.println("PASS prayer pause off, all durations, stale or early trigger, TV, buffering and recovery");
  for(int bits=0;bits<64;bits++){
   boolean ok=Smart.mayResume(10,(bits&1)==0?10:11,(bits&2)==0?15:0,(bits&4)==0?100:120000,(bits&8)==0,(bits&16)!=0,(bits&32)!=0);
   assert ok==(bits==0);
  }
  System.out.println("PASS 64 resume cases for session changes, disabled, late, suppression, sleep timer and route loss");
  String ambient=Files.readString(Path.of("app/src/main/java/my/sonar/raya/Ambient.java"));
  assert ambient.contains("new RadioWave(a,true,a.levels)")&&ambient.contains("removeCallbacks(clock)")&&!ambient.contains("new ExoPlayer");
  assert main.contains("if(ambient!=null)ambient.dismiss()")&&main.contains("Ambient.open(this)");
  System.out.println("PASS source wiring for shared spectrum and ambient cleanup");
  Smart.Idle timer=new Smart.Idle();
  Object station=new Object(),other=new Object();
  assert timer.arm(1000,5,station,false)&&timer.deadline==301000;
  for(int t=1001;t<301000;t+=100)assert !timer.arm(t,5,station,false);
  assert timer.deadline==301000;
  System.out.println("PASS default 5 minutes independent of track, meter and metadata refreshes");
  assert timer.arm(300999,5,station,true)&&timer.deadline==600999;
  assert timer.arm(301000,5,other,false)&&timer.deadline==601000;
  timer.clear();assert timer.deadline==0&&timer.current==null;
  assert timer.arm(400000,5,other,false)&&timer.deadline==700000;
  System.out.println("PASS input at last millisecond, station change and re-entry after pause");
  for(int delay:new int[]{1,3,5,10,15,30,60}){
   assert timer.arm(500000,delay,station,true)&&timer.deadline==500000+delay*60000L;
   assert !timer.arm(500001,0,station,true)&&timer.deadline==0;
   assert !timer.arm(500002,delay,null,false)&&timer.deadline==0;
  }
  System.out.println("PASS seven selectable durations, Off and no station");
  assert main.contains("s.p.isPlaying()")&&main.contains("hasWindowFocus()")&&main.contains("meterClock.removeCallbacks(idleCheck)");
  assert ambient.contains("if(!automatic)return super.dispatchKeyEvent(e)")&&ambient.contains("KeyEvent.ACTION_UP")&&ambient.contains("MotionEvent.ACTION_DOWN)dismiss()");
  System.out.println("PASS source wiring for remote key release, touch dismissal and manual control preservation");
  assert main.indexOf("root.addView(pinned,")>=0&&main.indexOf("root.addView(pinned,")<main.indexOf("root.addView(scroll,");
  assert main.contains("pinned.addView(hero,")&&main.contains("pinned.removeAllViews()")&&main.contains("scroll.addView(body,");
  assert main.contains("controls.addView(heroButton,")&&main.contains("controls.addView(heroStop,");
  System.out.println("PASS source structure: independent pinned container, scroll body and compact transport buttons");
  String raw=Files.readString(Path.of("app/src/main/assets/seed.json"));
  List<Item> stations=unpack(new JSONArray(raw));
  List<Item> picks=Smart.picks(stations,List.of(stations.get(0)),List.of(stations.get(1)),stations.get(2).id());
  assert picks.size()==8;
  for(Item x:picks)assert x.k==0&&!stations.subList(0,3).contains(x);
  assert picks.get(0).g.equals(stations.get(0).g);
  System.out.println("PASS recommendations prioritise affinity and exclude TV, favourites and recent stations");
  for(int bits=0;bits<64;bits++){
   boolean v=Smart.recoverDisplay((bits&1)>0,(bits&2)>0,(bits&4)>0,(bits&8)>0,(bits&16)>0,(bits&32)>0);
   assert v==(bits==23);
  }
  System.out.println("PASS display recovery intent table including pause, suppression and duplicate recovery");
  assert !Smart.expired(0,100)&&!Smart.expired(100,99)&&Smart.expired(100,100)&&Smart.expired(100,180);
  System.out.println("PASS timer disabled, not due, due and late");
  assert Smart.waitOffline(false,true,100,899999)&&!Smart.waitOffline(false,true,100,900100);
  assert !Smart.waitOffline(true,true,100,300)&&!Smart.waitOffline(false,false,100,300);
  System.out.println("PASS offline defer limit, opt-out and network return");
  Smart.Level level=new Smart.Level();level.enabled=true;
  ByteBuffer signal=ByteBuffer.allocate(16000).order(ByteOrder.LITTLE_ENDIAN);
  while(signal.hasRemaining())signal.putShort((short)16384);
  signal.flip();level.sample(signal.asReadOnlyBuffer(),8000,1);
  assert signal.position()==0&&Math.abs(level.rms-.5)<.001;
  float volume=1;
  float first=Smart.gain(1,level.rms);
  assert first>.96f:"One 250 ms tick must be inaudible";
  for(int i=0;i<200;i++)volume=Smart.gain(volume,level.rms);
  assert volume>=.5f&&volume<.52f;
  // Speech-like programme: 1.5 s at -12 dBFS, 1.5 s at -26 dBFS. Gain must not pump with it.
  float g=1,low=2,high=0;
  for(int i=0;i<800;i++){g=Smart.gain(g,(i/6)%2==0?.251f:.0501f);if(i>400){low=Math.min(low,g);high=Math.max(high,g);}}
  assert 20*Math.log10(high/low)<.6:high+" "+low;
  assert Smart.gain(volume,0)==volume&&Smart.gain(volume,.04f)>volume&&Smart.gain(1,.01f)==1;
  System.out.println("PASS RMS detection, bounded attenuation, gentle recovery and silence hold");
  String[] song=Smart.song("","Artist – Song");
  assert song!=null&&Smart.song("","no title")==null;
  assert Smart.song("","https://test.com - news")==null;
  JSONObject row=new JSONObject().put("artistName","artist").put("trackName","song").put("artworkUrl100","https://is1.mzstatic.com/abc.jpg");
  JSONArray rows=new JSONArray().put(row);
  assert !Smart.cover(rows,song).isEmpty();
  assert Smart.cover(rows,new String[]{"Artist","Song (Live)"}).isEmpty();
  row.put("artworkUrl100","https://is1.mzstatic.com.bad.example/wrong");assert Smart.cover(rows,song).isEmpty();
  System.out.println("PASS metadata parsing, exact artwork match, variant and host rejection");
  String[] actual=Smart.song("","ELLY MAZLEIN • BUNGAKU BAKAWALI");
  assert actual!=null;
  JSONObject coverRow=new JSONObject().put("artistName","Elly Mazlein").put("trackName","Bungaku Bakawali");
  String ssl="https://is1-ssl.mzstatic.com/image/thumb/sample/100x100bb.jpg";
  coverRow.put("artworkUrl100",ssl);
  JSONArray albums=new JSONArray().put(coverRow);
  assert Smart.cover(albums,actual).equals(ssl);
  assert Smart.larger(ssl).endsWith("/300x300bb.jpg");
  assert Smart.cover(albums,new String[]{actual[1],actual[0]}).equals(ssl);
  System.out.println("PASS Suria FM artwork in both orders and 300px upgrade");
  for(String bad:new String[]{"http://is1-ssl.mzstatic.com/a","https://is1-ssl.mzstatic.com.bad.example/a","https://is1-ssl.mzstatic.com@bad.example/a"}){coverRow.put("artworkUrl100",bad);assert Smart.cover(albums,actual).isEmpty();}
  System.out.println("PASS reject insecure and spoofed host");
  assert Smart.delay(0,1000)==0&&Smart.delay(2000,3000)==3000&&Smart.delay(2000,6000)==0;
  System.out.println("PASS delayed lookup after rapid change");
  if(args.length==1){
   String live=Smart.cover(new JSONObject(Files.readString(Path.of(args[0]))).getJSONArray("results"),actual);
   if(live.isEmpty())throw new AssertionError();
   System.out.println("LIVE_ART="+Smart.larger(live));
  }
  for(String zone:new String[]{"PLS01","KDH01","WLY01"}){
   String data=Files.readString(Path.of("QA/fixtures/"+zone+".json"));
   Calendar day=Times.now();day.clear();day.set(2026,11,1,0,0);
   for(int n=0;n<31;n++){
    long start=day.getTimeInMillis();
    PrayerPlan.Event event=PrayerPlan.next(data,zone,start,7);
    assert event!=null;
    assert event.id==(zone.equals("PLS01")?6:0);
    PrayerPlan.Event fajr=PrayerPlan.next(data,zone,start,1);
    assert fajr.id==1&&fajr.at>=event.at;
    PrayerPlan.Event maghrib=PrayerPlan.next(data,zone,start,4);
    assert maghrib.id==4&&maghrib.label(true,7).contains("Buka puasa");
    assert PrayerPlan.next(data,zone,start,0)==null;
    assert PrayerPlan.next(data,zone,start,2).id==0;
    long last=start;
    for(int id=1;id<=5;id++){
     PrayerPlan.Event next=PrayerPlan.next(data,zone,last,1);
     assert next.id==id&&next.at>last;
     last=next.at;
    }
    PrayerPlan.Event tomorrow=PrayerPlan.next(data,zone,last,1);
    assert n==30?tomorrow==null:tomorrow.id==1;
    day.add(5,1);
   }
   System.out.println("PASS "+zone+" • 31 days, imsak, Fajr, no sunrise alert, Maghrib merge, midnight, missing next month");
  }
 }
}
