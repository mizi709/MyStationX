package fake.host;
import android.app.*;import android.content.*;import android.database.*;import android.media.*;import android.media.browse.MediaBrowser;import android.media.session.*;import android.net.Uri;import android.os.*;import android.util.Log;
/** Test only: stands in for Android Auto on an emulator. Writes down what a real MediaController receives. */
public class Host extends Service {
 static MediaBrowser b;static MediaController c;static MediaController.Callback cb;static String was="";
 static void log(String s){Log.i("HOST",s+" @"+SystemClock.uptimeMillis());}
 static String text(MediaMetadata m){return m.getString("android.media.metadata.TITLE")+"|"+String.valueOf(m.getString("android.media.metadata.ARTIST")).replace("\n"," / ")+"|"+m.getString("android.media.metadata.ALBUM")+"|art="+(m.getBitmap("android.media.metadata.ALBUM_ART")!=null)+"|#"+m.getLong("probe.number");}
 /** One listener at a time, also when the browser comes back by itself after the app was killed. */
 static void deaf(){if(c!=null)try{c.unregisterCallback(cb);}catch(RuntimeException gone){}c=null;}
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int f,int id){
  String d=i.getStringExtra("do");log("do "+d);
  if("connect".equals(d)){deaf();if(b!=null)b.disconnect();b=new MediaBrowser(this,new ComponentName("my.sonar.raya.direct.test.dev","my.sonar.raya.Audio"),new MediaBrowser.ConnectionCallback(){
    public void onConnected(){deaf();c=new MediaController(Host.this,b.getSessionToken());c.registerCallback(cb=new MediaController.Callback(){
     public void onMetadataChanged(MediaMetadata m){if(m==null){log("GOT null");return;}log("GOT "+text(m));}
     public void onSessionDestroyed(){log("DEAD");}
     public void onPlaybackStateChanged(PlaybackState p){StringBuilder x=new StringBuilder();for(PlaybackState.CustomAction a:p.getCustomActions())x.append(a.getAction()).append("=").append(a.getName()).append(";");if(!x.toString().equals(was)){was=x.toString();log("ACTIONS "+x);}}
    });log("connected");}public void onConnectionFailed(){log("REFUSED");}},null);b.connect();}
  if("again".equals(d)){for(int k=0;k<20;k++){MediaBrowser x=new MediaBrowser(this,new ComponentName("my.sonar.raya.direct.test.dev","my.sonar.raya.Audio"),new MediaBrowser.ConnectionCallback(),null);x.connect();new Handler().postDelayed(x::disconnect,1500);}}
  if("look".equals(d)){MediaMetadata m=c==null?null:c.getMetadata();log("HOLDS "+(m==null?"nothing":text(m)));}
  if("lyrics".equals(d)&&c!=null)c.getTransportControls().sendCustomAction("my.sonar.LYRICS",null);
  if("car".equals(d)){getSharedPreferences("s",0).edit().putInt("v",Integer.parseInt(i.getStringExtra("v"))).commit();sendBroadcast(new Intent("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"));}
  if("bye".equals(d)&&b!=null){deaf();b.disconnect();}
  return START_NOT_STICKY;
 }
 public static class State extends ContentProvider {
  public boolean onCreate(){return true;}public String getType(Uri u){return null;}public Uri insert(Uri u,ContentValues v){return null;}public int delete(Uri u,String w,String[] a){return 0;}public int update(Uri u,ContentValues v,String w,String[] a){return 0;}
  public Cursor query(Uri u,String[] p,String w,String[] a,String o){MatrixCursor m=new MatrixCursor(new String[]{"CarConnectionState"});m.addRow(new Object[]{getContext().getSharedPreferences("s",0).getInt("v",0)});return m;}
 }
}
