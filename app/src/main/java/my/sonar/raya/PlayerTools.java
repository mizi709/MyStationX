package my.sonar.raya;
import android.os.*;
import android.content.*;
import android.media.*;
import android.net.*;
import android.app.*;
import static my.sonar.raya.Library.*;
import androidx.media3.common.Player;

final class PlayerTools {
 final Audio a;
 final Handler ui=new Handler(Looper.getMainLooper());
 final SharedPreferences prefs;
 final boolean tv;
 final RadioBreak prayer;
 boolean smart,normal,keep;
 long until,waiting=-1;
 float volume=1;
 PlayerTools(Audio owner){
  a=owner;prefs=a.getSharedPreferences("sona",0);
  prayer=new RadioBreak(this);
  UiModeManager m=(UiModeManager)a.getSystemService(Context.UI_MODE_SERVICE);
  tv=a.getPackageManager().hasSystemFeature("android.software.leanback")||(m!=null&&m.getCurrentModeType()==4);
 }
 boolean privateRoute(){
  try{
   AudioManager m=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);
   if(m==null)return true;
   if(Build.VERSION.SDK_INT<23)return m.isWiredHeadsetOn()||m.isBluetoothA2dpOn();
   for(AudioDeviceInfo d:m.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
    int t=d.getType();
    if(t==3||t==4||t==7||t==8||t==11||t==12||t==22||t==23||t==26||t==30)return true;
   }
   return false;
  }catch(RuntimeException e){return true;}
 }
 void route(){
  // Keep HDMI audio through display changes only on TV. Never override actual focus loss.
  a.p.setHandleAudioBecomingNoisy(!keep||privateRoute());
 }
 final AudioDeviceCallback callbackFactory(){return new AudioDeviceCallback(){
  public void onAudioDevicesAdded(AudioDeviceInfo[] d){routeLater();}
  public void onAudioDevicesRemoved(AudioDeviceInfo[] d){routeLater();}
 };}
 Object callback;
 void start(){
  apply();
  if(tv&&Build.VERSION.SDK_INT>=23)try{
   callback=callbackFactory();
   ((AudioManager)a.getSystemService(Context.AUDIO_SERVICE)).registerAudioDeviceCallback((AudioDeviceCallback)callback,ui);
  }catch(RuntimeException ignored){}
 }
 void routeLater(){
  ui.removeCallbacks(checkRoute);ui.postDelayed(checkRoute,900);
 }
 final Runnable checkRoute=()->check();
 void check(){
  if(a!=Audio.live)return;
  route();
  if(Smart.recoverDisplay(keep,a.item!=null,a.desired,a.recovering,a.p.getPlayWhenReady(),a.p.getPlaybackSuppressionReason()!=Player.PLAYBACK_SUPPRESSION_REASON_NONE)){
   if(a.p.getPlaybackState()==Player.STATE_IDLE)a.fail();
   else if(!a.p.isPlaying())a.monitorStart();
  }
 }
 void apply(){
  normal=prefs.getBoolean("normalize",true);smart=prefs.getBoolean("reconnect",true);
  keep=tv&&prefs.getBoolean("homeAudio",true);
  a.meter.level.enabled=normal;
  if(!normal){volume=1;a.p.setVolume(1);}
  route();a.tone.apply(a,a.p.getAudioSessionId());
  tickSoon();
 }
 void tickSoon(){ui.removeCallbacks(tick);ui.post(tick);}
 final Runnable tick=new Runnable(){public void run(){
  if(a!=Audio.live)return;
  long now=SystemClock.elapsedRealtime();
  if(Smart.expired(until,now)){until=0;if(a.item!=null)a.end();return;}
  boolean audio=normal&&a.item!=null&&a.p.isPlaying();
  if(audio){
   volume=Smart.gain(volume,a.meter.level.rms);
   if(Math.abs(volume-a.p.getVolume())>.005f)a.p.setVolume(volume);
  }
  if(audio||until>0)ui.postDelayed(this,audio?250:1000);
 }};
 void sleep(int min){
  until=min==0?0:SystemClock.elapsedRealtime()+min*60000L;
  tickSoon();a.changed();
 }
 String timer(){return until==0?(ms?"Mati":"Off"):Math.max(0,(until-SystemClock.elapsedRealtime()+59999)/60000)+" min";}
 void stop(){prayer.cancel();until=0;waiting=-1;ui.removeCallbacks(tick);}
 void close(){
  prayer.close();
  if(callback!=null&&Build.VERSION.SDK_INT>=23)try{
   ((AudioManager)a.getSystemService(Context.AUDIO_SERVICE)).unregisterAudioDeviceCallback((AudioDeviceCallback)callback);
  }catch(RuntimeException ignored){}
  ui.removeCallbacksAndMessages(null);
 }
 /** Requesting focus during a call is refused and would cancel the listener's play intent. */
 boolean inCall(){
  try{
   int mode=((AudioManager)a.getSystemService(Context.AUDIO_SERVICE)).getMode();
   return mode==AudioManager.MODE_RINGTONE||mode==AudioManager.MODE_IN_CALL||mode==AudioManager.MODE_IN_COMMUNICATION;
  }catch(RuntimeException e){return false;}
 }
 boolean offline(){
  if(!smart)return false;
  try{
   ConnectivityManager cm=(ConnectivityManager)a.getSystemService(Context.CONNECTIVITY_SERVICE);
   if(cm==null)return false;
   if(Build.VERSION.SDK_INT>=23){
    NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
    return caps==null||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
   }
   NetworkInfo info=cm.getActiveNetworkInfo();return info==null||!info.isConnected();
  }catch(RuntimeException e){return false;}
 }
 boolean defer(){
  if(!offline()){waiting=-1;return false;}
  long now=SystemClock.elapsedRealtime();if(waiting<0)waiting=now;
  return Smart.waitOffline(false,smart,waiting,now);
 }
}
