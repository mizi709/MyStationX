package my.sonar.raya;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import java.util.*;
/**
 * The line being sung on Android Auto, below the name of the song, and all of it: one that needs more than the two rows a car
 * was seen to give comes in parts. Until 0.9.3 up to three lines to come stood below, and a long one was cut. Four things are kept apart: what the listener chose
 * ("car_lyrics", on until turned off), whether a car is connected, whether the radio plays, and the engine that
 * follows from these. The app cannot see whether the car moves or whether its screen is shown, and does not claim to.
 * The media session is one for all: while a car is connected the line is on the phone's own media controls as well.
 */
final class LyricCar implements SharedPreferences.OnSharedPreferenceChangeListener {
 static final String CHOICE="car_lyrics";
 static final int REST=1500,PART=72;
 static final String PAUSE="♪";           // no line to show just now: the name of the song stays where it is
 /** How Android Auto says that it is connected; what androidx.car.app's CarConnection reads, without that library. */
 static final String AUTO="com.google.android.projection.gearhead",HOST="androidx.car.app.connection",STATE="CarConnectionState",UPDATED="androidx.car.app.connection.action.CAR_CONNECTION_UPDATED";
 final Audio a;private final Handler h=new Handler(Looper.getMainLooper());
 int connected;                                  // 0: no car
 /**
  * What Android Auto answered last, and whether it has used the player since the radio began. One question is not enough: in a
  * Civic there was no line and no button for a whole drive, while the car's screen showed the station.
  */
 private int answer,step=WAIT.length,questions,answers;boolean used,held;private boolean asks,more,late;private String fault="";
 private int known=-1,epoch,stale;                // the last answer of use, whatever came of it since; the changes heard of; the answers left out for one
 private Ask open;                               // the question that is out
 private long last,failed;                 // when it was asked last, and when the answers began to be of no use
 private long good;                               // until when the last press counts
 /** Asked again after each of these; no more than once a second; no use for so long is no car; a press is good for so long. */
 static final int[] WAIT={1000,2000,4000,8000,15000};static final long GAP=1000,GRACE=25000,PRESS=7200000,LIMIT=5000;
 String line="";                                 // what stands in the artist's place; empty: the artist
 String name="";                                 // the song that this line is of, as the engine has it and nobody else
 Lyrics follow;private Library.Item of;          // the engine and the station it was started for
 private Side side;
 private long shown;
 private LyricLines lyrics;private int how=-1,at=NOWHERE;private String said="";
 private long got;                               // when the lyrics came
 private long since;                             // when it said so
 private static final int NOWHERE=-2;               // the engine has not said which line
 private BroadcastReceiver updates;
 private final Runnable put=this::put,rest=this::put,settle=this::settle,again=this::again,over=this::stopped,limit=this::giveUp,look=()->{Lyrics f=follow;if(f!=null)f.look();put();};
 LyricCar(Audio service){a=service;}
 private static String t(String en,String bm){return Library.ms?bm:en;}
 private SharedPreferences prefs(){return a.getSharedPreferences("sona",0);}
 static boolean on(Context c){return LyricMode.on(c)&&c.getSharedPreferences("sona",0).getBoolean(CHOICE,true);}

 void start(){
  prefs().registerOnSharedPreferenceChangeListener(this);
  if(Device.tv(a))return;
  asks=true;
  updates=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){held=false;epoch++;nudge();}};
  IntentFilter f=new IntentFilter(UPDATED);
  if(Build.VERSION.SDK_INT>=33)a.registerReceiver(updates,f,Context.RECEIVER_EXPORTED);else a.registerReceiver(updates,f); // all it does is ask the host again
  nudge();
 }
 /** Something happened that may have to do with a car: it is asked now and five more times within half a minute. However often this comes, one question waits for its answer, and the next is no sooner than a second after it. */
 void nudge(){if(!asks)return;late=false;step=0;plan(0);}
 /** Once is enough: a new song says little about a car, and the question wakes Android Auto up. */
 private void check(){if(asks&&step==WAIT.length){late=false;plan(0);}}
 private void plan(long in){h.removeCallbacks(again);h.postDelayed(again,Math.max(in,last==0?0:last+GAP-SystemClock.elapsedRealtime()));}
 private void again(){
  if(!asks)return;last=SystemClock.elapsedRealtime();
  if(open!=null){more=true;unknown("slow");}else ask();
  if(step<WAIT.length)plan(WAIT[step++]);
 }
 /** No answer is not a no. Only when nothing better comes for a while is there no car. */
 private void unknown(String why){
  long now=SystemClock.elapsedRealtime();fault=why;
  if(failed==0){failed=now;step=0;plan(0);}else if(now-failed>=GRACE){answer=0;tell();} // which does not say that the car of a press is gone
 }
 /**
  * One question, on a thread of its own: Android's AsyncQueryHandler has one thread for all, where a host that never answers
  * would hold up every question after it. After LIMIT it is given up. What it says later is about a time that is over and
  * counts for nothing, but shows that the host is back. No more than two are under way in the whole process, however often the
  * service comes and goes; one that hangs holds no service.
  */
 private static final class Ask implements Runnable {
  static final java.util.concurrent.atomic.AtomicInteger out=new java.util.concurrent.atomic.AtomicInteger();
  final CancellationSignal stop=new CancellationSignal();final ContentResolver from;final int epoch;LyricCar to; // main thread only; null: given up
  Ask(LyricCar c){to=c;epoch=c.epoch;from=c.a.getApplicationContext().getContentResolver();}
  public void run(){
   int state=0;String bad="";Cursor c=null;
   try{
    c=from.query(new Uri.Builder().scheme("content").authority(HOST).build(),new String[]{STATE},null,null,null,stop);
    int i=c==null?-1:c.getColumnIndex(STATE);if(c==null)bad="no answer";else if(i<0)bad="no column";else if(!c.moveToNext()||c.isNull(i))bad="empty";else state=c.getInt(i);
   }catch(RuntimeException unreadable){bad="unreadable";}finally{if(c!=null)try{c.close();}catch(RuntimeException gone){}out.decrementAndGet();}
   final int said=state;final String why=bad;
   new Handler(Looper.getMainLooper()).post(()->{Audio on=Audio.live;if(to!=null)to.done(this,said,why);else if(on!=null)on.lyricCar.back();});
  }
 }
 private void giveUp(){if(open==null)return;open.to=null;open.stop.cancel();open=null;unknown("slow");if(more){more=false;plan(0);}}
 private void back(){if(asks&&!late){late=true;plan(0);}}
 private void done(Ask q,int state,String bad){
  h.removeCallbacks(limit);open=null;
  // Asked before Android Auto said that something changed: about a time that is over too. Three in a row at most, for anyone can say so without end.
  if(q.epoch!=epoch&&stale<3){stale++;more=false;plan(0);return;}
  stale=0;if(bad.isEmpty()){answers++;connection(state);}else unknown(bad);
  if(more){more=false;plan(0);} // it may be about a time before the last request
 }
 /** A button or a station on the car's screen was pressed and the radio is on: there is a car, whatever the answer. A broadcast does not end that, for anyone can send one. */
 void pressed(){
  if(Build.VERSION.SDK_INT<28||!a.desired||!asks)return;String p;
  try{p=a.session.getCurrentControllerInfo().getPackageName();}catch(IllegalStateException outside){return;}
  if(p.equals(AUTO)&&auto()){good=SystemClock.elapsedRealtime()+PRESS;count();nudge();}
 }
 private void count(){used=true;h.removeCallbacks(over);h.postDelayed(over,good-SystemClock.elapsedRealtime());tell();}
 /** The pause for a prayer is over and the radio goes on by itself. The press counts again, unless Android Auto had something to say since. */
 void resumed(){if(asks&&good>SystemClock.elapsedRealtime())count();}
 /** The radio stopped, by whatever way, or the last press is hours ago. */
 void stopped(){if(used){used=false;h.removeCallbacks(over);tell();}}
 /** For Dev builds. */
 String word(){return "car "+connected+" says "+(known<0?"?":known)+(used?" pressed":"")+(fault.isEmpty()?"":" "+fault)+" "+answers+"/"+questions;}
 private void ask(){
  questions++;ProviderInfo p=a.getPackageManager().resolveContentProvider(HOST,0);
  if(p==null){unknown("no provider");return;}
  if(!host(p)){fault="not Android Auto";told(0);return;}
  if(Ask.out.get()>1){unknown("stuck");return;}
  Ask.out.incrementAndGet();open=new Ask(this);h.postDelayed(limit,LIMIT);new Thread(open,"car").start();
 }
 /** Google's certificate for Android Auto, SHA-256, as in androidx.car.app's list of hosts. */
 static final String[] KEYS={"fdb00c43dbde8b51cb312aa81d3b5fa17713adb94b28f598d77f8eb89daceedf"};
 /** Android Auto, or a part of the system as in cars that run Android; no other app that took the name. */
 private boolean host(ProviderInfo p){return p.applicationInfo!=null&&(p.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0||p.packageName.equals(AUTO)&&auto();}
 /** The app itself, whether its provider is there or not: by its certificate, or because it came with the phone, where Android lets nobody else update it. */
 private boolean auto(){
  PackageManager m=a.getPackageManager();
  try{
   if((m.getApplicationInfo(AUTO,0).flags&ApplicationInfo.FLAG_SYSTEM)!=0)return true;
   Signature[] all;
   if(Build.VERSION.SDK_INT>=28){SigningInfo k=m.getPackageInfo(AUTO,PackageManager.GET_SIGNING_CERTIFICATES).signingInfo;all=k.hasMultipleSigners()?null:k.getSigningCertificateHistory();} // with the keys it had before, which Android has checked
   else{all=m.getPackageInfo(AUTO,PackageManager.GET_SIGNATURES).signatures;if(all.length!=1)all=null;}
   if(all!=null)for(Signature x:all){StringBuilder b=new StringBuilder();for(byte y:java.security.MessageDigest.getInstance("SHA-256").digest(x.toByteArray()))b.append(String.format("%02x",y));if(b.toString().equals(KEYS[0]))return true;}
   return false;
  }catch(Exception unknown){return false;}
 }
 /** 1: a car that runs Android, 2: Android Auto. Whatever else it says is no car. */
 void connection(int state){failed=0;fault="";told(state==1||state==2?state:0);}
 /** That the car it had told of is gone ends what a press meant too. */
 private void told(int state){if(known>0&&state==0)used=held=false;answer=known=state;tell();}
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
  return p.equals(AUTO)&&auto()||p.equals("com.google.android.apps.automotive.templates.host")||p.equals("com.android.systemui")||p.equals(a.getPackageName());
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
 void moved(){check();if(follow==null)return;if(!same())blank();h.removeCallbacks(look);h.post(look);}
 /** Whether the engine is at the very title that the station gave last: the same object, not a name that looks like it. */
 private boolean same(){
  LyricTitles.Title s=follow.song;if(s==null||!s.song())return lyrics==null;
  return s==a.lyricMode.titles.now&&a.lyricMode.titles.whole;
 }
 void close(){
  prefs().unregisterOnSharedPreferenceChangeListener(this);if(updates!=null)a.unregisterReceiver(updates);updates=null;asks=false;if(open!=null){open.to=null;open.stop.cancel();}open=null;
  drop();connected=answer=0;used=held=more=false;h.removeCallbacksAndMessages(null);
 }

 /** What one engine says. Once another has taken over, or none, it speaks to nobody. */
 private final class Side implements Lyrics.Screen {
  private boolean gone(){return side!=this;}
  public void lyrics(LyricLines l){if(gone())return;lyrics=l;got=SystemClock.elapsedRealtime();how=-1;at=NOWHERE;blank();put();}
  public void place(int x){if(gone()||how==x)return;how=x;if(x==LyricSheet.FREE)at=NOWHERE;put();}
  public void line(int i){if(gone()||at==i)return;at=i;since=SystemClock.elapsedRealtime();put();}
  public void state(String s){if(gone())return;said=s;put();}
 }
 private String now(){
  if(follow==null||!same())return "";
  if(lyrics==null)return said.equals(Lyrics.message(true,true,Lyrics.ASKING))?"":said; // that it looks for them, or does not know the time yet, helps nobody in a car
  if(lyrics.untimed){ // an empty screen looked as if the app had failed
   long left=got+Lyrics.SAY-SystemClock.elapsedRealtime();if(left<=0)return "";
   h.removeCallbacks(rest);h.postDelayed(rest,left);return Library.ms?"Lirik lagu ini belum ada masa":"These lyrics have no timing yet";
  }
  if(how==LyricSheet.FREE||at==NOWHERE)return "";
  String s=row(at);if(s.isEmpty())return PAUSE;
  // Only what is sung, but all of it: a car was seen to give two rows, and a line that needs more comes in parts, one after the other.
  List<String> p=parts(s);if(p.size()>1){long all=lasts(at);int k=(int)Math.min(p.size()-1,(SystemClock.elapsedRealtime()-since)*p.size()/all);s=p.get(k);if(k<p.size()-1){h.removeCallbacks(rest);h.postDelayed(rest,Math.max(50,since+all*(k+1)/p.size()-SystemClock.elapsedRealtime()));}}
  return how==LyricSheet.EXACT?s:"≈ "+s;
 }
 /** How long the line stays, as far as the lyrics say; no part is gone before it could be read. */
 private long lasts(int i){return Math.max(REST*parts(row(i)).size(),Math.min(LyricWords.STAY,i+1<lyrics.size()?lyrics.time(i+1)-lyrics.time(i):LyricWords.STAY));}
 /** A line in parts of about the same length that fit two rows, never in the middle of a word. */
 static List<String> parts(String s){
  List<String> out=new ArrayList<>();
  while(s.length()>PART){int n=(s.length()+PART-1)/PART,cut=s.lastIndexOf(' ',Math.min(PART,s.length()/n+8));if(cut<=0)cut=PART;out.add(s.substring(0,cut).trim());s=s.substring(cut).trim();}
  if(!s.isEmpty())out.add(s);return out;
 }
 private String row(int i){return i<0||i>=lyrics.size()?"":lyrics.shown(i).replace('\n',' ').trim();}
 private void blank(){h.removeCallbacks(put);h.removeCallbacks(rest);if(line.isEmpty())return;line=name="";a.line();}
 /** Taking a line away is never put off, nor is the note in its place. A new one waits until the one before could be read, and the same is not sent twice. */
 private void put(){
  h.removeCallbacks(put);h.removeCallbacks(rest);String s=now();if(s.isEmpty()){blank();return;}
  if(s.equals(line))return;long time=SystemClock.elapsedRealtime();
  if(!s.startsWith(PAUSE)){long wait=shown+REST-time;if(shown!=0&&wait>0){h.postDelayed(put,wait);return;}shown=time;}
  LyricTitles.Title t=follow.song;line=s;name=t==null?"":t.artist+"  •  "+t.title;a.line();
  if(lyrics!=null&&!lyrics.untimed&&at>=0&&!s.startsWith(PAUSE))follow.sent(true,at);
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
   .setMessage(t("On from the start. On the ten stations with lyrics, the car's playback screen shows the song with the line being sung below it, a long one in parts, in place of the station's name. The same is seen, while the car is connected, on the phone's lock screen and notification.\n\nThis is for passengers. The driver must not read it: words that change take the eyes off the road, and Google's rules for media apps in cars do not allow text that scrolls by itself. The app cannot tell whether the car is moving."+(button?" The lyrics button on the playback screen hides them at any time.":" Turn them off here.")+"\n\nWhile the radio plays in the car, artist and title of each song are sent to lrclib.net, and for Suria FM the station's name to np.tritondigital.com. Android Auto decides what it shows. \"≈\" means that the time is estimated and can be off by some lines.",
    "Aktif dari awal. Pada sepuluh stesen yang ada lirik, skrin playback kereta menunjukkan nama lagu dengan baris yang sedang dinyanyikan di bawahnya, baris panjang dipecahkan, menggantikan nama stesen. Paparan yang sama keluar, semasa kereta disambung, pada skrin kunci serta notifikasi telefon.\n\nIni untuk penumpang. Pemandu tidak boleh membacanya: teks yang bertukar mengalihkan mata dari jalan, dan garis panduan Google untuk app media kereta tidak membenarkan teks yang bergerak sendiri. App tidak dapat mengesan sama ada kereta sedang bergerak."+(button?" Butang lirik pada skrin playback boleh menutupnya pada bila-bila masa.":" Matikannya di sini.")+"\n\nSemasa radio dimainkan dalam kereta, artis dan tajuk setiap lagu dihantar ke lrclib.net, dan bagi Suria FM nama stesen ke np.tritondigital.com. Android Auto menentukan apa yang dipaparkan. \"≈\" bermaksud masanya anggaran dan boleh lari beberapa baris."))
   .setPositiveButton(on?t("Turn off","Matikan"):t("Turn on","Aktifkan"),(d,n)->{o.p.edit().putBoolean(CHOICE,!on).apply();if(o.a.tab==3)o.a.render();})
   .setNegativeButton(on?t("Keep on","Kekal aktif"):t("Cancel","Batal"),null).show();
 }
}
