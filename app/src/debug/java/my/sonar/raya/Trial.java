package my.sonar.raya;
import android.app.AlertDialog;
import android.content.Context;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import androidx.media3.exoplayer.audio.AudioSink;
/** MyStationX Dev: lyrics in Ambient mode. src/release has a Trial that does nothing, so none of this is in the real app. */
final class Trial {
 final LyricEar ear=new LyricEar();
 LyricTitles titles;
 static AudioSink sink(Context c,AudioSink s){return c instanceof Audio?new LyricTap(s,((Audio)c).trial.ear):s;}
 void start(Audio a){titles=new LyricTitles(ear::heard);a.p.addListener(titles);}
 private static String t(String en,String bm){return Library.ms?bm:en;}
 static boolean on(Context c){return c.getPackageName().endsWith(".dev")&&c.getSharedPreferences("sona",0).getBoolean("lyrics",false);}

 static Page page(Ambient a,LinearLayout content,LinearLayout info,boolean landscape,boolean low){return new Page(a,content,info,landscape,low);}
 static final class Page implements Lyrics.Screen {
  final Ambient a;final LinearLayout content,info;final boolean landscape;final int cover;
  final LyricPanel lyrics;final TextView test;Lyrics follow;
  Page(Ambient a,LinearLayout content,LinearLayout info,boolean landscape,boolean low){
   this.a=a;this.content=content;this.info=info;this.landscape=landscape;cover=a.art.getLayoutParams().width;
   lyrics=new LyricPanel(a.a,TypedValue.applyDimension(2,landscape?(low?18:26):20,a.a.getResources().getDisplayMetrics()));lyrics.setVisibility(View.GONE);
   test=a.a.txt("",landscape&&!low?18:14,a.a.muted,false);test.setGravity(Gravity.CENTER);test.setPadding(0,a.a.dp(low?2:10),0,0);test.setVisibility(View.GONE);
   info.addView(test,-1,-2);info.addView(lyrics,new LinearLayout.LayoutParams(-1,0,1));
  }
  void start(){
   Audio s=Audio.live;if(s==null||follow!=null||!on(a.a))return;
   follow=new Lyrics(s,this);follow.open();
  }
  void stop(){Lyrics f=follow;follow=null;if(f!=null)f.close();}
  public void lyrics(LyricLines l){if((l!=null)!=(lyrics.lines!=null))room(l!=null);lyrics.lines(l);}
  public void line(int i){lyrics.line(i);}
  public void state(String s){if(s.contentEquals(test.getText()))return;test.setText(s);test.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);}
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

 static void options(Options o){
  boolean on=on(o.a);
  o.a.body.addView(o.a.chip(t("Test: lyrics in Ambient","Ujian: lirik dalam Ambien")+"  •  "+(on?t("On","Aktif"):t("Off","Mati")),on,()->toggle(o)),-1,o.a.dp(45));o.a.space(o.a.body,8);
 }
 static void toggle(Options o){
  if(on(o.a)){o.p.edit().putBoolean("lyrics",false).apply();o.a.render();return;}
  new AlertDialog.Builder(o.a).setTitle(t("Lyrics in Ambient • test","Lirik dalam Ambien • ujian"))
   .setMessage(t("For testing only, on 10 stations. While Ambient is open the app contacts two services over the internet: lrclib.net gets the artist and title of the song, and for Suria FM np.tritondigital.com gets the station's name. Both can see your IP address and the time. No sound leaves the device and the microphone is not used.\n\nLRCLIB lets apps use its service but gives no rights to the lyrics, so please do not share or publish them. Lyrics appear only once their timing is clear, often more than a minute into a song, and many songs have none.",
    "Untuk ujian sahaja, pada 10 stesen. Semasa Ambien dibuka, app menghubungi dua perkhidmatan melalui internet: lrclib.net menerima artis dan tajuk lagu, dan bagi Suria FM np.tritondigital.com menerima nama stesen. Kedua-duanya boleh melihat alamat IP dan masa anda. Tiada bunyi dihantar keluar dan mikrofon tidak digunakan.\n\nLRCLIB membenarkan app menggunakan perkhidmatannya tetapi tidak memberi hak ke atas lirik, jadi jangan kongsi atau terbitkan lirik itu. Lirik hanya muncul apabila masanya jelas, selalunya lebih seminit selepas lagu bermula, dan banyak lagu tiada lirik."))
   .setPositiveButton(t("Turn on","Aktifkan"),(d,n)->{o.p.edit().putBoolean("lyrics",true).apply();if(o.a.tab==3)o.a.render();}).setNegativeButton(t("Cancel","Batal"),null).show();
 }
}
