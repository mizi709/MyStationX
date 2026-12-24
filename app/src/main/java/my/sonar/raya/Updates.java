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
 static final long HOUR=3600000L;
 static final AtomicBoolean working=new AtomicBoolean();
 static volatile boolean video;
 static WeakReference<Main> screen=new WeakReference<>(null);
 static final Handler ui=new Handler(Looper.getMainLooper());
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("releases",0);}
 static int mode(Context c){return prefs(c).getInt("mode",2);}
 static String t(String en,String bm){return ms?bm:en;}
 static File apk(Context c){return new File(c.getCacheDir(),"mystationx-update.apk");}
 static int installed(Context c){
  try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}
  catch(Exception e){return Integer.MAX_VALUE;}
 }
 static void schedule(Context c){
  if(!Release.ID.equals(c.getPackageName()))return;
  try{
   JobScheduler jobs=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
   if(mode(c)==0){jobs.cancel(JOB);return;}
   for(JobInfo j:jobs.getAllPendingJobs())if(j.getId()==JOB&&j.getIntervalMillis()==HOUR)return;
   jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class))
    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(HOUR).build());
  }catch(RuntimeException e){android.util.Log.w("MyStationX","Update job unavailable");}
 }
 static void foreground(Main a){
  screen=new WeakReference<>(a);
  if(!Release.ID.equals(a.getPackageName()))return;
  Context c=a.getApplicationContext();
  schedule(c);
  SharedPreferences p=prefs(c);
  if(p.getInt("ready",0)>0&&p.getInt("ready",0)<=installed(c))cleanup(c);
  if(p.getBoolean("allowReturn",false)){
   p.edit().remove("allowReturn").apply();
   if(allowed(c)&&p.getInt("ready",0)>installed(c)){offer(a);return;}
   if(!allowed(c))return;
  }
  if(p.getInt("ready",0)>installed(c)&&apk(c).isFile()&&!"my.sonar.UPDATE".equals(a.getIntent().getAction())
      &&!busy()&&mode(c)>0&&System.currentTimeMillis()-p.getLong("prompted",0)>86400000L){
   p.edit().putLong("prompted",System.currentTimeMillis()).apply();
   offer(a);return;
  }
  long elapsed=System.currentTimeMillis()-p.getLong("checked",0);
  if(!"my.sonar.UPDATE".equals(a.getIntent().getAction())&&mode(c)>0&&(elapsed<0||elapsed>=HOUR))io.execute(()->check(c,false));
 }
 static void cleanup(Context c){
  apk(c).delete();
  prefs(c).edit().remove("ready").remove("record").remove("attempt").remove("sid").apply();
  ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTE);
 }
 static boolean allowed(Context c){return Build.VERSION.SDK_INT<26||c.getPackageManager().canRequestPackageInstalls();}
 static void allow(Main a){
  if(Build.VERSION.SDK_INT>=26)try{
   prefs(a).edit().putBoolean("allowReturn",true).apply();
   a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
  }catch(Exception e){a.toast(t("Open Install unknown apps in Android settings","Buka pemasangan aplikasi tidak diketahui di tetapan Android"));}
 }
 static void menu(Main a){
  SharedPreferences p=prefs(a);long stamp=p.getLong("checked",0);
  String last=stamp==0?"—":android.text.format.DateFormat.format("dd MMM, h:mm a",stamp).toString();
  boolean ready=p.getInt("ready",0)>installed(a)&&apk(a).isFile();
  String[] modes={t("Off","Mati"),t("Notify only","Notifikasi sahaja"),t("Auto • unmetered","Auto • tanpa caj data bermeter")};
  String[] items={ready?t("Install downloaded update","Pasang kemas kini"):t("Check now","Semak sekarang"),
   t("Hourly checks","Semakan setiap jam")+"  ·  "+modes[mode(a)],
   allowed(a)?t("Install permission granted","Kebenaran pemasangan aktif"):t("Allow installation","Benarkan pemasangan"),
   t("Allow notifications","Benarkan notifikasi")};
  new AlertDialog.Builder(a).setTitle("MyStationX "+a.version+"\n"+t("Last check • ","Semakan terakhir • ")+last)
   .setItems(items,(d,n)->{
    if(n==0){if(ready)offer(a);else manual(a);}
    if(n==1)new AlertDialog.Builder(a).setTitle(t("App updates","Kemas kini aplikasi")).setSingleChoiceItems(modes,mode(a),(dlg,i)->{
     p.edit().putInt("mode",i).apply();schedule(a);dlg.dismiss();
     if(i==0)((NotificationManager)a.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTE);
     if(i>0&&Build.VERSION.SDK_INT>=33&&!Reminders.permitted(a))a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},84);
    }).show();
    if(n==2){if(!allowed(a))allow(a);else a.toast(t("Permission granted","Kebenaran aktif"));}
    if(n==3){
     if(Build.VERSION.SDK_INT>=33&&!Reminders.permitted(a))a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},84);
     else try{a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.getPackageName())));}catch(Exception ignored){}
    }
   }).setNegativeButton(android.R.string.cancel,null).show();
 }
 static void manual(Main a){
  a.toast(t("Checking GitHub…","Menyemak GitHub…"));
  Context c=a.getApplicationContext();io.execute(()->check(c,true));
 }
 static void message(String en,String bm){ui.post(()->{Main a=screen.get();if(a!=null&&a.active)a.toast(t(en,bm));});}
 static HttpURLConnection open(String link)throws IOException{
  HttpURLConnection h=(HttpURLConnection)new URL(link).openConnection();
  h.setConnectTimeout(10000);h.setReadTimeout(20000);h.setUseCaches(false);h.setInstanceFollowRedirects(false);
  h.setRequestProperty("Cache-Control","no-cache");h.setRequestProperty("Accept-Encoding","identity");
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
 static void check(Context c,boolean manual){
  if(!manual&&mode(c)==0)return;
  if(!working.compareAndSet(false,true)){if(manual)message("Already checking","Semakan sedang berjalan");return;}
  File tmp=new File(c.getCacheDir(),"release.part");
  try{
   SharedPreferences p=prefs(c);
   HttpURLConnection h=open(Release.ROOT+"latest.json");
   String json;
   try{json=new String(read(h.getInputStream(),8192),"UTF-8");}finally{h.disconnect();}
   Release r=new Release(json);
   p.edit().putLong("checked",System.currentTimeMillis()).apply();
   if(r.code<=installed(c)){
    if(manual)message("Up to date","Versi terkini");
    return;
   }
   if(Thread.currentThread().isInterrupted()||(!manual&&mode(c)==0))return;
   File dest=apk(c);
   boolean cached=p.getInt("ready",0)==r.code&&dest.isFile()&&dest.length()==r.bytes;
   if(cached)try(InputStream in=new FileInputStream(dest)){r.copy(in,null);}catch(Exception err){cached=false;}
   if(!cached){
    ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
    if(!manual&&(mode(c)!=2||cm==null||cm.isActiveNetworkMetered())){notice(c,r.name,false,null);return;}
    if(manual)message("Downloading "+r.name,"Memuat turun "+r.name);
    HttpURLConnection download=open(r.url());
    try(InputStream in=download.getInputStream();OutputStream out=new FileOutputStream(tmp)){r.copy(in,out);}
    finally{download.disconnect();}
    verify(c,tmp,r);
    if(!tmp.renameTo(dest))throw new IOException("Storage");
   }else verify(c,dest,r);
   p.edit().putInt("ready",r.code).putString("record",json).apply();
   ui.post(()->{
    Main a=screen.get();
    if(manual&&a!=null&&a.active){offer(a);return;}
    if(mode(c)==0&&!manual)return;
    if(Release.automatic(mode(c),allowed(c),busy()||(a!=null&&a.active),Build.VERSION.SDK_INT>=31,p.getInt("attempt",0)==r.code))
      io.execute(()->install(c,false));
    else notice(c,r.name,true,null);
   });
  }catch(Exception ex){if(manual)message("Update check failed. Try again.","Semakan gagal. Cuba lagi.");}
  finally{tmp.delete();working.set(false);}
 }
 static boolean busy(){return video||(Audio.live!=null&&Audio.live.item!=null&&Audio.live.requested());}
 static void offer(Main a){
  if(!a.active||a.isFinishing()||a.isDestroyed())return;
  try{
   Release r=new Release(prefs(a).getString("record",""));
   if(r.code<=installed(a)||!apk(a).exists()){manual(a);return;}
   boolean permitted=allowed(a);
   new AlertDialog.Builder(a).setTitle("MyStationX "+r.name).setMessage(permitted?
     t("Verified update. Close playback before installation.","Kemas kini disahkan. Hentikan siaran sebelum pemasangan."):
     t("Allow MyStationX to install its own updates.","Benarkan MyStationX memasang kemas kini sendiri."))
     .setPositiveButton(permitted?t("Install","Pasang"):t("Settings","Tetapan"),(d,i)->{
      if(!permitted){allow(a);return;}
      if(busy()){a.toast(t("Stop playback first","Hentikan siaran dahulu"));return;}
      Context c=a.getApplicationContext();io.execute(()->install(c,true));
     }).setNegativeButton(t("Later","Kemudian"),null).show();
  }catch(Exception e){cleanup(a);manual(a);}
 }
 static void install(Context c,boolean manual){
  if(!working.compareAndSet(false,true)){if(manual)message("Try again shortly","Cuba semula sebentar lagi");return;}
  SharedPreferences p=prefs(c);
  PackageInstaller installer=c.getPackageManager().getPackageInstaller();int sid=-1;
  try{
   Release r=new Release(p.getString("record",""));File f=apk(c);
   verify(c,f,r);
   int old=p.getInt("sid",-1);
   if(old>=0&&installer.getSessionInfo(old)!=null)try{installer.abandonSession(old);}catch(Exception ignored){}
   PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
   params.setAppPackageName(Release.ID);params.setSize(r.bytes);
   if(Build.VERSION.SDK_INT>=31)params.setRequireUserAction(manual?PackageInstaller.SessionParams.USER_ACTION_REQUIRED:PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
   sid=installer.createSession(params);
   try(PackageInstaller.Session s=installer.openSession(sid)){
    try(InputStream in=new FileInputStream(f);OutputStream out=s.openWrite("base.apk",0,r.bytes)){r.copy(in,out);s.fsync(out);}
    if(!manual&&mode(c)!=2){installer.abandonSession(sid);return;}
    Intent status=new Intent(c,UpdateResult.class).setAction("my.sonar.INSTALL."+sid);
    PendingIntent pi=PendingIntent.getBroadcast(c,sid,status,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
    p.edit().putInt("sid",sid).putInt("attempt",r.code).commit();
    final int sessionId=sid;
    ui.post(()->{
     Main a=screen.get();
     if(busy()||(!manual&&(mode(c)!=2||a!=null&&a.active))){
      try{installer.abandonSession(sessionId);}catch(Exception ignored){}
      p.edit().remove("attempt").remove("sid").apply();notice(c,r.name,true,null);return;
     }
     try(PackageInstaller.Session session=installer.openSession(sessionId)){session.commit(pi.getIntentSender());}
     catch(Exception e){try{installer.abandonSession(sessionId);}catch(Exception ignored){}notice(c,r.name,true,null);}
    });
   }
  }catch(Exception e){
   if(sid>=0)try{installer.abandonSession(sid);}catch(Exception ignored){}
   cleanup(c);message("Check and retry installation","Semak dan cuba pemasangan semula");
  }finally{working.set(false);}
 }
 static void notice(Context c,String version,boolean ready,Intent approval){
  if(!Reminders.permitted(c)){
   if(ready)ui.post(()->{
    Main a=screen.get();SharedPreferences p=prefs(c);
    if(a!=null&&a.active&&!busy()&&mode(c)>0&&System.currentTimeMillis()-p.getLong("prompted",0)>86400000L){
     p.edit().putLong("prompted",System.currentTimeMillis()).apply();offer(a);
    }
   });
   return;
  }
  boolean bm=Reminders.prefs(c).getBoolean("ms",false);
  try{
   NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
   if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("updates","MyStationX updates",NotificationManager.IMPORTANCE_DEFAULT));
   Intent open=approval!=null?approval:new Intent(c,Main.class).setAction("my.sonar.UPDATE").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   PendingIntent pi=PendingIntent.getActivity(c,NOTE,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"updates"):new Notification.Builder(c);
   nm.notify(NOTE,b.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("MyStationX "+version)
      .setContentText(ready?(bm?"Tekan untuk pasang":"Tap to install"):(bm?"Kemas kini tersedia":"Update available")).setContentIntent(pi).setAutoCancel(true).build());
  }catch(RuntimeException ignored){}
 }
}
