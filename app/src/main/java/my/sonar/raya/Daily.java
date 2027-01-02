package my.sonar.raya;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;
import static my.sonar.raya.Library.*;
public class Daily extends JobService {
 static final int ID=64061;
 static final long DAY=86400000L;
 static final Object[] lock={new Object(),new Object()};
 static final long[] lastTry={0,0};
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("sona",0);}
 static boolean on(Context c){return prefs(c).getBoolean("daily",true);}
 static void schedule(Context c){
  JobScheduler js=(JobScheduler)c.getSystemService(JOB_SCHEDULER_SERVICE);
  try{
   if(!on(c)){js.cancel(ID);return;}
   for(JobInfo info:js.getAllPendingJobs())if(info.getId()==ID)return;
   int result=js.schedule(new JobInfo.Builder(ID,new ComponentName(c,Daily.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(DAY).build());
   if(result!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("MyStationX","Daily job unavailable");
  }catch(RuntimeException e){android.util.Log.w("MyStationX","No background scheduling",e);}
 }
 static File file(Context c,int k){return new File(c.getFilesDir(),"feed6_"+k);}
 static List<Item> cached(Context c,int k){try{return cache(file(c,k));}catch(Exception e){return new ArrayList<>();}}
 static List<Item> fetch(Context c,int k,boolean force,boolean failure)throws Exception{
  synchronized(lock[k]){
   File f=file(c,k);long age=System.currentTimeMillis()-f.lastModified();
   if(!force&&(!on(c)||(!failure&&age>=0&&age<DAY&&f.exists())||(failure&&lastTry[k]!=0&&SystemClock.elapsedRealtime()-lastTry[k]<180000)))return cache(f);
   lastTry[k]=SystemClock.elapsedRealtime();
   List<Item> data=new ArrayList<>();
   if(k==0)data=load(f,0,true);
   else{
    boolean changed=false;int fresh=0;
    for(int i=1;i<feeds.length;i++){
     File part=new File(c.getFilesDir(),"part6_"+i);
     try{
      List<Item> section=tv(new String(get(feeds[i],2000000),"UTF-8"));
      if(section.size()<(i==3?2:10))throw new IOException();
      save(part,section);changed=true;fresh++;data.addAll(section);
     }catch(Exception e){try{data.addAll(cache(part));}catch(Exception ignored){}}
    }
    if(!changed)throw new IOException();
    prefs(c).edit().putInt("tvParts",fresh).apply();save(f,data);
   }
   return data;
  }
 }
 static List<String> routes(Context c,Item x,boolean failed){
  List<Item> feed;
  if(x.k>1)return Collections.singletonList(x.u);
  try{feed=failed?fetch(c,x.k,false,true):cached(c,x.k);}catch(Exception e){feed=cached(c,x.k);}
  return Routes.links(x,feed,best(c,x));
 }
 /** The link that worked last. Not where the station comes in pieces: lyrics need them, and one lost connection used to make the plain stream the first choice for good.
  * Without lyrics it is as it always was. */
 static String best(Context c,Item x){return x.k==0&&Routes.pieces(x.u)&&LyricMode.on(c)?"":prefs(c).getString("best:"+x.id(),"");}
 static void success(Context c,Item x,String url){
  if(x==null||x.k>1||x.tag.equals("M3U")||url==null||!url.startsWith("https://"))return;
  prefs(c).edit().putString("best:"+x.id(),url).apply();
 }
 volatile JobParameters current;
 public boolean onStartJob(JobParameters params){
  if(!on(this))return false;current=params;
  io.execute(()->{
   boolean retry=false;
   for(int k=0;k<2;k++){if(current!=params||!on(this))break;try{fetch(this,k,true,false);}catch(Exception e){retry=true;}}
   boolean again=retry;
   new Handler(Looper.getMainLooper()).post(()->{if(current==params){current=null;jobFinished(params,again);}});
  });return true;
 }
 public boolean onStopJob(JobParameters params){current=null;return on(this);}
}
