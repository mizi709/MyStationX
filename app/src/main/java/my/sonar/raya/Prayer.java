package my.sonar.raya;

import android.app.AlertDialog;
import android.os.*;
import android.location.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import java.util.*;
import org.json.*;
import static my.sonar.raya.Library.*;

final class Prayer implements LocationListener{
 final Main a;
 final Handler h=new Handler(Looper.getMainLooper());
 final Map<String,String> zones=new LinkedHashMap<>();
 static final String FINE=android.Manifest.permission.ACCESS_FINE_LOCATION,COARSE=android.Manifest.permission.ACCESS_COARSE_LOCATION;
 LocationManager lm;
 TextView imsak, countdown,place,headline,caption,status,source;
 TextView[] values=new TextView[6];
 String[] names;
 String code="",raw="",note="",border="";
 int request,fix;
 boolean running,verified,updating;
 long checkAt;
 Prayer(Main owner){a=owner;}
 String t(String en,String bm){return ms?bm:en;}
 private Boolean locates;
 boolean canLocate(){if(locates==null)locates=Device.location(a);return locates;}
 boolean auto(){return canLocate()&&a.prefs.getBoolean("geo",true);}
 boolean permitted(){return Build.VERSION.SDK_INT<23||a.checkSelfPermission(COARSE)==0||a.checkSelfPermission(FINE)==0;}
 void show(){
  if(zones.isEmpty())try{
   JSONArray rows=new JSONArray(new String(read(a.getAssets().open("zones.json"),60000),"UTF-8"));
   for(int i=0;i<rows.length();i++){
    JSONObject r=rows.getJSONObject(i);zones.put(r.getString("jakimCode"),r.getString("negeri")+" • "+r.getString("daerah"));
   }
  }catch(Exception ignored){}
  names=ms?new String[]{"Subuh","Syuruk","Zohor","Asar","Maghrib","Isyak"}:new String[]{"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha"};
  LinearLayout top=a.line(false);
  top.addView(a.txt(t("Prayer times","Waktu Solat"),21,a.white,true),a.weight(a.dp(42)));
  top.addView(a.txt("JAKIM  /  MYT",12,a.accent,true));a.body.addView(top,-1,a.dp(45));
  LinearLayout panel=a.line(true);int pad=a.dp(17);panel.setPadding(pad,pad,pad,pad);
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff134c49,0xff12252e});g.setCornerRadius(a.dp(20));panel.setBackground(g);
  caption=a.txt("",13,0xff8cede1,true);headline=a.txt("",24,a.white,true);place=a.txt("",14,a.white,false);place.setSingleLine(false);
  panel.addView(caption,-1,a.dp(23));panel.addView(headline,-1,a.dp(46));countdown=a.txt("",14,0xff8cede1,false);panel.addView(countdown,-1,-2);panel.addView(place,-1,-2);
  a.body.addView(panel,-1,-2);a.space(a.body,12);
  LinearLayout controls=a.line(false);
  TextView gps=a.chip(t("Locate","Kesan"),auto(),this::enable);
  if(canLocate()){controls.addView(gps,a.weight(a.dp(42)));a.space(controls,6);}
  TextView zone=a.chip(t("Zone","Zon"),!auto(),this::pick);controls.addView(zone,a.weight(a.dp(42)));a.space(controls,6);
  controls.addView(a.chip(t("Refresh","Kemas kini"),false,()->{if(auto())locate();if(!code.isEmpty())download(true);}),a.weight(a.dp(42)));
  a.body.addView(controls,-1,-2);a.space(a.body,10);
  status=a.txt("",13,a.muted,false);status.setSingleLine(false);a.body.addView(status,-1,-2);a.space(a.body,10);
  a.options.pauseButton();
  if(!a.tv){ // without a compass sensor, Qibla still gives the bearing from true north
   TextView compass=a.chip(Device.compass(a)?t("Qibla compass","Kompas kiblat"):t("Qibla bearing","Sudut kiblat"),false,()->a.startActivity(new android.content.Intent(a,Qibla.class)));
   a.body.addView(compass,-1,a.dp(46));a.space(a.body,12);
  }
  if(!a.tv){a.body.addView(a.chip(t("Daily notifications","Notifikasi harian"),a.prefs.getInt("alerts",0)!=0,a.options::alerts),-1,a.dp(45));a.space(a.body,10);}
  int width=a.wide?6:3;
  for(int i=0;i<6;i+=width){
   LinearLayout row=a.line(false);
   for(int j=i;j<i+width;j++){
    if(j>i)a.space(row,6);
    LinearLayout box=a.line(true);box.setBackground(a.shape(a.card,13));box.setGravity(17);
    TextView name=a.txt(names[j],13,a.muted,false);name.setGravity(17);box.addView(name,-1,-2);values[j]=a.txt("–",16,a.white,true);if(Build.VERSION.SDK_INT>=26)values[j].setAutoSizeTextTypeUniformWithConfiguration(10,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);values[j].setGravity(17);box.addView(values[j],-1,a.dp(35));
    row.addView(box,a.weight(a.dp(78)));
   }
   a.body.addView(row,-1,-2);a.space(a.body,7);
  }
  imsak=a.txt("",14,a.accent,true);a.body.addView(imsak,-1,-2);a.space(a.body,6);
  source=a.txt("",12,a.muted,false);source.setSingleLine(false);a.body.addView(source,-1,-2);
  if(a.tv)(canLocate()?gps:zone).requestFocus();
  if(a.active)start();
 }
 void start(){
  if(running||a.tab!=2||status==null)return;
  running=true;verified=false;note="";
  load(a.prefs.getString("zone",""));
  h.post(clock);
  if(auto()){
   if(!permitted()&&!a.tv&&!a.prefs.getBoolean("asked",false))enable();else locate();
  }
 }
 void stop(){
  running=false;h.removeCallbacksAndMessages(null);unregister();request++;fix++;updating=false;
 }
 void enable(){
  a.prefs.edit().putBoolean("geo",true).putBoolean("asked",true).apply();
  if(!permitted()&&Build.VERSION.SDK_INT>=23)a.requestPermissions(new String[]{COARSE,FINE},54);
  else a.render();
 }
 void permissionResult(){if(running)locate();}
 void pick(){
  String[] codes=zones.keySet().toArray(new String[0]),options=codes.clone();
  for(int i=0;i<codes.length;i++)options[i]=codes[i]+"   "+zones.get(codes[i]);
  new AlertDialog.Builder(a).setTitle(t("Choose JAKIM zone","Pilih zon JAKIM")).setItems(options,(d,i)->{
   a.prefs.edit().putBoolean("geo",false).apply();Reminders.choose(a,codes[i],a.prefs.getInt("alerts",0));a.render();
  }).show();
 }
 void unregister(){try{if(lm!=null)lm.removeUpdates(this);}catch(Exception ignored){}}
 final Runnable retryGeo=()->{if(running&&auto())locate();};
 void locate(){
  if(!running||!auto())return;
  unregister();verified=false;int id=++fix;
  h.removeCallbacks(retryGeo);h.postDelayed(retryGeo,300000);
  if(!permitted()){unavailable();return;}
  lm=(LocationManager)a.getSystemService("location");
  boolean registered=false;
  for(String provider:new String[]{"network","gps","passive"})try{
   if(lm!=null&&lm.isProviderEnabled(provider)){
    Location l=lm.getLastKnownLocation(provider);
    if(fresh(l)){onLocationChanged(l);return;}
    if(!provider.equals("passive")){lm.requestLocationUpdates(provider,10000L,100f,this,Looper.getMainLooper());registered=true;}
   }
  }catch(Exception ignored){}
  if(!registered){unavailable();return;}
  status.setText(t("Locating…","Mengesan lokasi…"));
  h.postDelayed(()->{if(fix==id){unregister();unavailable();}},25000);
 }
 boolean fresh(Location l){
  if(l==null||!l.hasAccuracy()||l.getAccuracy()>5000)return false;
  long age=SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos();return age>=0&&age<180000000000L;
 }
 void unavailable(){
  verified=false;status.setText(t("Location unavailable. Pick a zone manually.","Lokasi tidak tersedia. Pilih zon secara manual."));paint();
 }
 public void onLocationChanged(Location l){
  if(!running||!auto()||!fresh(l))return;
  unregister();final int ticket=++fix;
  io.execute(()->{
   String found="",others="";
   try{
    byte[] map=read(a.getAssets().open("areas.bin"),1000000);
    found=Times.locate(new java.io.ByteArrayInputStream(map),l.getLatitude(),l.getLongitude());
    others=Times.near(map,l.getLatitude(),l.getLongitude(),Math.max(3000,l.getAccuracy()));
   }catch(Exception ignored){}
   final String zone=found,close=others;
   a.runOnUiThread(()->{
    if(!running||fix!=ticket||!auto())return;
    if(!zones.containsKey(zone)){unavailable();return;}
    verified=true;border=close;Reminders.choose(a,zone,a.prefs.getInt("alerts",0));load(zone);
   });
  });
 }
 public void onProviderEnabled(String s){}public void onProviderDisabled(String s){}public void onStatusChanged(String s,int i,Bundle b){}
 void load(String zone){
  if(!zones.containsKey(zone)){code="";raw="";paint();return;}
  if(!zone.equals(code)){request++;updating=false;note="";checkAt=0;}
  code=zone;raw=a.prefs.getString("month"+code,"");
  if(!auto()||verified)status.setText(auto()?border.isEmpty()?t("Zone matched to your location","Zon dipadankan dengan lokasi anda"):t("Near "+border+" border. Confirm your district and use Zone if needed.","Dekat sempadan "+border+". Sahkan daerah anda dan guna Zon jika perlu."):t("Manual zone","Zon manual"));
  paint();download(false);if(Device.alerts(a)!=0||a.prefs.getInt("pauseMinutes",0)>0)Reminders.update(a);
 }
 boolean valid(){try{Times.read(raw,code,Times.now());return true;}catch(Exception e){return false;}}
 void download(boolean force){
  if(code.isEmpty()||updating)return;
  long age=System.currentTimeMillis()-a.prefs.getLong("updated"+code,0);
  if(!force&&valid()&&age>=0&&age<21600000)return;
  updating=true;checkAt=SystemClock.elapsedRealtime()+300000;int id=++request;String zone=code,previous=raw;
  note=t("Updating…","Mengemas kini…");paint();
  io.execute(()->{
   String received="";
   try{received=PrayerFetch.month(zone,previous);}catch(Exception ignored){}
   final String result=received;
   a.runOnUiThread(()->{
    if(!running||id!=request)return;
    updating=false;
    if(result.isEmpty())note=t("Refresh failed","Kemas kini gagal");
    else{
     raw=result;note="";a.prefs.edit().putString("month"+zone,raw).putLong("updated"+zone,System.currentTimeMillis()).apply();if(Device.alerts(a)!=0||a.prefs.getInt("pauseMinutes",0)>0)Reminders.update(a);
    }paint();
   });
  });
 }
 final Runnable clock=new Runnable(){public void run(){
  if(!running)return;paint();if(SystemClock.elapsedRealtime()>=checkAt)download(false);
  h.postDelayed(this,60000-System.currentTimeMillis()%60000);
 }};
 void paint(){
  Calendar now=Times.now();String[] times=null;int next=-1;
  try{times=Times.read(raw,code,now);next=Times.coming(times,now.get(11)*60+now.get(12));}catch(Exception ignored){}
  String date=String.format(Locale.US,"%02d/%02d/%d",now.get(5),now.get(2)+1,now.get(1));
  caption.setText(date+"  •  "+(code.isEmpty()?"MYT":code)+(auto()&&!verified&&!code.isEmpty()?t("  •  Last zone","  •  Zon terakhir"):""));
  place.setText(zones.containsKey(code)?zones.get(code):!canLocate()?t("Choose a Malaysian zone.","Pilih zon Malaysia."):t("Use location or choose a Malaysian zone.","Gunakan lokasi atau pilih zon Malaysia."));
  headline.setText(code.isEmpty()?t("Select zone","Pilih zon"):times==null?t("No schedule","Tiada jadual"):next<0?t("After Isha","Selepas Isyak"):names[next]+"   "+PrayerMath.display(times[next]));
  for(int i=0;i<6;i++){values[i].setText(times==null?"–":PrayerMath.display(times[i]));values[i].setTextColor(next==i?0xff8cede1:a.white);}
  int remaining=next<0?-1:PrayerMath.minutes(times[next])-now.get(11)*60-now.get(12);
  if(next<0&&times!=null){
   Calendar tomorrow=(Calendar)now.clone();tomorrow.add(Calendar.DATE,1);
   try{
    String dawn=Times.read(raw,code,tomorrow)[0];
    headline.setText(names[0]+"   "+PrayerMath.display(dawn));
    remaining=1440-now.get(11)*60-now.get(12)+PrayerMath.minutes(dawn);
   }catch(Exception missing){}
  }
  countdown.setVisibility(remaining<0?8:0);
  if(remaining>=0)countdown.setText(String.format(Locale.US,t("In %dh %02dm","Lagi %d jam %02d min"),remaining/60,remaining%60));
  imsak.setVisibility(8);
  if(times!=null&&(a.tv||(a.prefs.getInt("alerts",0)&2)!=0))try{
   String value=Times.row(raw,code,now).optString("imsak");
   if(value.matches("([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?")&&PrayerMath.minutes(value)<=PrayerMath.minutes(times[0])){
    imsak.setText("Imsak   "+PrayerMath.display(value));imsak.setVisibility(0);
   }
  }catch(Exception ignored){}
  long stamp=a.prefs.getLong("updated"+code,0);
  Calendar updated=Times.now();updated.setTimeInMillis(stamp);
  source.setText("e-Solat JAKIM"+(times!=null&&stamp>0?String.format(Locale.US,t(" • saved %1$td/%1$tm %1$tI:%1$tM %1$Tp"," • disimpan %1$td/%1$tm %1$tI:%1$tM %1$Tp"),updated).replace(" am"," AM").replace(" pm"," PM"):"")+"  "+note);
 }
}
