package my.sonar.raya;
import static my.sonar.raya.PrayerWidgetTest.*;
import static org.junit.Assert.*;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
/**
 * Prayer alerts while the phone restarts and its clock is corrected, on every kind of Android the app supports.
 * No test waits for real time: the clock and the uptime counter are set by hand, and the receiver's worker is held back
 * by the lock it needs, so each order of events is exact.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={21,23,24,34,35},application=Application.class)
public class PrayerClockTest{
 Context c;String raw;int number;
 @Before public void start()throws Exception{
  c=RuntimeEnvironment.getApplication();raw=new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");
  Shadows.shadowOf((Application)c).grantPermissions("android.permission.POST_NOTIFICATIONS");
  quiet();number=1;boot(c,number);newProcess();
 }
 @After public void end()throws Exception{
  drain();Reminders.clock=System::currentTimeMillis;Reminders.uptime=SystemClock::elapsedRealtime;
 }
 /** What a new process forgets. */
 static void newProcess(){Reminders.started.set(null);Reminders.bound=false;}
 /**
  * Waits for background work of the app that this test did not start on purpose, here or in an earlier test. A simulated
  * restart must not overtake it: on a phone no thread outlives a restart.
  */
 static void quiet()throws Exception{
  for(Thread t:Thread.getAllStackTraces().keySet())if(t.getName().equals("PrayerWidget"))t.join();
  CyclicBarrier all=new CyclicBarrier(4);
  for(int i=0;i<3;i++)Library.io.execute(()->{try{all.await();}catch(Exception e){throw new RuntimeException(e);}});
  all.await(60,TimeUnit.SECONDS);drain();
 }
 static void drain()throws Exception{Reminders.worker.submit(()->{}).get();}
 static void set(long wall,long run){Reminders.clock=()->wall;Reminders.uptime=()->run;up=run;}
 static void pass(long ms){set(Reminders.clock.now()+ms,up+ms);}
 static void correct(long wall){set(wall,up);}
 static long s(int h,int m,int s,int ms){return at(h,m)+s*1000L+ms;}
 void choose(int h,int m,int flags){
  Reminders.prefs(c).edit().clear().putBoolean("ms",true).putString("monthKDH04",raw).commit();
  set(at(h,m),3600000);Reminders.choose(c,"KDH04",flags);Reminders.schedule(c);none();
 }
 void send(String action){
  c.sendBroadcast(new Intent(action).setClass(c,Reminders.class));Shadows.shadowOf(Looper.getMainLooper()).idle();
 }
 /** Android starts: the uptime counter begins again, and nothing of the app is in memory. */
 void powerOn(long run){newProcess();boot(c,++number);set(Reminders.clock.now(),run);}
 void restart()throws Exception{powerOn(20000);send(Intent.ACTION_BOOT_COMPLETED);drain();}
 String shown(){
  NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  Notification x=notes(c).getNotification(731);n.cancelAll();return x==null?null:x.extras.getString(Notification.EXTRA_TITLE);
 }
 void none(){assertNull(shown());}
 void one(String name){Reminders.schedule(c);assertEquals(name,shown());Reminders.schedule(c);none();}
 /** The record must describe the present start of the phone, and place the choice where it belongs on this clock. */
 void consistent(long since){
  SharedPreferences p=Reminders.prefs(c);
  assertEquals(Reminders.boot(c),p.getInt("alertBoot",-1));
  assertEquals(since,Reminders.clock.now()-(up-p.getLong("alertUp",0)),0);
  assertEquals(since,p.getLong("alertSince",0),999);
 }
 // The clock is corrected after BOOT_COMPLETED arrived and before its worker ran.
 @Test public void correctedBackBeforeTheFirstWorker()throws Exception{
  for(int other=0;other<2;other++){
   choose(16,44,1);powerOn(60000);correct(at(16,45));
   synchronized(Reminders.class){ // the worker is waiting
    int boots=Reminders.prefs(c).getInt("boots",0);
    send(Intent.ACTION_BOOT_COMPLETED);correct(s(16,40,59,900));pass(200);
    assertEquals("the main thread writes nothing",boots,Reminders.prefs(c).getInt("boots",0));
    if(other==1)Reminders.schedule(c); // someone else gets in first
   }
   drain();assertEquals("Asar",shown());consistent(s(16,39,59,900));Reminders.schedule(c);none();
   pass(at(19,13)-Reminders.clock.now());one("Maghrib");
  }
 }
 @Test public void correctedForwardBeforeTheFirstWorker()throws Exception{
  for(int other=0;other<2;other++){
   choose(16,36,1);powerOn(60000);correct(at(16,37));
   synchronized(Reminders.class){
    send(Intent.ACTION_BOOT_COMPLETED);correct(at(16,44));pass(200);
    if(other==1)Reminders.schedule(c);
   }
   drain();none();consistent(at(16,43));Reminders.schedule(c);none();
   pass(at(19,13)-Reminders.clock.now());one("Maghrib");
  }
 }
 @Test public void firstWorkerRunsAtThePrayerItself()throws Exception{
  choose(16,44,1);powerOn(60000);
  synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);correct(at(16,36));pass(300000);}
  drain();assertEquals("Asar",shown());Reminders.schedule(c);none();
 }
 @Test public void timeSetWhileTheBootWorkerWaits()throws Exception{
  choose(16,44,1);powerOn(60000);
  synchronized(Reminders.class){
   send(Intent.ACTION_BOOT_COMPLETED);correct(at(16,36));send(Intent.ACTION_TIME_CHANGED);
   correct(at(16,39));send(Intent.ACTION_TIME_CHANGED);pass(120000);send(Reminders.FIRE);
  }
  drain();assertEquals("Asar",shown());consistent(at(16,39));Reminders.schedule(c);none();
 }
 // The phone restarts, with corrections once the first schedule is done.
 @Test public void correctedAfterChoice(){
  for(int seen=0;seen<2;seen++){
   choose(16,44,1);correct(at(16,36));if(seen==1)Reminders.schedule(c);none();
   pass(300000);one("Asar");pass(at(19,13)-Reminders.clock.now());one("Maghrib");
   choose(16,36,1);correct(at(16,44));if(seen==1)Reminders.schedule(c);none();
   Reminders.schedule(c);none();pass(at(19,13)-Reminders.clock.now());one("Maghrib");
  }
 }
 @Test public void correctedAfterTheFirstWorker()throws Exception{
  choose(16,44,1);restart();none();correct(at(16,36));pass(300000);one("Asar");
  choose(16,36,1);restart();none();correct(at(16,44));Reminders.schedule(c);none();consistent(at(16,44));
  pass(at(19,13)-Reminders.clock.now());one("Maghrib");
 }
 @Test public void restartsAloneChangeNothing()throws Exception{
  choose(16,36,1);
  for(int i=0;i<5;i++){pass(30000);restart();none();consistent(at(16,36));}
  pass(at(16,41)-Reminders.clock.now());one("Asar");
  for(int i=0;i<5;i++){restart();none();}
  pass(at(19,13)-Reminders.clock.now());restart();assertEquals("Maghrib",shown());restart();none();
 }
 /** Killed after the worker wrote its record: a later process still measures the correction. */
 @Test public void newProcessAfterTheRecord()throws Exception{
  choose(16,44,1);restart();newProcess();correct(at(16,36));newProcess();pass(300000);one("Asar");
 }
 /** Killed before the worker could write: the correction is unknown, but the record is sound and later alerts are right. */
 @Test public void newProcessBeforeTheRecord()throws Exception{
  choose(16,44,1);powerOn(60000);
  synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);newProcess();}
  drain();none();correct(at(16,36));Reminders.schedule(c);
  pass(300000);one("Asar");pass(at(19,13)-Reminders.clock.now());one("Maghrib");
 }
 /** Alerts chosen, and the clock corrected, before a slow phone announces that it has started. */
 @Test public void chosenBeforeBootCompleted()throws Exception{
  choose(13,30,2);powerOn(20000);correct(at(16,44));Reminders.choose(c,"KDH04",5);Reminders.schedule(c);none();
  correct(at(16,36));send(Intent.ACTION_BOOT_COMPLETED);drain();none();pass(300000);one("Asar");
  choose(13,30,2);powerOn(20000);correct(at(16,36));Reminders.choose(c,"KDH04",1);Reminders.schedule(c);none();
  correct(at(16,44));send(Intent.ACTION_BOOT_COMPLETED);drain();none();consistent(at(16,44));
 }
 @Test public void repeatedBootBroadcast()throws Exception{
  choose(16,44,1);powerOn(60000);
  synchronized(Reminders.class){
   send(Intent.ACTION_BOOT_COMPLETED);correct(at(16,36));send(Intent.ACTION_BOOT_COMPLETED);
  }
  drain();send(Intent.ACTION_BOOT_COMPLETED);drain();none();pass(300000);one("Asar");
 }
 /** Android 7 and newer count restarts; older ones, or a phone that hides the count, use the app's own. */
 @Test public void whichCountIsUsed()throws Exception{
  choose(16,36,1);number=41;restart();
  assertEquals(1,Reminders.prefs(c).getInt("boots",0));
  assertEquals(Build.VERSION.SDK_INT<24?1:42,Reminders.boot(c));
  boot(c,-1);assertEquals(1,Reminders.boot(c));
  choose(16,44,1);powerOn(60000);boot(c,-1); // the count disappears
  synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);correct(at(16,36));}
  drain();pass(300000);one("Asar");
 }
 @Test public void bootWithoutAnyChoice()throws Exception{
  Reminders.prefs(c).edit().clear().commit();set(at(16,45),3600000);restart();none();
  assertFalse(Reminders.prefs(c).contains("alertSince"));
 }
 // What must not change.
 @Test public void updateFrom086WithRestart()throws Exception{
  for(int told=0;told<2;told++){
   Reminders.prefs(c).edit().clear().putBoolean("ms",true).putString("monthKDH04",raw).putString("zone","KDH04").putInt("alerts",1).putLong("notifiedAt",told==1?at(16,41):at(13,19)).commit();
   set(at(16,42),3600000);send(Intent.ACTION_MY_PACKAGE_REPLACED);drain();assertEquals(told==1?null:"Asar",shown());
   restart();none();pass(at(19,13)-Reminders.clock.now());one("Maghrib");
  }
 }
 @Test public void lateBoundary(){
  choose(16,36,1);pass(s(16,55,59,999)-Reminders.clock.now());one("Asar");
  choose(16,36,1);pass(at(16,56)-Reminders.clock.now());Reminders.schedule(c);none();
 }
 @Test public void rollbackBoundary(){
  // Exactly 15 minutes back from the prayer shown keeps the record; a second more plans the day again.
  choose(16,36,1);pass(300000);one("Asar");correct(at(16,26));Reminders.schedule(c);none();pass(900000);Reminders.schedule(c);none();
  choose(16,36,1);pass(300000);one("Asar");correct(s(16,25,59,0));Reminders.schedule(c);none();pass(901000);one("Asar");
 }
 @Test public void imsakAfterSubuh()throws Exception{
  choose(5,50,2);powerOn(60000);synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);pass(1260000);}drain();none();
  choose(5,50,3);powerOn(60000);synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);pass(1260000);}drain();assertEquals("Subuh",shown());
 }
 @Test public void offAndOtherZoneWhileTheWorkerWaits()throws Exception{
  choose(16,36,1);powerOn(60000);pass(360000);
  synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);Reminders.choose(c,"KDH04",0);}
  drain();none();Reminders.choose(c,"KDH04",1);Reminders.schedule(c);none();
  // Perlis, two minutes later than Kedah: its Asar at 4:43 began before the move at 4:44.
  String other=raw.replace("KDH04","PLS01").replace("16:41:00","16:43:00");
  choose(16,36,1);Reminders.prefs(c).edit().putString("monthPLS01",other).commit();pass(300000);one("Asar");
  powerOn(60000);pass(180000);
  synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);Reminders.choose(c,"PLS01",1);}
  drain();none();pass(at(19,13)-Reminders.clock.now());Reminders.schedule(c);
  assertTrue(notes(c).getNotification(731).extras.getString(Notification.EXTRA_TEXT).startsWith("PLS01"));
 }
 /** Every caller at once, many times. One alert for one prayer, no deadlock, and never more than one worker thread. */
 @Test(timeout=60000) public void everyCallerAtOnce()throws Exception{
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  Shadows.shadowOf(m).createWidget(PrayerWidget.class,R.layout.widget_wide);
  quiet();
  for(int round=0;round<10;round++){
   int before=workers();choose(16,44,1);powerOn(60000);
   synchronized(Reminders.class){send(Intent.ACTION_BOOT_COMPLETED);correct(at(16,36));pass(300000);for(int i=0;i<5;i++)send(Intent.ACTION_TIME_CHANGED);}
   java.util.concurrent.atomic.AtomicReference<Throwable> bad=new java.util.concurrent.atomic.AtomicReference<>();
   List<Thread> all=new ArrayList<>();
   for(int i=0;i<12;i++){int k=i%4;all.add(new Thread(()->{try{
    if(k==0)Reminders.schedule(c);else if(k==1)PrayerWidget.draw(c);else if(k==2)Reminders.refresh(c,false);else Reminders.choose(c,"KDH04",1);
   }catch(Throwable t){bad.set(t);}}));}
   for(Thread t:all)t.start();
   int workers=workers()-before;
   for(Thread t:all)t.join();drain();
   assertNull(bad.get());assertTrue(workers+" workers",workers<=1);
   assertEquals("Asar",shown());consistent(at(16,36));Reminders.schedule(c);none();
  }
 }
 /**
  * The shared alarm alone drives three days over New Year: every choice of alerts, with and without a widget and exact
  * alarms, on time or late. The widget's own changes, Syuruk among them, must not lose, repeat, hurry or add an alert.
  */
 @Test @Config(sdk={23,35}) public void alarmsDriveEveryAlert()throws Exception{
  String jan=new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04-2027-01.json")),"UTF-8");
  String both=Times.join(raw,jan,"KDH04",Times.nextMonth(cal(at(12,0)+5*86400000L)));
  long first=at(0,0)+4*86400000L;AppWidgetManager m=AppWidgetManager.getInstance(c);Random r=new Random(SEED);int total=0,atSyuruk=0;
  for(int k=0;k<96;k++){
   int flags=k&7;boolean widget=(k&8)!=0,exact=(k&16)!=0;int late=k/32;String n="flags "+flags+" widget "+widget+" exact "+exact+" late "+late;
   org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(exact);
   for(int id:m.getAppWidgetIds(new ComponentName(c,PrayerWidget.class)))Shadows.shadowOf(m).bindAppWidgetId(id,new ComponentName(c,"none"));
   if(widget){Shadows.shadowOf(m).createWidget(PrayerWidget.class,R.layout.widget_wide);quiet();}
   Reminders.prefs(c).edit().clear().putBoolean("ms",true).putString("monthKDH04",both).commit();
   set(first,3600000);Reminders.choose(c,"KDH04",flags);PrayerWidget.draw(c);none();
   long[] state={0,first};List<String> got=new ArrayList<>(),all=new ArrayList<>();
   for(int guard=0;Reminders.clock.now()<first+3*86400000L;guard++){
    assertTrue(n,guard<200);long at=0;
    for(org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm x:Shadows.shadowOf((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms())if(Shadows.shadowOf(x.operation).getRequestCode()==731)at=x.getTriggerAtMs();
    if(at==0){assertTrue(n+" has no alarm",(flags==0||Device.alerts(c)==0)&&!widget);break;}
    if(at>=first+3*86400000L)break;
    long now=Reminders.clock.now();assertTrue(n,at>now);pass(at-now+(late==0?0:r.nextInt(late==1?60000:840000)));now=Reminders.clock.now();
    long day=first+(now-first)/86400000L*86400000L;String[] t=Times.read(both,"KDH04",cal(now));
    long[] times={0,WidgetPlan.at(cal(now),t[0]),WidgetPlan.at(cal(now),t[2]),WidgetPlan.at(cal(now),t[3]),WidgetPlan.at(cal(now),t[4]),WidgetPlan.at(cal(now),t[5])};
    times[0]=times[1]-600000;String want=model(times,new String[]{"Imsak","Subuh","Zohor","Asar","Maghrib","Isyak"},now,state,flags);
    if(at==WidgetPlan.at(cal(now),t[1])){atSyuruk++;assertNull(n,want);}
    if(r.nextBoolean())PrayerWidget.draw(c);else Reminders.schedule(c);
    String is=shown();assertEquals(n+" at "+new Date(now),want,is);if(is!=null)got.add(is);
    for(int i=0;i<3;i++)PrayerWidget.draw(c);none();
   }
   int a=(flags&1)!=0?5:(flags&4)!=0?1:0,b=(flags&2)!=0?1:0;
   if(late<2)assertEquals(n+" "+got,3*(a+b),got.size());total+=got.size();
  }
  org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true);
  assertTrue(atSyuruk>=48*3/2);System.out.println("shared alarm sdk "+Build.VERSION.SDK_INT+": "+total+" alerts, "+atSyuruk+" silent wake-ups at Syuruk");
 }
 static int workers(){int n=0;for(Thread t:Thread.getAllStackTraces().keySet())if(t.getName().equals("PrayerAlert"))n++;return n;}
 static final long SEED=20261226L;
 static final int ROUNDS=1000;
 /**
  * Random days against a separate, simple model of the rules. The model knows each clock correction directly, where
  * the app has to measure it. Every step compares the alert shown with the one the model expects.
  */
 @Test public void randomDays()throws Exception{
  long[] times={at(6,0),at(6,10),at(13,19),at(16,41),at(19,13),at(20,28)};
  String[] names={"Imsak","Subuh","Zohor","Asar","Maghrib","Isyak"};
  int alerts=0,restarts=0,corrections=0;
  for(int round=0;round<ROUNDS;round++){
   Random r=new Random(SEED+round);StringBuilder log=new StringBuilder("seed "+(SEED+round));
   int flags=1+r.nextInt(7);int near=r.nextInt(6);
   long now=times[near]-r.nextInt(1200)*1000L,since=now,done=0;
   Reminders.prefs(c).edit().clear().putBoolean("ms",true).putString("monthKDH04",raw).commit();
   set(now,3600000);Reminders.choose(c,"KDH04",flags);shown();
   for(int step=0;step<14;step++){
    int what=r.nextInt(8);long by=0;
    if(what<3){by=1000L*(1+r.nextInt(what==0?1200:240));pass(by);log.append(" +"+by/1000);}
    else if(what==3){by=1000L*((2+r.nextInt(700))*(r.nextBoolean()?1:-1));correct(Reminders.clock.now()+by);since+=by;corrections++;log.append(" clock"+by/1000);}
    else if(what==4){powerOn(20000+r.nextInt(100000));restarts++;log.append(" restart");}
    else if(what==5){flags=r.nextInt(8);log.append(" flags"+flags);}
    now=Reminders.clock.now();
    if(now<at(5,0)||now>at(21,30))break;
    if(what==5){
     // An alert already due and still wanted is shown first; then the choice starts again from now.
     int old=Reminders.prefs(c).getInt("alerts",0);
     if(old!=flags){
      long[] m={done,since};String want=model(times,names,now,m,old&flags);done=m[0];since=now;
      Reminders.choose(c,"KDH04",flags);assertEquals(log+"",want,shown());
     }
     continue;
    }
    if(what==4){
     // BOOT_COMPLETED arrives; the clock may be corrected and time may pass before anyone gets the lock.
     synchronized(Reminders.class){
      send(Intent.ACTION_BOOT_COMPLETED);
      if(r.nextBoolean()){by=1000L*((2+r.nextInt(600))*(r.nextBoolean()?1:-1));correct(Reminders.clock.now()+by);since+=by;corrections++;log.append(" early"+by/1000);}
      by=r.nextInt(400000);pass(by);log.append(" wait"+by);
     }
    }
    now=Reminders.clock.now();
    long[] m={done,since};String want=model(times,names,now,m,Reminders.prefs(c).getInt("alerts",0));done=m[0];since=m[1];
    int who=r.nextInt(3);if(who==0)send(Intent.ACTION_TIME_CHANGED);else if(who==1)Reminders.schedule(c);else PrayerWidget.draw(c);
    drain();if(r.nextInt(4)==0)newProcess();
    assertEquals(log+"",want,shown());if(want!=null)alerts++;
    if(r.nextInt(3)==0){Reminders.schedule(c);assertNull(log+" repeated",shown());}
    if(Reminders.prefs(c).getInt("alerts",0)!=0)consistent(since);
   }
  }
  System.out.println("randomDays sdk "+Build.VERSION.SDK_INT+" seed "+SEED+": "+ROUNDS+" days, "+alerts+" alerts, "+restarts+" restarts, "+corrections+" corrections");
  assertTrue(alerts>200&&restarts>200&&corrections>200);
 }
 /** m = {last alert shown, time of the choice}. */
 static String model(long[] times,String[] names,long now,long[] m,int flags){
  if(flags==0)return null;
  if(m[0]>now+900000){m[0]=0;m[1]=now;}
  for(int i=5;i>=0;i--){
   boolean on=i==0?(flags&2)!=0:(flags&1)!=0||i==4&&(flags&4)!=0;
   if(!on||times[i]>now)continue;
   if(times[i]<=Math.max(m[0],m[1])||now-times[i]>=900000)return null;
   if(i==0&&now>=times[1])return null;
   m[0]=times[i];return i==4&&(flags&4)!=0?(flags&1)!=0?"Maghrib • Buka puasa":"Buka puasa":names[i];
  }
  return null;
 }
}
