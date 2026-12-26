package my.sonar.raya;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;
import org.json.*;
import static my.sonar.raya.Library.*;

public class PrayerWidget extends AppWidgetProvider{
 static final String TICK="my.sonar.raya.WIDGET_TICK";
 static final int GOLD=0xffffd98a,WHITE=0xffffffff;
 static final int[] shown={0,2,3,4,5};
 static final int[] cols={R.id.w_c0,R.id.w_c1,R.id.w_c2,R.id.w_c3,R.id.w_c4},names={R.id.w_n0,R.id.w_n1,R.id.w_n2,R.id.w_n3,R.id.w_n4},values={R.id.w_t0,R.id.w_t1,R.id.w_t2,R.id.w_t3,R.id.w_t4};
 enum Shape{SMALL,STRIP,WIDE,LARGE}
 static Shape shape(int w,int h){
  if(w<235)return Shape.SMALL;
  if(h<149)return Shape.STRIP;
  return h<242?Shape.WIDE:Shape.LARGE;
 }
 static int[] ids(Context c){
  try{
   AppWidgetManager m=AppWidgetManager.getInstance(c);
   int[] ids=m==null?null:m.getAppWidgetIds(new ComponentName(c,PrayerWidget.class));
   return ids==null?new int[0]:ids;
  }catch(RuntimeException unavailable){return new int[0];}
 }
 static boolean active(Context c){return ids(c).length>0;}
 /** Safe to call from anywhere: it does nothing when no widget is on the home screen. */
 static void update(Context c){
  Context app=c.getApplicationContext();
  io.execute(()->{try{draw(app);}catch(RuntimeException e){android.util.Log.w("Widget","Cannot update",e);}});
 }
 public void onReceive(Context c,Intent i){
  PendingResult pending=goAsync();Context app=c.getApplicationContext();
  new Thread(()->{
   try{Reminders.refresh(app,false);draw(app);}
   catch(RuntimeException e){android.util.Log.w("Widget","Cannot update",e);}
   finally{if(pending!=null)pending.finish();}
  },"PrayerWidget").start();
 }
 /** Immutable copy of what the widget may show about the radio. Only the main thread publishes it. */
 static final class Radio{
  final String id,title;final boolean on;
  Radio(String id,String title,boolean on){this.id=id;this.title=title;this.on=on;}
 }
 static final Radio OFF=new Radio("","",false);
 static volatile Radio radio=OFF;
 /** Called from the main thread on every radio change; only a different station or play state redraws. */
 static void radio(Context c,Audio s){
  Radio x=s==null||s.item==null?OFF:new Radio(s.item.id(),s.item.t,s.requested()),old=radio;
  if(x.on==old.on&&x.id.equals(old.id))return;
  radio=x;update(c);
 }
 static PendingIntent alarm(Context c,int code){
  return PendingIntent.getBroadcast(c,code,new Intent(c,PrayerWidget.class).setAction(TICK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 /**
  * Two alarms. The tick only moves the sun, so a sleeping phone is left asleep. The turn is a prayer or midnight,
  * at most six a day, and also runs in Doze so an old prayer is not still shown as next when the screen comes on.
  */
 static void schedule(Context c,long tick,long turn){
  AlarmManager m=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);PendingIntent a=alarm(c,741),b=alarm(c,745);
  if(tick==0){m.cancel(a);m.cancel(b);return;}
  m.set(AlarmManager.RTC,tick,a);
  if(Reminders.precise(c))try{
   if(Build.VERSION.SDK_INT>=23)m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,turn,b);else m.setExact(AlarmManager.RTC_WAKEUP,turn,b);return;
  }catch(SecurityException ignored){}
  if(Build.VERSION.SDK_INT>=23)m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,turn,b);else m.set(AlarmManager.RTC_WAKEUP,turn,b);
 }
 static synchronized void draw(Context c){
  int[] ids=ids(c);
  if(ids.length==0){schedule(c,0,0);return;}
  SharedPreferences prefs=Reminders.prefs(c);String zone=prefs.getString("zone","");
  long now=System.currentTimeMillis();WidgetPlan plan=null;
  try{plan=WidgetPlan.of(prefs.getString("month"+zone,""),zone,now);}catch(Exception missing){}
  schedule(c,plan==null?WidgetPlan.retry(now):plan.wake,plan==null?WidgetPlan.midnight(now):plan.turn);
  if(plan==null&&!zone.isEmpty())Reminders.refresh(c,true);
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  for(int id:ids){
   Bundle o=m.getAppWidgetOptions(id);
   int minW=o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),maxW=o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
   int minH=o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),maxH=o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
   if(minW<=0||maxH<=0){minW=maxW=320;minH=maxH=170;}
   RemoteViews tall=build(c,plan,zone,now,minW,maxH);
   m.updateAppWidget(id,maxW>minW&&minH>0&&minH<maxH?new RemoteViews(build(c,plan,zone,now,maxW,minH),tall):tall);
  }
 }
 static String place(Context c,String zone){
  try{
   JSONArray rows=new JSONArray(new String(read(c.getAssets().open("zones.json"),60000),"UTF-8"));
   for(int i=0;i<rows.length();i++)if(zone.equals(rows.getJSONObject(i).getString("jakimCode")))return zone+" • "+rows.getJSONObject(i).getString("daerah");
  }catch(Exception ignored){}
  return zone;
 }
 static PendingIntent open(Context c,int code,Intent i){
  return PendingIntent.getActivity(c,code,i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static RemoteViews build(Context c,WidgetPlan p,String zone,long now,int w,int h){
  boolean ms=Reminders.prefs(c).getBoolean("ms",false);
  Shape shape=shape(w,h);boolean wide=shape==Shape.WIDE||shape==Shape.LARGE,compact=shape==Shape.SMALL&&h<148;
  RemoteViews v=new RemoteViews(c.getPackageName(),shape==Shape.SMALL?R.layout.widget_small:shape==Shape.STRIP?R.layout.widget_strip:R.layout.widget_wide);
  float density=c.getResources().getDisplayMetrics().density;
  android.graphics.Bitmap sky;
  if(shape==Shape.SMALL)sky=Sky.draw(p,w,h,18,compact?0:w-18,h-50,h-14,density);
  else if(shape==Shape.STRIP)sky=Sky.draw(p,w,h,0,0,0,0,density);
  else{
   float base=h-(shape==Shape.LARGE?143:67);
   sky=Sky.draw(p,w,h,w*.56f,w-22,Math.min(60,base-27),base,density);
  }
  v.setImageViewBitmap(R.id.w_sky,sky);
  if(shape==Shape.SMALL){
   v.setViewPadding(R.id.w_text,Math.round(14*density),Math.round((compact?0:8)*density),Math.round(12*density),Math.round((compact?0:54)*density));
   for(int part:new int[]{R.id.w_date,R.id.w_place})v.setViewVisibility(part,compact?View.GONE:View.VISIBLE);
  }
  v.setViewVisibility(R.id.w_kicker,compact&&h<66||shape==Shape.WIDE&&h<163?View.GONE:View.VISIBLE);
  v.setOnClickPendingIntent(R.id.w_root,open(c,742,new Intent(c,Main.class).setAction("my.sonar.OPEN_PRAYER").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)));
  v.setTextViewText(R.id.w_place,zone.isEmpty()?"MyStationX":shape==Shape.SMALL||shape==Shape.STRIP?zone:place(c,zone));
  String date=WidgetPlan.date(now,ms);if(wide&&w<360)date=date.substring(0,date.length()-5);
  String hijri=p==null?"":p.hijri(ms);
  if(shape!=Shape.STRIP)v.setTextViewText(R.id.w_date,w<300&&!hijri.isEmpty()?hijri:join(date,hijri).replace("  ·  "," · "));
  String[] label=ms?WidgetPlan.bm:WidgetPlan.en;
  boolean ready=p!=null&&p.nextAt>0;
  String kicker,title;
  if(p==null){
   kicker=zone.isEmpty()?(ms?"Zon belum dipilih":"No zone yet"):(ms?"Tiada jadual hari ini":"No timetable for today");
   title=zone.isEmpty()?(ms?"Tekan untuk pilih":"Tap to choose"):(ms?"Tekan untuk kemas kini":"Tap to update");
  }else{
   kicker=p.entered>=0?(ms?"Masuk waktu "+label[p.entered]:label[p.entered]+" has begun"):(ms?"Seterusnya":"Next prayer");
   title=label[p.next]+(p.tomorrow?ms?" esok":" tomorrow":"")+(ready?"  "+PrayerMath.display(p.nextTime):"  —");
  }
  v.setTextViewText(R.id.w_kicker,kicker);v.setTextColor(R.id.w_kicker,p!=null&&p.entered>=0?GOLD:0xe6ffffff);
  v.setTextViewText(R.id.w_next,title);
  boolean counts=ready&&Build.VERSION.SDK_INT>=24;
  v.setViewVisibility(R.id.w_count,counts?View.VISIBLE:View.GONE);
  if(counts){
   v.setChronometerCountDown(R.id.w_count,true);
   v.setChronometer(R.id.w_count,SystemClock.elapsedRealtime()+p.nextAt-now,null,true);
  }
  if(!wide)return v;
  for(int i=0;i<5;i++){
   int n=shown[i];boolean on=ready&&!p.tomorrow&&n==p.next;String time=p==null?"":p.times[n];
   v.setTextViewText(names[i],label[n]);v.setTextViewText(values[i],time.isEmpty()?"–":PrayerMath.display(time));
   v.setTextColor(names[i],on?GOLD:0xe6ffffff);v.setTextColor(values[i],on?GOLD:WHITE);
   v.setInt(cols[i],"setBackgroundResource",on?R.drawable.widget_next:0);
  }
  v.setOnClickPendingIntent(R.id.w_qibla,open(c,743,new Intent(c,Qibla.class)));
  v.setContentDescription(R.id.w_qibla,ms?"Arah kiblat":"Qibla direction");
  Radio s=radio;boolean playing=s.on;
  int icon=playing?R.drawable.widget_pause:R.drawable.widget_play;String act=playing?(ms?"Jeda radio":"Pause radio"):(ms?"Main radio":"Play radio");
  PendingIntent radio=open(c,744,new Intent(c,WidgetRadio.class).putExtra("play",!playing));
  boolean large=shape==Shape.LARGE;
  v.setViewVisibility(R.id.w_radio,large?View.GONE:View.VISIBLE);
  v.setViewVisibility(R.id.w_extra,large?View.VISIBLE:View.GONE);
  if(!large){
   v.setImageViewResource(R.id.w_radio,icon);v.setContentDescription(R.id.w_radio,act);v.setOnClickPendingIntent(R.id.w_radio,radio);
  }else{
   String more="";
   if(p!=null)more=join(p.imsak.isEmpty()?"":"Imsak "+PrayerMath.display(p.imsak),"Syuruk "+PrayerMath.display(p.times[1]),p.dhuha.isEmpty()?"":"Dhuha "+PrayerMath.display(p.dhuha));
   v.setTextViewText(R.id.w_more,more);
   String station=s.title;
   if(station.isEmpty()){Item last=WidgetRadio.last(c);if(last!=null)station=last.t;}
   v.setImageViewResource(R.id.w_play,icon);
   v.setTextViewText(R.id.w_station,station.isEmpty()?(ms?"Buka radio":"Open radio"):station);
   v.setTextViewText(R.id.w_state,playing?(ms?"Radio dibuka":"Radio on"):station.isEmpty()?"MyStationX":(ms?"Tekan untuk main":"Tap to play"));
   v.setContentDescription(R.id.w_bar,act+(station.isEmpty()?"":", "+station));v.setOnClickPendingIntent(R.id.w_bar,radio);
  }
  return v;
 }
 /** Asks the launcher to place the widget. False when it cannot, so the caller can explain the manual way. */
 static boolean pin(Context c){
  if(Build.VERSION.SDK_INT<26)return false;
  try{
   AppWidgetManager m=AppWidgetManager.getInstance(c);
   return m!=null&&m.isRequestPinAppWidgetSupported()&&m.requestPinAppWidget(new ComponentName(c,PrayerWidget.class),null,null);
  }catch(RuntimeException e){return false;}
 }
}
