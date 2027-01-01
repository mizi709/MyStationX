package my.sonar.raya;
import android.app.AlertDialog;
import android.content.Context;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import androidx.media3.exoplayer.audio.AudioSink;
/** Lyrics in Ambient mode: where they meet the player, the Ambient screen and Settings. On until the listener turns them off. */
final class LyricMode {
 final LyricEar ear=new LyricEar();
 LyricTitles titles;
 Page page;                                      // the Ambient screen that is open, if any
 static AudioSink sink(Context c,AudioSink s){return c instanceof Audio?new LyricTap(s,((Audio)c).lyricMode.ear):s;}
 private Lyrics engine;private All all;
 /** The only way to an engine, so that there is never more than one: Ambient and the car look at the same, and a line tapped on the phone is right in the car too. */
 Lyrics take(Audio a,Lyrics.Screen s){
  if(engine!=null&&!engine.runs()){engine=null;all=null;}
  if(engine==null){all=new All();all.screens.add(s);(engine=new Lyrics(a,all)).open();}
  else if(!all.screens.contains(s)){all.screens.add(s);s.lyrics(all.up);if(all.up!=null&&all.how!=LyricSheet.FREE){s.place(all.how);if(all.at!=NOWHERE)s.line(all.at);}s.state(all.said);}
  return engine;
 }
 /** One of them looks away. The engine stops with the last. */
 void drop(Lyrics l,Lyrics.Screen s){
  if(engine!=l){l.close();return;}
  if(all.screens.size()==1&&all.screens.contains(s)){engine=null;l.close();all=null;}else if(all.screens.remove(s)){s.lyrics(null);s.state("");}
 }
 /** Tells everybody, and whoever comes later what was said last. */
 private static final int NOWHERE=-2;               // no line, or one from before the time was lost: not to be told to anybody
 private static final class All implements Lyrics.Screen {
  final java.util.List<Lyrics.Screen> screens=new java.util.ArrayList<>();LyricLines up;int how=LyricSheet.FREE,at=NOWHERE;String said="";
  private Lyrics.Screen[] now(){return screens.toArray(new Lyrics.Screen[0]);}
  public void lyrics(LyricLines l){up=l;how=LyricSheet.FREE;at=NOWHERE;for(Lyrics.Screen s:now())s.lyrics(l);}
  public void place(int h){how=h;if(h==LyricSheet.FREE)at=NOWHERE;for(Lyrics.Screen s:now())s.place(h);}
  public void line(int i){at=i;for(Lyrics.Screen s:now())s.line(i);}
  public void why(String t){for(Lyrics.Screen s:now())s.why(t);}
  public void state(String t){said=t;for(Lyrics.Screen s:now())s.state(t);}
 }
 void start(Audio a){try{LyricShelf.version=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionCode;}catch(android.content.pm.PackageManager.NameNotFoundException never){}LyricShelf.dir=shelf(a);titles=new LyricTitles(ear::heard);titles.moved=a.lyricCar::moved;a.p.addListener(titles);}
 private static String t(String en,String bm){return Library.ms?bm:en;}
 static boolean on(Context c){return c.getSharedPreferences("sona",0).getBoolean("lyrics",true);}

 static Page page(Ambient a,LinearLayout content,LinearLayout info,boolean landscape,boolean low){return new Page(a,content,info,landscape,low);}
 static final class Page implements Lyrics.Screen {
  final Ambient a;final LinearLayout content,info;final boolean landscape,low;final int cover;
  final LyricSheet lyrics;final TextView test;private String said="";private int how=-1;Lyrics follow;
  Page(Ambient a,LinearLayout content,LinearLayout info,boolean landscape,boolean low){
   this.a=a;this.content=content;this.info=info;this.landscape=landscape;this.low=low;cover=a.art.getLayoutParams().width;
   lyrics=new LyricSheet(a.a,landscape?(low?17:30):22,a.a.dp(low?6:10),a.automatic?null:(l,i)->{if(l.untimed)return;Lyrics f=follow;if(f!=null)f.pick(l,i);if(!a.toggle.isInTouchMode())a.toggle.requestFocus();});lyrics.setVisibility(View.GONE);
   test=a.a.txt("",landscape&&!low?18:14,a.a.muted,false);test.setGravity(Gravity.CENTER);test.setSingleLine(false);test.setMaxLines(2);test.setPadding(0,a.a.dp(low?2:10),0,0);test.setVisibility(View.GONE);
   info.addView(test,-1,-2);info.addView(lyrics,new LinearLayout.LayoutParams(-1,0,1));
  }
  private boolean open;
  void start(){open=true;Audio s=Audio.live;if(s!=null)s.lyricCar.nudge();look();}
  /** Also when the engine stopped by itself, or the player was started anew: nobody has to close Ambient for that. */
  void look(){
   if(!open)return;Lyrics f=follow;if(f!=null&&(!f.runs()||f.a!=Audio.live))rest();
   Audio s=Audio.live;if(s==null||follow!=null||!on(a.a))return;
   s.lyricMode.page=this;notice(a.a);
   lyrics.back=a.toggle;follow=s.lyricMode.take(s,this);
  }
  void stop(){open=false;Audio s=Audio.live;if(s!=null&&s.lyricMode.page==this)s.lyricMode.page=null;rest();}
  void rest(){Lyrics f=follow;follow=null;if(f!=null)f.a.lyricMode.drop(f,this);}
  public void lyrics(LyricLines l){
   boolean change=(l!=null)!=(lyrics.lines!=null);if(l==null&&lyrics.hasFocus())a.toggle.requestFocus();
   lyrics.lines(l);how=-1;if(change)room(l!=null);label();
  }
  public void line(int i){lyrics.at(i,how);}
  public void place(int h){if(h==how)return;how=h;if(h==LyricSheet.FREE)lyrics.at(-1,h);label();}
  public void state(String s){said=s;label();}
  private TextView why;
  public void why(String s){
   if(why==null){why=a.a.txt("",10,a.a.muted,false);why.setSingleLine(false);why.setMaxLines(3);why.setGravity(Gravity.CENTER);info.addView(why,-1,-2);}
   Audio on=Audio.live;String t="DEV · "+(on==null?"":on.lyricCar.word()+" · ")+s;if(!t.contentEquals(why.getText()))why.setText(t);
  }
  /** One line above the lyrics says how sure their time is, and what to do about it. */
  private void label(){
   String s=lyrics.lines==null?said:lyrics.lines.untimed?(a.automatic?t("Lyrics • no timing for this song","Lirik • tiada masa untuk lagu ini"):a.a.tv?t("No timing for this song • ▲ to scroll","Tiada masa untuk lagu ini • ▲ untuk skrol"):t("No timing for this song • swipe to scroll","Tiada masa untuk lagu ini • leret untuk skrol")):how==LyricSheet.ABOUT?(a.automatic?t("Lyrics • approximate time","Lirik • masa anggaran"):a.a.tv?t("Approximate • ▲ and OK on the right line","Anggaran • ▲ dan OK pada baris yang betul"):t("Approximate • tap the right line to correct","Anggaran • tekan baris yang betul jika lari"))
    :how==LyricSheet.FREE?(a.automatic?t("Full lyrics","Lirik penuh"):a.a.tv?t("▲ and OK on the line being sung","▲ dan OK pada baris yang sedang dinyanyikan"):t("Tap the line being sung","Tekan baris yang sedang dinyanyikan")):"";
   if(s.contentEquals(test.getText()))return;test.setText(s);test.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);
  }
  /** Lyrics take the place of the spectrum and the prayer line; in portrait the cover makes room too. */
  void room(boolean on){
   for(View v:new View[]{a.spectrum,a.next})v.setVisibility(on?View.GONE:View.VISIBLE);
   lyrics.setVisibility(on?View.VISIBLE:View.GONE);
   LinearLayout.LayoutParams box=(LinearLayout.LayoutParams)info.getLayoutParams();
   if(landscape)box.height=on?-1:-2;
   else{box.height=on?0:-2;box.weight=on?1:0;ViewGroup.LayoutParams p=a.art.getLayoutParams();p.width=p.height=on?cover/2:cover;}
   content.requestLayout();
  }
 }

 /** Nobody had to turn this on, so the first Ambient says once what is sent where. */
 private static void notice(Main a){
  if(a.prefs.getBoolean("lyrics_told",false))return;a.prefs.edit().putBoolean("lyrics_told",true).apply();
  Toast.makeText(a,t("Lyrics are on: song titles are sent to lrclib.net. Turn off in Settings.","Lirik aktif: tajuk lagu dihantar ke lrclib.net. Boleh ditutup di Tetapan."),Toast.LENGTH_LONG).show();
 }
 static void options(Options o){
  boolean on=on(o.a);
  o.a.body.addView(o.a.chip(t("Lyrics in Ambient","Lirik dalam Ambien")+"  •  "+(on?t("On","Aktif"):t("Off","Mati")),on,()->ask(o)),-1,o.a.dp(45));o.a.space(o.a.body,8);
 }
 /** The stations with lyrics heard last, without this one, the last first. This one counts once it has been on for a while. */
 static java.util.List<String> recent(Context c,String now,boolean stays){
  String old=c.getSharedPreferences("sona",0).getString("lyric_recent","");java.util.List<String> all=new java.util.ArrayList<>();
  for(String s:old.split(" "))if(LyricSide.plain(s)!=null&&LyricTitles.timing(s)!=null&&!s.equals(now))all.add(s);
  if(stays){StringBuilder b=new StringBuilder(now);for(int i=0;i<all.size()&&i<LyricSide.OTHERS;i++)b.append(' ').append(all.get(i));if(!b.toString().equals(old))c.getSharedPreferences("sona",0).edit().putString("lyric_recent",b.toString()).apply();}
  return all;
 }
 static java.io.File shelf(Context c){return new java.io.File(c.getNoBackupFilesDir(),"lyrics");}
 static java.io.File folder(Context c){return new java.io.File(c.getNoBackupFilesDir(),"songs");}
 static void toggle(Options o){
  boolean on=!on(o.a);o.p.edit().putBoolean("lyrics",on).apply();if(!on){LyricMemory.erase(folder(o.a));LyricPlaces.erase(o.a);LyricSide.forget();LyricShelf.erase(shelf(o.a));o.p.edit().remove("lyric_recent").apply();}if(o.a.tab==3)o.a.render();
 }
 /** Says what it does and what is sent, whether it is on or off. */
 static void ask(Options o){
  boolean on=on(o.a);
  new AlertDialog.Builder(o.a).setTitle(t("Lyrics in Ambient","Lirik dalam Ambien"))
   .setMessage(t("On 10 stations: ERA, SINAR, GEGAR, MIX, HITZ, LITE, Hot FM, Fly FM, Kool 101 and Suria FM. While Ambient is open, or the radio plays in a car and lyrics on Android Auto are on, the app contacts two services over the internet: lrclib.net gets the artist and title of the song, and for Suria FM np.tritondigital.com gets the station's name. Both can see your IP address and the time. To know when a song began, it also listens to the station's plain stream beside the one that you hear, which uses more data, on mobile data mostly near the end of a song, and asks up to two stations heard before what they play. No sound leaves the device and the microphone is not used.\n\nLRCLIB lets apps use its service but gives no rights to the lyrics, so please do not share or publish them. Lyrics appear four lines at a time and their timing is approximate; tap a line to correct it. Many songs have none. To be more exact the next time, the app notes about 20 kB of measurements of each such song on this device. They hold no sound and no lyrics, and turning this off deletes them.",
    "Pada 10 stesen: ERA, SINAR, GEGAR, MIX, HITZ, LITE, Hot FM, Fly FM, Kool 101 dan Suria FM. Semasa Ambien dibuka, atau radio dimainkan dalam kereta dan lirik di Android Auto aktif, app menghubungi dua perkhidmatan melalui internet: lrclib.net menerima artis dan tajuk lagu, dan bagi Suria FM np.tritondigital.com menerima nama stesen. Kedua-duanya boleh melihat alamat IP dan masa anda. Untuk tahu bila lagu bermula, app turut mendengar strim biasa stesen itu di sebelah strim yang anda dengar, yang guna lebih data, pada data mudah alih kebanyakannya hampir tamat lagu, dan bertanya sehingga dua stesen yang didengar sebelum ini lagu apa yang dimainkan. Tiada bunyi dihantar keluar dan mikrofon tidak digunakan.\n\nLRCLIB membenarkan app menggunakan perkhidmatannya tetapi tidak memberi hak ke atas lirik, jadi jangan kongsi atau terbitkan lirik itu. Lirik dipaparkan empat baris pada satu masa dan masanya anggaran; tekan baris yang betul untuk membetulkannya. Banyak lagu tiada lirik. Supaya lebih tepat pada masa akan datang, app menyimpan kira-kira 20 kB ukuran bagi setiap lagu itu dalam peranti ini. Ia tidak mengandungi bunyi atau lirik, dan dipadam apabila fungsi ini dimatikan."))
   .setPositiveButton(on?t("Turn off","Matikan"):t("Turn on","Aktifkan"),(d,n)->{if(on(o.a)==on)toggle(o);}).setNegativeButton(on?t("Keep on","Kekal aktif"):t("Cancel","Batal"),null).show();
 }
}
