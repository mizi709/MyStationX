package my.sonar.raya;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;
import org.json.*;
import static my.sonar.raya.Library.*;

public class PrayerWidget extends AppWidgetProvider{
 static final String TICK="my.sonar.raya.WIDGET_TICK";
 static final int GOLD=0xffffd98a,WHITE=0xffffffff;
 static final int[] shown={0,1,2,3,4,5};
 static final int[] cols={R.id.w_c0,R.id.w_cs,R.id.w_c1,R.id.w_c2,R.id.w_c3,R.id.w_c4},names={R.id.w_n0,R.id.w_ns,R.id.w_n1,R.id.w_n2,R.id.w_n3,R.id.w_n4},values={R.id.w_t0,R.id.w_ts,R.id.w_t1,R.id.w_t2,R.id.w_t3,R.id.w_t4};
 enum Shape{SMALL,STRIP,WIDE,LARGE}
 static Shape shape(int w,int h){
  if(w<235)return Shape.SMALL;
  if(h<149)return Shape.STRIP;
  return h<242?Shape.WIDE:Shape.LARGE;
 }
 static int[] ids(Context c){
  try{
   AppWidgetManager m=AppWidgetManager.getInstance(c);
   if(!enabled(c))return new int[0]; // Android removes the widgets a moment after they are turned off
   int[] ids=m==null?null:m.getAppWidgetIds(new ComponentName(c,PrayerWidget.class));
   return ids==null?new int[0]:ids;
  }catch(RuntimeException unavailable){return new int[0];}
 }
 static boolean active(Context c){return ids(c).length>0;}
 static boolean enabled(Context c){
  return c.getPackageManager().getComponentEnabledSetting(new ComponentName(c,PrayerWidget.class))!=PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
 }
 /** Use WidgetSetup.enable and disable. Alarms and timetable jobs are worked out again, for the widget and without it. */
 static void enable(Context c,boolean on){
  c.getPackageManager().setComponentEnabledSetting(new ComponentName(c,PrayerWidget.class),
   on?PackageManager.COMPONENT_ENABLED_STATE_DEFAULT:PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
  Context app=c.getApplicationContext();
  io.execute(()->{try{Reminders.refresh(app,false);draw(app);}catch(RuntimeException e){android.util.Log.w("Widget","Cannot update",e);}});
 }
 /** Safe to call from anywhere: it does nothing when no widget is on the home screen. */
 static void update(Context c){
  Context app=c.getApplicationContext();
  io.execute(()->{try{draw(app);}catch(RuntimeException e){android.util.Log.w("Widget","Cannot update",e);}});
 }
 public void onReceive(Context c,Intent i){
  WidgetSetup.changed(c,i);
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
 /** Moves the sun and ends the entry notice. It never wakes the phone. Prayer changes and midnight are in Reminders. */
 static void tick(Context c,long at){
  AlarmManager m=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  PendingIntent p=PendingIntent.getBroadcast(c,741,new Intent(c,PrayerWidget.class).setAction(TICK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  if(at==0){m.cancel(p);return;}
  try{if(Reminders.precise(c)){m.setExact(AlarmManager.RTC,at,p);return;}}catch(SecurityException ignored){}
  m.set(AlarmManager.RTC,at,p);
 }
 static synchronized void draw(Context c){
  long now=Reminders.clock.now();
  int[] ids=ids(c);
  if(ids.length==0){tick(c,0);Reminders.schedule(c);return;}
  SharedPreferences prefs=Reminders.prefs(c);String zone=prefs.getString("zone","");
  WidgetPlan plan=null;
  try{plan=WidgetPlan.of(prefs.getString("month"+zone,""),zone,now);}catch(Exception missing){}
  tick(c,plan==null?WidgetPlan.retry(now):plan.wake);Reminders.schedule(c);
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
 /** Android 8 and later shrink widget text themselves. Older versions get a size measured here. */
 static boolean autoSize=Build.VERSION.SDK_INT>=26;
 /** Largest size up to sp that fits a box of the given dp width and height. */
 static void fit(Context c,RemoteViews v,int id,String text,float sp,float width,float height){
  if(autoSize||text.isEmpty())return;
  android.graphics.Paint paint=new android.graphics.Paint();paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));paint.setTextSize(100);
  float size=Math.min(sp*c.getResources().getConfiguration().fontScale,height/1.2f);
  size=Math.max(6,Math.min(size,width*.95f/paint.measureText(text)*100));
  v.setTextViewTextSize(id,android.util.TypedValue.COMPLEX_UNIT_DIP,size);
 }
 static RemoteViews build(Context c,WidgetPlan p,String zone,long now,int w,int h){
  boolean ms=Reminders.prefs(c).getBoolean("ms",false);
  Shape shape=shape(w,h);boolean wide=shape==Shape.WIDE||shape==Shape.LARGE,row=shape==Shape.SMALL&&w>=190&&h>=148,compact=shape==Shape.SMALL&&(h<148||row);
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
   v.setViewPadding(R.id.w_text,Math.round(14*density),Math.round((compact?0:8)*density),Math.round(12*density),Math.round((row?48:compact?0:54)*density));
   v.setViewVisibility(R.id.w_date,compact&&!row?View.GONE:View.VISIBLE);v.setViewVisibility(R.id.w_place,compact?View.GONE:View.VISIBLE);v.setViewVisibility(R.id.w_row,row?View.VISIBLE:View.GONE);
  }
  v.setViewVisibility(R.id.w_kicker,compact&&h<66||shape==Shape.WIDE&&h<163?View.GONE:View.VISIBLE);
  v.setOnClickPendingIntent(R.id.w_root,open(c,742,new Intent(c,Main.class).setAction("my.sonar.OPEN_PRAYER").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)));
  v.setTextViewText(R.id.w_place,zone.isEmpty()?"MyStationX":shape==Shape.SMALL||shape==Shape.STRIP?zone:place(c,zone));
  String date=WidgetPlan.date(now,ms);if(wide&&w<360)date=date.substring(0,date.length()-5);
  String hijri=p==null?"":p.hijri(ms);
  if(shape!=Shape.STRIP){
   String line=w<300&&!hijri.isEmpty()?hijri:join(date,hijri).replace("  ·  "," · ");if(row&&!zone.isEmpty())line=zone+" · "+line;
   v.setTextViewText(R.id.w_date,line);fit(c,v,R.id.w_date,line,wide?12:11,wide?w-28-(shape==Shape.LARGE?48:96):w-26,wide?17:15);
  }
  String[] label=ms?WidgetPlan.bm:WidgetPlan.en;
  boolean ready=p!=null&&p.nextAt>0;
  String kicker,title;
  if(p==null){
   kicker=zone.isEmpty()?(ms?"Zon belum dipilih":"No zone yet"):(ms?"Tiada jadual hari ini":"No timetable for today");
   title=zone.isEmpty()?(ms?"Tekan untuk pilih":"Tap to choose"):(ms?"Tekan untuk kemas kini":"Tap to update");
  }else{
   kicker=p.entered>=0?(ms?"Masuk waktu "+label[p.entered]:label[p.entered]+" has begun"):p.fajr?(ms?"Subuh tamat":"Fajr ends"):(ms?"Seterusnya":"Next prayer");
   title=label[p.next]+(p.tomorrow?ms?" esok":" tomorrow":"")+(ready?"  "+PrayerMath.display(p.nextTime):"  —");
  }
  v.setTextViewText(R.id.w_kicker,kicker);v.setTextColor(R.id.w_kicker,p!=null&&p.entered>=0?GOLD:0xe6ffffff);
  v.setTextViewText(R.id.w_next,title);
  boolean small=shape==Shape.SMALL;float text=small?w-26:shape==Shape.STRIP?(w-32)/2f:(w-24)*.54f-4;
  fit(c,v,R.id.w_kicker,kicker,small?10:11,text,small?13:14);
  fit(c,v,R.id.w_next,title,small?15:16,text,small?19:20);
  fit(c,v,R.id.w_count,"88:88:88",small?21:shape==Shape.STRIP?22:24,text,small?25:shape==Shape.STRIP?26:28);
  fit(c,v,R.id.w_place,"KDH04",small?9:shape==Shape.STRIP?10:11,60,small?12:shape==Shape.STRIP?13:16);
  boolean counts=ready&&Build.VERSION.SDK_INT>=24;
  v.setViewVisibility(R.id.w_count,counts?View.VISIBLE:View.GONE);
  if(counts){
   v.setChronometerCountDown(R.id.w_count,true);
   v.setChronometer(R.id.w_count,SystemClock.elapsedRealtime()+p.nextAt-now,null,true);
  }
  if(!wide&&!row)return v;
  boolean brief=w<360; // six narrow cells leave no room for AM and PM
  for(int i=0;i<6;i++){
   int n=shown[i];boolean on=ready&&!p.tomorrow&&n==p.next;String time=p==null?"":p.times[n];
   v.setTextViewText(names[i],label[n]);String shows=time.isEmpty()?"–":PrayerMath.display(time);
   v.setTextViewText(values[i],brief?shows.replaceAll(" [AP]M",""):shows);
   float cell=(w-(row?8:24))/6f-2;fit(c,v,names[i],label[n],row?9:12,cell,row?14:16);fit(c,v,values[i],brief?"88:88":"88:88 PM",13,cell,row?17:18);
   v.setTextColor(names[i],on?GOLD:0xe6ffffff);v.setTextColor(values[i],on?GOLD:WHITE);
   v.setInt(cols[i],"setBackgroundResource",on?R.drawable.widget_next:0);
  }
  if(!wide)return v;
  v.setOnClickPendingIntent(R.id.w_qibla,open(c,743,new Intent(c,Qibla.class)));
  if(Device.tv(c))v.setViewVisibility(R.id.w_qibla,View.GONE);
  v.setContentDescription(R.id.w_qibla,ms?"Arah kiblat":"Qibla direction");
  Radio s=radio;boolean playing=s.on;
  int icon=playing?R.drawable.widget_pause:R.drawable.widget_play;String act=playing?(ms?"Jeda radio":"Pause radio"):(ms?"Main radio":"Play radio");
  PendingIntent radio=open(c,744,new Intent(c,WidgetRadio.class).setAction(playing?WidgetRadio.PAUSE:WidgetRadio.PLAY));
  boolean large=shape==Shape.LARGE;
  v.setViewVisibility(R.id.w_radio,large?View.GONE:View.VISIBLE);
  v.setViewVisibility(R.id.w_extra,large?View.VISIBLE:View.GONE);
  if(!large){
   v.setImageViewResource(R.id.w_radio,icon);v.setContentDescription(R.id.w_radio,act);v.setOnClickPendingIntent(R.id.w_radio,radio);
  }else{
   String more="";
   if(p!=null)more=join(p.imsak.isEmpty()?"":"Imsak "+PrayerMath.display(p.imsak),p.dhuha.isEmpty()?"":"Dhuha "+PrayerMath.display(p.dhuha));
   v.setTextViewText(R.id.w_more,more);fit(c,v,R.id.w_more,more,11,w-24,24);
   String station=s.title;
   if(station.isEmpty()){Item last=WidgetRadio.last(c);if(last!=null)station=last.t;}
   v.setImageViewResource(R.id.w_play,icon);
   v.setTextViewText(R.id.w_station,station.isEmpty()?(ms?"Buka radio":"Open radio"):station);
   v.setTextViewText(R.id.w_state,playing?(ms?"Radio dibuka":"Radio on"):station.isEmpty()?"MyStationX":(ms?"Tekan untuk main":"Tap to play"));
   fit(c,v,R.id.w_station,"M",14,60,19);fit(c,v,R.id.w_state,"M",11,60,15);
   v.setContentDescription(R.id.w_bar,act+(station.isEmpty()?"":", "+station));v.setOnClickPendingIntent(R.id.w_bar,radio);
  }
  return v;
 }
}
