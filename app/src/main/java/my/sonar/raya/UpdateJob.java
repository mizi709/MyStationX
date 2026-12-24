package my.sonar.raya;
import android.app.job.*;
import java.util.concurrent.Future;
public class UpdateJob extends JobService {
 private Future<?> task;
 private volatile JobParameters current;
 @Override public boolean onStartJob(JobParameters params){
  current=params;
  task=Library.io.submit(()->{
   try{Updates.check(getApplicationContext(),false);}
   finally{if(current==params)jobFinished(params,false);}
  });
  return true;
 }
 @Override public boolean onStopJob(JobParameters params){
  current=null;if(task!=null)task.cancel(true);return false;
 }
}
