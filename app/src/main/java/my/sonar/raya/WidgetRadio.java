package my.sonar.raya;
import android.app.Activity;
import android.content.*;
import android.os.*;
import org.json.*;
import static my.sonar.raya.Library.*;
/** Invisible step behind the widget's radio button. An activity may always start playback; a widget broadcast may not. */
public class WidgetRadio extends Activity{
 /** Separate actions give separate PendingIntents, so building Play can never change a Pause already on screen. */
 static final String PLAY="my.sonar.raya.WIDGET_PLAY",PAUSE="my.sonar.raya.WIDGET_PAUSE";
 static Item last(Context c){
  SharedPreferences p=c.getSharedPreferences("sona",0);String id=p.getString("lastRadio","");
  if(id.isEmpty())return null;
  try{for(Item x:seed(c))if(x.k==0&&x.id().equals(id)&&x.u.startsWith("https://"))return x;}catch(Exception ignored){}
  try{Item x=new Item(new JSONObject(p.getString("radioCard","{}")));if(x.k==0&&x.id().equals(id)&&x.u.startsWith("https://"))return x;}catch(Exception ignored){}
  return null;
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);
  try{
   Audio s=Audio.live;Item x;boolean play=!PAUSE.equals(getIntent().getAction());
   // Does what the button showed. After Android killed the app, an old Pause must not start the radio.
   if(!play||s!=null&&s.requested()){
    if(!play&&s!=null&&s.requested())s.toggle();
    else PrayerWidget.update(this);
   }else if(s!=null&&s.item!=null)s.toggle();
   else if((x=last(this))==null)startActivity(new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   else{
    Intent i=new Intent(this,Audio.class).putExtra("auth",Audio.token).putExtra("queue",new JSONArray().put(x.json()).toString()).putExtra("item",x.json().toString());
    if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
   }
  }catch(RuntimeException e){android.util.Log.w("Widget","Radio unavailable",e);}
  finish();
 }
}
