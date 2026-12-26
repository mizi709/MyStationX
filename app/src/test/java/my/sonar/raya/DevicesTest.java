package my.sonar.raya;
import static org.junit.Assert.*;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.nio.file.*;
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
 void open(boolean tv){
  Context c=RuntimeEnvironment.getApplication();
  Shadows.shadowOf(c.getPackageManager()).setSystemFeature("android.software.leanback",tv);
  Reminders.prefs(c).edit().putBoolean("daily",false).putBoolean("asked",true).putInt("ambientMinutes",0).commit();
  ActivityController<Main> a=Robolectric.buildActivity(Main.class).setup();
  assertEquals(tv,a.get().tv);
  for(int t=0;t<5;t++){
   a.get().switchTab(t);Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertEquals(t,a.get().tab);assertTrue("tab "+t,a.get().body.getChildCount()>0);
  }
  a.pause().stop().destroy();
 }
 @Test @Config(qualifiers="w320dp-h533dp-hdpi") public void smallPhone(){open(false);}
 @Test @Config(qualifiers="sw800dp-w1280dp-h800dp-land-xhdpi") public void tablet(){open(false);}
 @Test @Config(qualifiers="w960dp-h540dp-land-television-xhdpi") public void tv(){open(true);}
 @Test @Config(sdk={21,23,28,34}) public void widget()throws Exception{
  Context c=RuntimeEnvironment.getApplication();
  String raw=new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");long now=PrayerWidgetTest.at(14,52);
  for(int[] s:new int[][]{{150,167},{316,70},{316,167},{600,300}}){
   View v=PrayerWidget.build(c,WidgetPlan.of(raw,"KDH04",now),"KDH04",now,s[0],s[1]).apply(c,new FrameLayout(c));
   assertEquals("Asr  4:41 PM",((TextView)v.findViewById(R.id.w_next)).getText().toString());
  }
 }
}
