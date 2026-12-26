package my.sonar.raya;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.*;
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
  SharedPreferences p=prefs(c);return p.getInt("alerts",0)!=0||p.getInt("pauseMinutes",0)>0||PrayerWidget.active(c);
 }
 static void update(Context c){
  Context app=c.getApplicationContext();
  io.execute(()->{schedule(app);try{refresh(app,false);}catch(RuntimeException ignored){}});
 }
 static PendingIntent token(Context c,String zone,long at){
  Intent intent=new Intent(c,Reminders.class).setAction(FIRE).putExtra("zone",zone).putExtra("at",at);
  return PendingIntent.getBroadcast(c,731,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 /**
  * The app's only alarm that may run in Doze, because Android limits those per app. It fires at the next alert or the
  * widget's next change, whichever is first. Every call first delivers what is already due, so replacing the alarm can
  * never lose an alert, in whatever order alarms, redraws and syncs arrive. "at" is 0 for a missing timetable and -1
  * when only the widget needs it.
  */
 static void schedule(Context c){schedule(c,System.currentTimeMillis());}
 static synchronized void schedule(Context c,long now){
  try{
   SharedPreferences p=prefs(c);int flags=p.getInt("alerts",0);
   String zone=p.getString("zone","");AlarmManager m=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
   try{deliver(c,now);}catch(Exception e){android.util.Log.w("Prayer","Cannot deliver",e);}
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
   PendingIntent alarm=token(c,zone,mark);
   if(exact&&precise(c))try{
    if(Build.VERSION.SDK_INT>=23)m.setExactAndAllowWhileIdle(0,at,alarm);else m.setExact(0,at,alarm);return;
   }catch(SecurityException ignored){}
   if(Build.VERSION.SDK_INT>=23)m.setAndAllowWhileIdle(0,at,alarm);else m.set(0,at,alarm);
  }catch(RuntimeException failure){android.util.Log.w("Prayer","Cannot schedule",failure);}
 }
 public void onReceive(Context c,Intent i){
  PendingResult pending=goAsync();
  new Thread(()->{
   try{
    schedule(c);refresh(c,FIRE.equals(i.getAction())&&i.getLongExtra("at",0)==0);PrayerWidget.draw(c.getApplicationContext());
   }catch(Exception e){android.util.Log.w("Prayer","Cannot update",e);}finally{pending.finish();}
  },"PrayerAlert").start();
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
  * Shows the alert that is due, once. "alertDone" only moves forward, so a repeated or out-of-order alarm finds nothing.
  * A new zone or choice of alerts starts from now, without announcing a prayer that began before it.
  */
 private static void deliver(Context c,long now)throws Exception{
  SharedPreferences p=prefs(c);int flags=p.getInt("alerts",0);String zone=p.getString("zone",""),setup=zone+"/"+flags;
  if(!setup.equals(p.getString("alertFor",""))){p.edit().putString("alertFor",setup).putLong("alertDone",now).commit();return;}
  if(flags==0||zone.isEmpty()||!permitted(c))return;
  long done=p.getLong("alertDone",0);
  if(done>now){done=now;p.edit().putLong("alertDone",now).commit();} // the clock was moved back
  PrayerPlan.Event event=PrayerPlan.due(p.getString("month"+zone,""),zone,now,done,flags);
  if(event==null)return;
  post(c,zone,event,flags);
  p.edit().putLong("alertDone",event.at).commit();
 }
 private static void post(Context c,String zone,PrayerPlan.Event event,int flags){
  long at=event.at;boolean local=prefs(c).getBoolean("ms",false);
  Calendar d=Times.now();d.setTimeInMillis(at);
  NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  if(Build.VERSION.SDK_INT>=26){
   NotificationChannel channel=new NotificationChannel(CHANNEL,local?"Waktu solat":"Prayer times",NotificationManager.IMPORTANCE_DEFAULT);
   channel.setSound(null,null);nm.createNotificationChannel(channel);
  }
  Notification.Builder n=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
  Intent open=new Intent(c,Main.class).setAction("my.sonar.OPEN_PRAYER").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  nm.notify(731,n.setSmallIcon(R.drawable.prayer_notice).setContentTitle(event.label(local,flags))
    .setContentText(zone+"  •  "+PrayerMath.clock(d.get(11),d.get(12))+" MYT  •  JAKIM")
    .setContentIntent(PendingIntent.getActivity(c,731,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
    .setCategory(Notification.CATEGORY_REMINDER).setWhen(at).setAutoCancel(true).build());
 }
}
