package my.sonar.raya;
import android.app.job.*;
import android.content.*;
import static my.sonar.raya.Library.*;

public final class PrayerSync extends JobService {
 public boolean onStartJob(JobParameters job){
  io.execute(()->{
   boolean retry=false;
   try{
    SharedPreferences p=Reminders.prefs(this);String z=p.getString("zone","");
    if((p.getInt("alerts",0)!=0||p.getInt("pauseMinutes",0)>0)&&z.matches("[A-Z]{3}[0-9]{2}")){
     String data=PrayerFetch.month(z,p.getString("month"+z,""));
     p.edit().putString("month"+z,data).putLong("updated"+z,System.currentTimeMillis()).apply();
    }
   }catch(Exception e){retry=true;}
   Reminders.schedule(this);jobFinished(job,retry&&job.getJobId()==735);
  });return true;
 }
 public boolean onStopJob(JobParameters job){return true;}
}
