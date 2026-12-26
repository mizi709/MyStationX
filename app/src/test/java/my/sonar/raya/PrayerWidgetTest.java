package my.sonar.raya;
import static org.junit.Assert.*;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
/** Inflates the real RemoteViews and draws them with Android's own graphics. Pictures go to app/build/widget. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=35,qualifiers="w400dp-h800dp-xxhdpi",application=Application.class)
public class PrayerWidgetTest{
 Context c;String raw;
 @Before public void start()throws Exception{
  c=RuntimeEnvironment.getApplication();
  raw=new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");
  Reminders.prefs(c).edit().putBoolean("ms",true).putString("lastRadio","0_era|").putString("radioCard","{\"k\":0,\"t\":\"ERA\",\"u\":\"https://example.org/a\"}").commit();
 }
 static long at(int h,int m){Calendar d=Calendar.getInstance(Times.MY,Locale.US);d.clear();d.set(2026,11,26,h,m);return d.getTimeInMillis();}
 View show(String name,WidgetPlan p,String zone,long now,int w,int h)throws Exception{
  View v=PrayerWidget.build(c,p,zone,now,w,h).apply(c,new FrameLayout(c));
  float d=c.getResources().getDisplayMetrics().density;int pw=Math.round(w*d),ph=Math.round(h*d);
  for(int i=0;i<2;i++){v.measure(View.MeasureSpec.makeMeasureSpec(pw,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(ph,View.MeasureSpec.EXACTLY));v.layout(0,0,pw,ph);}
  Bitmap b=Bitmap.createBitmap(pw,ph,Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
  File f=new File("build/widget/"+name+".png");f.getParentFile().mkdirs();
  try(OutputStream out=new FileOutputStream(f)){b.compress(Bitmap.CompressFormat.PNG,100,out);}
  fits(name,v);return v;
 }
 /** Every visible text must be drawn in full, inside its parent. */
 static void fits(String name,View v){
  if(v.getVisibility()!=View.VISIBLE)return;
  if(v instanceof TextView){
   TextView t=(TextView)v;Layout l=new Layout(t);
   if(t.length()>0&&t.getId()!=R.id.w_place)assertFalse(name+" cuts \""+t.getText()+"\"",l.cut);
  }
  if(v.getParent() instanceof View&&((View)v.getParent()).getHeight()>0)assertTrue(name+" overflows at "+c(v),v.getBottom()<=((View)v.getParent()).getHeight()&&v.getTop()>=0);
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)fits(name,((ViewGroup)v).getChildAt(i));
 }
 static String c(View v){return v.getClass().getSimpleName()+" "+v.getTop()+"-"+v.getBottom()+" of "+((View)v.getParent()).getHeight();}
 static final class Layout{
  final boolean cut;
  Layout(TextView t){android.text.Layout l=t.getLayout();cut=l==null||l.getEllipsisCount(0)>0||l.getLineWidth(0)>t.getWidth()+1||l.getHeight()>t.getHeight()+2;}
 }
 @Test public void pictures()throws Exception{
  int[][] times={{3,20},{6,12},{7,40},{10,30},{14,52},{17,30},{19,5},{19,50},{22,15}};
  for(int[] t:times){
   long now=at(t[0],t[1]);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
   String n=String.format(Locale.US,"%02d%02d",t[0],t[1]);
   show("wide-"+n,p,"KDH04",now,316,167);show("large-"+n,p,"KDH04",now,316,260);show("small-"+n,p,"KDH04",now,150,167);show("strip-"+n,p,"KDH04",now,316,70);
  }
  show("wide-nozone",null,"",at(12,0),316,167);show("small-old",null,"KDH04",at(12,0),150,167);
 }
 @Test public void everySizeFits()throws Exception{
  long now=at(12,30)-2*86400000L;WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  p.hijri="1448-06-26";p.hijriDay=26; // Khamis, 24 Dis and Jamadilakhir: the longest date line
  for(int w:new int[]{110,150,234,235,280,360,410,600})for(int h:new int[]{50,104,110,148,149,150,163,167,234,241,242,300,420})show("sizes-"+w+"x"+h,p,"KDH04",now,w,h);
 }
 @Test @Config(fontScale=1.3f) public void largeTextFits()throws Exception{
  long now=at(18,0);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  show("font-wide",p,"KDH04",now,316,167);show("font-large",p,"KDH04",now,316,260);show("font-small",p,"KDH04",now,150,167);show("font-strip",p,"KDH04",now,316,70);
 }
 @Test public void content()throws Exception{
  long now=at(14,52);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  View v=show("content",p,"KDH04",now,316,167);
  assertEquals("Sabtu, 26 Dis · 16 Rejab 1448H",text(v,R.id.w_date));
  assertEquals("Asar  4:41 PM",text(v,R.id.w_next));
  String[] want={"6:10 AM","1:19 PM","4:41 PM","7:13 PM","8:28 PM"};
  for(int i=0;i<5;i++)assertEquals(want[i],text(v,PrayerWidget.values[i]));
  Chronometer count=v.findViewById(R.id.w_count);
  assertTrue(count.isCountDown());
  assertEquals(109*60000L,count.getBase()-SystemClock.elapsedRealtime(),1500);
  assertTrue(text(v,R.id.w_place).startsWith("KDH04 • "));
 }
 @Test public void afterIshaKeepsTodaysRow()throws Exception{
  String both=Times.join(raw,new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04-2027-01.json")),"UTF-8"),"KDH04",Times.nextMonth(cal(at(20,31)+5*86400000L)));
  long now=at(20,31)+5*86400000L;
  View v=show("isha-3112",WidgetPlan.of(both,"KDH04",now),"KDH04",now,316,167);
  assertEquals("Masuk waktu Isyak",text(v,R.id.w_kicker));
  assertEquals("Subuh esok  6:13 AM",text(v,R.id.w_next));
  assertEquals("6:12 AM",text(v,R.id.w_t0));
 }
 static Calendar cal(long at){Calendar d=Times.now();d.setTimeInMillis(at);return d;}
 @Test public void failedSyncDoesNotLoop(){
  place();Reminders.prefs(c).edit().putString("zone","KDH04").commit();
  android.app.job.JobScheduler jobs=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
  PrayerWidget.draw(c);
  android.app.job.JobInfo job=jobs.getPendingJob(735);
  assertNotNull(job);assertFalse("must wait for a network",job.isRequireDeviceIdle()||job.getMaxExecutionDelayMillis()>0);
  assertEquals(PrayerPlan.PAUSE,job.getInitialBackoffMillis());
  PrayerWidget.draw(c);assertSame("a queued job is not replaced",job,jobs.getPendingJob(735));
  jobs.cancel(735);Reminders.prefs(c).edit().putLong("triedKDH04",System.currentTimeMillis()).commit();
  PrayerWidget.draw(c);assertNull("no new sync right after a failure",jobs.getPendingJob(735));
 }
 /** Alarm for a prayer or midnight must wake the phone; the one that moves the sun must not. */
 @Test public void alarms(){
  long tick=System.currentTimeMillis()+60000,turn=tick+60000;
  PrayerWidget.schedule(c,tick,turn);
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  List<org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm> all=Shadows.shadowOf(am).getScheduledAlarms();
  assertEquals(2,all.size());
  for(org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm x:all){
   boolean t=x.getTriggerAtMs()==turn;assertEquals(t?AlarmManager.RTC_WAKEUP:AlarmManager.RTC,x.getType());assertEquals(t,x.isAllowWhileIdle());
  }
  PrayerWidget.schedule(c,0,0);assertTrue(Shadows.shadowOf(am).getScheduledAlarms().isEmpty());
 }
 @Test public void oldPauseButtonDoesNotStartRadio(){
  for(int i=0;i<2;i++)Robolectric.buildActivity(WidgetRadio.class,new Intent().putExtra("play",false)).create();
  assertNull(Shadows.shadowOf((Application)c).getNextStartedService());
  assertNull(Shadows.shadowOf((Application)c).getNextStartedActivity());
 }
 @Test public void radioComesFromOneSnapshot()throws Exception{
  long now=at(14,52);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  try{
   PrayerWidget.radio=new PrayerWidget.Radio("0_x|","Hot FM",true);
   View v=show("playing",p,"KDH04",now,316,260);
   assertEquals("Hot FM",text(v,R.id.w_station));assertEquals("Radio dibuka",text(v,R.id.w_state));
   assertEquals("Jeda radio, Hot FM",v.findViewById(R.id.w_bar).getContentDescription());
  }finally{PrayerWidget.radio=PrayerWidget.OFF;}
  assertEquals("ERA",text(show("stopped",p,"KDH04",now,316,260),R.id.w_station));
 }
 int place(){
  AppWidgetManager m=AppWidgetManager.getInstance(c);int id=Shadows.shadowOf(m).createWidget(PrayerWidget.class,R.layout.widget_wide);
  Shadows.shadowOf(m).bindAppWidgetId(id,new ComponentName(c,PrayerWidget.class));return id;
 }
 static String text(View v,int id){return ((TextView)v.findViewById(id)).getText().toString();}
 @Test public void providerDrawsAndSchedules()throws Exception{
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  PrayerWidget.draw(c);
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  assertNull("no widget, no alarm",Shadows.shadowOf(am).getNextScheduledAlarm());
  assertFalse(Reminders.needed(c));
  int id=place();
  assertTrue(PrayerWidget.active(c));
  PrayerWidget.draw(c);
  assertNotNull(Shadows.shadowOf(am).getNextScheduledAlarm());
  assertTrue(Reminders.needed(c));
  assertEquals("Zon belum dipilih",text(Shadows.shadowOf(m).getViewFor(id),R.id.w_kicker));
 }
 @Test public void radioButtonStartsLastStation(){
  Robolectric.buildActivity(WidgetRadio.class).create();
  Intent i=Shadows.shadowOf((Application)c).getNextStartedService();
  assertEquals(Audio.class.getName(),i.getComponent().getClassName());
  assertTrue(i.getStringExtra("item").contains("ERA"));assertEquals(Audio.token,i.getStringExtra("auth"));
  Reminders.prefs(c).edit().clear().commit();
  Robolectric.buildActivity(WidgetRadio.class).create();
  assertNull(Shadows.shadowOf((Application)c).getNextStartedService());
  assertEquals(Main.class.getName(),Shadows.shadowOf((Application)c).getNextStartedActivity().getComponent().getClassName());
 }
}
