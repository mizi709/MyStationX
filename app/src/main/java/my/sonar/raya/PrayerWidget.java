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
 /** The six times in order. With two rows of three, the last three move to the second line. */
 static final int[][] line1={{R.id.w_c0,R.id.w_cn0,R.id.w_ct0},{R.id.w_c1,R.id.w_cn1,R.id.w_ct1},{R.id.w_c2,R.id.w_cn2,R.id.w_ct2},{R.id.w_c3,R.id.w_cn3,R.id.w_ct3},{R.id.w_c4,R.id.w_cn4,R.id.w_ct4},{R.id.w_c5,R.id.w_cn5,R.id.w_ct5}};
 static final int[][] line2={{R.id.w_d3,R.id.w_dn3,R.id.w_dt3},{R.id.w_d4,R.id.w_dn4,R.id.w_dt4},{R.id.w_d5,R.id.w_dn5,R.id.w_dt5}};
 enum Shape{SMALL,STRIP,WIDE,LARGE}
 /** The layout for one size. columns: 6 in one row, 3 in two rows, or 0 when the times cannot be read at that size. */
 static final class Form{
  final Shape shape;final int columns;
  Form(int w,int h,float font,float widest){
   if(w<235){shape=Shape.SMALL;columns=w<190?0:columns((w-8)/6f-2,font,widest,h>=108,h>=144);}
   else if(h<148){shape=Shape.STRIP;columns=columns((w-8)/6f-2,font,widest,h>=88,h>=124);}
   else{columns=columns((w-24)/6f-2,font,widest,true,h>=189);shape=h<(columns==3?279:242)?Shape.WIDE:Shape.LARGE;}
  }
  /** One row if the longest name fits at the size the user asked for, else two if there is room, else one at 8 dp or more. */
  private static int columns(float cell,float font,float widest,boolean one,boolean two){
   if(one&&widest*Math.min(9*font,12)<=cell)return 6;
   return two?3:one&&widest*8<=cell?6:0;
  }
  /** Height taken from the bottom by the times. */
  int row(){return columns==0?0:shape==Shape.SMALL||shape==Shape.STRIP?columns==3?74:38:columns==3?84:44;}
 }
 static Form form(Context c,int w,int h,String[] label){
  android.graphics.Paint paint=new android.graphics.Paint();paint.setTextSize(100);float widest=0;
  for(String x:label)widest=Math.max(widest,paint.measureText(x)/100);
  return new Form(w,h,c.getResources().getConfiguration().fontScale,widest*1.02f);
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
  String[] label=ms?WidgetPlan.bm:WidgetPlan.en;
  Form form=form(c,w,h,label);Shape shape=form.shape;boolean wide=shape==Shape.WIDE||shape==Shape.LARGE,row=form.columns>0,two=form.columns==3,compact=shape==Shape.SMALL&&(h<148||row);
  RemoteViews v=new RemoteViews(c.getPackageName(),shape==Shape.SMALL?R.layout.widget_small:shape==Shape.STRIP?R.layout.widget_strip:R.layout.widget_wide);
  float density=c.getResources().getDisplayMetrics().density;
  android.graphics.Bitmap sky;
  if(shape==Shape.SMALL)sky=Sky.draw(p,w,h,18,compact?0:w-18,h-50,h-14,density);
  else if(shape==Shape.STRIP)sky=Sky.draw(p,w,h,0,0,0,0,density);
  else{
   float base=h-(shape==Shape.LARGE?99:23)-form.row();
   sky=Sky.draw(p,w,h,w*.56f,w-22,Math.min(60,base-27),base,density);
  }
  v.setImageViewBitmap(R.id.w_sky,sky);
  if(shape==Shape.SMALL){
   v.setViewPadding(R.id.w_text,Math.round(14*density),Math.round((compact?0:8)*density),Math.round(12*density),Math.round((row?form.row()+10:compact?0:54)*density));
   v.setViewVisibility(R.id.w_date,compact&&(!row||h<(two?160:124))?View.GONE:View.VISIBLE);v.setViewVisibility(R.id.w_place,compact?View.GONE:View.VISIBLE);
  }else if(shape==Shape.STRIP)v.setViewPadding(R.id.w_text,Math.round(16*density),0,Math.round(16*density),Math.round((row?form.row()+9:0)*density));
  v.setViewVisibility(R.id.w_row,row?View.VISIBLE:View.GONE);
  boolean head=!(compact&&h<66||shape==Shape.WIDE&&h<(two?203:163));v.setViewVisibility(R.id.w_kicker,head?View.VISIBLE:View.GONE);
  v.setOnClickPendingIntent(R.id.w_root,open(c,742,new Intent(c,Main.class).setAction("my.sonar.OPEN_PRAYER").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)));
  v.setTextViewText(R.id.w_place,zone.isEmpty()?"MyStationX":shape==Shape.SMALL||shape==Shape.STRIP?zone:place(c,zone));
  String date=WidgetPlan.date(now,ms);if(wide&&w<360)date=date.substring(0,date.length()-5);
  String hijri=p==null?"":p.hijri(ms);if(w<150)hijri=hijri.replaceAll(" \\d{4}H$","");
  if(shape!=Shape.STRIP){
   String line=w<300&&!hijri.isEmpty()?hijri:join(date,hijri).replace("  ·  "," · ");if(row&&!wide&&!zone.isEmpty())line=zone+" · "+line;
   v.setTextViewText(R.id.w_date,line);fit(c,v,R.id.w_date,line,wide?12:11,wide?w-28-(shape==Shape.LARGE?48:96):w-26,wide?17:15);
  }
  boolean ready=p!=null&&p.nextAt>0,counts=ready&&Build.VERSION.SDK_INT>=24;
  String kicker,title;
  if(p==null){
   kicker=zone.isEmpty()?(ms?"Zon belum dipilih":"No zone yet"):(ms?"Tiada jadual hari ini":"No timetable for today");
   title=zone.isEmpty()?(ms?"Tekan untuk pilih":"Tap to choose"):(ms?w<150?"Kemas kini":"Tekan untuk kemas kini":"Tap to update");
  }else{
   kicker=p.entered>=0?(ms?"Masuk waktu "+label[p.entered]:label[p.entered]+" has begun"):p.fajr?counts?(ms?"Baki waktu Subuh":"Fajr time remaining"):(ms?"Subuh berakhir pada":"Fajr ends at"):(ms?"Seterusnya":"Next prayer");
   String time=PrayerMath.display(p.nextTime);if(w<150&&(p.fajr||p.tomorrow))time=time.replace(" AM","");
   // Without the line above it, a time to Syuruk still has to say what it is.
   title=p.fajr&&!head?(ms?"Subuh hingga ":"Fajr until ")+time:label[p.next]+(p.tomorrow?ms?" esok":" tomorrow":"")+(ready?"  "+time:"  —");
  }
  v.setTextViewText(R.id.w_kicker,kicker);v.setTextColor(R.id.w_kicker,p!=null&&p.entered>=0?GOLD:0xe6ffffff);
  v.setTextViewText(R.id.w_next,title);v.setContentDescription(R.id.w_next,head?title:kicker+", "+title);
  boolean small=shape==Shape.SMALL;float text=small?w-26:shape==Shape.STRIP?(w-32)/2f:(w-24)*.54f-4;
  fit(c,v,R.id.w_kicker,kicker,small?10:11,text,small?13:14);
  fit(c,v,R.id.w_next,title,small?15:16,text,small?19:20);
  fit(c,v,R.id.w_count,"88:88:88",small?21:shape==Shape.STRIP?22:24,text,small?25:shape==Shape.STRIP?26:27);
  fit(c,v,R.id.w_place,"KDH04",small?9:shape==Shape.STRIP?10:11,60,small?12:shape==Shape.STRIP?13:16);
  v.setViewVisibility(R.id.w_count,counts&&!(small&&h<46)?View.VISIBLE:View.GONE);
  if(counts){
   v.setChronometerCountDown(R.id.w_count,true);
   v.setChronometer(R.id.w_count,SystemClock.elapsedRealtime()+p.nextAt-now,null,true);
  }
  if(row){
   v.setViewVisibility(R.id.w_line2,two?View.VISIBLE:View.GONE);
   boolean brief=!two&&w<360;float cell=(w-(wide?24:8))/(float)form.columns-2; // six narrow cells leave no room for AM and PM
   for(int n=0;n<6;n++){
    int[] id=two&&n>2?line2[n-3]:line1[n];if(n>2)v.setViewVisibility(line1[n][0],two?View.GONE:View.VISIBLE);
    boolean on=ready&&!p.tomorrow&&n==p.next;String time=p==null||p.times[n].isEmpty()?"–":PrayerMath.display(p.times[n]);
    v.setTextViewText(id[1],label[n]);v.setTextViewText(id[2],brief?time.replaceAll(" [AP]M",""):time);
    v.setContentDescription(id[0],label[n]+(time.equals("–")?"":", "+time));
    fit(c,v,id[1],label[n],wide?12:9,cell,wide?16:14);fit(c,v,id[2],brief?"88:88":"88:88 PM",13,cell,wide?18:17);
    v.setTextColor(id[1],on?GOLD:0xe6ffffff);v.setTextColor(id[2],on?GOLD:WHITE);
    v.setInt(id[0],"setBackgroundResource",on?R.drawable.widget_next:0);
   }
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
