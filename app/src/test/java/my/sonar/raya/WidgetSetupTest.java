package my.sonar.raya;
import static my.sonar.raya.WidgetSetup.State.*;
import static org.junit.Assert.*;
import android.app.*;
import android.app.job.JobScheduler;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;
/** Placing the widget through the real Settings screen, against a launcher that does only what the test says. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={26,28,31,34,35},qualifiers="w411dp-h891dp-xxhdpi",shadows=FakeLauncher.class,application=Application.class)
public class WidgetSetupTest{
 static final long SEED=20261227;
 Context c;ActivityController<Main> ac;Main a;
 @Before public void start()throws Exception{
  FakeLauncher.clear();fresh();c=RuntimeEnvironment.getApplication();
  Reminders.prefs(c).edit().putBoolean("daily",false).putBoolean("asked",true).putInt("ambientMinutes",0).commit();
 }
 @After public void stop()throws Exception{io();if(ac!=null&&!a.isDestroyed()){ac.pause().stop().destroy();}io();}
 /** What a new process starts with: every variable of the class at its first value. */
 static void fresh()throws Exception{
  WidgetSetup.paused();WidgetSetup.cancel();
  for(Field f:WidgetSetup.class.getDeclaredFields()){
   if(!java.lang.reflect.Modifier.isStatic(f.getModifiers())||f.isSynthetic())continue;f.setAccessible(true);Object v=f.get(null);
   if(v instanceof Handler)((Handler)v).removeCallbacksAndMessages(null);
   if(java.lang.reflect.Modifier.isFinal(f.getModifiers())){if(v instanceof Set)((Set<?>)v).clear();continue;}
   Class<?> t=f.getType();
   f.set(null,t==int.class?(Object)0:t==long.class?(Object)0L:t==boolean.class?(Object)false:t==String.class?"":t==Set.class?new HashSet<Integer>():t==WidgetSetup.Result.class?WidgetSetup.Result.NONE:null);
  }
 }
 static Field field(String n)throws Exception{Field f=WidgetSetup.class.getDeclaredField(n);f.setAccessible(true);return f;}
 static Object get(String n)throws Exception{return field(n).get(null);}
 /** Everything already queued on the app's three background threads has run. */
 static void io()throws Exception{
  java.util.concurrent.CyclicBarrier all=new java.util.concurrent.CyclicBarrier(4);
  for(int i=0;i<3;i++)Library.io.execute(()->{try{all.await();}catch(Exception e){throw new RuntimeException(e);}});all.await(30,java.util.concurrent.TimeUnit.SECONDS);
 }
 static void wait(int ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
 void open(){ac=Robolectric.buildActivity(Main.class).setup();a=ac.get();a.switchTab(3);wait(1);}
 static List<AlertDialog> open(boolean any){
  List<AlertDialog> all=new ArrayList<>();for(Dialog d:ShadowDialog.getShownDialogs())if(d.isShowing()&&d instanceof AlertDialog&&!all.contains(d))all.add((AlertDialog)d);return all;
 }
 static int dialogs(){return open(true).size();}
 static String title(){List<AlertDialog> l=open(true);assertEquals("dialogs",1,l.size());return String.valueOf(Shadows.shadowOf(l.get(0)).getTitle());}
 static String said(){return String.valueOf(Shadows.shadowOf(open(true).get(0)).getMessage());}
 static void button(int n){open(true).get(0).getButton(n).performClick();wait(1);}
 static TextView find(View v,String s){
  if(v instanceof TextView&&((TextView)v).getText().toString().startsWith(s))return (TextView)v;
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){TextView t=find(((ViewGroup)v).getChildAt(i),s);if(t!=null)return t;}
  return null;
 }
 String chip(){return find(a.body,"Prayer widget").getText().toString().replaceAll(".*•  ","");}
 void menu(String item){
  if(dialogs()==0){find(a.body,"Prayer widget").performClick();wait(1);}
  ShadowAlertDialog d=Shadows.shadowOf(open(true).get(0));CharSequence[] all=d.getItems();
  for(int i=0;i<all.length;i++)if(all[i].toString().equals(item)){d.clickOnItem(i);wait(1);return;}
  fail(item+" not in "+Arrays.toString(all));
 }
 void add(){menu("Add to home screen");}
 /** The launcher tells the widget, as Android does. */
 void told(String action){WidgetSetup.changed(c,new Intent(action));wait(1);}
 int confirm()throws Exception{int id=FakeLauncher.put();FakeLauncher.done.send();wait(1);io();return id;}

 // A. Placement
 @Test @Config(sdk={26,28,30,31,33,34,35}) public void acceptedAndConfirmed()throws Exception{
  open();assertEquals("Not placed",chip());add();
  assertEquals("Adding…",chip());assertEquals("Adding widget…",title());
  ac.pause();confirm();ac.resume();wait(1);
  assertEquals("Active",chip());assertEquals(0,dialogs());assertEquals(1,FakeLauncher.asked);
  wait(200000);assertEquals(0,dialogs());assertEquals(1,FakeLauncher.asked);
 }
 void registersAfter(int ms){
  open();FakeLauncher.registeredAt=SystemClock.uptimeMillis()+ms;add();if(SystemClock.uptimeMillis()<FakeLauncher.registeredAt)assertEquals(0,FakeLauncher.asked);
  wait(ms+WidgetSetup.STEP);assertEquals(1,FakeLauncher.asked);assertEquals("Adding…",chip());
 }
 @Test public void registeredAfter300(){registersAfter(300);}
 @Test public void registeredAfter1000(){registersAfter(1000);}
 @Test public void registeredAfter3000(){registersAfter(3000);}
 @Test public void neverRegistered(){
  open();FakeLauncher.registeredAt=Long.MAX_VALUE;add();wait(16000);
  assertEquals("Add manually",title());assertTrue(said().startsWith("Android has not listed"));assertEquals("Not placed",chip());
  wait(200000);assertEquals(0,FakeLauncher.asked);assertEquals(1,dialogs());
 }
 @Test public void rejected(){FakeLauncher.accepts=false;open();add();assertEquals("Add manually",title());assertTrue(said().startsWith("The home screen refused"));assertEquals(1,FakeLauncher.asked);}
 @Test public void unsupported(){FakeLauncher.supported=false;open();add();assertEquals("Add manually",title());assertTrue(said().startsWith("This home screen cannot"));assertEquals(0,FakeLauncher.asked);}
 @Test public void launcherThrows(){
  for(RuntimeException e:new RuntimeException[]{new SecurityException("x"),new IllegalStateException("x")}){
   FakeLauncher.error=e;if(a==null)open();add();assertEquals("Add manually",title());button(-3);
   assertTrue(said(),said().contains("Error: pin: "+e.getClass().getSimpleName()));assertTrue(said().contains("Last request: ERROR"));button(-1);
  }
 }
 @Test public void silentLauncherIsNotFailure(){
  open();add();wait(60000);assertEquals("Adding widget…",title());
  wait(61000);assertEquals("Not confirmed",title());assertEquals("Not placed",chip());assertEquals(1,FakeLauncher.asked);
 }
 @Test public void userSaysNo(){
  open();add();ac.pause();wait(10000);ac.resume();wait(1);assertEquals("Adding widget…",title());
  wait(3000);assertEquals("Not confirmed",title());assertEquals("Not placed",chip());
  wait(200000);assertEquals("never asked again by itself",1,FakeLauncher.asked);
  button(-1);assertEquals("Add manually",title());assertTrue(said().startsWith("1. Touch and hold"));
 }
 @Test public void confirmedLate()throws Exception{open();add();ac.pause();wait(60000);confirm();ac.resume();wait(1);assertEquals("Active",chip());assertEquals(0,dialogs());}
 @Test public void placedByHand(){
  open();menu("Add manually");assertTrue(said().startsWith("1. Touch and hold"));button(-1);
  ac.pause();FakeLauncher.put();ac.resume();wait(1);assertEquals("Active",chip());assertEquals(0,FakeLauncher.asked);
 }
 @Test public void helpIsAlwaysThere(){
  open();menu("Turn off");assertEquals("Off",chip());menu("Placement help");assertTrue(said().startsWith("The widget is off."));button(-1);
  menu("Turn on and add manually");assertTrue(PrayerWidget.enabled(c));assertTrue(said().startsWith("1. Touch"));assertEquals("Not placed",chip());
 }
 // B. Lifecycle
 @Test public void pausedWhileWaiting(){
  open();FakeLauncher.registeredAt=SystemClock.uptimeMillis()+1000;add();ac.pause();wait(20000);
  assertEquals("nothing is asked from the background",0,FakeLauncher.asked);
  ac.resume();wait(400);assertEquals(1,FakeLauncher.asked);assertEquals(1,dialogs());
 }
 @Test public void quickPausesKeepOneChain(){
  open();FakeLauncher.registeredAt=Long.MAX_VALUE;add();
  for(int i=0;i<5;i++){ac.pause();ac.resume();}wait(1500);assertTrue("still waiting",WidgetSetup.running());
 }
 @Test public void screenClosed()throws Exception{
  open();FakeLauncher.registeredAt=SystemClock.uptimeMillis()+1000;add();a.finish();ac.pause().stop().destroy();
  assertFalse(WidgetSetup.running());assertNull(get("observer"));assertEquals(0,dialogs());wait(200000);assertEquals(0,FakeLauncher.asked);
 }
 @Test public void screenRecreated()throws Exception{
  open();add();Bundle b=new Bundle();ac.saveInstanceState(b).pause().stop().destroy();assertNull("no screen is kept",get("observer"));assertEquals(0,dialogs());
  ac=Robolectric.buildActivity(Main.class).setup(b);a=ac.get();wait(1);assertEquals(3,a.tab);assertEquals("Adding…",chip());
  confirm();assertEquals("Active",chip());assertEquals(1,FakeLauncher.asked);
 }
 @Test public void rotated(){
  open();add();android.content.res.Configuration n=new android.content.res.Configuration(a.getResources().getConfiguration());n.orientation=2;
  ac.configurationChange(n);wait(1000);assertTrue(dialogs()<=1);assertEquals("Adding…",chip());assertEquals(1,FakeLauncher.asked);
 }
 @Test public void processRecreated()throws Exception{
  open();add();ac.pause().stop().destroy();fresh();ac=null;open();assertEquals("Not placed",chip());assertEquals(0,dialogs());
  FakeLauncher.put();FakeLauncher.done.send();wait(1);io();assertEquals("a late answer still counts","Active",chip());
 }
 @Test public void otherTabs(){
  for(int tab:new int[]{0,1,2,4}){
   FakeLauncher.registeredAt=Long.MAX_VALUE;int was=FakeLauncher.asked;
   if(a==null)open();else a.switchTab(3);
   add();a.switchTab(tab);FakeLauncher.registeredAt=0;wait(200000);assertEquals("tab "+tab,0,dialogs());assertEquals(was,FakeLauncher.asked);
   FakeLauncher.registeredAt=0;a.switchTab(3);add();a.switchTab(tab);wait(200000);assertEquals("tab "+tab,0,dialogs());
   a.switchTab(3);wait(1);assertEquals("Not placed",chip());
  }
 }
 @Test public void cancelled()throws Exception{
  open();add();button(-2);assertEquals("Not placed",chip());wait(200000);assertEquals(0,dialogs());assertEquals(1,FakeLauncher.asked);
  confirm();assertEquals("the widget is real even so","Active",chip());assertEquals(0,dialogs());
 }
 @Test public void staleAnswerDoesNotEndNewRequest()throws Exception{
  open();add();PendingIntent first=FakeLauncher.done;button(-2);add();
  first.send();wait(1);io();assertTrue("no widget came with it",WidgetSetup.running());assertEquals(1,dialogs());
 }
 // C. Concurrency and stale IDs
 @Test public void rapidTaps(){
  open();for(int i=0;i<20;i++)a.options.addWidget();wait(1);
  assertEquals(1,FakeLauncher.asked);assertEquals(1,dialogs());
  button(-2);FakeLauncher.registeredAt=Long.MAX_VALUE;for(int i=0;i<20;i++)a.options.addWidget();wait(200000);assertEquals(1,dialogs());assertEquals(1,FakeLauncher.asked);
 }
 @Test public void offWhilePending(){
  open();FakeLauncher.registeredAt=SystemClock.uptimeMillis()+1000;add();WidgetSetup.disable(a);
  assertEquals("Off",chip());wait(200000);assertEquals(0,dialogs());assertEquals(0,FakeLauncher.asked);assertFalse(PrayerWidget.enabled(c));
 }
 /** The launcher forgets the widgets. On again must not claim one is there. */
 @Test public void offForgetsWidgets(){
  FakeLauncher.put();FakeLauncher.put();open();assertEquals("Active",chip());
  menu("Remove and turn off");button(-1);assertEquals("Off",chip());assertEquals(0,PrayerWidget.ids(c).length);FakeLauncher.ids.clear();wait(5000);
  menu("Turn on and add manually");assertEquals("Not placed",chip());wait(10000);assertEquals("Not placed",chip());
 }
 /** It still names them for a moment after on. */
 @Test public void staleThenForgotten()throws Exception{
  int gone=FakeLauncher.put();open();WidgetSetup.disable(a);wait(200);
  menu("Turn on and add to home screen");assertEquals("Adding…",chip());assertEquals("not asked while Android is still changing",0,FakeLauncher.asked);
  FakeLauncher.ids.remove(gone);wait(600);assertEquals(1,FakeLauncher.asked);assertEquals("Adding…",chip());
  confirm();assertEquals("Active",chip());assertEquals(1,PrayerWidget.ids(c).length);
 }
 @Test public void staleBesideNew()throws Exception{
  FakeLauncher.put();open();WidgetSetup.disable(a);WidgetSetup.enable(a);assertEquals(NOT_PLACED,WidgetSetup.state(c));
  int id=FakeLauncher.put();told("x");assertEquals(ACTIVE,WidgetSetup.state(c));assertEquals(Collections.singleton(id),WidgetSetup.ids(c));
 }
 /** Off and on again so fast that Android never dropped the widget: it is in use, and no second one is asked for. */
 @Test public void offAndOnAtOnceKeepsWidgets(){
  FakeLauncher.put();FakeLauncher.put();open();
  WidgetSetup.disable(a);WidgetSetup.enable(a);assertEquals("Not placed",chip());wait(WidgetSetup.SETTLE);assertEquals("Active",chip());assertEquals(0,dialogs());assertEquals(2,WidgetSetup.ids(c).size());
  WidgetSetup.disable(a);menu("Turn on and add to home screen");wait(WidgetSetup.SETTLE+1000);assertEquals("Active",chip());assertEquals("KEPT",WidgetSetup.result.name());assertEquals(0,FakeLauncher.asked);assertEquals(0,dialogs());
 }
 @Test public void onOffOn(){
  open();add();WidgetSetup.disable(a);wait(300);a.options.addWidget();wait(300);
  assertEquals("one request for each choice",2,FakeLauncher.asked);assertEquals(1,dialogs());assertEquals("Adding…",chip());
 }
 @Test public void placedByHandDuringRetry(){
  open();FakeLauncher.registeredAt=SystemClock.uptimeMillis()+2000;add();FakeLauncher.put();told("x");wait(200000);
  assertEquals("Active",chip());assertEquals(0,FakeLauncher.asked);assertEquals(0,dialogs());
 }
 @Test public void removedByHandWhileOpen(){
  int id=FakeLauncher.put(),two=FakeLauncher.put();open();FakeLauncher.ids.remove(id);told("x");assertEquals("Active",chip());
  FakeLauncher.ids.remove(two);told("x");assertEquals("Not placed",chip());
 }
 @Test public void addAnother()throws Exception{
  FakeLauncher.put();open();menu("Add another");assertEquals("the first one is not the answer","Adding…",chip());confirm();assertEquals("Active",chip());assertEquals(2,WidgetSetup.ids(c).size());
 }
 // D. Background work
 Set<Integer> jobs(){Set<Integer> s=new TreeSet<>();for(android.app.job.JobInfo j:((JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).getAllPendingJobs())if(j.getId()==734||j.getId()==735)s.add(j.getId());return s;}
 /** Trigger times by request code: 731 is shared by alerts and the widget, 741 moves the sun. */
 Map<Integer,Long> alarms(){
  Map<Integer,Long> m=new TreeMap<>();
  for(ShadowAlarmManager.ScheduledAlarm x:Shadows.shadowOf((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms())assertNull("one alarm each",m.put(Shadows.shadowOf(x.operation).getRequestCode(),x.getTriggerAtMs()));
  return m;
 }
 /** Every combination of widget, alerts, Smart Prayer Pause, exact alarms and timetable age. */
 @Test @Config(sdk={26,34}) public void backgroundWork()throws Exception{
  String raw=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");
  long now=PrayerWidgetTest.at(6,45),syuruk=PrayerWidgetTest.at(7,23),dhuhr=PrayerWidgetTest.at(13,19),real=System.currentTimeMillis();
  Shadows.shadowOf((Application)c).grantPermissions("android.permission.POST_NOTIFICATIONS");
  Reminders.clock=()->now;
  try{
   for(int k=0;k<64;k++){
    boolean widget=(k&1)!=0,alerts=(k&2)!=0,pause=(k&4)!=0,exact=(k&8)!=0;int age=k>>4;String n="widget "+widget+" alerts "+alerts+" pause "+pause+" exact "+exact+" timetable "+new String[]{"current","old","missing","old, just tried"}[age];
    ShadowAlarmManager.setCanScheduleExactAlarms(exact);
    SharedPreferences.Editor e=Reminders.prefs(c).edit().putString("zone","KDH04").putInt("alerts",alerts?1:0).putInt("pauseMinutes",pause?10:0)
     .putLong("updatedKDH04",age==0?real:age==2?0:real-7*3600000L).putLong("triedKDH04",age==3?real-60000:0);
    if(age==2)e.remove("monthKDH04");else e.putString("monthKDH04",raw);e.commit();
    // Always from the other state, so that something has to change.
    FakeLauncher.ids.clear();FakeLauncher.put();WidgetSetup.enable(c);PrayerWidget.enable(c,true);io();assertTrue(n,jobs().contains(734));
    ((JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).cancelAll();
    if(widget)PrayerWidget.enable(c,true);else{WidgetSetup.disable(c);FakeLauncher.ids.clear();}
    io();
    Set<Integer> want=new TreeSet<>();
    if(widget||alerts||pause){want.add(734);if(age==1||age==2)want.add(735);}
    assertEquals(n,want,jobs());
    Map<Integer,Long> a=alarms();
    assertEquals(n,widget,a.containsKey(741));assertEquals(n,widget||alerts,a.containsKey(731));
    if(age!=2&&widget){assertEquals(n+": the widget changes at Syuruk",syuruk,(long)a.get(731));assertEquals(n,now+WidgetPlan.TICK,(long)a.get(741));}
    if(age!=2&&!widget&&alerts)assertEquals(n+": alerts wait for Dhuhr",dhuhr,(long)a.get(731));
   }
  }finally{Reminders.clock=System::currentTimeMillis;ShadowAlarmManager.setCanScheduleExactAlarms(true);}
 }
 // E. Upgrade from 0.8.7: only Android's own list is used, so there is nothing to convert
 @Test public void upgrade()throws Exception{
  SharedPreferences p=c.getSharedPreferences("sona",0);p.edit().putString("favs","x").commit();Reminders.prefs(c).edit().putString("zone","KDH04").commit();
  Map<String,?> prayer=new HashMap<>(Reminders.prefs(c).getAll());
  for(int n=0;n<3;n++){
   if(ac!=null){ac.pause().stop().destroy();fresh();FakeLauncher.ids.clear();}
   for(int i=0;i<n;i++)FakeLauncher.put();open();
   assertEquals(n==0?"Not placed":"Active",chip());assertEquals(n,WidgetSetup.ids(c).size());assertEquals(0,dialogs());
  }
  assertEquals("x",p.getString("favs",""));for(String k:prayer.keySet())assertEquals(k,prayer.get(k),Reminders.prefs(c).getAll().get(k));
 }
 // F. Devices
 /** Robolectric cannot lay out the main screen of Android 5 (its simulated text widths disagree), so this has no screen. */
 @Test @Config(sdk=21) public void android5(){
  int[] told={0};WidgetSetup.resumed(c,()->told[0]++);assertEquals(NOT_PLACED,WidgetSetup.state(c));
  assertTrue(WidgetSetup.start(c));assertFalse(WidgetSetup.running());assertEquals(WidgetSetup.Result.UNSUPPORTED,WidgetSetup.result);
  int id=FakeLauncher.put();told("x");assertEquals(ACTIVE,WidgetSetup.state(c));assertTrue(told[0]>2);assertTrue(WidgetSetup.report(c).contains("API 21"));
  WidgetSetup.disable(c);assertEquals(OFF,WidgetSetup.state(c));FakeLauncher.ids.remove(id);WidgetSetup.enable(c);assertEquals(NOT_PLACED,WidgetSetup.state(c));
 }
 @Test @Config(sdk=23) public void beforeAndroid8(){
  open();add();assertEquals("Add manually",title());assertTrue(said().startsWith("This home screen cannot"));button(-1);
  FakeLauncher.put();told("x");assertEquals("Active",chip());menu("Remove and turn off");button(-1);assertEquals("Off",chip());
 }
 void everyDialog(){
  open();for(String s:new String[]{"Add manually","Widget diagnostics","Add to home screen"}){menu(s);assertEquals(1,dialogs());button(s.startsWith("Add to")?-2:-1);}
  menu("Refresh status");assertEquals(0,dialogs());
 }
 @Test @Config(qualifiers="w320dp-h533dp-hdpi") public void smallPhone(){everyDialog();}
 @Test @Config(qualifiers="sw800dp-w800dp-h1280dp-port-xhdpi") public void tablet(){everyDialog();}
 @Test @Config(qualifiers="sw800dp-w1280dp-h800dp-land-xhdpi") public void tabletLandscape(){everyDialog();}
 @Test @Config(qualifiers="w960dp-h540dp-land-television-xhdpi") public void tvHasNoButton(){
  Shadows.shadowOf(c.getPackageManager()).setSystemFeature("android.software.leanback",true);open();assertNull(find(a.body,"Prayer widget"));a.options.addWidget();wait(200000);assertEquals(0,dialogs());
 }
 @Test public void malay(){Reminders.prefs(c).edit().putBoolean("ms",true).commit();c.getSharedPreferences("sona",0).edit().putBoolean("ms",true).commit();open();
  a.options.manual("");assertTrue(said().startsWith(Library.ms?"1. Tekan lama":"1. Touch"));}

 // Second audit, F5-03 to F5-10
 /** The audit's case: an ID from before off, still listed at 3.3 s and gone at 4 s. No moment may call it a success. */
 @Test public void staleIdIsNeverSuccess(){
  for(int gone:new int[]{100,1000,3200,3300,3400,4000,4999,5000,5100,10000,11900})for(boolean known:new boolean[]{true,false}){
   String n="gone at "+gone+" registered "+known;if(a==null)open();else{WidgetSetup.cancel();FakeLauncher.ids.clear();}
   int id=FakeLauncher.put(),was=FakeLauncher.asked;WidgetSetup.disable(a);FakeLauncher.registeredAt=known?0:SystemClock.uptimeMillis()+gone+100;
   a.options.addWidget();FakeLauncher.drop(gone,false,id);
   for(int t=0;t<14000;t+=100){wait(100);assertEquals(n+" after "+t,"Adding…",chip());assertNotEquals(n,WidgetSetup.Result.PLACED,WidgetSetup.result);}
   assertEquals(n+": one request, after the old one was gone",was+1,FakeLauncher.asked);
  }
 }
 @Test public void staleIdKeptForGood(){
  open();int one=FakeLauncher.put(),two=FakeLauncher.put();WidgetSetup.disable(a);a.options.addWidget();
  wait(11000);assertEquals("Adding…",chip());wait(3000);
  assertEquals("KEPT",WidgetSetup.result.name());assertEquals("Active",chip());assertEquals(0,FakeLauncher.asked);assertEquals(new HashSet<>(Arrays.asList(one,two)),WidgetSetup.ids(c));
 }
 @Test public void staleIdOfUnknownProviderStaysDoubted(){
  open();FakeLauncher.put();WidgetSetup.disable(a);FakeLauncher.registeredAt=Long.MAX_VALUE;a.options.addWidget();wait(30000);
  assertEquals(WidgetSetup.Result.NOT_REGISTERED,WidgetSetup.result);assertEquals("Not placed",chip());
 }
 @Test public void registrationDelays(){
  for(int ms:new int[]{0,300,1000,3000,3300,3400,4000,4900,5000,5100,10000,12000}){
   if(a==null)open();else WidgetSetup.cancel();
   int was=FakeLauncher.asked;FakeLauncher.registeredAt=SystemClock.uptimeMillis()+ms;a.options.addWidget();wait(ms+1100);assertEquals(ms+" ms",was+1,FakeLauncher.asked);assertEquals("Adding…",chip());
  }
 }
 /** Two minutes from the first press, whatever happens in between. */
 @Test public void absoluteExpiry(){
  for(int away:new int[]{30000,119998,120000,150000,600000})for(boolean slept:new boolean[]{false,true}){
   String n="away "+away+" slept "+slept;if(a==null)open();else WidgetSetup.cancel();
   int was=FakeLauncher.asked;FakeLauncher.registeredAt=Long.MAX_VALUE;long from=SystemClock.elapsedRealtime();a.options.addWidget();ac.pause();FakeLauncher.registeredAt=0;
   if(slept)ShadowSystemClock.advanceBy(Duration.ofMillis(away-(SystemClock.elapsedRealtime()-from)));else wait((int)(away-(SystemClock.elapsedRealtime()-from)));
   boolean live=away<120000;assertEquals(n,live,WidgetSetup.running());
   ac.resume();wait(1);assertEquals(n,was+(live?1:0),FakeLauncher.asked);
   if(!live){assertEquals(n,"Not confirmed",title());button(-2);assertEquals(n,"Not placed",chip());}
   wait(200000);assertEquals(n+": never asked again by itself",was+(live?1:0),FakeLauncher.asked);assertFalse(WidgetSetup.running());
   if(dialogs()>0)button(-2);
  }
 }
 @Test public void resumeDoesNotAddTime(){
  open();add();for(int i=0;i<13;i++){ac.pause();wait(8900);ac.resume();wait(500);}
  assertTrue("122 s of short visits",!WidgetSetup.running());
 }
 /** Back is Cancel, before and after the launcher has the request. */
 @Test @SuppressWarnings("deprecation") public void back()throws Exception{
  open();FakeLauncher.registeredAt=Long.MAX_VALUE;add();assertEquals("Adding widget…",title());open(true).get(0).onBackPressed();wait(1);
  assertEquals(0,dialogs());assertEquals("Not placed",chip());FakeLauncher.registeredAt=0;wait(200000);assertEquals(0,FakeLauncher.asked);assertEquals(0,dialogs());
  add();open(true).get(0).onBackPressed();wait(1);assertEquals("Not placed",chip());assertEquals(WidgetSetup.Result.CANCELLED,WidgetSetup.result);
  confirm();assertEquals("the widget is real even so","Active",chip());assertEquals(0,dialogs());
 }
 @Test public void eachRequestHasItsOwnAnswer()throws Exception{
  open();add();PendingIntent first=FakeLauncher.done;button(-2);add();PendingIntent second=FakeLauncher.done;
  assertNotEquals("two requests, two PendingIntents",first,second);assertEquals(745,Shadows.shadowOf(second).getRequestCode());
  if(Build.VERSION.SDK_INT>=31)assertTrue(second.isImmutable());
  first.send();wait(1);io();assertFalse("an old answer",(Boolean)get("confirmed"));assertTrue(WidgetSetup.running());
  second.send();wait(1);io();assertTrue((Boolean)get("confirmed"));assertTrue("no widget came with it",WidgetSetup.running());
  try{second.send();}catch(PendingIntent.CanceledException once){}
  wait(1);io();FakeLauncher.put();told("x");assertEquals(WidgetSetup.Result.PLACED,WidgetSetup.result);assertEquals("Active",chip());
 }
 @Test public void answerWhilePaused()throws Exception{open();add();ac.pause();confirm();assertFalse(WidgetSetup.running());assertEquals("no dialog from the background",1,dialogs());ac.resume();wait(1);assertEquals(0,dialogs());assertEquals("Active",chip());}
 /** Simulation only. A blank tile without an ID cannot be seen by the app, so it must not claim a widget, and must explain. */
 @Test public void blankTile()throws Exception{
  open();int id=FakeLauncher.put();told("x");WidgetSetup.disable(a);FakeLauncher.drop(1000,true,id);wait(2000);
  assertEquals("blank",FakeLauncher.tiles.get(id));assertEquals("Off",chip());
  menu("Turn on and add manually");assertTrue(said(),said().contains("Blank or frozen tile"));button(-1);wait(20000);assertEquals("Not placed",chip());
  add();confirm();assertEquals("Active",chip());assertEquals("the blank tile is not counted",1,WidgetSetup.ids(c).size());
  FakeLauncher.tiles.put(id+1,"failed");menu("Widget diagnostics");assertTrue(said().contains("Widgets listed by Android: 1 (an app cannot see if they are drawn)"));
 }
 /**
  * Random steps in small moves of time. The model keeps Android's and the launcher's state itself. It says when a
  * request may and must be running, what is really placed, and which IDs are only left over.
  */
 void random(long seed,int steps)throws Exception{
  Random r=new Random(seed);Set<Integer> real=new TreeSet<>(),left=new TreeSet<>(),born=new TreeSet<>();Map<Integer,Long> dies=new HashMap<>();
  boolean on=true,front=true,run=false,away=false;long begun=0,sure=0,known=0,grace=0;int starts=0;
  Runnable screen=()->{};WidgetSetup.resumed(c,screen);
  for(int n=0;n<steps;n++){
   int op=r.nextInt(12);String at="seed "+seed+" step "+n+" op "+op;long now=SystemClock.elapsedRealtime();int askedWas=FakeLauncher.asked;boolean mayAsk=run;
   if(op==0||op==1){
    if(!front)continue;boolean was=WidgetSetup.start(c);
    if(was){assertFalse(at+" two at once",run&&now<begun+120000&&left.isEmpty()&&!away&&now<sure);starts++;run=mayAsk=true;away=false;begun=now;grace=0;born.clear();
     if(!on){on=true;sure=now+12000;known=now+r.nextInt(14000);FakeLauncher.registeredAt=SystemClock.uptimeMillis()+known-now;}}
   }else if(op==2){WidgetSetup.cancel();run=false;}
   else if(op==3){WidgetSetup.paused();if(front&&run)away=true;front=false;grace=0;}
   else if(op==4){WidgetSetup.resumed(c,screen);front=true;if(run&&away)grace=now+3000;}
   else if(op==5){if(!on)continue;int id=FakeLauncher.put();real.add(id);born.add(id);WidgetSetup.changed(c,new Intent("x"));run=false;assertFalse(at,WidgetSetup.running());}
   else if(op==6){if(real.isEmpty())continue;Integer id=real.iterator().next();real.remove(id);left.remove(id);FakeLauncher.ids.remove(id);WidgetSetup.changed(c,new Intent("x"));}
   else if(op==7||op==8){
    if(!on)continue;WidgetSetup.disable(c);on=run=false;left.clear();left.addAll(real);sure=Long.MAX_VALUE;
    for(Integer id:real)if(r.nextInt(3)>0)dies.put(id,now+100+r.nextInt(11500));
    assertEquals(at,OFF,WidgetSetup.state(c));
    if(op==8){WidgetSetup.enable(c);on=true;sure=now+12000;known=now+r.nextInt(14000);FakeLauncher.registeredAt=SystemClock.uptimeMillis()+known-now;}
   }else{
    int total=new int[]{100,700,3500,20000}[r.nextInt(4)];if(op==11&&r.nextInt(5)==0)total=130000;
    for(int t=0;t<total;t+=100){
     wait(100);now=SystemClock.elapsedRealtime();
     for(Iterator<Map.Entry<Integer,Long>> i=dies.entrySet().iterator();i.hasNext();){Map.Entry<Integer,Long> d=i.next();if(now>=d.getValue()){FakeLauncher.ids.remove(d.getKey());real.remove(d.getKey());left.remove(d.getKey());i.remove();}}
     check(at+" +"+t,on,run,begun,real,left,sure,known,now);
    }
   }
   now=SystemClock.elapsedRealtime();
   // A request may end by itself for a reason the model can name, and never go on without one.
   boolean live=WidgetSetup.running();
   if(run&&!live){
    WidgetSetup.Result e=WidgetSetup.result;boolean kept=!left.isEmpty()&&now>=sure&&now>=known;
    assertTrue(at+" ended "+e,now>=begun+120000||grace>0&&now>=grace||e.name().equals("KEPT")&&(kept||now>=sure)||e==WidgetSetup.Result.UNCONFIRMED&&away);run=false;
   }
   assertFalse(at+" runs on",live&&!run);
   assertTrue(at+" asked "+(FakeLauncher.asked-askedWas),FakeLauncher.asked-askedWas<=(mayAsk?1:0));assertTrue(at,FakeLauncher.asked<=starts);
   assertNotEquals(at+" success without a new widget",true,WidgetSetup.result==WidgetSetup.Result.PLACED&&born.isEmpty());
   check(at,on,run,begun,real,left,sure,known,now);
  }
  assertTrue(starts>steps/40);assertTrue(FakeLauncher.asked>steps/100);
 }
 void check(String at,boolean on,boolean run,long begun,Set<Integer> real,Set<Integer> left,long sure,long known,long now){
  Set<Integer> want=new TreeSet<>();if(on){want.addAll(real);if(now<sure||now<known)want.removeAll(left);else left.clear();}
  assertEquals(at,want,WidgetSetup.ids(c));WidgetSetup.State s=WidgetSetup.state(c);
  assertEquals(at,!on,s==OFF);if(s==ADDING)assertTrue(at,run&&now<begun+120000);
  if(on&&s!=ADDING)assertEquals(at,want.isEmpty()?NOT_PLACED:ACTIVE,s);
 }
 @Test @Config(sdk={28,35}) public void randomSteps1()throws Exception{random(SEED,4000);}
 @Test @Config(sdk={28,35}) public void randomSteps2()throws Exception{random(7090401,4000);}
 @Test @Config(sdk={28,35}) public void randomSteps3()throws Exception{random(20270203,4000);}
 /** Whatever is pressed, in any order: one dialog at most, and none away from Settings. */
 @Test @Config(sdk={28,35}) public void randomPresses()throws Exception{
  Random r=new Random(SEED);open();boolean front=true;
  for(int n=0;n<1000;n++){
   int op=r.nextInt(9);String at="seed "+SEED+" step "+n+" op "+op;
   if(op==0){if(front){ac.pause();front=false;}else{ac.resume();front=true;}}
   else if(op==1)a.switchTab(r.nextBoolean()?3:r.nextInt(5));
   else if(op==2)wait(new int[]{50,400,3500,130000}[r.nextInt(4)]);
   else if(op==3&&PrayerWidget.enabled(c)){FakeLauncher.put();told("x");}
   else if(op==4){FakeLauncher.ids.clear();told("x");}
   else if(op==5){FakeLauncher.accepts=r.nextInt(3)>0;FakeLauncher.supported=r.nextInt(4)>0;FakeLauncher.registeredAt=SystemClock.uptimeMillis()+r.nextInt(5000);}
   else if(front&&a.tab==3){
    if(dialogs()==0)find(a.body,"Prayer widget").performClick();
    else{
     AlertDialog d=open(true).get(0);CharSequence[] items=d.getListView()==null?null:Shadows.shadowOf(d).getItems();
     if(items!=null&&items.length>0)Shadows.shadowOf(d).clickOnItem(r.nextInt(items.length));
     else{Button b=new Button(d,-1-r.nextInt(3));b.press();}
    }
   }
   wait(1);assertTrue(at,dialogs()<=1);if(a.tab!=3)assertEquals(at,0,dialogs());
  }
 }
 static final class Button{
  final android.widget.Button b;Button(AlertDialog d,int n){b=d.getButton(n);}
  void press(){if(b!=null&&b.getVisibility()==View.VISIBLE)b.performClick();}
 }
}
