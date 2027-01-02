package my.sonar.raya;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static my.sonar.raya.Library.*;

public class Reminders extends BroadcastReceiver {
 static final String CHANNEL="PrayerAlerts",FIRE="my.sonar.raya.PRAYER_TICK";
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("sona",0);}
 static boolean permitted(Context c){
  return Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==0;
 }
 static boolean precise(Context c){
  return Build.VERSION.SDK_INT<31||((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms();
 }
 /** True while something still needs a fresh timetable in the background. */
 static boolean needed(Context c){
  SharedPreferences p=prefs(c);return Device.alerts(c)!=0||p.getInt("pauseMinutes",0)>0||PrayerWidget.active(c);
 }
 static void update(Context c){
  Context app=c.getApplicationContext();
  io.execute(()->{schedule(app);try{refresh(app,false);}catch(RuntimeException ignored){}});
 }
 static PendingIntent token(Context c,String zone,long at){return token(c,zone,at,0);}
 /** due: when Android was asked to call, to see how late it is. */
 static PendingIntent token(Context c,String zone,long at,long due){
  Intent intent=new Intent(c,Reminders.class).setAction(FIRE).putExtra("zone",zone).putExtra("at",at).putExtra("due",due);
  return PendingIntent.getBroadcast(c,731,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 /**
  * The app's only alarm that may run in Doze, because Android limits those per app. It fires at the next alert or the
  * widget's next change, whichever is first. Every call first delivers what is already due, so replacing the alarm can
  * never lose an alert, in whatever order alarms, redraws and syncs arrive. "at" is 0 for a missing timetable and -1
  * when only the widget needs it.
  */
 interface Clock{long now();}
 static Clock clock=System::currentTimeMillis,uptime=SystemClock::elapsedRealtime;
 static synchronized void schedule(Context c){
  long now=clock.now(); // read inside the lock, so a delayed caller cannot bring an old time
  try{
   settle(c);
   SharedPreferences p=prefs(c);int flags=Device.alerts(c);
   String zone=p.getString("zone","");AlarmManager m=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
   try{deliver(c,now,flags);}catch(Exception e){android.util.Log.w("Prayer","Cannot deliver",e);}
   boolean alerts=flags!=0&&!zone.isEmpty()&&permitted(c),widget=PrayerWidget.active(c);
   if(!alerts&&!widget){m.cancel(token(c,"",0));return;}
   String month=p.getString("month"+zone,"");PrayerPlan.Event event=null;
   if(alerts)try{event=PrayerPlan.next(month,zone,now,flags);}catch(Exception ignored){}
   long at=!alerts?Long.MAX_VALUE:event==null?now+3600000L:event.at,mark=!alerts?-1:event==null?0:at;
   boolean exact=event!=null;
   if(widget){
    long turn=WidgetPlan.midnight(now);
    try{turn=WidgetPlan.of(month,zone,now).turn;}catch(Exception missing){}
    if(turn<at){at=turn;mark=mark==0?0:-1;exact=true;}
   }
   PendingIntent alarm=token(c,zone,mark,at);
   if(exact&&precise(c))try{
    if(Build.VERSION.SDK_INT>=23)m.setExactAndAllowWhileIdle(0,at,alarm);else m.setExact(0,at,alarm);return;
   }catch(SecurityException ignored){}
   if(Build.VERSION.SDK_INT>=23)m.setAndAllowWhileIdle(0,at,alarm);else m.set(0,at,alarm);
  }catch(RuntimeException failure){android.util.Log.w("Prayer","Cannot schedule",failure);}
 }
 /** One thread for every broadcast, in the order received. It ends after ten idle seconds. */
 static final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,new LinkedBlockingQueue<>(),r->new Thread(r,"PrayerAlert"));
 static{worker.allowCoreThreadTimeOut(true);}
 /**
  * {clock, uptime} at BOOT_COMPLETED, until the first caller inside the lock has written it to the record. The clock is
  * often corrected around then, and whoever comes next must still be able to measure that.
  */
 static final AtomicReference<long[]> started=new AtomicReference<>();
 /** True once this process has tied the record to the uptime counter. A process never outlives a restart. */
 static boolean bound;
 public void onReceive(Context c,Intent i){
  // On the main thread: two clock readings and a queue, no storage.
  if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))started.compareAndSet(null,new long[]{clock.now(),uptime.now()});
  PendingResult pending=goAsync();final long came=clock.now(),due=FIRE.equals(i.getAction())?i.getLongExtra("due",0):0;
  try{worker.execute(()->{
   try{
    if(due>0)prefs(c).edit().putLong("alarmDue",due).putLong("alarmLate",came-due).apply(); // for the widget's diagnostics
    schedule(c);refresh(c,FIRE.equals(i.getAction())&&i.getLongExtra("at",0)==0);PrayerWidget.draw(c.getApplicationContext());
   }catch(Exception e){android.util.Log.w("Prayer","Cannot update",e);}finally{pending.finish();}
  });}catch(RuntimeException refused){android.util.Log.w("Prayer","Cannot start",refused);pending.finish();}
 }
 static synchronized void refresh(Context c,boolean force){
  SharedPreferences p=prefs(c);JobScheduler jobs=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
  if(!needed(c)){jobs.cancel(734);jobs.cancel(735);return;}
  String z=p.getString("zone","");if(z.isEmpty())return;
  ComponentName name=new ComponentName(c,PrayerSync.class);
  boolean exists=false,queued=false;
  for(JobInfo j:jobs.getAllPendingJobs()){if(j.getId()==734)exists=true;if(j.getId()==735)queued=true;}
  if(!exists)jobs.schedule(new JobInfo.Builder(734,name).setRequiredNetworkType(1).setPersisted(true).setPeriodic(43200000L).build());
  // A queued, running or backed-off job is left alone. No deadline: one would run it without a network.
  if(!queued&&PrayerPlan.due(System.currentTimeMillis(),p.getLong("updated"+z,0),p.getLong("tried"+z,0),force))
    jobs.schedule(new JobInfo.Builder(735,name).setRequiredNetworkType(1).setBackoffCriteria(PrayerPlan.PAUSE,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build());
 }
 /**
  * Shows the alert that is due, once. "alertDone" is the prayer last shown and stays put when the clock is corrected, so
  * nothing repeats. "alertSince" is when the user made this choice and follows the clock, so nothing after it is lost.
  * "notifiedAt" is the record of 0.8.6 and older.
  */
 private static void deliver(Context c,long now,int flags)throws Exception{
  SharedPreferences p=prefs(c);String zone=p.getString("zone","");
  if(flags==0||zone.isEmpty()||!permitted(c))return;
  long done=Math.max(p.getLong("alertDone",0),p.getLong("notifiedAt",0));
  long since=since(c,now);
  // A larger step back means the prayer shown is now well ahead, so the day is planned again from here.
  if(done>now+PrayerPlan.LATE){done=0;since=now;since(c,p.edit().putLong("alertDone",0).remove("notifiedAt"),now).commit();}
  PrayerPlan.Event event=PrayerPlan.due(p.getString("month"+zone,""),zone,now,Math.max(done,since),flags);
  if(event==null)return;
  post(c,zone,event,flags,now);
  p.edit().putLong("alertDone",event.at).remove("notifiedAt").commit();
 }
 /**
  * The time of the user's choice on the present clock. If the clock was corrected since, it moves by the same amount,
  * measured with the uptime counter. That counter starts again after a restart, so the choice is then tied to the new
  * one. A correction made while the phone was off cannot be measured; the choice is only kept from lying in the future.
  */
 private static long since(Context c,long now){
  SharedPreferences p=prefs(c);long since=p.getLong("alertSince",0);if(since==0)return 0;
  long up=uptime.now(),run=up-p.getLong("alertUp",0);int boot=boot(c);
  if(run<0||boot!=p.getInt("alertBoot",-1)){
   bind(p,p.edit(),boot,now,up).commit();bound=true;return Math.min(since,now);
  }
  long real=now-run;if(Math.abs(real-since)<1000)return since;
  p.edit().putLong("alertSince",real).commit();return real;
 }
 /** Ties the choice to an uptime counter that showed "up" when the clock showed "now". */
 private static SharedPreferences.Editor bind(SharedPreferences p,SharedPreferences.Editor e,int boot,long now,long up){
  long since=Math.min(p.getLong("alertSince",0),now);
  return since==0?e:e.putLong("alertSince",since).putLong("alertUp",up-(now-since)).putInt("alertBoot",boot);
 }
 /**
  * Records a restart: the app's own count and the new uptime reference, in one write, so a killed process leaves either
  * all of it or none. Everything that uses the record calls this first, in the lock, whichever caller gets there first.
  */
 private static void settle(Context c){
  long[] at=started.getAndSet(null);if(at==null)return;
  SharedPreferences p=prefs(c);int boots=p.getInt("boots",0)+1,system=system(c),boot=system<0?boots:system;
  SharedPreferences.Editor e=p.edit().putInt("boots",boots);
  // Already tied to this start by an earlier caller, whose reading is older and therefore better.
  if(bound||system>=0&&system==p.getInt("alertBoot",-1)){if(p.contains("alertBoot"))e.putInt("alertBoot",boot);}
  else bind(p,e,boot,at[0],at[1]);
  e.commit();bound=true;
 }
 private static SharedPreferences.Editor since(Context c,SharedPreferences.Editor e,long now){
  return e.putLong("alertSince",now).putLong("alertUp",uptime.now()).putInt("alertBoot",boot(c));
 }
 /** Which start of the phone this is. Android 5 and 6 do not say, so the app counts BOOT_COMPLETED itself. */
 static int boot(Context c){int system=system(c);return system<0?prefs(c).getInt("boots",0):system;}
 private static int system(Context c){return Build.VERSION.SDK_INT<24?-1:android.provider.Settings.Global.getInt(c.getContentResolver(),"boot_count",-1);}
 /**
  * The only way to change the zone or the alerts. An alert already due is shown first, unless the user just turned it
  * off. The new choice counts from this moment, however late the next schedule runs, and announces no earlier prayer.
  */
 static synchronized void choose(Context c,String zone,int flags){
  settle(c);SharedPreferences p=prefs(c);
  if(zone.equals(p.getString("zone",""))&&flags==p.getInt("alerts",0))return;
  long now=clock.now();
  try{deliver(c,now,Device.alerts(c)&flags);}catch(Exception e){android.util.Log.w("Prayer","Cannot deliver",e);}
  SharedPreferences.Editor e=p.edit().putString("zone",zone).putInt("alerts",flags);
  if(!zone.equals(p.getString("zone","")))e.putLong("alertDone",0).remove("notifiedAt"); // another zone, other prayer times
  since(c,e,now).commit();bound=true;
 }
 private static void post(Context c,String zone,PrayerPlan.Event event,int flags,long now){
  long at=event.at;boolean local=prefs(c).getBoolean("ms",false);
  Calendar d=Times.now();d.setTimeInMillis(at);
  NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  if(Build.VERSION.SDK_INT>=26){
   NotificationChannel channel=new NotificationChannel(CHANNEL,local?"Waktu solat":"Prayer times",NotificationManager.IMPORTANCE_DEFAULT);
   channel.setSound(null,null);nm.createNotificationChannel(channel);
  }
  long late=(now-at)/60000L;String delay=late<2?"":"  •  "+(local?"lewat "+late+" min":late+" min late");
  Notification.Builder n=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
  Intent open=new Intent(c,Main.class).setAction("my.sonar.OPEN_PRAYER").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  nm.notify(731,n.setSmallIcon(R.drawable.prayer_notice).setContentTitle(event.label(local,flags))
    .setContentText(zone+"  •  "+PrayerMath.clock(d.get(11),d.get(12))+" MYT  •  JAKIM"+delay)
    .setContentIntent(PendingIntent.getActivity(c,731,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
    .setCategory(Notification.CATEGORY_REMINDER).setWhen(at).setAutoCancel(true).build());
 }
}
