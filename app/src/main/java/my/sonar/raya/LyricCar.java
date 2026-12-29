package my.sonar.raya;
import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
/**
 * One line of the lyrics on Android Auto, where the artist's name stands. Four things are kept apart: what the listener chose
 * ("car_lyrics", off until turned on in Settings), whether a car is connected, whether the radio plays, and the engine that
 * follows from these. The app cannot see whether the car moves or whether its screen is shown, and does not claim to.
 * The media session is one for all: while a car is connected the line is on the phone's own media controls as well.
 */
final class LyricCar implements SharedPreferences.OnSharedPreferenceChangeListener {
 static final String CHOICE="car_lyrics";
 static final int REST=1500,TELL=10000;
 /** How Android Auto says that it is connected; what androidx.car.app's CarConnection reads, without that library. */
 static final String AUTO="com.google.android.projection.gearhead",HOST="androidx.car.app.connection",STATE="CarConnectionState",UPDATED="androidx.car.app.connection.action.CAR_CONNECTION_UPDATED";
 final Audio a;private final Handler h=new Handler(Looper.getMainLooper());
 int connected;                                  // 0: no car
 String line="";                                 // what stands in the artist's place; empty: the artist
 Lyrics follow;private Library.Item of;          // the engine and the station it was started for
 private Side side;
 private boolean held;                           // the sound broke off and the engine has not looked yet
 private String[] named;                         // artist and title as the player gives them now; null while it does not give both
 private long shown,free;private int asked;
 private LyricLines lyrics;private int how=-1,at=-1;private String said="";
 private AsyncQueryHandler query;private BroadcastReceiver updates;
 private final Runnable put=this::put,settle=this::settle,look=()->{held=false;Lyrics f=follow;if(f!=null)f.look();put();};
 LyricCar(Audio service){a=service;}
 private static String t(String en,String bm){return Library.ms?bm:en;}
 private SharedPreferences prefs(){return a.getSharedPreferences("sona",0);}
 static boolean on(Context c){return LyricMode.on(c)&&c.getSharedPreferences("sona",0).getBoolean(CHOICE,false);}

 void start(){
  prefs().registerOnSharedPreferenceChangeListener(this);
  if(Device.tv(a))return;
  query=new AsyncQueryHandler(a.getContentResolver()){
   @Override protected void onQueryComplete(int token,Object cookie,Cursor c){
    if(token!=asked){if(c!=null)c.close();return;} // asked again since
    int state=0;if(c!=null)try{int i=c.getColumnIndex(STATE);if(i>=0&&c.moveToNext())state=c.getInt(i);}catch(RuntimeException ignored){}finally{c.close();}
    connection(state);
   }
  };
  updates=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){ask();}};
  IntentFilter f=new IntentFilter(UPDATED);
  if(Build.VERSION.SDK_INT>=33)a.registerReceiver(updates,f,Context.RECEIVER_EXPORTED);else a.registerReceiver(updates,f); // all it does is ask the host again
  ask();
 }
 private void ask(){AsyncQueryHandler q=query;if(q==null)return;q.cancelOperation(asked++);if(!host()){connection(0);return;}q.startQuery(asked,null,new Uri.Builder().scheme("content").authority(HOST).build(),new String[]{STATE},null,null,null);}
 /** Android Auto itself, or a part of the system as in cars that run Android; no other app that took the name. */
 private boolean host(){
  android.content.pm.ProviderInfo p=a.getPackageManager().resolveContentProvider(HOST,0);
  return p!=null&&(p.packageName.equals(AUTO)||p.applicationInfo!=null&&(p.applicationInfo.flags&android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0);
 }
 /** 1: a car that runs Android, 2: Android Auto. Whatever else it says is no car. */
 void connection(int state){if(state!=1&&state!=2)state=0;if(state==connected||Audio.live!=a)return;connected=state;sync();a.changed();}
 @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if(key==null||key.equals(CHOICE)||key.equals("lyrics")){sync();a.changed();}}

 private boolean station(){return a.item!=null&&a.item.k==0&&LyricTitles.timing(a.stream)!=null;}
 private boolean wanted(){return Audio.live==a&&connected!=0&&a.desired&&station()&&on(a);}
 /** For who has chosen before in Settings, where it says what this is for. Before Android 9 nobody can tell who presses, so there it is Settings only. */
 boolean offered(){return Build.VERSION.SDK_INT>=28&&connected!=0&&station()&&LyricMode.on(a)&&prefs().contains(CHOICE);}
 String label(){return on(a)?t("Hide lyrics","Tutup lirik"):t("Show lyrics","Tunjuk lirik");}
 /** The button on the playback screen. */
 void press(){if(offered())prefs().edit().putBoolean(CHOICE,!on(a)).apply();}
 /** The car, and the phone's own media controls; no other app that found the session. */
 boolean allowed(){
  if(Build.VERSION.SDK_INT<28)return false;String p;
  try{p=a.session.getCurrentControllerInfo().getPackageName();}catch(IllegalStateException outside){return false;}
  return p.equals(AUTO)||p.equals("com.google.android.apps.automotive.templates.host")||p.equals("com.android.systemui")||p.equals(a.getPackageName());
 }

 /** Brings the engine in line with the rest. It stops at once and starts after the player is done with what it is doing. */
 void sync(){
  if(follow!=null&&(!wanted()||of!=a.item))drop();
  h.removeCallbacks(settle);if(follow==null&&(wanted()||a.lyricMode.page!=null))h.post(settle);
 }
 private void settle(){
  if(follow!=null)return;
  LyricMode.Page page=a.lyricMode.page;
  if(!wanted()){if(page!=null)page.start();return;}
  if(page!=null)page.rest();                     // one engine, and the car goes first
  of=a.item;held=false;side=new Side();follow=a.lyricMode.take(a,side);
 }
 /** The radio stops, another station comes, the car is gone or it was turned off. The choice itself stays. */
 void drop(){
  Lyrics f=follow;follow=null;side=null;of=null;held=false;lyrics=null;how=at=-1;said="";h.removeCallbacks(put);h.removeCallbacks(look);
  if(f!=null)a.lyricMode.drop(f);blank();
 }
 /** Another station, or none: the name before counts no more either. */
 void forget(){named=null;drop();}
 /** What the player names, called before it goes out. Unless it is the same song, the line belongs to the one before. */
 void song(CharSequence artist,CharSequence title){
  String x=artist==null?"":artist.toString(),y=title==null?"":title.toString();String[] n=Smart.song(x,y);
  if(n==null?named==null:named!=null&&Smart.key(n[0]).equals(Smart.key(named[0]))&&Smart.key(n[1]).equals(Smart.key(named[1])))return;
  named=n;if(follow==null)return;blank();h.removeCallbacks(look);h.post(look);
 }
 /** Whether the engine is at the song that the player names. However long either takes, until then nothing of a song is shown. */
 private boolean same(){
  LyricTitles.Title s=follow.song;if(s==null||!s.song())return lyrics==null;
  return named!=null&&Smart.key(s.artist).equals(Smart.key(named[0]))&&Smart.key(s.title).equals(Smart.key(named[1]));
 }
 /** The sound breaks off: nothing until the engine has looked again. */
 void again(){if(follow==null)return;held=true;blank();h.removeCallbacks(look);h.post(look);}
 void close(){
  prefs().unregisterOnSharedPreferenceChangeListener(this);if(updates!=null)a.unregisterReceiver(updates);updates=null;if(query!=null)query.cancelOperation(1);query=null;
  drop();connected=0;h.removeCallbacksAndMessages(null);
 }

 /** What one engine says. Once another has taken over, or none, it speaks to nobody. */
 private final class Side implements Lyrics.Screen {
  private boolean gone(){return side!=this;}
  public void lyrics(LyricLines l){if(gone())return;lyrics=l;how=at=-1;blank();put();}
  public void place(int x){if(gone()||how==x)return;how=x;if(x==LyricSheet.FREE)free=SystemClock.elapsedRealtime();put();}
  public void line(int i){if(gone()||at==i)return;at=i;put();}
  public void state(String s){if(gone())return;said=s;put();}
 }
 private String now(){
  if(follow==null||held||!same())return "";
  if(lyrics==null)return said;
  if(how==LyricSheet.FREE)return SystemClock.elapsedRealtime()-free<TELL?t("Lyrics found, but not their time yet","Lirik ada, tapi masanya belum diketahui"):"";
  String s=at<0||at>=lyrics.size()?"":lyrics.shown(at).replace('\n',' ').trim();
  return s.isEmpty()||how==LyricSheet.EXACT?s:"≈ "+s;
 }
 private void blank(){h.removeCallbacks(put);if(line.isEmpty())return;line="";a.line();}
 /** Taking a line away is never put off. A new one waits until the one before could be read, and the same is not sent twice. */
 private void put(){
  h.removeCallbacks(put);String s=now();if(s.isEmpty()){blank();return;}
  long time=SystemClock.elapsedRealtime();
  if(lyrics!=null&&how==LyricSheet.FREE)h.postDelayed(put,Math.max(1,free+TELL-time)); // the notice goes by itself
  if(s.equals(line))return;
  long wait=shown+REST-time;if(shown!=0&&wait>0){h.postDelayed(put,wait);return;}
  line=s;shown=time;a.line();
 }

 /** The row in Settings, on phones and tablets. */
 static void options(Options o){
  if(o.a.tv||!LyricMode.on(o.a))return;boolean on=on(o.a);
  o.a.body.addView(o.a.chip(t("Lyrics on Android Auto","Lirik di Android Auto")+"  •  "+(on?t("On","Aktif"):t("Off","Mati")),on,()->ask(o)),-1,o.a.dp(45));o.a.space(o.a.body,8);
 }
 static void ask(Options o){
  boolean on=on(o.a),button=Build.VERSION.SDK_INT>=28;
  new AlertDialog.Builder(o.a).setTitle(t("Lyrics on Android Auto","Lirik di Android Auto"))
   .setMessage(t("On the ten stations with lyrics, one line at a time takes the artist's place on the car's playback screen and, while the car is connected, on the phone's lock screen and notification.\n\nThis is for passengers. The driver must not read it: words that change take the eyes off the road, and Google's rules for media apps in cars do not allow text that scrolls by itself. The app cannot tell whether the car is moving."+(button?" The lyrics button on the playback screen hides them at any time.":" Turn them off here.")+"\n\nWhile the radio plays in the car, artist and title of each song are sent to lrclib.net. Android Auto decides what it shows. \"≈\" means that the time is estimated and can be off by some lines.",
    "Pada sepuluh stesen yang ada lirik, sebaris lirik mengambil tempat nama artis pada skrin playback kereta dan, semasa kereta disambung, pada skrin kunci serta notifikasi telefon.\n\nIni untuk penumpang. Pemandu tidak boleh membacanya: teks yang bertukar mengalihkan mata dari jalan, dan garis panduan Google untuk app media kereta tidak membenarkan teks yang bergerak sendiri. App tidak dapat mengesan sama ada kereta sedang bergerak."+(button?" Butang lirik pada skrin playback boleh menutupnya pada bila-bila masa.":" Matikannya di sini.")+"\n\nSemasa radio dimainkan dalam kereta, artis dan tajuk setiap lagu dihantar ke lrclib.net. Android Auto menentukan apa yang dipaparkan. \"≈\" bermaksud masanya anggaran dan boleh lari beberapa baris."))
   .setPositiveButton(on?t("Turn off","Matikan"):t("Turn on","Aktifkan"),(d,n)->{o.p.edit().putBoolean(CHOICE,!on).apply();if(o.a.tab==3)o.a.render();})
   .setNegativeButton(on?t("Keep on","Kekal aktif"):t("Cancel","Batal"),null).show();
 }
}
