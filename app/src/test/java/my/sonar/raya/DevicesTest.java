package my.sonar.raya;
import static org.junit.Assert.*;
import android.app.*;
import android.content.*;
import android.hardware.*;
import android.view.*;
import android.widget.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
/** Opens the app and every tab as a small phone, a tablet and a TV, from Android 6 upwards.
 * On Android 5 Robolectric cannot shorten any text, even in a plain TextView, so only the widget is checked there. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={23,24,28,31,34},application=Application.class)
public class DevicesTest{
 static void texts(View v,Set<String> out){
  if(v instanceof TextView)out.add(((TextView)v).getText().toString());
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)texts(((ViewGroup)v).getChildAt(i),out);
 }
 static void compass(Context c){
  Shadows.shadowOf((SensorManager)c.getSystemService(Context.SENSOR_SERVICE)).addSensor(org.robolectric.shadows.ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR));
 }
 static final String[] PRAYER={"Daily notifications"},SETTINGS={"Prayer notifications","Prayer widget  •  Off"};
 void open(boolean tv){open(tv,false);}
 void open(boolean tv,boolean qibla){open(tv,qibla,!tv);}
 void open(boolean tv,boolean qibla,boolean locate){
  Context c=RuntimeEnvironment.getApplication();
  Shadows.shadowOf(c.getPackageManager()).setSystemFeature("android.software.leanback",tv);
  Reminders.prefs(c).edit().putBoolean("daily",false).putBoolean("asked",true).putInt("ambientMinutes",0).commit();
  ActivityController<Main> a=Robolectric.buildActivity(Main.class).setup();
  assertEquals(tv,a.get().tv);
  for(int t=0;t<5;t++){
   a.get().switchTab(t);Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertEquals(t,a.get().tab);assertTrue("tab "+t,a.get().body.getChildCount()>0);
   Set<String> seen=new HashSet<>();texts(a.get().body,seen);
   if(t==2){for(String x:PRAYER)assertEquals(x,!tv,seen.contains(x));assertEquals("Locate",locate,seen.contains("Locate"));assertEquals(qibla,seen.contains("Qibla compass"));assertEquals(!tv&&!qibla,seen.contains("Qibla bearing"));assertTrue(seen.contains("Zone")&&seen.contains("Refresh"));}
   if(t==3)for(String x:SETTINGS)assertEquals(x,!tv,seen.contains(x));
   if(t>1){boolean pause=false;for(String x:seen)pause|=x.startsWith("Smart Prayer Pause");assertEquals("tab "+t,t!=4,pause);}
  }
  a.pause().stop().destroy();
 }
 @Test @Config(qualifiers="w320dp-h533dp-hdpi") public void smallPhone(){open(false);}
 @Test @Config(qualifiers="sw800dp-w1280dp-h800dp-land-xhdpi") public void tablet(){open(false);}
 @Test @Config(qualifiers="w960dp-h540dp-land-television-xhdpi") public void tv(){
  Context c=RuntimeEnvironment.getApplication();compass(c); // some boxes report sensors they do not have
  Reminders.prefs(c).edit().putInt("alerts",7).putString("zone","KDH04").commit();
  providers(c);open(true);assertEquals(0,Device.alerts(c));assertFalse(Reminders.needed(c));
 }
 static void providers(Context c,String... on){
  org.robolectric.shadows.ShadowLocationManager m=Shadows.shadowOf((android.location.LocationManager)c.getSystemService(Context.LOCATION_SERVICE));
  for(String x:new String[]{"gps","network"})if(!Arrays.asList(on).contains(x))m.removeProvider(x);
  for(String x:on)m.setProviderEnabled(x,true);
 }
 /** Every button in Prayer and Settings must be reachable with the arrow keys alone. */
 @Test @Config(sdk=34,qualifiers="w960dp-h540dp-land-television-xhdpi") public void remoteReachesEveryButton(){
  Context c=RuntimeEnvironment.getApplication();Shadows.shadowOf(c.getPackageManager()).setSystemFeature("android.software.leanback",true);
  Reminders.prefs(c).edit().putBoolean("daily",false).putInt("ambientMinutes",0).commit();
  org.robolectric.shadows.ShadowInstrumentation.getInstrumentation().setInTouchMode(false); // a remote, not a finger
  for(boolean locate:new boolean[]{true,false}){
   if(locate)providers(c,"network");else providers(c);
   ActivityController<Main> a=Robolectric.buildActivity(Main.class).setup().visible();
   for(int t=2;t<4;t++){
    a.get().switchTab(t);Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    View start=a.get().root.findFocus(); // Robolectric does not track getCurrentFocus()
    assertNotNull("tab "+t+" has focus",start);
    if(t==2){Set<String> first=new HashSet<>();texts(start,first);assertTrue(first+"",first.contains(locate?"Locate":"Zone"));}
    Set<View> found=new HashSet<>(),want=new HashSet<>();Deque<View> todo=new ArrayDeque<>();todo.add(start);
    while(!todo.isEmpty()){
     View v=todo.poll();if(v==null||!found.add(v))continue;
     for(int d:new int[]{View.FOCUS_UP,View.FOCUS_DOWN,View.FOCUS_LEFT,View.FOCUS_RIGHT}){View n=v.focusSearch(d);if(n!=null)todo.add(n);}
    }
    buttons(a.get().root,want);want.removeAll(found);
    Set<String> missed=new TreeSet<>();for(View v:want)texts(v,missed);
    assertTrue("tab "+t+" cannot reach "+missed,want.isEmpty());
   }
   a.pause().stop().destroy();
  }
 }
 static TextView chip(View v,String start){
  if(v instanceof TextView&&((TextView)v).getText().toString().startsWith(start))return (TextView)v;
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){TextView x=chip(((ViewGroup)v).getChildAt(i),start);if(x!=null)return x;}
  return null;
 }
 static android.app.AlertDialog dialog(){return org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();}
 static String said(){return Shadows.shadowOf(dialog()).getMessage().toString();}
 static void press(){dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();}
 static void wait(int ms){Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));}
 /** Settings turns the widget on and off, and helps when the launcher stays silent or cannot place widgets. */
 @Test @Config(sdk={23,28,34},qualifiers="w411dp-h891dp-xxhdpi") public void widgetSwitch(){
  Context c=RuntimeEnvironment.getApplication();Reminders.prefs(c).edit().putBoolean("daily",false).putInt("ambientMinutes",0).commit();
  android.appwidget.AppWidgetManager m=android.appwidget.AppWidgetManager.getInstance(c);
  if(android.os.Build.VERSION.SDK_INT>=26)Shadows.shadowOf(m).setRequestPinAppWidgetSupported(true);
  Main a=Robolectric.buildActivity(Main.class).setup().get();a.switchTab(3);
  chip(a.body,"Prayer widget").performClick();press();wait(1500);
  // The simulated launcher places it at once. Take it away again: a launcher that accepts and then does nothing.
  for(int id:m.getAppWidgetIds(new ComponentName(c,PrayerWidget.class)))Shadows.shadowOf(m).bindAppWidgetId(id,new ComponentName(c,"none"));
  wait(5000);
  assertTrue(said(),said().startsWith("1. Hold"));press();
  Shadows.shadowOf(m).createWidget(PrayerWidget.class,R.layout.widget_wide);
  a.options.widgetChanged();assertEquals("Prayer widget  •  On",chip(a.body,"Prayer widget").getText().toString());
  chip(a.body,"Prayer widget").performClick();assertTrue(said().startsWith("Turning it off"));press();
  assertEquals("Prayer widget  •  Off",chip(a.body,"Prayer widget").getText().toString());
  assertFalse(PrayerWidget.enabled(c));assertFalse(Reminders.needed(c));
  chip(a.body,"Prayer widget").performClick();press();assertTrue("on again",PrayerWidget.enabled(c));
  wait(5000);if(android.os.Build.VERSION.SDK_INT<26)a.options.widgetChanged(); // placed by hand, then back to the app
  assertEquals("Prayer widget  •  On",chip(a.body,"Prayer widget").getText().toString());
 }
 static void buttons(View v,Set<View> out){
  if(v.getVisibility()!=View.VISIBLE)return;
  if(v.isClickable()&&v.isFocusable())out.add(v);
  if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)buttons(((ViewGroup)v).getChildAt(i),out);
 }
 /** Mi Box and similar: a TV with Wi-Fi location but no GPS. */
 @Test @Config(qualifiers="w960dp-h540dp-land-television-xhdpi") public void boxWithLocation(){
  providers(RuntimeEnvironment.getApplication(),"network");open(true,false,true);
 }
 @Test @Config(qualifiers="w411dp-h891dp-xxhdpi") public void phoneWithCompass(){compass(RuntimeEnvironment.getApplication());open(false,true);}
 @Test @Config(sdk={21,23,28,34}) public void widget()throws Exception{
  Context c=RuntimeEnvironment.getApplication();
  String raw=new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");long now=PrayerWidgetTest.at(14,52);
  for(int[] s:new int[][]{{150,167},{316,70},{316,167},{600,300}}){
   View v=PrayerWidget.build(c,WidgetPlan.of(raw,"KDH04",now),"KDH04",now,s[0],s[1]).apply(c,new FrameLayout(c));
   assertEquals("Asr  4:41 PM",((TextView)v.findViewById(R.id.w_next)).getText().toString());
  }
 }
}
