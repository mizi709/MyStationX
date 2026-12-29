package my.sonar.raya;
import android.os.*;
/**
 * One line of the lyrics on Android Auto, where the artist's name stands. Only while the listener says that the car is parked: the app
 * cannot see that for itself. The word holds until the app is closed in the car; opened again, it asks again.
 */
final class LyricCar implements Lyrics.Screen {
 static final int OFF=0,ASKED=1,ON=2,ANSWER=15000,LOOK=2000,REST=1500,TELL=10000;
 final Audio a;private final Handler h=new Handler(Looper.getMainLooper());
 int state=OFF;String line="";                  // what stands in the artist's place; empty: the artist
 boolean car;                                    // Android Auto has asked for the stations since the service began
 private boolean told;private Lyrics follow;private long shown;
 private LyricLines lyrics;private int how=-1,at=-1;private String said="";private long free;
 private final Runnable look=this::look,put=this::put,unanswered=()->{if(state==ASKED)set(OFF);};
 LyricCar(Audio service){a=service;}
 private static String t(String en,String bm){return Library.ms?bm:en;}

 /** The button is there on the stations that have lyrics, and stays while it is on so that it can be turned off. */
 boolean offered(){return state==ON||car&&a.item!=null&&a.item.k==0&&LyricMode.on(a)&&LyricTitles.timing(a.stream)!=null;}
 String label(){return state==ON?t("Hide lyrics","Tutup lirik"):t("Car is parked: show lyrics","Kereta parkir: tunjuk lirik");}
 /** The radio plays: the first time in the car, say what the button is for. */
 void playing(){if(!told&&state==OFF&&offered()){told=true;ask();}}
 /** Android Auto opens the app: whatever was said before is over. */
 void opened(){car=true;told=false;if(state==ON)set(OFF);else a.changed();if(a.p.isPlaying())playing();}
 /** The app was closed there. */
 void closed(){car=false;h.removeCallbacks(unanswered);set(OFF);}
 private void ask(){set(ASKED);h.removeCallbacks(unanswered);h.postDelayed(unanswered,ANSWER);}
 /** Without the question on the screen a press only brings it up, so that one stray touch does not start the lyrics. */
 void press(){
  if(state==ON){set(OFF);return;}
  if(!offered())return;
  if(state==OFF){ask();return;}
  h.removeCallbacks(unanswered);set(ON);
 }
 private void set(int s){
  if(s==state)return;boolean was=state==ON;state=s;
  if(s==ON){
   if(a.lyricMode.page!=null)a.lyricMode.page.rest(); // one listener at a time, and the car was asked for
   follow=new Lyrics(a,this);follow.open();h.postDelayed(look,LOOK);
  }else if(was){
   h.removeCallbacks(look);Lyrics f=follow;follow=null;if(f!=null)f.close();lyrics=null;how=at=-1;said="";
   if(a.lyricMode.page!=null)a.lyricMode.page.start();
  }
  put();a.changed();
 }
 private void look(){
  if(state!=ON)return;
  if(Audio.live!=a||a.item==null||!LyricMode.on(a)){set(OFF);return;}
  put();h.postDelayed(look,LOOK);
 }
 void close(){state=OFF;h.removeCallbacksAndMessages(null);Lyrics f=follow;follow=null;if(f!=null)f.close();}

 public void lyrics(LyricLines l){lyrics=l;how=at=-1;put();}
 public void place(int h){if(how==h)return;how=h;if(h==LyricSheet.FREE)free=SystemClock.elapsedRealtime();put();}
 public void line(int i){if(at==i)return;at=i;put();}
 public void state(String s){if(said.equals(s))return;said=s;put();}
 private String now(){
  if(state==ASKED)return t("Parked? Press the lyrics button","Kereta parkir? Tekan butang lirik");
  if(state!=ON)return "";
  if(lyrics==null)return said;
  if(how==LyricSheet.FREE)return SystemClock.elapsedRealtime()-free<TELL?t("Lyrics found, but not their time yet","Lirik ada, tapi masanya belum diketahui"):"";
  String s=at<0||at>=lyrics.size()?"":lyrics.shown(at).replace('\n',' ').trim();
  return s.isEmpty()||how==LyricSheet.EXACT?s:"≈ "+s;
 }
 /** Lines that come faster than one can read them are left out, and the car is not sent the same line twice. */
 private void put(){
  h.removeCallbacks(put);if(now().equals(line))return;
  long wait=shown+REST-SystemClock.elapsedRealtime();if(state==ON&&wait>0){h.postDelayed(put,wait);return;}
  line=now();shown=SystemClock.elapsedRealtime();a.metadata();
 }
}
