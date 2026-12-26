package my.sonar.raya;
import android.app.job.*;
import android.content.*;
import java.util.concurrent.*;
import static my.sonar.raya.Library.*;

public final class PrayerSync extends JobService {
 private final ConcurrentHashMap<Integer,Future<?>> work=new ConcurrentHashMap<>();
 public boolean onStartJob(JobParameters job){
  work.put(job.getJobId(),io.submit(()->{
   boolean retry=false;
   try{
    SharedPreferences p=Reminders.prefs(this);String z=p.getString("zone","");
    if(Reminders.needed(this)&&z.matches("[A-Z]{3}[0-9]{2}")){
     p.edit().putLong("tried"+z,System.currentTimeMillis()).apply();
     String data=PrayerFetch.month(z,p.getString("month"+z,""));
     p.edit().putString("month"+z,data).putLong("updated"+z,System.currentTimeMillis()).apply();
     PrayerWidget.update(this);
    }
   }catch(Exception e){retry=true;}
   if(Thread.currentThread().isInterrupted())return;
   Reminders.schedule(this);jobFinished(job,retry&&job.getJobId()==735);
  }));return true;
 }
 /** The system took the job back. Stop asking e-Solat; the system retries it later with backoff. */
 public boolean onStopJob(JobParameters job){
  Future<?> running=work.remove(job.getJobId());if(running!=null)running.cancel(true);
  return true;
 }
}
