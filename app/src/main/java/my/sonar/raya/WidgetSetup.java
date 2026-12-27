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
 enum Result{NONE,PLACED,CANCELLED,UNSUPPORTED,NOT_REGISTERED,REJECTED,UNCONFIRMED,ERROR}
 static final String PINNED="my.sonar.raya.WIDGET_PINNED";
 /** Waits up to WAIT for Android to register the widget, looking every STEP. */
 static final int STEP=300,WAIT=3300;
 /** After the user comes back from the launcher, and for a launcher that never shows anything. */
 static final int GRACE=3000,EXPIRE=120000;
 /** How long IDs from before "off" are doubted once the widget is on again. */
 static final int SETTLE=5000;
 private static final Handler main=new Handler(Looper.getMainLooper()),settle=new Handler(Looper.getMainLooper());
 private static Runnable observer;
 private static int session,last,tries,visit;
 private static boolean asked,away,confirmed;
 private static Set<Integer> before=new HashSet<>();
 private static final Set<Integer> old=new HashSet<>();
 private static long doubt,until;
 static Result result=Result.NONE;
 private static String error="";

 static State state(Context c){
  if(!PrayerWidget.enabled(c))return State.OFF;
  return session!=0?State.ADDING:ids(c).isEmpty()?State.NOT_PLACED:State.ACTIVE;
 }
 static boolean running(){return session!=0;}
 /** Widgets Android has registered. Just after off and on it can still name those it is about to drop. */
 static Set<Integer> ids(Context c){
  Set<Integer> now=new HashSet<>();for(int id:PrayerWidget.ids(c))now.add(id);
  if(PrayerWidget.enabled(c)){
   if(SystemClock.uptimeMillis()>=doubt)old.clear();
   old.retainAll(now);now.removeAll(old);
  }
  return now;
 }
 private static boolean placed(Context c){Set<Integer> now=ids(c);now.removeAll(before);return !now.isEmpty();}
 static boolean registered(Context c){
  try{
   ComponentName me=new ComponentName(c,PrayerWidget.class);
   for(AppWidgetProviderInfo i:AppWidgetManager.getInstance(c).getInstalledProviders())if(me.equals(i.provider))return true;
  }catch(RuntimeException unavailable){note("providers",unavailable);}
  return false;
 }
 /** Asks for a widget. False if a request is already running. */
 static boolean start(Context x){
  if(session!=0)return false;
  Context c=x.getApplicationContext();enable(c);
  before=ids(c);session=++last;tries=0;until=SystemClock.uptimeMillis()+WAIT;asked=away=confirmed=false;error="";result=Result.NONE;
  log("start "+session);tell();attempt(c,session);return true;
 }
 private static void attempt(Context c,int s){
  if(s!=session||asked)return;
  if(!PrayerWidget.enabled(c)){end(Result.CANCELLED);return;}
  if(placed(c)){end(Result.PLACED);return;}
  if(observer==null)return; // resumed() goes on from here; Android accepts requests only from a visible app
  if(Build.VERSION.SDK_INT<26){end(Result.UNSUPPORTED);return;}
  boolean known=registered(c);
  if((!known||!old.isEmpty())&&SystemClock.uptimeMillis()<until){tries++;main.postDelayed(()->attempt(c,s),STEP);return;}
  if(!old.isEmpty()){ // Android kept them through off and on, so they are in use
   old.clear();if(placed(c)){end(Result.PLACED);return;}
  }
  try{
   AppWidgetManager m=AppWidgetManager.getInstance(c);
   if(!m.isRequestPinAppWidgetSupported()){end(Result.UNSUPPORTED);return;}
   PendingIntent ok=PendingIntent.getBroadcast(c,745,new Intent(c,PrayerWidget.class).setAction(PINNED),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   if(!m.requestPinAppWidget(new ComponentName(c,PrayerWidget.class),null,ok)){end(known?Result.REJECTED:Result.NOT_REGISTERED);return;}
   asked=true;log("accepted "+s);
   main.postDelayed(()->{if(s==session)end(placed(c)?Result.PLACED:Result.UNCONFIRMED);},EXPIRE);
  }catch(RuntimeException refused){note("pin",refused);end(Result.ERROR);}
 }
 private static void end(Result r){
  log("end "+session+" "+r);session=0;result=r;main.removeCallbacksAndMessages(null);tell();
 }
 static void cancel(){if(session!=0)end(Result.CANCELLED);}
 /** The user went to another tab. A request the launcher already has stays open, without a dialog. */
 static void leave(){if(!asked)cancel();}
 private static void tell(){if(observer!=null)observer.run();}

 static void resumed(Context x,Runnable screen){
  Context c=x.getApplicationContext();observer=screen;
  if(session!=0){
   int s=session;
   if(placed(c)){end(Result.PLACED);return;}
   int v=++visit;
   if(!asked){main.removeCallbacksAndMessages(null);until=SystemClock.uptimeMillis()+WAIT;attempt(c,s);}
   else if(away)main.postDelayed(()->{if(s==session&&v==visit&&observer!=null)end(placed(c)?Result.PLACED:Result.UNCONFIRMED);},GRACE);
  }
  tell();
 }
 static void paused(){observer=null;visit++;if(asked)away=true;}
 /** Android told the widget something: added, removed, resized or due for an update. */
 static void changed(Context c,Intent i){
  if(PINNED.equals(i.getAction())){
   if(asked)confirmed=true;log("launcher confirmed"); // only noted: a widget that Android lists is what counts
  }
  if(session!=0&&placed(c))end(Result.PLACED);else tell();
 }

 static void enable(Context x){
  Context c=x.getApplicationContext();if(PrayerWidget.enabled(c))return;
  PrayerWidget.enable(c,true);doubt=SystemClock.uptimeMillis()+SETTLE;
  if(!old.isEmpty())settle.postDelayed(WidgetSetup::tell,SETTLE);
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
   +"\nRegistered with Android: "+(registered(c)?"yes":"no")+"\nWidgets placed: "+ids(c).size()
   +"\nLast request: "+(session!=0?asked?"waiting for launcher":"preparing":result)+(tries>0?", "+tries+" waits":"")+(confirmed?", confirmed by launcher":"")
   +(error.isEmpty()?"":"\nError: "+error);
 }
}
