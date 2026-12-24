package my.sonar.raya;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.lang.ref.WeakReference;
import static my.sonar.raya.Library.*;

final class Updates {
 static final int JOB=740,NOTE=741;
 static final AtomicBoolean working=new AtomicBoolean();
 static volatile boolean video;
 static WeakReference<Main> screen=new WeakReference<>(null);
 static final Handler ui=new Handler(Looper.getMainLooper());
 static Context app;
 static AlertDialog dialog;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("releases",0);}
 static String t(String en,String bm){return ms?bm:en;}
 static File apk(Context c){return new File(c.getCacheDir(),"mystationx-update.apk");}
 static int installed(Context c){
  try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}
  catch(Exception e){return Integer.MAX_VALUE;}
 }
 static boolean busy(){return video||(Audio.live!=null&&Audio.live.item!=null&&Audio.live.requested());}
 static boolean visible(){Main a=screen.get();return a!=null&&a.active&&!a.isFinishing()&&!a.isDestroyed();}
 static void schedule(Context c){
  if(!Release.ID.equals(c.getPackageName()))return;
  try{
   JobScheduler jobs=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
   for(JobInfo j:jobs.getAllPendingJobs())if(j.getId()==JOB&&j.getIntervalMillis()==Release.BACKGROUND)return;
   jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class))
    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(Release.BACKGROUND).build());
  }catch(RuntimeException e){android.util.Log.w("MyStationX","Update job unavailable");}
 }
 static void activityChanged(Context context){
  if(!Release.ID.equals(context.getPackageName()))return;
  app=context.getApplicationContext();
  ui.removeCallbacks(pulse);
  if(visible()||busy())ui.post(pulse);
 }
 static final Runnable pulse=new Runnable(){
  public void run(){
   if(app==null||(!visible()&&!busy()))return;
   long now=System.currentTimeMillis(),last=prefs(app).getLong("probe",0);
   boolean due=Release.due(last,now);
   if(due)io.execute(()->check(app,false));
   ui.postDelayed(this,due?Release.ACTIVE:Math.max(1000,Release.ACTIVE-(now-last)));
  }
 };
 static void cleanup(Context c){
  apk(c).delete();
  prefs(c).edit().clear().apply();
  cancelNote(c);
 }
 static void cancelNote(Context c){
  ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTE);
 }
 static boolean allowed(Context c){return Build.VERSION.SDK_INT<26||c.getPackageManager().canRequestPackageInstalls();}
 static void foreground(Main a){
  screen=new WeakReference<>(a);
  if(!Release.ID.equals(a.getPackageName()))return;
  schedule(a);activityChanged(a);
  SharedPreferences p=prefs(a);
  boolean tap="my.sonar.UPDATE".equals(a.getIntent().getAction());
  if(tap)a.setIntent(new Intent(a,Main.class));
  if(p.contains("approved")){
   String json=p.getString("available","");
   boolean accepted=false;
   try{
    Release r=new Release(json);
    accepted=Release.consent(r.code,r.hash,p.getInt("approved",0),p.getString("digest",""),p.getLong("since",0),System.currentTimeMillis());
   }catch(Exception ignored){}
   p.edit().remove("approved").remove("digest").remove("since").apply();
   if(accepted&&allowed(a)){begin(a,json);return;}
   if(accepted){a.toast(t("Installation not allowed","Pemasangan tidak dibenarkan"));return;}
  }
  if(tap){pending(a,true);return;}
  if(Build.VERSION.SDK_INT>=33&&a.tab!=2&&!Reminders.permitted(a)&&!p.getBoolean("askedPush",false)){
   p.edit().putBoolean("askedPush",true).apply();
   a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},84);return;
  }
  pending(a,false);
 }
 static void menu(Main a){manual(a);}
 static void manual(Main a){
  a.toast(t("Checking updates…","Menyemak kemas kini…"));
  Context c=a.getApplicationContext();io.execute(()->check(c,true));
 }
 static void pending(Main a,boolean explicit){
  if(a==null||!a.active||a.isFinishing()||a.isDestroyed())return;
  SharedPreferences p=prefs(a);String json=p.getString("available","");
  try{
   Release r=new Release(json);
   if(r.code<=installed(a)){cleanup(a);if(explicit)manual(a);return;}
   if(explicit||Release.remind(r.code,p.getInt("shown",0),p.getLong("at",0),System.currentTimeMillis()))offer(a,json,r);
  }catch(Exception empty){if(explicit)manual(a);}
 }
 static void offer(Main a,String json,Release r){
  if(dialog!=null&&dialog.isShowing())return;
  if(!a.active||a.isFinishing()||a.isDestroyed())return;
  cancelNote(a);
  prefs(a).edit().putInt("shown",r.code).putLong("at",System.currentTimeMillis()).apply();
  String size=String.format(java.util.Locale.US,"%.1f MB",r.bytes/1000000.0);
  String msg=t("Download and install this update?","Muat turun dan pasang kemas kini ini?")+"  ("+size+")";
  if(!allowed(a))msg+=t("\nAndroid will ask you to allow installation from MyStationX.","\nAndroid akan minta kebenaran pemasangan daripada MyStationX.");
  if(busy())msg+=t("\nStop playback before installing.","\nHentikan siaran sebelum memasang.");
  dialog=new AlertDialog.Builder(a).setTitle("MyStationX "+r.name).setMessage(msg)
    .setNegativeButton(t("Later","Nanti"),null)
    .setPositiveButton(t("Update","Kemas kini"),(d,n)->{
     if(busy()){a.toast(t("Stop playback, then tap App updates","Hentikan siaran, kemudian tekan Kemas kini aplikasi"));return;}
     if(allowed(a)){begin(a,json);return;}
     if(Build.VERSION.SDK_INT>=26)try{
      prefs(a).edit().putInt("approved",r.code).putString("digest",r.hash).putLong("since",System.currentTimeMillis()).apply();
      a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
     }catch(Exception e){prefs(a).edit().remove("approved").apply();a.toast(t("Installation setting unavailable","Tetapan pemasangan tidak tersedia"));}
    }).create();
  dialog.setOnDismissListener(d->{if(dialog==d)dialog=null;});
  dialog.show();dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
 }
 static void message(String en,String bm){ui.post(()->{Main a=screen.get();if(a!=null&&a.active)a.toast(t(en,bm));});}
 static HttpURLConnection open(String link)throws IOException{
  HttpURLConnection h=(HttpURLConnection)new URL(link).openConnection();
  h.setConnectTimeout(10000);h.setReadTimeout(20000);h.setUseCaches(false);h.setInstanceFollowRedirects(false);
  h.setRequestProperty("Cache-Control","no-cache");h.setRequestProperty("Accept-Encoding","identity");
  if(link.startsWith(Release.API)){
   h.setRequestProperty("Accept","application/vnd.github.raw+json");
   h.setRequestProperty("User-Agent","MyStationX-Android");
  }
  try{if(h.getResponseCode()!=200)throw new IOException("GitHub HTTP "+h.getResponseCode());return h;}
  catch(IOException e){h.disconnect();throw e;}
 }
 static byte[] cert(PackageInfo info)throws IOException{
  if(info==null)throw new IOException("Missing package");
  Signature[] signers=Build.VERSION.SDK_INT>=28?info.signingInfo.getApkContentsSigners():info.signatures;
  if(signers==null||signers.length!=1)throw new IOException("Signer");
  return signers[0].toByteArray();
 }
 static void verify(Context c,File file,Release r)throws Exception{
  PackageManager pm=c.getPackageManager();
  int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
  PackageInfo local=pm.getPackageInfo(c.getPackageName(),flags),remote=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
  if(remote==null||!Release.ID.equals(local.packageName)||!Release.accepts(remote.packageName,
     Build.VERSION.SDK_INT>=28?remote.getLongVersionCode():remote.versionCode,remote.versionName,r.name,r.code,
     Build.VERSION.SDK_INT>=28?local.getLongVersionCode():local.versionCode,cert(remote),cert(local)))throw new IOException("Package mismatch");
 }
 static String fetch(boolean api,long now){
  try{
   HttpURLConnection h=open(Release.endpoint(api,now));
   try{
    String body=new String(read(h.getInputStream(),8192),"UTF-8");
    new Release(body);
    return body;
   }finally{h.disconnect();}
  }catch(Exception e){return null;}
 }
 static void check(Context c,boolean manual){
  if(!Release.ID.equals(c.getPackageName()))return;
  SharedPreferences p=prefs(c);
  if(!manual&&!Release.due(p.getLong("probe",0),System.currentTimeMillis()))return;
  if(!working.compareAndSet(false,true)){if(manual)message("Please wait…","Sila tunggu…");return;}
  try{
   p.edit().putLong("probe",System.currentTimeMillis()).apply();
   int local=installed(c);
   if(local<1||local==Integer.MAX_VALUE)throw new IOException("Local version unavailable");
   long now=System.currentTimeMillis();
   String primary=fetch(manual,now);
   String other=(primary==null||manual&&new Release(primary).code<=local)?fetch(!manual,now):null;
   String network=Release.newest(primary,other);
   final String json=Release.newest(network,p.getString("available",""));
   if(json==null)throw new IOException("No release");
   Release r=new Release(json);
   if(r.code<=local){
    if(manual){
     if(primary==null||new Release(primary).code<local||r.code<local||!r.name.equals(c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName))
      message("Could not confirm latest version. Retry shortly.","Versi terkini belum dapat disahkan. Cuba lagi.");
     else message("Up to date • v"+r.name,"Versi terkini • v"+r.name);
    }
    return;
   }
   p.edit().putString("available",json).apply();
   ui.post(()->{
    Main a=screen.get();
    if(visible()&&(manual||!busy())&&a.hasWindowFocus()){pending(a,manual);return;}
    if(Release.remind(r.code,p.getInt("shown",0),p.getLong("at",0),System.currentTimeMillis())
       &&Release.remind(r.code,p.getInt("notified",0),p.getLong("notifiedAt",0),System.currentTimeMillis())
       &&notice(c,r.name,false,null))
      p.edit().putInt("notified",r.code).putLong("notifiedAt",System.currentTimeMillis()).apply();
   });
  }catch(Exception e){if(manual)message("Check failed. Try again.","Semakan gagal. Cuba lagi.");}
  finally{working.set(false);}
 }
 static void begin(Main a,String json){
  if(busy()){a.toast(t("Stop playback before updating","Hentikan siaran sebelum mengemas kini"));return;}
  if(!allowed(a))return;
  Context c=a.getApplicationContext();
  a.toast(t("Preparing update…","Menyediakan kemas kini…"));
  io.execute(()->install(c,json));
 }
 static void install(Context c,String selected){
  if(!working.compareAndSet(false,true)){message("Try again shortly","Cuba sebentar lagi");return;}
  SharedPreferences p=prefs(c);
  File tmp=new File(c.getCacheDir(),"release.part");
  PackageInstaller installer=c.getPackageManager().getPackageInstaller();int sid=-1;
  try{
   Release r=new Release(selected);
   if(!selected.equals(p.getString("available",""))||!allowed(c)||r.code<=installed(c))throw new IOException("Release changed");
   File f=apk(c);
   boolean cached=f.isFile()&&f.length()==r.bytes;
   if(cached)try(InputStream in=new FileInputStream(f)){r.copy(in,null);}catch(Exception e){cached=false;}
   if(!cached){
    HttpURLConnection h=open(r.url());
    try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(tmp)){r.copy(in,out);}
    finally{h.disconnect();}
    verify(c,tmp,r);
    if(!tmp.renameTo(f))throw new IOException("Storage");
   }else verify(c,f,r);
   int old=p.getInt("sid",-1);
   if(old>=0&&installer.getSessionInfo(old)!=null)try{installer.abandonSession(old);}catch(Exception ignored){}
   PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
   params.setAppPackageName(Release.ID);params.setSize(r.bytes);
   if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
   sid=installer.createSession(params);
   try(PackageInstaller.Session s=installer.openSession(sid)){
    try(InputStream in=new FileInputStream(f);OutputStream out=s.openWrite("base.apk",0,r.bytes)){r.copy(in,out);s.fsync(out);}

    Intent status=new Intent(c,UpdateResult.class).setAction("my.sonar.INSTALL."+sid);
    PendingIntent pi=PendingIntent.getBroadcast(c,sid,status,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
    p.edit().putInt("sid",sid).putInt("attempt",r.code).commit();
    final int sessionId=sid;
    ui.post(()->{
     Main a=screen.get();
     if(busy()||!visible()){
      try{installer.abandonSession(sessionId);}catch(Exception ignored){}
      p.edit().remove("attempt").remove("sid").apply();notice(c,r.name,true,null);return;
     }
     try(PackageInstaller.Session session=installer.openSession(sessionId)){session.commit(pi.getIntentSender());}
     catch(Exception e){try{installer.abandonSession(sessionId);}catch(Exception ignored){}notice(c,r.name,true,null);}
    });
   }
  }catch(Exception e){
   if(sid>=0)try{installer.abandonSession(sid);}catch(Exception ignored){}
   apk(c).delete();message("Check and retry installation","Semak dan cuba pemasangan semula");
  }finally{tmp.delete();working.set(false);}
 }
 static boolean notice(Context c,String version,boolean ready,Intent approval){
  if(!Reminders.permitted(c))return false;
  boolean bm=Reminders.prefs(c).getBoolean("ms",false);
  try{
   NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("updates","MyStationX updates",NotificationManager.IMPORTANCE_DEFAULT));
   Intent open=approval!=null?approval:new Intent(c,Main.class).setAction("my.sonar.UPDATE").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent pi=PendingIntent.getActivity(c,NOTE,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"updates"):new Notification.Builder(c);
   nm.notify(NOTE,b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("MyStationX "+version)
      .setContentText(ready?(bm?"Tekan untuk pasang":"Tap to install"):(bm?"Kemas kini tersedia":"Update available")).setContentIntent(pi).setAutoCancel(true).build());
   return true;
  }catch(RuntimeException ignored){return false;}
 }
}
