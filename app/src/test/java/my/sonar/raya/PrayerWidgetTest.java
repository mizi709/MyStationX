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
  RemoteViews views=PrayerWidget.build(c,p,zone,now,w,h);View v=views.apply(c,new FrameLayout(c));
  if(!PrayerWidget.autoSize){noAutoSize(v);views.reapply(c,v);}
  float d=c.getResources().getDisplayMetrics().density;int pw=Math.round(w*d),ph=Math.round(h*d);
  for(int i=0;i<2;i++){v.measure(View.MeasureSpec.makeMeasureSpec(pw,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(ph,View.MeasureSpec.EXACTLY));v.layout(0,0,pw,ph);}
  Bitmap b=Bitmap.createBitmap(pw,ph,Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
  File f=new File("build/widget/"+name+".png");f.getParentFile().mkdirs();
  try(OutputStream out=new FileOutputStream(f)){b.compress(Bitmap.CompressFormat.PNG,100,out);}
  fits(name,v);return v;
 }
 /** What Android 5 to 7 do with the same layout: fixed text sizes only. */
 static void noAutoSize(View v){
  if(v instanceof TextView){TextView t=(TextView)v;t.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);t.setTextSize(24);}
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)noAutoSize(((ViewGroup)v).getChildAt(i));
 }
 @Test public void fitsBeforeAndroid8()throws Exception{
  PrayerWidget.autoSize=false;try{everySizeFits();}finally{PrayerWidget.autoSize=true;}
 }
 @Test @Config(fontScale=1.3f) public void largeTextFitsBeforeAndroid8()throws Exception{
  PrayerWidget.autoSize=false;try{largeTextFits();}finally{PrayerWidget.autoSize=true;}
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
  int[][] times={{3,20},{6,12},{6,45},{7,40},{10,30},{14,52},{17,30},{19,5},{19,50},{22,15}};
  for(int[] t:times){
   long now=at(t[0],t[1]);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
   String n=String.format(Locale.US,"%02d%02d",t[0],t[1]);
   show("wide-"+n,p,"KDH04",now,316,167);show("large-"+n,p,"KDH04",now,316,260);show("small-"+n,p,"KDH04",now,150,167);show("row-"+n,p,"KDH04",now,205,167);show("strip-"+n,p,"KDH04",now,316,70);
  }
  show("wide-nozone",null,"",at(12,0),316,167);show("small-old",null,"KDH04",at(12,0),150,167);show("row-old",null,"KDH04",at(12,0),205,167);
 }
 @Test public void everySizeFits()throws Exception{
  long now=at(12,30)-2*86400000L;WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  p.hijri="1448-06-26";p.hijriDay=26; // Khamis, 24 Dis and Jamadilakhir: the longest date line
  for(int w:new int[]{110,150,189,190,205,220,234,235,280,360,410,600})for(int h:new int[]{50,104,110,148,149,150,163,167,234,241,242,300,420})show("sizes-"+w+"x"+h,p,"KDH04",now,w,h);
 }
 @Test @Config(fontScale=1.3f) public void largeTextFits()throws Exception{
  long now=at(18,0);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  show("font-wide",p,"KDH04",now,316,167);show("font-large",p,"KDH04",now,316,260);show("font-small",p,"KDH04",now,150,167);show("font-strip",p,"KDH04",now,316,70);show("font-row",p,"KDH04",now,205,167);
 }
 @Test public void content()throws Exception{
  long now=at(14,52);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);
  View v=show("content",p,"KDH04",now,316,167);
  assertEquals("Sabtu, 26 Dis · 16 Rejab 1448H",text(v,R.id.w_date));
  assertEquals("Asar  4:41 PM",text(v,R.id.w_next));
  String[] want={"6:10","7:23","1:19","4:41","7:13","8:28"};
  for(int i=0;i<6;i++)assertEquals(want[i],text(v,PrayerWidget.line1[i][2]));
  Chronometer count=v.findViewById(R.id.w_count);
  assertTrue(count.isCountDown());
  assertEquals(109*60000L,count.getBase()-SystemClock.elapsedRealtime(),1500);
  assertTrue(text(v,R.id.w_place).startsWith("KDH04 • "));
 }
 /** Between Fajr and Syuruk the widget says how long Fajr lasts, in every size, and then goes on to Dhuhr. */
 @Test public void fajrEndsAtSyuruk()throws Exception{
  for(int[] s:new int[][]{{150,167},{205,167},{316,70},{316,167},{316,260}})for(boolean ms:new boolean[]{true,false}){
   Reminders.prefs(c).edit().putBoolean("ms",ms).commit();String rise=ms?"Syuruk":"Sunrise";
   long now=at(6,45);View v=PrayerWidget.build(c,WidgetPlan.of(raw,"KDH04",now),"KDH04",now,s[0],s[1]).apply(c,new FrameLayout(c));
   assertEquals(ms?"Baki waktu Subuh":"Fajr time remaining",text(v,R.id.w_kicker));assertTrue(text(v,R.id.w_next),text(v,R.id.w_next).startsWith(rise+"  7:2"));
   assertEquals(WidgetPlan.of(raw,"KDH04",now).nextAt-now,((Chronometer)v.findViewById(R.id.w_count)).getBase()-SystemClock.elapsedRealtime(),1500);
   if(s[0]!=150&&s[1]!=70)assertEquals(rise,text(v,R.id.w_cn1));
   now=at(6,12);v=PrayerWidget.build(c,WidgetPlan.of(raw,"KDH04",now),"KDH04",now,s[0],s[1]).apply(c,new FrameLayout(c));
   assertEquals(ms?"Masuk waktu Subuh":"Fajr has begun",text(v,R.id.w_kicker));assertTrue(text(v,R.id.w_next).startsWith(rise));
   now=WidgetPlan.of(raw,"KDH04",now).nextAt;v=PrayerWidget.build(c,WidgetPlan.of(raw,"KDH04",now),"KDH04",now,s[0],s[1]).apply(c,new FrameLayout(c));
   assertEquals(ms?"Seterusnya":"Next prayer",text(v,R.id.w_kicker));assertEquals((ms?"Zohor":"Dhuhr")+"  1:19 PM",text(v,R.id.w_next));
  }
 }
 @Test public void afterIshaKeepsTodaysRow()throws Exception{
  String both=Times.join(raw,new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04-2027-01.json")),"UTF-8"),"KDH04",Times.nextMonth(cal(at(20,31)+5*86400000L)));
  long now=at(20,31)+5*86400000L;
  View v=show("isha-3112",WidgetPlan.of(both,"KDH04",now),"KDH04",now,316,167);
  assertEquals("Masuk waktu Isyak",text(v,R.id.w_kicker));
  assertEquals("Subuh esok  6:13 AM",text(v,R.id.w_next));
  assertEquals("6:12",text(v,R.id.w_ct0));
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
 List<org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm> alarms(){return Shadows.shadowOf((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms();}
 static final org.robolectric.shadows.ShadowNotificationManager notes(Context c){return Shadows.shadowOf((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE));}
 /** Alerts on 26 December in KDH04: Imsak 6:00, Subuh 6:10, Asar 4:41 PM.  */
 void alertDay(int flags,int h,int m){
  Shadows.shadowOf((Application)c).grantPermissions("android.permission.POST_NOTIFICATIONS");
  Reminders.prefs(c).edit().putString("monthKDH04",raw).putLong("updatedKDH04",at(h,m)).commit();
  clock(h,m,0);Reminders.choose(c,"KDH04",flags);Reminders.schedule(c);assertNull("nothing announced at set-up",shown());
 }
 static long up;
 /** Time passes: the clock and the uptime counter move together. */
 static void clock(int h,int m,int s){long t=at(h,m)+s*1000L;up+=t-Reminders.clock.now();correct(h,m,s);}
 /** Only the clock is changed. */
 static void correct(int h,int m,int s){long t=at(h,m)+s*1000L,u=up;Reminders.clock=()->t;Reminders.uptime=()->u;}
 static void boot(Context c,int n){android.provider.Settings.Global.putInt(c.getContentResolver(),"boot_count",n);}
 @Before public void firstBoot(){boot(RuntimeEnvironment.getApplication(),1);}
 @After public void realClock(){Reminders.clock=System::currentTimeMillis;Reminders.uptime=android.os.SystemClock::elapsedRealtime;}
 /** Title of the alert now showing, then clears it. */
 String shown(){
  Notification n=notes(c).getNotification(731);((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancelAll();
  return n==null?null:n.extras.getString(Notification.EXTRA_TITLE);
 }
 long doze(){for(org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm x:alarms())if(x.isAllowWhileIdle())return x.getTriggerAtMs();return 0;}
 @Test public void redrawBeforeTheAlarmKeepsTheAlert(){
  place();alertDay(1,16,40);
  assertEquals(at(16,41),doze());
  clock(16,41,1);PrayerWidget.draw(c);
  assertEquals("Asar",shown());assertEquals(at(19,13),doze());
  Reminders.schedule(c);assertNull("the late alarm finds nothing new",shown());
  clock(19,13,0);Reminders.schedule(c);assertEquals("Maghrib",shown());
  PrayerWidget.draw(c);assertNull(shown());
 }
 @Test public void lateAlarmDoesNotLoseTheNextAlert(){
  alertDay(3,5,50);assertEquals(at(6,0),doze());
  clock(6,11,0);Reminders.schedule(c);assertEquals("Subuh",shown());assertEquals(at(13,19),doze());
 }
 @Test public void repeatedAndOldAlarmsAreSilent(){
  alertDay(3,5,50);
  clock(6,0,0);Reminders.schedule(c);assertEquals("Imsak",shown());
  clock(6,10,0);Reminders.schedule(c);assertEquals("Subuh",shown());
  for(int i=0;i<3;i++){clock(6,11+i,0);Reminders.schedule(c);assertNull(shown());}
 }
 @Test public void lateAlertPolicy(){
  alertDay(1,16,40);clock(16,55,59);Reminders.schedule(c);assertEquals("shown while under 15 minutes old","Asar",shown());
 }
 @Test public void tooLateIsSilentButStillPlansTheNext(){
  alertDay(1,16,40);clock(16,57,0);Reminders.schedule(c);assertNull(shown());assertEquals(at(19,13),doze());
 }
 String text(){return notes(c).getNotification(731).extras.getString(Notification.EXTRA_TEXT);}
 @Test public void changedSettings(){
  alertDay(1,16,45);
  Reminders.choose(c,"KDH04",3);Reminders.schedule(c);assertNull("not for a prayer already begun",shown());
  // Changed at 4:40, but the worker only runs at 4:42.
  Reminders.prefs(c).edit().clear().putString("monthKDH04",raw).commit();
  clock(16,40,0);Reminders.choose(c,"KDH04",1);clock(16,42,0);Reminders.schedule(c);assertEquals("Asr",shown());
 }
 @Test public void changeKeepsAnAlertAlreadyDue(){
  alertDay(1,16,40);clock(16,42,0);Reminders.choose(c,"KDH04",3);assertEquals("Asar",shown());
  Reminders.schedule(c);assertNull(shown());
 }
 @Test public void updateFrom086(){
  Shadows.shadowOf((Application)c).grantPermissions("android.permission.POST_NOTIFICATIONS");
  Reminders.prefs(c).edit().putString("zone","KDH04").putString("monthKDH04",raw).putInt("alerts",1).putLong("notifiedAt",at(13,19)).commit();
  clock(16,42,0);Reminders.schedule(c);assertEquals("due during the update","Asar",shown());
  Reminders.schedule(c);assertNull(shown());assertFalse(Reminders.prefs(c).contains("notifiedAt"));
  Reminders.prefs(c).edit().remove("alertDone").putLong("notifiedAt",at(16,41)).commit();
  Reminders.schedule(c);assertNull("0.8.6 had already shown it",shown());
 }
 /**
  * The clock is corrected after alerts are turned on, on Android with and without its own restart count, and with and
  * without a schedule in between. Fast: 4:44 becomes 4:36 and Asar at 4:41 is still to come. Slow: it already began.
  */
 @Test @Config(sdk={21,23,24,34,35}) public void clockCorrectedAfterChoice(){
  for(int seen=0;seen<2;seen++){
   fresh();alertDay(1,16,44);
   correct(16,36,0);if(seen==1)Reminders.schedule(c);assertNull(shown());
   clock(16,41,0);Reminders.schedule(c);assertEquals("Asar",shown());
   clock(16,42,0);Reminders.schedule(c);assertNull(shown());
   fresh();alertDay(1,16,36);
   correct(16,44,0);if(seen==1)Reminders.schedule(c);assertNull(shown());
   clock(16,45,0);Reminders.schedule(c);assertNull("Asar began before the choice",shown());
   clock(19,13,0);Reminders.schedule(c);assertEquals("Maghrib",shown());
  }
 }
 void fresh(){Reminders.prefs(c).edit().clear().putBoolean("ms",true).commit();}
 /** The phone starts again: a new boot number and an uptime counter from the beginning. */
 void restart(int number)throws Exception{
  PrayerClockTest.newProcess();up=20000;long u=up;Reminders.uptime=()->u;boot(c,number);
  int before=Reminders.prefs(c).getInt("boots",0);
  c.sendBroadcast(new Intent(Intent.ACTION_BOOT_COMPLETED).setClass(c,Reminders.class));
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  PrayerClockTest.drain();
  assertEquals(before+1,Reminders.prefs(c).getInt("boots",0));
 }
 @Test @Config(sdk={21,23,24,34,35}) public void restartThenCorrection()throws Exception{
  // Corrected after the restart, and nothing runs until the prayer itself.
  fresh();alertDay(1,16,38);restart(2);
  correct(16,30,0);clock(16,41,0);Reminders.schedule(c);assertEquals("Asar",shown());
  // Chosen on a fast clock, restarted, then corrected.
  fresh();alertDay(1,16,44);restart(3);
  correct(16,36,0);clock(16,41,0);Reminders.schedule(c);assertEquals("Asar",shown());
  // The clock is already right when the phone starts.
  fresh();alertDay(1,16,44);correct(16,36,0);restart(4);
  clock(16,41,0);Reminders.schedule(c);assertEquals("Asar",shown());
  // An ordinary restart neither loses nor repeats anything.
  restart(5);assertNull(shown());clock(19,13,0);Reminders.schedule(c);assertEquals("Maghrib",shown());
  restart(6);assertNull(shown());
 }
 @Test public void turningOffIsSilentAtOnce(){
  alertDay(1,16,40);clock(16,42,0);Reminders.choose(c,"KDH04",0);assertNull(shown());Reminders.schedule(c);assertNull(shown());
  clock(16,43,0);Reminders.choose(c,"KDH04",1);Reminders.schedule(c);assertNull(shown());
 }
 @Test public void clockSteps(){
  alertDay(1,16,40);clock(16,41,1);Reminders.schedule(c);assertEquals("Asar",shown());
  correct(16,40,59);Reminders.schedule(c);clock(16,41,2);Reminders.schedule(c);assertNull("a small correction does not repeat it",shown());
  correct(13,0,0);Reminders.schedule(c);clock(13,19,0);Reminders.schedule(c);assertEquals("a large step back starts again","Zohor",shown());
 }
 /** Callers wait at the lock in any order while the clock passes Asar; the time is read inside, so one alert results. */
 @Test public void delayedCallersShowOneAlert()throws Exception{
  alertDay(1,16,40);
  java.util.concurrent.atomic.AtomicLong time=new java.util.concurrent.atomic.AtomicLong(at(16,41)-20);Reminders.clock=time::incrementAndGet;Reminders.uptime=time::get;
  List<Thread> all=new ArrayList<>();for(int i=0;i<40;i++){Thread t=new Thread(()->Reminders.schedule(c));all.add(t);t.start();}
  for(Thread t:all)t.join();
  assertEquals(1,Shadows.shadowOf((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).getAllNotifications().size());
  assertEquals(at(16,41),Reminders.prefs(c).getLong("alertDone",0));
  assertEquals("Asar",shown());Reminders.schedule(c);assertNull(shown());
 }
 @Test public void imsakAloneEndsAtFajr(){
  alertDay(2,5,50);clock(6,9,0);Reminders.schedule(c);
  assertTrue(text(),text().endsWith("lewat 9 min"));assertEquals("Imsak",shown());
  Reminders.prefs(c).edit().putLong("alertDone",0).commit();
  clock(6,11,0);Reminders.schedule(c);assertNull(shown());
 }
 @Test public void turnedOffStopsItsAlarms(){
  place();alertDay(0,16,40);PrayerWidget.draw(c);assertFalse(alarms().isEmpty());
  PrayerWidget.enable(c,false);PrayerWidget.draw(c);assertFalse(PrayerWidget.active(c));assertTrue(alarms().isEmpty());
  PrayerWidget.enable(c,true);PrayerWidget.draw(c);assertTrue(PrayerWidget.active(c));assertFalse(alarms().isEmpty());
 }
 @Test public void withoutExactPermissionStillPlans(){
  org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(false);
  try{alertDay(1,16,40);assertEquals(at(16,41),doze());clock(16,49,0);Reminders.schedule(c);assertEquals("Asar",shown());}
  finally{org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true);}
 }
 /** From Android 13 on nobody has to allow it. Without it Android may come an hour late, and the launcher counts on below zero. */
 @Test @Config(sdk={31,33,35}) public void exactAlarmsNeedNoPermissionFromTheUser()throws Exception{
  List<String> asked=Arrays.asList(c.getPackageManager().getPackageInfo(c.getPackageName(),android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions);
  assertTrue(asked.contains("android.permission.USE_EXACT_ALARM"));assertEquals("Android 12 has only this one",Build.VERSION.SDK_INT<33,asked.contains("android.permission.SCHEDULE_EXACT_ALARM"));
 }
 /** The owner saw Isha at -33. All seven changes of a day go the same way: called on the minute, and then it counts to the next. */
 @Test public void everyChangeIsCalledOnTheMinuteAndCountsOn()throws Exception{
  org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true); // Robolectric does not look at the permission
  place();Reminders.prefs(c).edit().putString("zone","KDH04").putString("monthKDH04",raw).putLong("updatedKDH04",at(0,0)).commit();clock(0,0,0);PrayerWidget.draw(c);
  WidgetPlan day=WidgetPlan.of(raw,"KDH04",at(0,0));
  for(int n=0;n<6;n++){
   long when=WidgetPlan.at(calendar(),day.times[n]);assertEquals(WidgetPlan.bm[n],when,doze());
   org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm a=null;for(org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm x:alarms())if(x.isAllowWhileIdle())a=x;
   assertEquals("exact",0,a.getWindowLengthMs());Intent call=Shadows.shadowOf(a.operation).getSavedIntent();assertEquals(when,call.getLongExtra("due",0));
   int m=PrayerMath.minutes(day.times[n]);clock(m/60,m%60,n==5?33:0);new Reminders().onReceive(c,call);for(int i=0;i<200&&doze()==when;i++)Thread.sleep(20);
   WidgetPlan now=WidgetPlan.of(raw,"KDH04",Reminders.clock.now());assertTrue(WidgetPlan.bm[n]+" counts to the next",now.nextAt>Reminders.clock.now());assertTrue(doze()>Reminders.clock.now());
  }
  String s=WidgetSetup.report(c);assertTrue(s,s.contains("Exact alarms: yes")&&s.contains("came 33 s late"));
 }
 private static Calendar calendar(){Calendar d=Calendar.getInstance(Times.MY,Locale.US);d.setTimeInMillis(at(0,0));return d;}
 /** Alerts and widget share one Doze alarm; the one that moves the sun never wakes the phone. */
 @Test public void oneDozeAlarm()throws Exception{
  Calendar day=Times.now();
  org.json.JSONObject month=new org.json.JSONObject(raw);org.json.JSONArray rows=month.getJSONArray("prayerTime");
  String[] names={"Jan","Feb","Mac","Apr","Mei","Jun","Jul","Ogo","Sep","Okt","Nov","Dis"};
  for(int i=0;i<3;i++,day.add(5,1))rows.getJSONObject(i).put("date",String.format(Locale.US,"%02d-%s-%d",day.get(5),names[day.get(2)],day.get(1)));
  for(int flags:new int[]{0,1,7}){
   Reminders.prefs(c).edit().putLong("alertDone",System.currentTimeMillis()).putString("zone","KDH04").putString("monthKDH04",month.toString()).putInt("alerts",flags).commit();
   Shadows.shadowOf((Application)c).grantPermissions("android.permission.POST_NOTIFICATIONS");
   if(flags==0)place();
   PrayerWidget.draw(c);
   long now=System.currentTimeMillis(),turn=WidgetPlan.of(month.toString(),"KDH04",now).turn;
   int doze=0;
   for(org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm x:alarms()){
    if(!x.isAllowWhileIdle()){assertEquals(AlarmManager.RTC,x.getType());continue;}
    doze++;assertEquals(AlarmManager.RTC_WAKEUP,x.getType());
    PrayerPlan.Event e=PrayerPlan.next(month.toString(),"KDH04",now,flags);
    assertEquals(e==null?turn:Math.min(turn,e.at),x.getTriggerAtMs());
    assertEquals(e!=null&&e.at<=turn?e.at:-1,Shadows.shadowOf(x.operation).getSavedIntent().getLongExtra("at",9));
   }
   assertEquals("flags "+flags,1,doze);assertEquals(2,alarms().size());
  }
 }
 @Test public void oldPauseTokenStaysPause()throws Exception{
  long now=at(14,52);WidgetPlan p=WidgetPlan.of(raw,"KDH04",now);View old;
  try{PrayerWidget.radio=new PrayerWidget.Radio("0_x|","Hot FM",true);old=PrayerWidget.build(c,p,"KDH04",now,316,167).apply(c,new FrameLayout(c));}
  finally{PrayerWidget.radio=PrayerWidget.OFF;}
  View fresh=PrayerWidget.build(c,p,"KDH04",now,316,167).apply(c,new FrameLayout(c));
  old.findViewById(R.id.w_radio).performClick();
  assertEquals(WidgetRadio.PAUSE,Shadows.shadowOf((Application)c).getNextStartedActivity().getAction());
  fresh.findViewById(R.id.w_radio).performClick();
  assertEquals(WidgetRadio.PLAY,Shadows.shadowOf((Application)c).getNextStartedActivity().getAction());
 }
 String today()throws Exception{
  String[] names={"Jan","Feb","Mac","Apr","Mei","Jun","Jul","Ogo","Sep","Okt","Nov","Dis"};Calendar d=Times.now();
  org.json.JSONObject m=new org.json.JSONObject(raw);m.getJSONArray("prayerTime").getJSONObject(0).put("date",String.format(Locale.US,"%02d-%s-%d",d.get(5),names[d.get(2)],d.get(1)));
  return m.toString();
 }
 @Test public void twoJobsDownloadOnce()throws Exception{
  String reply=today();java.util.concurrent.CountDownLatch in=new java.util.concurrent.CountDownLatch(1),go=new java.util.concurrent.CountDownLatch(1);
  java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
  PrayerSync.Task a=new PrayerSync.Task(c,735,"KDH04"),b=new PrayerSync.Task(c,734,"KDH04");
  Thread t=new Thread(()->a.run((u,f)->{calls.incrementAndGet();in.countDown();go.await();if(f!=null)throw new IOException();return reply;}));
  t.start();in.await();
  PrayerFetch.Net never=(u,f)->{throw new AssertionError("second download");};
  assertFalse("the periodic job leaves it to the first",b.run(never));
  go.countDown();t.join();
  assertEquals(reply,Reminders.prefs(c).getString("monthKDH04",""));assertTrue(PrayerSync.running.isEmpty());
  assertFalse("fresh data is not fetched again",new PrayerSync.Task(c,734,"KDH04").run(never));
  assertFalse("not within 15 minutes, even as a one-off",new PrayerSync.Task(c,735,"KDH04").run(never));
 }
 @Test public void stoppedJobSavesNothing()throws Exception{
  String reply=today();PrayerSync.Task a=new PrayerSync.Task(c,735,"KDH04");
  a.run((u,f)->{a.stop();return reply;});
  assertFalse(Reminders.prefs(c).contains("monthKDH04"));assertFalse(Reminders.prefs(c).contains("updatedKDH04"));
  assertTrue(PrayerSync.running.isEmpty());
 }
 /** A real socket that never answers: stop() must end the read long before its 12 second timeout. */
 @Test(timeout=9000) public void stopClosesTheConnection()throws Exception{
  try(java.net.ServerSocket s=new java.net.ServerSocket(0,5,java.net.InetAddress.getByName("127.0.0.1"))){
   PrayerSync.Task a=new PrayerSync.Task(c,735,"KDH04");
   Thread t=new Thread(()->a.run((u,f)->a.read("http://127.0.0.1:"+s.getLocalPort()+"/",f)));
   t.start();s.accept();Thread.sleep(300);
   long began=System.nanoTime();a.stop();t.join();
   assertTrue((System.nanoTime()-began)/1000000<4000);
   assertFalse(Reminders.prefs(c).contains("monthKDH04"));
  }
 }
 @Test public void oldPauseButtonDoesNotStartRadio(){
  for(int i=0;i<2;i++)Robolectric.buildActivity(WidgetRadio.class,new Intent(WidgetRadio.PAUSE)).create();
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
