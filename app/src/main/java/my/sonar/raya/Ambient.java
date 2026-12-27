package my.sonar.raya;
import android.app.Dialog;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import java.util.*;
import static my.sonar.raya.Library.*;

final class Ambient extends Dialog {
 final Main a;
 final RadioWave spectrum;
 final ImageView art;
 final TextView station,track,time,next,toggle;
 final TextView test;
 final LyricPanel lyrics;Lyrics follow;
 final HandlerClock clock=new HandlerClock();
 Bitmap previous;
 long minute=-1;
 interface Room {void lyrics(boolean on);}
 final Room room;
 boolean running;
 final boolean automatic;
 Ambient(Main main,boolean auto){
  super(main,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  a=main;automatic=auto;
  android.content.res.Configuration cfg=a.getResources().getConfiguration();
  int w=cfg.screenWidthDp,h=cfg.screenHeightDp;
  boolean landscape=w>=h||a.tv;
  int margin=Math.min(w,h)<380?12:24;
  int size=landscape?Math.min(w/3,Math.max(96,h-175)):Math.min(w-2*margin,Math.max(48,h-350));
  size=Math.min(340,size);final int cover=a.dp(size);
  LinearLayout panel=a.line(true);panel.setGravity(Gravity.CENTER);
  panel.setPadding(a.dp(margin),a.dp(margin),a.dp(margin),a.dp(margin));
  panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a.mix(a.bg,a.accent,.24f),a.bg,0xff070912}));
  LinearLayout header=a.line(false);
  header.addView(a.txt("MyStationX",17,a.white,true),a.weight(-2));
  time=a.txt("",landscape?23:18,a.white,true);header.addView(time);
  panel.addView(header,-1,a.dp(36));
  LinearLayout content=a.line(!landscape);content.setGravity(Gravity.CENTER);
  art=new ImageView(a);art.setBackground(a.shape(a.card,22));art.setClipToOutline(true);
  art.setScaleType(ImageView.ScaleType.FIT_CENTER);
  content.addView(art,a.dp(size),a.dp(size));a.space(content,landscape?28:14);
  LinearLayout info=a.line(true);info.setGravity(Gravity.CENTER);
  station=a.txt("",landscape?(h<390?23:34):25,a.white,true);
  track=a.txt("",landscape?18:15,a.accent,true);
  track.setEllipsize(TextUtils.TruncateAt.MARQUEE);track.setSelected(true);track.setMarqueeRepeatLimit(-1);
  next=a.txt("",14,a.muted,false);
  for(TextView v:new TextView[]{station,track,next})v.setGravity(Gravity.CENTER);
  info.addView(station,-1,-2);a.space(info,6);info.addView(track,-1,-2);
  spectrum=new RadioWave(a,true,a.levels);
  info.addView(spectrum,a.dp(132),a.dp(h<390?38:64));
  info.addView(next,-1,-2);
  lyrics=new LyricPanel(a,android.util.TypedValue.applyDimension(2,landscape?(h<390?18:26):20,a.getResources().getDisplayMetrics()));lyrics.setVisibility(View.GONE);
  test=a.txt("",12,a.muted,false);test.setGravity(Gravity.CENTER);test.setVisibility(Lyrics.on(a)?View.VISIBLE:View.GONE);info.addView(test,-1,-2);
  info.addView(lyrics,new LinearLayout.LayoutParams(-1,0,1));
  content.addView(info,landscape?a.weight(-2):a.lp(-1,-2));
  room=on->{
   // Lyrics take the place of the spectrum and the prayer line; in portrait the cover makes room too.
   for(View v:new View[]{spectrum,next})v.setVisibility(on?View.GONE:View.VISIBLE);lyrics.setVisibility(on?View.VISIBLE:View.GONE);
   LinearLayout.LayoutParams box=(LinearLayout.LayoutParams)info.getLayoutParams();
   if(landscape)box.height=on?-1:-2;else{box.height=on?0:-2;box.weight=on?1:0;art.getLayoutParams().height=art.getLayoutParams().width=on?cover/2:cover;}
   content.requestLayout();
  };
  panel.addView(content,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout buttons=a.line(false);buttons.setGravity(Gravity.CENTER);
  toggle=a.chip("",true,()->{Audio s=Audio.live;if(s!=null&&s.item!=null)s.toggle();});
  buttons.addView(toggle,a.dp(90),a.dp(46));a.space(buttons,8);
  buttons.addView(a.chip(ms?"Henti":"Stop",false,()->{Audio s=Audio.live;dismiss();if(s!=null)s.end();}),a.dp(78),a.dp(46));a.space(buttons,8);
  buttons.addView(a.chip(ms?"Tutup":"Close",false,this::dismiss),a.dp(78),a.dp(46));
  if(automatic){
   TextView hint=a.txt(ms?"Sentuh atau tekan remote untuk kembali":"Tap or press a remote key to return",14,a.muted,false);
   hint.setGravity(Gravity.CENTER);panel.addView(hint,-1,a.dp(40));
  }else panel.addView(buttons,-1,a.dp(50));
  setContentView(panel);
  Window window=getWindow();
  window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  window.getDecorView().setSystemUiVisibility(5894);
  setOnDismissListener(d->{if(a.ambient==this){a.ambient=null;a.syncIdle(true);}});
 }
 @Override public boolean dispatchTouchEvent(MotionEvent e){
  if(!automatic)return super.dispatchTouchEvent(e);
  if(e.getActionMasked()==MotionEvent.ACTION_DOWN)dismiss();
  return true;
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  if(!automatic)return super.dispatchKeyEvent(e);
  // Consume the whole press so OK or Back cannot reach the underlying screen.
  if(e.getAction()==KeyEvent.ACTION_UP||e.getAction()==KeyEvent.ACTION_MULTIPLE)dismiss();
  return true;
 }
 @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
  if(automatic&&e.getActionMasked()==MotionEvent.ACTION_SCROLL){dismiss();return true;}
  return super.dispatchGenericMotionEvent(e);
 }
 static void open(Main a){open(a,false);}
 static void open(Main a,boolean auto){
  Audio s=Audio.live;
  if(s==null||s.item==null||s.item.k!=0){a.toast(ms?"Mainkan radio dahulu":"Play a radio station first");return;}
  if(a.ambient!=null&&a.ambient.isShowing())return;
  a.resetIdle();a.ambient=new Ambient(a,auto);a.ambient.show();
 }
 protected void onStart(){
  super.onStart();getWindow().setLayout(-1,-1);running=true;if(!automatic)toggle.requestFocus();clock.run();
  Audio s=Audio.live;
  if(running&&s!=null&&Lyrics.on(a)){follow=new Lyrics(s,new Lyrics.Screen(){
   public void lyrics(LyricLines l){if((l!=null)!=(lyrics.lines!=null))room.lyrics(l!=null);lyrics.lines(l);}
   public void line(int i){lyrics.line(i);}
   public void state(String s){if(!s.contentEquals(test.getText()))test.setText(s);}
  });follow.open();}
 }
 protected void onStop(){running=false;if(follow!=null)follow.close();follow=null;a.meterClock.removeCallbacks(clock);art.setImageDrawable(null);previous=null;super.onStop();}
 void update(){
  Audio s=Audio.live;
  if(!running)return;
  if(s==null||s.item==null||s.item.k!=0||(automatic&&!s.requested())){dismiss();return;}
  station.setText(s.item.t);String text=s.status();
  if(!text.contentEquals(track.getText()))track.setText(text);
  toggle.setText(a.pauseText(s));
  Bitmap b=s.song.cover!=null?s.song.cover:s.artwork;
  if(previous!=b){art.setImageBitmap(b);previous=b;}
 }
 final class HandlerClock implements Runnable{
  public void run(){
   if(!running)return;
   update();if(!running)return;
   Calendar local=Calendar.getInstance();
   time.setText(PrayerMath.clock(local.get(11),local.get(12)));
   long now=System.currentTimeMillis();minute=now/60000;
   String z=a.prefs.getString("zone",""),raw=a.prefs.getString("month"+z,"");
   if(z.isEmpty()||raw.isEmpty())next.setText(z.isEmpty()?(ms?"Pilih zon di Solat":"Choose a zone in Prayer"):z+"  ·  —");
   if(!z.isEmpty())io.execute(()->{
    try{
     PrayerPlan.Event ev=PrayerPlan.next(raw,z,now,1);
     if(ev==null){a.meterClock.post(()->{if(running&&minute==now/60000)next.setText(z+"  ·  —");});return;}
     Calendar c=Times.now();c.setTimeInMillis(ev.at);
     String txt=ev.label(ms,1)+"  ·  "+PrayerMath.clock(c.get(11),c.get(12))+" MYT  ·  "+z;
     a.meterClock.post(()->{if(running&&minute==now/60000)next.setText(txt);});
    }catch(Exception ignored){}
   });
   a.meterClock.postDelayed(this,60000-now%60000+50);
  }
 }
}
