package my.sonar.raya;
import android.app.job.*;
import android.content.*;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.concurrent.*;
import static my.sonar.raya.Library.*;

public final class PrayerSync extends JobService {
 /** One background download per zone, whichever job started it. */
 static final ConcurrentHashMap<String,Task> running=new ConcurrentHashMap<>();
 static final class Task{
  final Context c;final int job;final String zone;
  private boolean stopped;private HttpURLConnection open;
  Task(Context c,int job,String zone){this.c=c;this.job=job;this.zone=zone;}
  synchronized void opened(HttpURLConnection h)throws IOException{if(stopped)throw new IOException("stopped");open=h;}
  String read(String url,String form)throws Exception{return new String(request(url,form,80000,this::opened),"UTF-8");}
  /** Nothing is saved after this returns. Closing the socket ends a blocked read at once. */
  void stop(){
   HttpURLConnection h;
   synchronized(this){stopped=true;h=open;open=null;}
   if(h!=null)new Thread(h::disconnect,"PrayerStop").start();
  }
  synchronized boolean stopped(){return stopped;}
  synchronized boolean save(String data){
   if(stopped)return false;
   Reminders.prefs(c).edit().putString("month"+zone,data).putLong("updated"+zone,System.currentTimeMillis()).apply();
   return true;
  }
  /** True when the job should be tried again later. */
  boolean run(PrayerFetch.Net net){
   if(running.putIfAbsent(zone,this)!=null)return again();
   try{
    SharedPreferences p=Reminders.prefs(c);long now=System.currentTimeMillis();
    synchronized(this){
     // Checked again here: the other job may have run since this one was scheduled.
     if(stopped||!PrayerPlan.due(now,p.getLong("updated"+zone,0),p.getLong("tried"+zone,0),job==735))return again();
     p.edit().putLong("tried"+zone,now).apply();
    }
    if(save(PrayerFetch.month(zone,p.getString("month"+zone,""),Times.now(),net)))PrayerWidget.update(c);
    return false;
   }catch(Exception failed){return job==735;}
   finally{running.remove(zone,this);}
  }
  private boolean again(){return job==735&&!PrayerFetch.covers(Reminders.prefs(c).getString("month"+zone,""),zone,Times.now());}
 }
 private final ConcurrentHashMap<Integer,Task> tasks=new ConcurrentHashMap<>();
 public boolean onStartJob(JobParameters job){
  String z=Reminders.prefs(this).getString("zone","");
  if(!Reminders.needed(this)||!z.matches("[A-Z]{3}[0-9]{2}"))return false;
  Task t=new Task(getApplicationContext(),job.getJobId(),z);tasks.put(job.getJobId(),t);
  io.execute(()->{
   boolean retry=t.run(t::read);
   if(t.stopped())return;
   Reminders.schedule(this);jobFinished(job,retry);
  });
  return true;
 }
 /** The system took the job back and will retry it with backoff. */
 public boolean onStopJob(JobParameters job){
  Task t=tasks.remove(job.getJobId());if(t!=null)t.stop();
  return true;
 }
}
