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
 /** What a new process starts with. */
 static void fresh()throws Exception{
  WidgetSetup.paused();WidgetSetup.cancel();set("observer",null);set("doubt",0L);set("result",WidgetSetup.Result.NONE);set("error","");
  ((Set<?>)get("old")).clear();set("before",new HashSet<Integer>());
  for(String h:new String[]{"main","settle"})((Handler)get(h)).removeCallbacksAndMessages(null);
 }
 static Field field(String n)throws Exception{Field f=WidgetSetup.class.getDeclaredField(n);f.setAccessible(true);return f;}
 static Object get(String n)throws Exception{return field(n).get(null);}
 static void set(String n,Object v)throws Exception{field(n).set(null,v);}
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
 @Test public void acceptedAndConfirmed()throws Exception{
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
  open();FakeLauncher.registeredAt=Long.MAX_VALUE;add();wait(4000);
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
  FakeLauncher.registeredAt=Long.MAX_VALUE;button(-2);for(int i=0;i<20;i++)a.options.addWidget();wait(200000);assertEquals(1,dialogs());assertEquals(1,FakeLauncher.asked);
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
  WidgetSetup.disable(a);WidgetSetup.enable(a);assertEquals("Not placed",chip());wait(WidgetSetup.SETTLE);assertEquals("Active",chip());assertEquals(2,WidgetSetup.ids(c).size());
  WidgetSetup.disable(a);menu("Turn on and add to home screen");wait(5000);assertEquals("Active",chip());assertEquals(0,FakeLauncher.asked);assertEquals(0,dialogs());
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
 int alarms(){return Shadows.shadowOf((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms().size();}
 @Test @Config(sdk={26,34}) public void backgroundWork()throws Exception{
  String raw=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");
  for(int[] x:new int[][]{{0,0},{1,0},{0,10},{1,10}}){
   String n="alerts "+x[0]+" pause "+x[1];
   Reminders.prefs(c).edit().putString("zone","KDH04").putString("rawKDH04",raw).putInt("alerts",x[0]).putInt("pauseMinutes",x[1]).commit();
   FakeLauncher.ids.clear();FakeLauncher.put();WidgetSetup.enable(c);PrayerWidget.enable(c,true);io();
   assertFalse(n,jobs().isEmpty());
   WidgetSetup.disable(c);FakeLauncher.ids.clear();io();
   assertEquals(n,x[0]!=0||x[1]!=0,!jobs().isEmpty());if(x[0]==0&&x[1]==0)assertEquals(n,0,alarms());
  }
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

 /** 2,000 random steps against a model that keeps its own record and never reads the app's. */
 @Test @Config(sdk={28,35}) public void randomSteps()throws Exception{
  Random r=new Random(SEED);Set<Integer> real=new TreeSet<>();boolean on=true,front=true,running=false,away=false;int asked=0,placed=0;long expire=0,grace=0;
  Runnable screen=()->{};WidgetSetup.resumed(c,screen);int[] seen=new int[10];
  for(int n=0;n<2000;n++){
   int op=r.nextInt(10);String at="seed "+SEED+" step "+n+" op "+op;seen[op]++;
   if(op==0||op==1){ // ask, when the app is in front
    if(!front)continue;
    boolean was=WidgetSetup.start(c);assertEquals(at,!running,was);on=true;
    if(!running){running=true;away=false;asked++;expire=SystemClock.uptimeMillis()+120000;grace=0;}
   }else if(op==2){WidgetSetup.cancel();running=false;}
   else if(op==3){WidgetSetup.paused();front=false;if(running)away=true;grace=0;}
   else if(op==4){WidgetSetup.resumed(c,screen);front=true;if(running&&away)grace=SystemClock.uptimeMillis()+3000;}
   else if(op==5){if(!on)continue;real.add(FakeLauncher.put());WidgetSetup.changed(c,new Intent("x"));running=false;placed++;}
   else if(op==6){
    if(real.isEmpty()||running)continue;Integer gone=real.iterator().next();real.remove(gone);FakeLauncher.ids.remove(gone);WidgetSetup.changed(c,new Intent("x"));
   }else if(op==7){ // off; Android drops the widgets
    WidgetSetup.disable(c);on=running=false;real.clear();assertEquals(at,OFF,WidgetSetup.state(c));wait(1000);FakeLauncher.ids.clear();
   }else if(op==8){ // off and on before Android notices
    WidgetSetup.disable(c);WidgetSetup.enable(c);on=true;running=false;wait(6000);
   }else{
    int ms=new int[]{100,1000,4000,130000}[r.nextInt(4)];wait(ms);long now=SystemClock.uptimeMillis();
    if(running&&(now>=expire||front&&grace>0&&now>=grace))running=false;
   }
   assertEquals(at,!on?OFF:running?ADDING:real.isEmpty()?NOT_PLACED:ACTIVE,WidgetSetup.state(c));assertEquals(at,asked,FakeLauncher.asked);
   assertEquals(at,on?real:Collections.emptySet(),WidgetSetup.ids(c));
  }
  for(int n:seen)assertTrue(n>100);assertTrue(asked>50&&placed>50);
 }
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
