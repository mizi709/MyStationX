package my.sonar.raya;
import android.content.SharedPreferences;
import android.os.SystemClock;
import static my.sonar.raya.Library.*;

final class RadioBreak implements SharedPreferences.OnSharedPreferenceChangeListener {
 final PlayerTools tools;
 final Audio a;
 final SharedPreferences p;
 int generation, ticket;
 long next, until;
 String zone="",label="";
 boolean privateAtStart;
 final Runnable clock=this::check;
 final Runnable finish=this::finish;
 RadioBreak(PlayerTools owner){
  tools=owner;a=tools.a;p=tools.prefs;
  p.registerOnSharedPreferenceChangeListener(this);
 }
 public void onSharedPreferenceChanged(SharedPreferences prefs,String key){
  if(key==null||"pauseMinutes".equals(key)||"zone".equals(key)){cancel();plan();}
  else if(key.equals("month"+zone))plan();
 }
 void cancel(){
  generation++;next=0;until=0;label="";a.lyricCar.held=false;
  tools.ui.removeCallbacks(clock);tools.ui.removeCallbacks(finish);
  if(a.item!=null)a.changed();
 }
 void close(){p.unregisterOnSharedPreferenceChangeListener(this);cancel();}
 void plan(){
  int id=++generation;tools.ui.removeCallbacks(clock);next=0;
  zone=p.getString("zone","");
  if(a!=Audio.live||a.item==null||a.item.k!=0||!a.desired||zone.isEmpty()||p.getInt("pauseMinutes",0)==0)return;
  String z=zone,raw=p.getString("month"+z,"");long start=System.currentTimeMillis();
  io.execute(()->{
   PrayerPlan.Event ev=null;
   try{ev=PrayerPlan.next(raw,z,start,1);}catch(Exception ignored){}
   final PrayerPlan.Event e=ev;
   tools.ui.post(()->{
    if(id!=generation||a!=Audio.live||!a.desired)return;
    if(e==null){tools.ui.postDelayed(clock,900000L);return;}
    next=e.at;label=e.label(ms,1);check();
   });
  });
 }
 void check(){
  if(a!=Audio.live||a.item==null||!a.desired)return;
  long now=System.currentTimeMillis();
  if(next==0){plan();return;}
  if(next>now){tools.ui.postDelayed(clock,Math.min(next-now,60000L));return;}
  int mins=p.getInt("pauseMinutes",0);
  if(!Smart.shouldPause(mins,now-next,a.item.k,a.p.isPlaying(),a.recovering)){
   plan();return;
  }
  rest(mins,label);
 }
 void rest(int mins,String name){
  privateAtStart=tools.privateRoute();
  boolean car=a.lyricCar.used;a.pause();a.lyricCar.held=car; // pressed in a car: see finish()
  ticket=a.version;until=SystemClock.elapsedRealtime()+mins*60000L;label=name;
  tools.ui.postDelayed(finish,30000L);a.changed();
 }
 void finish(){
  long now=SystemClock.elapsedRealtime();
  if(a!=Audio.live||until==0)return;
  if(now<until){tools.ui.postDelayed(finish,Math.min(30000L,until-now));return;}
  boolean allowed=Smart.mayResume(ticket,a.version,p.getInt("pauseMinutes",0),now-until,
    a.item!=null&&a.item.k==0&&!a.desired&&!a.recovering&&a.p.getPlaybackSuppressionReason()==0,
    Smart.expired(tools.until,now),privateAtStart&&!tools.privateRoute());
  boolean car=a.lyricCar.held;cancel();
  if(allowed){a.resume();if(car)a.lyricCar.resumed();}
 }
 String status(){
  java.util.Calendar end=java.util.Calendar.getInstance();
  end.setTimeInMillis(System.currentTimeMillis()+Math.max(0,until-SystemClock.elapsedRealtime()));
  return label+(ms?"  •  Sambung ":"  •  Resume ")+PrayerMath.clock(end.get(11),end.get(12));
 }
}
