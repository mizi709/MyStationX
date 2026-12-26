package my.sonar.raya;
import android.app.UiModeManager;
import android.content.*;
import android.content.res.Configuration;
import android.hardware.*;
/** What this device can really do. Screens hide a feature that cannot work here instead of failing when opened. */
final class Device{
 static boolean tv(Context c){
  UiModeManager m=(UiModeManager)c.getSystemService(Context.UI_MODE_SERVICE);
  return c.getPackageManager().hasSystemFeature("android.software.leanback")
   ||(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION
   ||m!=null&&m.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION;
 }
 /** The same sensors Qibla uses. Many tablets and nearly all TVs have none. */
 static boolean compass(Context c){
  if(tv(c))return false;
  SensorManager s=(SensorManager)c.getSystemService(Context.SENSOR_SERVICE);
  return s!=null&&(s.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)!=null
   ||s.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)!=null&&s.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)!=null);
 }
 /** Boxes and sticks such as Mi Box can often locate themselves by Wi-Fi. A TV without any location source cannot. */
 static boolean location(Context c){
  if(!tv(c))return true;
  try{
   android.location.LocationManager m=(android.location.LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
   java.util.List<String> all=m==null?null:m.getAllProviders();
   return all!=null&&(all.contains("network")||all.contains("gps"));
  }catch(RuntimeException unavailable){return false;}
 }
 /** Prayer alerts chosen by the user. A TV has no place to show them, so an older choice there is ignored, not erased. */
 static int alerts(Context c){return tv(c)?0:Reminders.prefs(c).getInt("alerts",0);}
}
