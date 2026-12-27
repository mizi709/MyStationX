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
 static final Set<Integer> ids=new TreeSet<>();static PendingIntent done;
 static void clear(){supported=accepts=true;registeredAt=0;asked=0;next=100;error=null;ids.clear();done=null;}
 static boolean registered(){return SystemClock.uptimeMillis()>=registeredAt;}
 /** The user confirms, or places a widget by hand. */
 static int put(){ids.add(++next);return next;}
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
