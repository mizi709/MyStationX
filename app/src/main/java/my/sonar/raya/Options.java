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
  LinearLayout top=a.line(false);
  top.addView(a.chip(t("Smart audio","Audio pintar"),false,this::smart),a.weight(a.dp(46)));a.space(top,6);
  top.addView(a.chip(t("Sleep timer","Pemasa tidur"),false,this::timer),a.weight(a.dp(46)));
  a.body.addView(top,-1,-2);a.space(a.body,8);
  if(!a.tv){a.body.addView(a.chip(t("Prayer notifications","Notifikasi solat"),p.getInt("alerts",0)!=0,this::alerts),-1,a.dp(45));a.space(a.body,8);a.body.addView(a.chip(t("Prayer widget","Widget waktu solat")+"  •  "+widgetLabel(shown=WidgetSetup.state(a)),shown==WidgetSetup.State.ACTIVE,this::widget),-1,a.dp(45));a.space(a.body,8);}
  int delay=p.getInt("ambientMinutes",5);
  a.body.addView(a.chip(t("Auto Ambient","Ambien automatik")+"  •  "+(delay==0?t("Off","Mati"):delay+" min"),delay>0,this::ambientTimer),-1,a.dp(45));
  a.space(a.body,8);
  pauseButton();
  if(Lyrics.dev(a)){boolean on=Lyrics.on(a);a.body.addView(a.chip(t("Test: lyrics in Ambient","Ujian: lirik dalam Ambien")+"  •  "+(on?t("On","Aktif"):t("Off","Mati")),on,this::lyrics),-1,a.dp(45));a.space(a.body,8);}
  a.body.addView(a.chip(t("App updates","Kemas kini aplikasi")+"  •  v"+a.version,false,()->Updates.menu(a)),-1,a.dp(45));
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
 void ambientTimer(){
  int[] choices={0,1,3,5,10,15,30,60};
  int current=p.getInt("ambientMinutes",5),selected=0;
  String[] labels=new String[choices.length];
  for(int i=0;i<choices.length;i++){
   labels[i]=i==0?t("Off","Mati"):choices[i]+" min";
   if(choices[i]==current)selected=i;
  }
  new AlertDialog.Builder(a).setTitle(t("Auto Ambient • keeps screen awake during radio playback","Ambien automatik • skrin kekal hidup semasa radio dimainkan"))
   .setSingleChoiceItems(labels,selected,(dialog,i)->{
    p.edit().putInt("ambientMinutes",choices[i]).apply();dialog.dismiss();
    a.syncIdle(true);a.render();
   }).setNegativeButton(t("Cancel","Batal"),null).show();
 }
 void pauseButton(){
  int minutes=p.getInt("pauseMinutes",0);
  String title=t("Smart Prayer Pause","Jeda solat pintar");
  a.body.addView(a.chip(title+"  •  "+(minutes==0?t("Off","Mati"):minutes+" min"),minutes>0,()->{
   int[] choices={0,5,10,15,20,30,45,60};
   String[] names=new String[choices.length];int selected=0;
   for(int i=0;i<choices.length;i++){
    names[i]=i==0?t("Off","Mati"):choices[i]+" min";
    if(choices[i]==minutes)selected=i;
   }
   String zone=p.getString("zone","");
   new AlertDialog.Builder(a).setTitle(title+" · "+(zone.isEmpty()?t("Set zone in Prayer","Pilih zon di Solat"):zone))
    .setSingleChoiceItems(names,selected,(dialog,index)->{
     dialog.dismiss();
     p.edit().putInt("pauseMinutes",choices[index]).apply();Reminders.update(a);
     if(index!=0)a.toast(zone.isEmpty()?t("Choose a zone in Prayer","Pilih zon dalam Solat"):t("Radio pauses at five prayers, then returns live","Jeda radio pada lima waktu, kemudian sambung siaran langsung"));
     a.render();
    }).setNegativeButton(t("Cancel","Batal"),null).show();
  }),-1,a.dp(46));a.space(a.body,8);
 }
 void timer(){
  Audio svc=Audio.live;
  if(svc==null||svc.item==null){a.toast(t("Play a radio station first","Mainkan radio dahulu"));return;}
  int[] mins={0,15,30,45,60,90,120};
  new AlertDialog.Builder(a).setTitle(t("Sleep timer","Pemasa tidur")+"  ·  "+svc.tools.timer())
   .setItems(new String[]{t("Cancel timer","Batalkan pemasa"),"15 min","30 min","45 min","60 min","90 min","120 min"},(d,n)->{
     if(svc==Audio.live&&svc.item!=null){svc.tools.sleep(mins[n]);a.toast(t("Timer","Pemasa")+" · "+svc.tools.timer());}
   }).show();
 }
 void refreshArt(){
  Audio svc=Audio.live;
  if(svc!=null&&svc.item!=null){
   svc.song.clear();svc.song.lookup=0;
   svc.onMediaMetadataChanged(svc.p.getMediaMetadata());
  }
  a.refreshTools();
 }
 void lyrics(){
  if(Lyrics.on(a)){p.edit().putBoolean("lyrics",false).apply();a.render();return;}
  new AlertDialog.Builder(a).setTitle(t("Lyrics in Ambient • test","Lirik dalam Ambien • ujian"))
   .setMessage(t("For testing only. While Ambient is open, the artist and title go to lrclib.net, a free public lyrics collection that states no licence for the lyrics. Lyrics appear only once their timing is clear, often a minute into the song, and many songs have none.",
    "Untuk ujian sahaja. Semasa Ambien dibuka, artis dan tajuk dihantar ke lrclib.net, koleksi lirik awam percuma yang tidak menyatakan lesen bagi lirik. Lirik hanya muncul apabila masanya jelas, selalunya seminit selepas lagu bermula, dan banyak lagu tiada lirik."))
   .setPositiveButton(t("Turn on","Aktifkan"),(d,n)->{p.edit().putBoolean("lyrics",true).apply();if(a.tab==3)a.render();}).setNegativeButton(t("Cancel","Batal"),null).show();
 }
 void artMenu(){
  boolean online=p.getBoolean("showArt",true)&&p.getBoolean("onlineArt",true);
  String info=t("Online by default. Matches send the artist and song title to Apple. No microphone or audio recording. A coloured track card appears if an album cover is missing.",
    "Online aktif secara lalai. Carian menghantar artis dan tajuk lagu ke Apple. Tiada akses mikrofon atau rakaman audio. Kad lagu berwarna dipaparkan jika kulit album tiada.");
  new AlertDialog.Builder(a).setTitle(t("Album art","Kulit album")).setMessage(info)
    .setPositiveButton(online?t("Search again","Cari semula"):t("Enable online","Aktifkan online"),(d,n)->{
      p.edit().putBoolean("showArt",true).putBoolean("onlineArt",true).apply();refreshArt();
    }).setNeutralButton(t("Offline only","Luar talian"),(d,n)->{
      p.edit().putBoolean("showArt",true).putBoolean("onlineArt",false).apply();refreshArt();
    }).setNegativeButton(t("Cancel","Batal"),null).show();
 }
 void smart(){
  String[] keys={"normalize","reconnect","recommend","showArt","onlineArt","homeAudio"};
  String[] items={t("Balance station volume","Seimbangkan volume stesen"),t("Smart reconnect","Sambung semula pintar"),
   t("For you • on this device","Untuk anda • pada peranti ini"),t("Dynamic cover art","Kulit album dinamik"),
   t("Look up covers • sends artist and title to Apple","Cari kulit album • hantar artis dan tajuk ke Apple"),
   t("Keep HDMI radio on TV standby","Teruskan radio HDMI ketika TV standby")};
  int count=a.tv?6:5;boolean[] on=new boolean[count];
  for(int i=0;i<count;i++)on[i]=p.getBoolean(keys[i],true);
  AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(t("Smart audio","Audio pintar"))
   .setMultiChoiceItems(Arrays.copyOf(items,count),on,(d,i,v)->on[i]=v)
   .setPositiveButton(t("Save","Simpan"),(d,n)->{
    SharedPreferences.Editor edit=p.edit();
    for(int i=0;i<count;i++)edit.putBoolean(keys[i],on[i]);
    if(!on[3])edit.putBoolean("onlineArt",false);
    edit.apply();
    Audio svc=Audio.live;
    if(svc!=null){
     svc.tools.apply();svc.notifyChildrenChanged("quick");
    }
    refreshArt();if(a.tab==0)a.render();a.toast(t("Saved","Disimpan"));
   }).setNegativeButton(t("Cancel","Batal"),null);
  if(!a.tv)b.setNeutralButton(t("Car EQ","EQ kereta"),(d,n)->choose(t("Android Auto • station controls","Android Auto • kawalan stesen"),
    new String[]{t("Use main EQ","Ikut EQ utama"),eq()[1],eq()[2],eq()[3],eq()[4],eq()[5]},"carPreset",p.getInt("carPreset",0)));
  b.show();
 }
 /** What the widget chip says now, and the only widget dialog that may be open. */
 WidgetSetup.State shown;
 AlertDialog dialog,adding;
 String widgetLabel(WidgetSetup.State s){
  switch(s){
   case ACTIVE:return t("Active","Aktif");
   case OFF:return t("Off","Mati");
   case ADDING:return t("Adding…","Menambah…");
   default:return t("Not placed","Belum diletak");
  }
 }
 boolean widgetScreen(){return a.active&&a.tab==3&&!a.tv&&!a.isFinishing();}
 AlertDialog only(AlertDialog.Builder b){
  closeWidget();return widgetScreen()?dialog=b.show():null;
 }
 void closeWidget(){AlertDialog d=dialog;dialog=adding=null;if(d!=null&&d.isShowing())d.dismiss();}
 void leaveWidget(){closeWidget();WidgetSetup.leave();}
 void widget(){
  WidgetSetup.State s=WidgetSetup.state(a);
  if(s==WidgetSetup.State.ADDING){adding();return;}
  java.util.LinkedHashMap<String,Runnable> menu=new java.util.LinkedHashMap<>();
  if(s==WidgetSetup.State.OFF){
   menu.put(t("Turn on and add to home screen","Hidupkan dan tambah ke skrin utama"),this::addWidget);
   menu.put(t("Turn on and add manually","Hidupkan dan letak sendiri"),()->{WidgetSetup.enable(a);manual("");});
  }else{
   boolean on=s==WidgetSetup.State.ACTIVE;
   menu.put(on?t("Add another","Tambah satu lagi"):t("Add to home screen","Tambah ke skrin utama"),this::addWidget);
   menu.put(t("Add manually","Letak sendiri"),()->manual(""));
   menu.put(t("Refresh status","Semak semula status"),()->{PrayerWidget.update(a);widgetChanged();a.toast(widgetLabel(WidgetSetup.state(a)));});
   menu.put(on?t("Remove and turn off","Buang dan matikan"):t("Turn off","Matikan"),()->{if(on)removeWidget();else WidgetSetup.disable(a);});
  }
  if(s==WidgetSetup.State.OFF)menu.put(t("Placement help","Bantuan meletak"),()->manual(t("The widget is off. Turn it on first.","Widget dimatikan. Hidupkan dahulu.")));
  if(!Reminders.precise(a))menu.put(t("Exact timing","Tepat masa"),this::exact);
  menu.put(t("Widget diagnostics","Diagnostik widget"),this::widgetReport);
  String[] names=menu.keySet().toArray(new String[0]);
  only(new AlertDialog.Builder(a).setTitle(t("Prayer widget","Widget waktu solat")+"  •  "+widgetLabel(s))
   .setItems(names,(d,i)->menu.get(names[i]).run()).setNegativeButton(t("Close","Tutup"),null));
 }
 void addWidget(){if(WidgetSetup.start(a)&&!WidgetSetup.running())widgetResult();else if(WidgetSetup.running())adding();}
 void adding(){
  AlertDialog d=only(new AlertDialog.Builder(a).setTitle(t("Adding widget…","Menambah widget…"))
   .setMessage(t("Confirm on the screen your phone shows. If nothing appears, choose Add manually.","Sahkan pada skrin yang telefon paparkan. Jika tiada apa muncul, pilih Letak sendiri."))
   .setPositiveButton(t("Add manually","Letak sendiri"),(x,n)->{adding=null;WidgetSetup.cancel();manual("");})
   .setNegativeButton(t("Cancel","Batal"),(x,n)->{adding=null;WidgetSetup.cancel();}));
  // Back means cancel. closeWidget() dismisses instead, so a tab change or a new screen does not come here.
  if(d!=null){d.setCanceledOnTouchOutside(false);d.setOnCancelListener(x->{adding=null;WidgetSetup.cancel();});adding=d;}
 }
 /** The widget, or a request for one, changed. Only an open "adding" dialog turns into its result; nothing else pops up. */
 void widgetChanged(){
  if(!widgetScreen())return;
  if(adding!=null&&!WidgetSetup.running()){boolean open=adding.isShowing();closeWidget();if(open)widgetResult();}
  if(shown!=WidgetSetup.state(a)){int y=a.scroll.getScrollY();a.render();a.scroll.post(()->a.scroll.scrollTo(0,y));}
 }
 void widgetResult(){
  switch(WidgetSetup.result){
   case PLACED:a.toast(t("Widget added","Widget ditambah"));return;
   case KEPT:a.toast(t("Android kept your existing widget","Android mengekalkan widget sedia ada"));return;
   case UNCONFIRMED:
    only(new AlertDialog.Builder(a).setTitle(t("Not confirmed","Belum disahkan"))
     .setMessage(t("Android has not reported a new widget. If you placed it, it will show as Active in a moment.","Android belum melaporkan widget baharu. Jika anda sudah meletakkannya, status akan jadi Aktif sebentar lagi."))
     .setPositiveButton(t("Add manually","Letak sendiri"),(d,n)->manual("")).setNeutralButton(t("Try again","Cuba lagi"),(d,n)->addWidget()).setNegativeButton(t("Close","Tutup"),null));return;
   case UNSUPPORTED:manual(t("This home screen cannot add widgets from an app.","Skrin utama ini tidak membenarkan app menambah widget."));return;
   case REJECTED:case ERROR:manual(t("The home screen refused the request.","Skrin utama menolak permintaan ini."));return;
   case NOT_REGISTERED:manual(t("Android has not listed the widget yet. Try again shortly, or restart the phone.","Android belum menyenaraikan widget. Cuba sebentar lagi, atau restart telefon."));return;
   default:
  }
 }
 void removeWidget(){
  only(new AlertDialog.Builder(a).setTitle(t("Remove widget?","Buang widget?"))
   .setMessage(t("Every MyStationX prayer widget is removed and hidden from the widget list until you turn it on again. If an empty space stays, hold it and remove it. Prayer notifications are not affected.",
    "Semua widget waktu solat MyStationX dibuang dan disembunyikan daripada senarai widget sehingga dihidupkan semula. Jika petak kosong tertinggal, tekan lama dan buang. Notifikasi solat tidak terjejas."))
   .setPositiveButton(t("Remove","Buang"),(d,n)->WidgetSetup.disable(a)).setNegativeButton(t("Cancel","Batal"),null));
 }
 void manual(String why){
  only(new AlertDialog.Builder(a).setTitle(t("Add manually","Letak sendiri")).setMessage((why.isEmpty()?"":why+"\n\n")
   +t("1. Touch and hold an empty area on your home screen.\n2. Select Widgets.\n3. Find MyStationX or Waktu Solat. Some phones list it under Android widgets.\n4. Touch and hold the prayer widget.\n5. Drag it to an empty area.\n6. Resize it if needed.\n\nIf it is not there:\n• Unlock the home screen layout.\n• Use a page with enough free space.\n• Close the widget list and open it again.\n• Blank or frozen tile: touch and hold it, remove it, then add the widget again.\n• As a last resort, restart the phone.",
    "1. Tekan lama ruang kosong pada skrin utama.\n2. Pilih Widget.\n3. Cari MyStationX atau Waktu Solat. Sesetengah telefon meletakkannya di bawah Widget Android.\n4. Tekan lama widget waktu solat.\n5. Seret ke ruang kosong.\n6. Laraskan saiz jika perlu.\n\nJika tiada dalam senarai:\n• Buka kunci susun atur skrin utama.\n• Guna halaman yang cukup ruang.\n• Tutup senarai widget dan buka semula.\n• Petak kosong atau beku: tekan lama, buang, kemudian tambah widget semula.\n• Pilihan terakhir, restart telefon."))
   .setPositiveButton("OK",null).setNeutralButton(t("Diagnostics","Diagnostik"),(d,n)->widgetReport()));
 }
 void widgetReport(){
  String s=WidgetSetup.report(a);
  only(new AlertDialog.Builder(a).setTitle(t("Widget diagnostics","Diagnostik widget")).setMessage(s).setPositiveButton("OK",null).setNeutralButton(t("Copy","Salin"),(d,n)->{
   try{((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("MyStationX",s));a.toast(t("Copied","Disalin"));}catch(RuntimeException ignored){}
  }));
 }
 void exact(){
  try{a.startActivity(new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM",android.net.Uri.parse("package:"+a.getPackageName())));}
  catch(Exception ignored){a.toast(t("Unavailable","Tidak tersedia"));}
 }
 void alerts(){
  int flags=p.getInt("alerts",0);
  boolean[] checks={(flags&1)!=0,(flags&2)!=0,(flags&4)!=0};
  AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(t("Daily alerts","Notifikasi harian")+" • "+p.getString("zone",t("Choose zone","Pilih zon")))
   .setMultiChoiceItems(new String[]{t("Five prayers","Lima waktu solat"),"Imsak",t("Iftar • Maghrib","Buka puasa • Maghrib")},checks,(d,i,v)->checks[i]=v)
   .setPositiveButton(t("Save","Simpan"),(d,n)->{
    int f=(checks[0]?1:0)|(checks[1]?2:0)|(checks[2]?4:0);
    Reminders.choose(a,p.getString("zone",""),f);
    if(f!=0&&p.getString("zone","").isEmpty()){a.switchTab(2);a.toast(t("Set a JAKIM zone","Tetapkan zon JAKIM"));}
    else a.render();
    if(f!=0&&!Reminders.permitted(a)&&android.os.Build.VERSION.SDK_INT>=33)a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},83);
    else if(f!=0&&!Reminders.precise(a))a.toast(t("Alerts may be late. Allow Alarms & reminders.","Notifikasi mungkin lewat. Benarkan Alarm & peringatan."));
    Reminders.update(a);
   }).setNegativeButton(t("Cancel","Batal"),null);
  if(!Reminders.precise(a))b.setNeutralButton(t("Exact timing","Tepat masa"),(d,i)->exact());
  b.show();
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
   if(key.equals("eq")||key.equals("carPreset"))apply();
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
