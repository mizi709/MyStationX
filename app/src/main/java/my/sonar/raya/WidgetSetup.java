package my.sonar.raya;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.util.*;
/**
 * Placing the prayer widget, one request at a time. Main thread only. It knows no Activity: the screen in front registers
 * an observer and clears it when it leaves, so nothing here can keep a screen alive or open a dialog on one.
 *
 * What Android can tell an app is limited. An ID means the widget is registered, not that the launcher draws it, and
 * nothing is reported when the user says no. So the answer to a request is "placed" or "not confirmed", never "failed".
 */
final class WidgetSetup{
 enum State{ACTIVE,OFF,NOT_PLACED,ADDING}
 /** KEPT: Android kept a widget from before off, so none was added. */
 enum Result{NONE,PLACED,KEPT,CANCELLED,UNSUPPORTED,NOT_REGISTERED,REJECTED,UNCONFIRMED,ERROR}
 static final String PINNED="my.sonar.raya.WIDGET_PINNED";
 /**
  * Waits up to WAIT for Android to register the widget, looking every STEP at first and every second later. Android
  * announces a component change after one second, or ten just after the phone starts.
  */
 static final int STEP=300,WAIT=15000;
 /** GRACE: after the user comes back from the launcher. EXPIRE: a request never lives longer, whatever happens. */
 static final int GRACE=3000,EXPIRE=120000;
 /** How long IDs from before "off" are doubted once the widget is on again: longer than the ten seconds above. */
 static final int SETTLE=12000;
 private static final Handler main=new Handler(Looper.getMainLooper());
 private static Runnable observer,retry,expiry,back;
 private static int session,last,tries;
 private static boolean asked,away,confirmed;
 private static Set<Integer> before=new HashSet<>(),kept=new HashSet<>();
 private static final Set<Integer> old=new HashSet<>();
 private static long doubt,until,deadline;
 private static String token="";
 static Result result=Result.NONE;
 private static String error="";

 /** Goes on while the phone sleeps, which Handler delays do not. */
 private static long now(){return SystemClock.elapsedRealtime();}
 static State state(Context c){
  if(!PrayerWidget.enabled(c))return State.OFF;
  return running()?State.ADDING:ids(c).isEmpty()?State.NOT_PLACED:State.ACTIVE;
 }
 static boolean running(){return session!=0&&now()<deadline;}
 /** Widgets Android has registered. After off and on it can still name those it is about to drop. */
 static Set<Integer> ids(Context c){
  Set<Integer> all=new HashSet<>();for(int id:PrayerWidget.ids(c))all.add(id);
  if(PrayerWidget.enabled(c)){
   old.retainAll(all);
   if(!old.isEmpty()&&now()>=doubt&&registered(c))old.clear(); // it had time to drop them and did not
   all.removeAll(old);
  }
  return all;
 }
 /** What has appeared since the request began, or null. */
 private static Result found(Context c){
  Set<Integer> fresh=ids(c);fresh.removeAll(before);if(fresh.isEmpty())return null;
  fresh.removeAll(kept);return fresh.isEmpty()?Result.KEPT:Result.PLACED;
 }
 static boolean registered(Context c){
  try{
   ComponentName me=new ComponentName(c,PrayerWidget.class);
   for(AppWidgetProviderInfo i:AppWidgetManager.getInstance(c).getInstalledProviders())if(me.equals(i.provider))return true;
  }catch(RuntimeException unavailable){note("providers",unavailable);}
  return false;
 }
 /** Asks for a widget. False if a request is already running. */
 static boolean start(Context x){
  Context c=x.getApplicationContext();
  if(session!=0&&!expired(c))return false;
  enable(c);
  before=ids(c);kept=new HashSet<>(old);session=++last;tries=0;asked=away=confirmed=false;error=token="";result=Result.NONE;
  deadline=now()+EXPIRE;until=now()+WAIT;
  expiry=()->expired(c);main.postDelayed(expiry,EXPIRE);
  log("start "+session);tell();attempt(c,session);return true;
 }
 /** Ends a request that is past its deadline. Checked at every step, because timers stand still while the phone sleeps. */
 private static boolean expired(Context c){
  if(session==0||now()<deadline)return false;
  finish(c);return true;
 }
 private static void finish(Context c){Result r=found(c);end(r==null?Result.UNCONFIRMED:r);}
 private static void attempt(Context c,int s){
  if(s!=session||asked||expired(c))return;
  if(!PrayerWidget.enabled(c)){end(Result.CANCELLED);return;}
  Result r=found(c);if(r!=null){end(r);return;}
  if(observer==null)return; // resumed() goes on from here; Android accepts requests only from a visible app
  if(Build.VERSION.SDK_INT<26){end(Result.UNSUPPORTED);return;}
  boolean known=registered(c);
  if((!known||!old.isEmpty())&&now()<until){retry=()->attempt(c,s);main.postDelayed(retry,tries++<11?STEP:1000);return;}
  try{
   AppWidgetManager m=AppWidgetManager.getInstance(c);
   if(!m.isRequestPinAppWidgetSupported()){end(Result.UNSUPPORTED);return;}
   // The address makes each request a different PendingIntent. Extras would not.
   token="mystationx:widget/"+UUID.randomUUID();
   PendingIntent ok=PendingIntent.getBroadcast(c,745,new Intent(c,PrayerWidget.class).setAction(PINNED).setData(android.net.Uri.parse(token)),PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_IMMUTABLE);
   if(!m.requestPinAppWidget(new ComponentName(c,PrayerWidget.class),null,ok)){end(known?Result.REJECTED:Result.NOT_REGISTERED);return;}
   asked=true;log("accepted "+s);
  }catch(RuntimeException refused){note("pin",refused);end(Result.ERROR);}
 }
 private static void end(Result r){
  log("end "+session+" "+r);session=0;result=r;
  for(Runnable x:new Runnable[]{retry,expiry,back})if(x!=null)main.removeCallbacks(x);
  retry=expiry=back=null;tell();
 }
 /** The user cancelled. A launcher that already has the request cannot be called back; its widget still counts. */
 static void cancel(){if(session!=0)end(Result.CANCELLED);}
 /** The user went to another tab. A request the launcher already has stays open, without a dialog. */
 static void leave(){if(!asked)cancel();}
 private static void tell(){if(observer!=null)observer.run();}

 static void resumed(Context x,Runnable screen){
  Context c=x.getApplicationContext();observer=screen;
  if(session!=0&&!expired(c)){
   int s=session;Result r=found(c);
   if(r!=null)end(r);
   else if(!asked){if(retry!=null)main.removeCallbacks(retry);until=now()+WAIT;attempt(c,s);}
   else if(away){
    if(back!=null)main.removeCallbacks(back);
    back=()->{if(s==session)finish(c);};main.postDelayed(back,GRACE);
   }
  }
  tell();
 }
 static void paused(){observer=null;if(back!=null)main.removeCallbacks(back);if(asked)away=true;}
 /** Android told the widget something: added, removed, resized or due for an update. */
 static void changed(Context c,Intent i){
  if(PINNED.equals(i.getAction())){
   // Only noted: a widget that Android lists is what counts.
   boolean mine=session!=0&&asked&&token.equals(i.getDataString());if(mine)confirmed=true;log("launcher confirmed, this request: "+mine);
  }
  if(session!=0&&!expired(c)){Result r=found(c);if(r!=null){end(r);return;}}
  tell();
 }

 static void enable(Context x){
  Context c=x.getApplicationContext();if(PrayerWidget.enabled(c))return;
  PrayerWidget.enable(c,true);doubt=now()+SETTLE;
  if(!old.isEmpty())main.postDelayed(WidgetSetup::tell,SETTLE);
  log("enabled");tell();
 }
 /** Android drops the widgets a moment later. This is the only way an app can take them away. */
 static void disable(Context x){
  Context c=x.getApplicationContext();
  for(int id:PrayerWidget.ids(c))old.add(id);doubt=Long.MAX_VALUE;
  PrayerWidget.enable(c,false);log("disabled");
  if(session!=0)cancel();else tell();
 }

 private static void note(String where,RuntimeException e){error=where+": "+e.getClass().getSimpleName();log(error);}
 private static Boolean debug;
 private static void log(String s){if(debug!=null&&debug)android.util.Log.d("WidgetSetup",s);}
 static void init(Context c){debug=(c.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;}
 /** How late Android was with the last change. With exact alarms more than a few seconds is the phone maker's saving. */
 private static String late(Context c){
  android.content.SharedPreferences p=Reminders.prefs(c);long due=p.getLong("alarmDue",0);if(due==0)return "";
  Calendar d=Times.now();d.setTimeInMillis(due);return "\nLast change: due "+PrayerMath.clock(d.get(11),d.get(12))+", came "+p.getLong("alarmLate",0)/1000+" s late";
 }
 /** Shown on the phone only, when the user opens it. Nothing personal, and nothing is sent. */
 static String report(Context c){
  String home="?";boolean pin=false;
  try{
   ResolveInfo r=c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
   if(r!=null&&r.activityInfo!=null)home=r.activityInfo.packageName;
  }catch(RuntimeException ignored){}
  try{pin=Build.VERSION.SDK_INT>=26&&AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported();}catch(RuntimeException e){note("supported",e);}
  String version="?";try{version=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception ignored){}
  return "MyStationX "+version+"\nAndroid "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\n"+Build.MANUFACTURER+" "+Build.MODEL
   +"\nLauncher: "+home+"\nLauncher can add widgets: "+(pin?"yes":"no")+"\nWidget switched on: "+(PrayerWidget.enabled(c)?"yes":"no")
   +"\nRegistered with Android: "+(registered(c)?"yes":"no")+"\nWidgets listed by Android: "+ids(c).size()+" (an app cannot see if they are drawn)"
   +"\nLast request: "+(running()?asked?"waiting for launcher":"preparing":result)+(tries>0?", "+tries+" waits":"")+(confirmed?", confirmed by launcher":"")
   +"\nExact alarms: "+(Reminders.precise(c)?"yes":"no")+late(c)
   +(error.isEmpty()?"":"\nError: "+error);
 }
}
