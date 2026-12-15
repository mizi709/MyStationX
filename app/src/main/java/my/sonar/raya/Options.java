package my.sonar.raya;
import android.app.*;
import android.widget.*;
import android.view.*;
import android.graphics.Typeface;
import android.content.*;
import java.util.*;
import static my.sonar.raya.Library.*;

final class Options {
 static final int[][] colors={
  {0xff0b0b11,0xff1b1b25,0xffff845b},{0xff041420,0xff112b40,0xff62d9ff},
  {0xff061b18,0xff123730,0xff69f0bc},{0xff160d25,0xff312246,0xffd4a2ff},
  {0xff000000,0xff1a1a1a,0xffffda65}};
 static final String[] themes={"Sunset","Ocean","Jade","Orchid","OLED Gold"};
 static final int[] limits={2160,1080,720,480};
 final Main a;final SharedPreferences p;
 int which=0;
 Options(Main a){this.a=a;p=a.prefs;}
 String t(String en,String bm){return ms?bm:en;}
 String[] eq(){return ms?new String[]{"Mati","Rata","Bass","Dialog","Pawagam","Treble","Tersuai"}:Tone.names;}
 String[] quality(){return new String[]{t("Auto · up to 4K","Auto · hingga 4K"),"1080p","720p","480p"};}
 String[] subs(){return new String[]{t("App language","Bahasa aplikasi"),"English","Bahasa Melayu",t("Off","Mati")};}
 String[] outputs(){return new String[]{"Auto","SurfaceView","TextureView","RGB","Software AVC"};}
 int qualityId(){for(int i=0;i<4;i++)if(limits[i]==p.getInt("res",2160))return i;return 0;}
 void draw(){
  a.body.addView(a.txt(a.labels[3],22,a.white,true),-1,a.dp(39));
  String[] titles={"Equalizer",t("Appearance","Tema"),t("Video quality","Kualiti video"),t("Subtitles","Sari kata"),tr("Paparan video"),"Language / Bahasa",t("Daily update","Kemas kini harian"),tr("Auto-tune sekarang"),tr("Status katalog"),tr("Import M3U"),tr("Kosongkan sejarah"),tr("Tentang MyStationX"),"H.264 + AAC","VP8 + Opus"};
  String[] values={eq()[p.getInt("eq",0)],themes[p.getInt("theme",0)],quality()[qualityId()],subs()[p.getInt("subs",0)],outputs()[p.getInt("surface",0)],ms?"Bahasa Melayu":"English",Daily.on(a)?t("On · when online","Aktif · dalam talian"):t("Off","Mati"),t("Radio and TV","Radio dan TV"),t("Last refresh","Kemas kini terakhir"),"HLS / DASH",t("Recent stations","Stesen terkini"),"Mizi  ·  v"+a.version,t("Stereo test","Ujian stereo"),t("Stereo test","Ujian stereo")};
  LinearLayout row=null;int cols=a.wide?2:1;
  for(int i=0;i<titles.length;i++){
   int index=i;
   if(i%cols==0){a.space(a.body,8);row=a.line(false);a.body.addView(row,-1,-2);}else a.space(row,10);
   LinearLayout tile=a.line(false);tile.setGravity(16);tile.setPadding(a.dp(16),0,a.dp(14),0);tile.setBackground(a.shape(a.card,14));
   LinearLayout lines=a.line(true);lines.addView(a.txt(titles[i],15,a.white,true));a.space(lines,3);lines.addView(a.txt(values[i],13,a.accent,false));tile.addView(lines,a.weight(-2));
   tile.addView(a.txt("›",22,a.muted,false));a.action(tile,()->{which=index;open(index);},14);row.addView(tile,a.weight(a.dp(65)));
   if(i==which)tile.post(()->{if(a.tab==3&&tile.isAttachedToWindow()&&!a.mini.hasFocus()){tile.requestFocus();tile.requestRectangleOnScreen(new android.graphics.Rect(0,0,tile.getWidth(),tile.getHeight()));}});
  }
 }
 void open(int n){
  switch(n){
   case 0:choose("Equalizer",eq(),"eq",p.getInt("eq",0));break;
   case 1:choose(t("Appearance","Tema"),themes,"theme",p.getInt("theme",0));break;
   case 2:choose(t("Video quality","Kualiti video"),quality(),"res",qualityId());break;
   case 3:choose(t("Subtitles","Sari kata"),subs(),"subs",p.getInt("subs",0));break;
   case 6:choose(t("Daily source update","Kemas kini sumber harian"),new String[]{t("On","Aktif"),t("Off","Mati")},"daily",Daily.on(a)?0:1);break;
   default:a.option(new int[]{0,0,0,0,7,8,0,0,2,1,4,3,6,5}[n]);
  }
 }
 void choose(String title,String[] options,String key,int current){
  new AlertDialog.Builder(a).setTitle(title).setSingleChoiceItems(options,current,(d,i)->{
   d.dismiss();
   if(key.equals("eq")&&i==6){custom();return;}
   if(key.equals("daily")){p.edit().putBoolean(key,i==0).apply();Daily.schedule(a);if(i==0)a.sync(false);}
   else p.edit().putInt(key,key.equals("res")?limits[i]:i).apply();
   if(key.equals("eq"))apply();
   if(key.equals("theme")){a.colors();a.setup();}else a.render();
  }).setNegativeButton(android.R.string.cancel,null).show();
 }
 void apply(){
  Audio s=Audio.live;
  if(s!=null&&!s.tone.apply(s,s.p.getAudioSessionId()))a.toast(t("Equalizer unavailable on this output","Equalizer tidak disokong pada output ini"));
 }
 void custom(){
  LinearLayout panel=a.line(true);panel.setPadding(a.dp(18),a.dp(6),a.dp(18),a.dp(6));
  SeekBar[] bars=new SeekBar[5];
  for(int i=0;i<5;i++){
   LinearLayout row=a.line(false);row.addView(a.txt(Tone.hz[i],13,-1,false),a.dp(70),-1);
   SeekBar bar=new SeekBar(a);bars[i]=bar;bar.setMax(20);bar.setKeyProgressIncrement(1);bar.setFocusable(true);row.addView(bar,a.weight(-1));
   TextView db=a.txt("",13,-1,true);row.addView(db,a.dp(56),-1);
   bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onProgressChanged(SeekBar s,int n,boolean u){db.setText((n-10)+" dB");}
    public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
   });
   int gain=p.getInt("band"+i,0);bar.setProgress(10+gain);db.setText(gain+" dB");panel.addView(row,-1,a.dp(44));
  }
  ScrollView scroll=new ScrollView(a);scroll.addView(panel);
  new AlertDialog.Builder(a).setTitle("Equalizer  ·  ±10 dB").setView(scroll).setPositiveButton("OK",(d,i)->{
   SharedPreferences.Editor e=p.edit().putInt("eq",6);for(int j=0;j<5;j++)e.putInt("band"+j,bars[j].getProgress()-10);e.apply();apply();a.render();
  }).setNegativeButton(android.R.string.cancel,null).show();
 }
}
