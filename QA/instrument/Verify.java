package my.sonar.raya;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.browse.MediaBrowser;
import android.util.Log;
import java.util.*;
import java.io.*;
import static my.sonar.raya.Library.*;
public class Verify extends Instrumentation{
 Main a;Watch w;MediaBrowser b;
 public void onCreate(Bundle args){super.onCreate(args);start();}
 void say(String m){Log.i("QA5",m);}
 public void onStart(){
  try{
   Context c=getTargetContext();
   String data=new String(read(getContext().getAssets().open("table"),80000),"UTF-8");
   c.getSharedPreferences("sona",0).edit().putBoolean("geo",false).putString("zone","PLS01").putString("monthPLS01",data).putLong("updatedPLS01",System.currentTimeMillis()).commit();
   for(String f:new String[]{"sample.ts","radio.aac"})try(FileOutputStream out=c.openFileOutput(f,0)){out.write(read(getContext().getAssets().open(f),2000000));}
   try(FileOutputStream out=c.openFileOutput("sample.m3u8",0)){out.write("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:7\n#EXTINF:6.006,\nsample.ts\n#EXT-X-ENDLIST\n".getBytes());}
   a=(Main)startActivitySync(new Intent(c,Main.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->{
    say("Home "+a.shown.size());a.switchTab(1);say("TV "+a.shown.size());a.switchTab(2);
    say("Prayer "+a.prayer.caption.getText()+" "+a.prayer.headline.getText());
    b=new MediaBrowser(a,new ComponentName(a,Audio.class),new MediaBrowser.ConnectionCallback(){
     public void onConnected(){for(String s:new String[]{"home","radio","fav","recent"})b.subscribe(s,new MediaBrowser.SubscriptionCallback(){
     public void onChildrenLoaded(String key,List<MediaBrowser.MediaItem> items){say("browser "+key+" "+items.size());}
     });}
    },null);b.connect();
   });
   Thread.sleep(6600);
   runOnMainSync(()->{
    a.switchTab(0);Item r=new Item(a.shown.get(0).json());r.u=android.net.Uri.fromFile(c.getFileStreamPath("radio.aac")).toString();
    r.t="Radio QA";a.play(r);
   });
   for(int i=0;i<9;i++){Thread.sleep(1800);runOnMainSync(()->{Audio z=Audio.live;if(z!=null)say("Radio "+z.status()+" "+z.p.getCurrentPosition());});}
   runOnMainSync(()->{Audio z=Audio.live;if(z!=null){z.pause();say("paused "+!z.requested());z.end();say("stopped "+(z.item==null));}b.disconnect();});
   Item x=new Item(new org.json.JSONObject());x.k=1;x.t="MovieSphere QA";x.u=android.net.Uri.fromFile(c.getFileStreamPath("sample.m3u8")).toString();
   w=(Watch)startActivitySync(new Intent(c,Watch.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("data",x.json().toString()));
   for(int i=0;i<22;i++){Thread.sleep(1250);runOnMainSync(()->{if(w.p!=null)say("HLS "+w.p.getCurrentPosition()+" "+w.p.getPlaybackState()+" "+w.p.getVideoFormat());});}
   say("END");
  }catch(Throwable e){Log.e("QA5","failure",e);}
  finish(0,new Bundle());
 }
}
