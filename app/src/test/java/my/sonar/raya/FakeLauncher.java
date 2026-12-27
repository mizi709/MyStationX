package my.sonar.raya;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import java.util.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAppWidgetManager;
/**
 * Android's widget service and a launcher that do only what a test tells them. Robolectric's own places a widget at once
 * and never forgets one, which no phone does.
 */
@Implements(AppWidgetManager.class)
public class FakeLauncher extends ShadowAppWidgetManager{
 static boolean supported,accepts;static long registeredAt;static int asked,next;static RuntimeException error;
 static final Set<Integer> ids=new TreeSet<>();
 /** What the user sees. A launcher may keep a blank tile after Android forgot its ID, or fail to draw one it lists. */
 static final Map<Integer,String> tiles=new TreeMap<>();
 static final Handler time=new Handler(Looper.getMainLooper());static PendingIntent done;
 static void clear(){supported=accepts=true;registeredAt=0;asked=0;next=100;error=null;ids.clear();tiles.clear();time.removeCallbacksAndMessages(null);done=null;}
 static boolean registered(){return SystemClock.uptimeMillis()>=registeredAt;}
 /** The user confirms, or places a widget by hand. */
 static int put(){ids.add(++next);tiles.put(next,"drawn");return next;}
 /** Android drops these widgets after a while. The launcher keeps a blank tile if told to. */
 static void drop(int ms,boolean blank,Integer... which){
  time.postDelayed(()->{for(int id:which){ids.remove(id);if(blank)tiles.put(id,"blank");else tiles.remove(id);}},ms);
 }
 @Implementation protected int[] getAppWidgetIds(ComponentName n){
  int[] a=new int[ids.size()];int i=0;for(int x:ids)a[i++]=x;return a;
 }
 @Implementation(minSdk=26) protected boolean isRequestPinAppWidgetSupported(){return supported;}
 @Implementation(minSdk=26) protected boolean requestPinAppWidget(ComponentName n,Bundle extras,PendingIntent ok){
  if(error!=null)throw error;
  if(!registered())return false;
  asked++;done=ok;return accepts;
 }
 @Implementation protected List<AppWidgetProviderInfo> getInstalledProviders(){
  List<AppWidgetProviderInfo> all=new ArrayList<>();if(!registered())return all;
  AppWidgetProviderInfo i=new AppWidgetProviderInfo();i.provider=new ComponentName(org.robolectric.RuntimeEnvironment.getApplication(),PrayerWidget.class);all.add(i);return all;
 }
}
