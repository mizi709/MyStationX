package my.sonar.raya;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.util.Log;
import java.io.*;
import java.util.*;
import static my.sonar.raya.Library.*;
public class Verify extends Instrumentation {
 Main a;Context c;volatile boolean passed;
 public void onCreate(Bundle b){super.onCreate(b);start();}
 void log(String s){Log.i("UI7",s);}
 void snap(String file,View v){
  log(file+" focus="+v.hasFocus()+" pos="+v.getWidth()+"x"+v.getHeight()+" text="+(v instanceof TextView?((TextView)v).getText():v.getContentDescription()));
  try{
   Bitmap b=Bitmap.createBitmap(a.root.getWidth(),a.root.getHeight(),Bitmap.Config.ARGB_8888);
   a.root.draw(new Canvas(b));
   try(FileOutputStream out=c.openFileOutput(file+".png",0)){b.compress(Bitmap.CompressFormat.PNG,95,out);}
  }catch(Exception e){log(e.toString());}
 }
 void step(Runnable r)throws Exception{runOnMainSync(r);Thread.sleep(950);}
 View find(View v,String text){
  if(v instanceof TextView&&((TextView)v).getText().toString().trim().equals(text))return v;
  if(v instanceof ViewGroup){ViewGroup box=(ViewGroup)v;for(int i=0;i<box.getChildCount();i++){View z=find(box.getChildAt(i),text);if(z!=null)return z;}}
  return null;
 }
 View target;
 public void onStart(){
  try{
   c=getTargetContext();
   try(FileOutputStream out=c.openFileOutput("radio.aac",0)){out.write(read(getContext().getAssets().open("radio.aac"),2000000));}
   a=(Main)startActivitySync(new Intent(c,Main.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   setInTouchMode(false);
   step(()->{
    Configuration cfg=new Configuration(a.getResources().getConfiguration());cfg.uiMode=(cfg.uiMode&~15)|4;
    a.getResources().updateConfiguration(cfg,null);a.setup();
    log("TV mode "+a.tv+" jobs="+((android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).getAllPendingJobs().size());
   });
   step(()->{
    Item x=new Item(a.shown.get(0).json());x.t="Radio QA";x.u=android.net.Uri.fromFile(c.getFileStreamPath("radio.aac")).toString();
    a.play(x);
   });
   for(int i=0;i<15&&Audio.live==null;i++)Thread.sleep(700);
   step(()->{Audio z=Audio.live;z.stream="file:///missing.aac";z.links.add(0,z.stream);z.prepare();log("Injected missing primary");});
   for(int j=0;j<25;j++){step(()->{Audio z=Audio.live;log("URL "+z.stream+" state "+z.p.getPlaybackState()+" pos "+z.p.getCurrentPosition());if(z.p.isPlaying()&&z.p.getCurrentPosition()>0)passed=true;});if(passed)break;}
   step(()->{Audio z=Audio.live;log("Recovery="+(z.reconnects>0&&z.stream.endsWith("/radio.aac")&&z.p.isPlaying()&&z.p.getCurrentPosition()>0)+" reconnects="+z.reconnects+" position="+z.p.getCurrentPosition());z.end();});
  }catch(Throwable t){Log.e("UI7","Test error",t);}
  finish(0,new Bundle());
 }
}
