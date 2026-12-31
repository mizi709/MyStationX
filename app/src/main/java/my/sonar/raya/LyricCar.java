package my.sonar.raya;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
/**
 * Up to four lines of the lyrics on Android Auto, below the name of the song: the one being sung first, then those to come.
 * How many of them fit is for Android Auto to say. Four things are kept apart: what the listener chose
 * ("car_lyrics", on until turned off), whether a car is connected, whether the radio plays, and the engine that
 * follows from these. The app cannot see whether the car moves or whether its screen is shown, and does not claim to.
 * The media session is one for all: while a car is connected the line is on the phone's own media controls as well.
 */
final class LyricCar implements SharedPreferences.OnSharedPreferenceChangeListener {
 static final String CHOICE="car_lyrics";
 static final int REST=1500,ROWS=4;
 static final String PAUSE="♪";           // no line to show just now: the name of the song stays where it is
 /** How Android Auto says that it is connected; what androidx.car.app's CarConnection reads, without that library. */
 static final String AUTO="com.google.android.projection.gearhead",HOST="androidx.car.app.connection",STATE="CarConnectionState",UPDATED="androidx.car.app.connection.action.CAR_CONNECTION_UPDATED";
 final Audio a;private final Handler h=new Handler(Looper.getMainLooper());
 int connected;                                  // 0: no car
 /**
  * What Android Auto answered last, and whether it has used the player since the radio began. One question is not enough: in a
  * Civic there was no line and no button for a whole drive, while the car's screen showed the station.
  */
 private int answer,step=WAIT.length,questions,answers;private boolean used;private String fault="";
 static final int[] WAIT={1000,2000,4000,8000,15000}; // it is asked again after each of these
 String line="";                                 // what stands in the artist's place; empty: the artist
 String name="";                                 // the song that this line is of, as the engine has it and nobody else
 Lyrics follow;private Library.Item of;          // the engine and the station it was started for
 private Side side;
 private long shown;private int asked;
 private LyricLines lyrics;private int how=-1,at=NOWHERE;private String said="";
 private static final int NOWHERE=-2;               // the engine has not said which line
 private AsyncQueryHandler query;private BroadcastReceiver updates;
 private final Runnable put=this::put,settle=this::settle,again=this::again,look=()->{Lyrics f=follow;if(f!=null)f.look();put();};
 LyricCar(Audio service){a=service;}
 private static String t(String en,String bm){return Library.ms?bm:en;}
 private SharedPreferences prefs(){return a.getSharedPreferences("sona",0);}
 static boolean on(Context c){return LyricMode.on(c)&&c.getSharedPreferences("sona",0).getBoolean(CHOICE,true);}

 void start(){
  prefs().registerOnSharedPreferenceChangeListener(this);
  if(Device.tv(a))return;
  query=new AsyncQueryHandler(a.getContentResolver()){
   @Override protected void onQueryComplete(int token,Object cookie,Cursor c){
    if(token!=asked){if(c!=null)c.close();return;} // asked again since
    if(c==null){fault="no answer";if(step==WAIT.length)connection(0);return;} // no answer is not a no, unless it stays away
    answers++;fault="";int state=0;try{int i=c.getColumnIndex(STATE);if(i>=0&&c.moveToNext())state=c.getInt(i);}catch(RuntimeException ignored){fault="unreadable";}finally{c.close();}
    connection(state);
   }
  };
  updates=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){used=false;nudge();}};
  IntentFilter f=new IntentFilter(UPDATED);
  if(Build.VERSION.SDK_INT>=33)a.registerReceiver(updates,f,Context.RECEIVER_EXPORTED);else a.registerReceiver(updates,f); // all it does is ask the host again
  nudge();
 }
 /** Something happened that may have to do with a car: it is asked now and five more times within half a minute. */
 void nudge(){if(query==null)return;step=0;h.removeCallbacks(again);ask();h.postDelayed(again,WAIT[0]);}
 private void again(){if(query==null||step>=WAIT.length)return;step++;ask();if(step<WAIT.length)h.postDelayed(again,WAIT[step]);}
 /** A button or a station on the car's screen was pressed: there is a car, whatever the answer. Until Android Auto says that something changed, or the radio stops. */
 void pressed(){
  if(Build.VERSION.SDK_INT<28)return;String p;
  try{p=a.session.getCurrentControllerInfo().getPackageName();}catch(IllegalStateException outside){return;}
  if(p.equals(AUTO)&&query!=null&&host()){used=true;tell();nudge();}
 }
 void stopped(){if(used){used=false;tell();}}
 /** For Dev builds. */
 String word(){return "car "+connected+(used?" pressed":"")+(fault.isEmpty()?"":" "+fault)+" "+answers+"/"+questions;}
 private void ask(){AsyncQueryHandler q=query;if(q==null)return;q.cancelOperation(asked++);questions++;if(!host()){fault="no Android Auto";used=false;connection(0);return;}q.startQuery(asked,null,new Uri.Builder().scheme("content").authority(HOST).build(),new String[]{STATE},null,null,null);}
 /** Google's certificate for Android Auto, SHA-256, as in androidx.car.app's list of hosts. */
 static final String[] KEYS={"fdb00c43dbde8b51cb312aa81d3b5fa17713adb94b28f598d77f8eb89daceedf"};
 /** Android Auto by its certificate, or a part of the system as in cars that run Android; no other app that took the name. */
 private boolean host(){
  PackageManager m=a.getPackageManager();ProviderInfo p=m.resolveContentProvider(HOST,0);if(p==null)return false;
  if(p.applicationInfo!=null&&(p.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0)return true;
  if(!p.packageName.equals(AUTO))return false;
  try{
   Signature[] all;
   if(Build.VERSION.SDK_INT>=28){SigningInfo k=m.getPackageInfo(AUTO,PackageManager.GET_SIGNING_CERTIFICATES).signingInfo;all=k.hasMultipleSigners()?null:k.getSigningCertificateHistory();} // with the keys it had before, which Android has checked
   else{all=m.getPackageInfo(AUTO,PackageManager.GET_SIGNATURES).signatures;if(all.length!=1)all=null;}
   if(all!=null)for(Signature x:all){StringBuilder b=new StringBuilder();for(byte y:java.security.MessageDigest.getInstance("SHA-256").digest(x.toByteArray()))b.append(String.format("%02x",y));if(b.toString().equals(KEYS[0]))return true;}
   return false;
  }catch(Exception unknown){return false;}
 }
 /** 1: a car that runs Android, 2: Android Auto. Whatever else it says is no car. */
 void connection(int state){answer=state==1||state==2?state:0;tell();}
 private void tell(){int state=answer!=0?answer:used?2:0;if(state==connected||Audio.live!=a)return;connected=state;sync();a.changed();}
 @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if(key==null||key.equals(CHOICE)||key.equals("lyrics")){sync();a.changed();}}

 private boolean station(){return a.item!=null&&a.item.k==0&&LyricTitles.timing(a.stream)!=null;}
 private boolean wanted(){return Audio.live==a&&connected!=0&&a.desired&&station()&&on(a);}
 /** Before Android 9 nobody can tell who presses, so there it is Settings only. */
 boolean offered(){return Build.VERSION.SDK_INT>=28&&connected!=0&&station()&&LyricMode.on(a);}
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
  if(follow!=null&&(!wanted()||of!=a.item||!follow.runs()))drop();
  h.removeCallbacks(settle);if(follow==null&&wanted())h.post(settle);
 }
 private void settle(){
  if(follow!=null||!wanted())return;
  of=a.item;side=new Side();follow=a.lyricMode.take(a,side);put(); // the engine may have known the line already
 }
 /** The radio stops, another station comes, the car is gone or it was turned off. The choice itself stays. */
 void drop(){
  Lyrics f=follow;Side s=side;follow=null;side=null;of=null;lyrics=null;how=-1;at=NOWHERE;said="";h.removeCallbacks(put);h.removeCallbacks(look);
  if(f!=null)a.lyricMode.drop(f,s);blank();
 }
 /** What the player says, before it goes out. The titles are read in one place only, for the engine and for this. */
 void song(androidx.media3.common.MediaMetadata m){a.lyricMode.titles.onMediaMetadataChanged(m);}
 /** Another title, half of one, or none because the sound was started anew: the line belongs to the song before. */
 void moved(){nudge();if(follow==null)return;if(!same())blank();h.removeCallbacks(look);h.post(look);}
 /** Whether the engine is at the very title that the station gave last: the same object, not a name that looks like it. */
 private boolean same(){
  LyricTitles.Title s=follow.song;if(s==null||!s.song())return lyrics==null;
  return s==a.lyricMode.titles.now&&a.lyricMode.titles.whole;
 }
 void close(){
  prefs().unregisterOnSharedPreferenceChangeListener(this);if(updates!=null)a.unregisterReceiver(updates);updates=null;if(query!=null)query.cancelOperation(asked++);query=null;
  drop();connected=answer=0;used=false;h.removeCallbacksAndMessages(null);
 }

 /** What one engine says. Once another has taken over, or none, it speaks to nobody. */
 private final class Side implements Lyrics.Screen {
  private boolean gone(){return side!=this;}
  public void lyrics(LyricLines l){if(gone())return;lyrics=l;how=-1;at=NOWHERE;blank();put();}
  public void place(int x){if(gone()||how==x)return;how=x;if(x==LyricSheet.FREE)at=NOWHERE;put();}
  public void line(int i){if(gone()||at==i)return;at=i;put();}
  public void state(String s){if(gone())return;said=s;put();}
 }
 private String now(){
  if(follow==null||!same())return "";
  if(lyrics==null)return said.equals(Lyrics.message(true,true,Lyrics.ASKING))?"":said; // that it looks for them, or does not know the time yet, helps nobody in a car
  if(how==LyricSheet.FREE||at==NOWHERE)return "";
  String s=row(at);StringBuilder b=new StringBuilder(s.isEmpty()?PAUSE:how==LyricSheet.EXACT?s:"≈ "+s);
  for(int i=Math.max(at,-1)+1,n=1;i<lyrics.size()&&n<ROWS;i++){s=row(i);if(!s.isEmpty()){b.append('\n').append(s);n++;}}
  return b.toString();
 }
 private String row(int i){return i<0||i>=lyrics.size()?"":lyrics.shown(i).replace('\n',' ').trim();}
 private void blank(){h.removeCallbacks(put);if(line.isEmpty())return;line=name="";a.line();}
 /** Taking a line away is never put off, nor is the note in its place. A new one waits until the one before could be read, and the same is not sent twice. */
 private void put(){
  h.removeCallbacks(put);String s=now();if(s.isEmpty()){blank();return;}
  if(s.equals(line))return;long time=SystemClock.elapsedRealtime();
  if(!s.startsWith(PAUSE)){long wait=shown+REST-time;if(shown!=0&&wait>0){h.postDelayed(put,wait);return;}shown=time;}
  LyricTitles.Title t=follow.song;line=s;name=t==null?"":t.artist+"  •  "+t.title;a.line();
 }

 /**
  * Nobody had to turn this on, so the phone says once what it does, what is sent where, and how to turn it off. Only where
  * there is an Android Auto, and never in the car. It stays on meanwhile, as the owner decided.
  */
 static void notice(Main a){
  SharedPreferences p=a.prefs;if(a.tv||!on(a)||p.contains(CHOICE)||p.getBoolean(TOLD,false)||told!=null&&told.isShowing()||a.getPackageManager().resolveContentProvider(HOST,0)==null)return;
  told=new AlertDialog.Builder(a).setTitle(t("Lyrics on Android Auto","Lirik di Android Auto"))
   .setMessage(t("Lyrics are on. While the radio plays in the car, the car's screen shows the song with a few lines of its lyrics, and so do the phone's lock screen and notification. They are for passengers, not for the driver.\n\nFor this, the artist and title of each song are sent to lrclib.net, and for Suria FM the station's name to np.tritondigital.com. Both can see your IP address and the time.\n\nYou can turn it off here or later in Settings.",
    "Lirik aktif. Semasa radio dimainkan dalam kereta, skrin kereta menunjukkan lagu dengan beberapa baris lirik, begitu juga skrin kunci dan notifikasi telefon. Ini untuk penumpang, bukan pemandu.\n\nUntuk itu, artis dan tajuk setiap lagu dihantar ke lrclib.net, dan bagi Suria FM nama stesen dihantar ke np.tritondigital.com. Kedua-duanya boleh melihat alamat IP dan masa anda.\n\nAnda boleh mematikannya di sini atau kemudian di Tetapan."))
   .setPositiveButton("OK",null).setNegativeButton(t("Turn off","Matikan"),(d,n)->p.edit().putBoolean(CHOICE,false).apply()).create();
  told.setOnDismissListener(d->{told=null;p.edit().putBoolean(TOLD,true).apply();});told.show();
 }
 static final String TOLD="car_told";private static AlertDialog told;
 /** The screen under it goes away before anybody answered: it is asked again. */
 static void leave(){AlertDialog d=told;told=null;if(d!=null){d.setOnDismissListener(null);d.dismiss();}}
 /** The row in Settings, on phones and tablets. */
 static void options(Options o){
  if(o.a.tv||!LyricMode.on(o.a))return;boolean on=on(o.a);
  o.a.body.addView(o.a.chip(t("Lyrics on Android Auto","Lirik di Android Auto")+"  •  "+(on?t("On","Aktif"):t("Off","Mati")),on,()->ask(o)),-1,o.a.dp(45));o.a.space(o.a.body,8);
 }
 static void ask(Options o){
  boolean on=on(o.a),button=Build.VERSION.SDK_INT>=28;
  new AlertDialog.Builder(o.a).setTitle(t("Lyrics on Android Auto","Lirik di Android Auto"))
   .setMessage(t("On from the start. On the ten stations with lyrics, the car's playback screen shows the song with the line being sung and up to three more below, as many as Android Auto has room for, in place of the station's name. The same is seen, while the car is connected, on the phone's lock screen and notification.\n\nThis is for passengers. The driver must not read it: words that change take the eyes off the road, and Google's rules for media apps in cars do not allow text that scrolls by itself. The app cannot tell whether the car is moving."+(button?" The lyrics button on the playback screen hides them at any time.":" Turn them off here.")+"\n\nWhile the radio plays in the car, artist and title of each song are sent to lrclib.net, and for Suria FM the station's name to np.tritondigital.com. Android Auto decides what it shows. \"≈\" means that the time is estimated and can be off by some lines.",
    "Aktif dari awal. Pada sepuluh stesen yang ada lirik, skrin playback kereta menunjukkan nama lagu dengan baris yang sedang dinyanyikan dan sehingga tiga baris berikutnya di bawahnya, ikut ruang yang Android Auto beri, menggantikan nama stesen. Paparan yang sama keluar, semasa kereta disambung, pada skrin kunci serta notifikasi telefon.\n\nIni untuk penumpang. Pemandu tidak boleh membacanya: teks yang bertukar mengalihkan mata dari jalan, dan garis panduan Google untuk app media kereta tidak membenarkan teks yang bergerak sendiri. App tidak dapat mengesan sama ada kereta sedang bergerak."+(button?" Butang lirik pada skrin playback boleh menutupnya pada bila-bila masa.":" Matikannya di sini.")+"\n\nSemasa radio dimainkan dalam kereta, artis dan tajuk setiap lagu dihantar ke lrclib.net, dan bagi Suria FM nama stesen ke np.tritondigital.com. Android Auto menentukan apa yang dipaparkan. \"≈\" bermaksud masanya anggaran dan boleh lari beberapa baris."))
   .setPositiveButton(on?t("Turn off","Matikan"):t("Turn on","Aktifkan"),(d,n)->{o.p.edit().putBoolean(CHOICE,!on).apply();if(o.a.tab==3)o.a.render();})
   .setNegativeButton(on?t("Keep on","Kekal aktif"):t("Cancel","Batal"),null).show();
 }
}
