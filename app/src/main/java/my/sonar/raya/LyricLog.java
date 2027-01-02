package my.sonar.raya;
import android.content.*;
import android.os.SystemClock;
import java.util.*;
import org.json.*;
/**
 * What became of the lyrics each time that a song was played, for the song history, so that a drive with empty screens can be
 * explained afterwards. Kept by the ID of the row in the history: the same song on another station, or later, is another one.
 * Facts are kept apart and as codes: what the look-up gave, how the lyrics were placed, how many lines were handed to a screen,
 * and the connection. On this device only, the last 60, gone with the history. Main thread.
 */
final class LyricLog {
 static final int MOST=60,GAP=5000;private static final String SINCE="since";
 /** What is known of one play. */
 static final class Play {
  final String id;
  /** asking, failed, none, untimed, differ, start, title, exact, sung, tapped */
  String state="asking";
  String why="";                                  // of the last look-up that failed
  int drops;                                      // how often the sound was started anew
  String link="";                                 // HLS with its pieces, or the plain stream
  String rows="";                                 // what LRCLIB had, when none of it could be used
  int failures;                                   // also of a song whose lyrics came in the end
  String net="";private BitSet car=new BitSet(),phone=new BitSet();private boolean hadCar;
  Play(String i){id=i;}
  /** Goes on with what was noted of it before: Ambient was closed and opened, or the engine was another one. */
  private Play(String i,JSONObject x){
   id=i;state=x.optString("s",state);why=x.optString("w");rows=x.optString("r");failures=x.optInt("f");net=x.optString("n");drops=x.optInt("d");link=x.optString("l");hadCar=x.optInt("c",-1)>=0;car=bits(x.optJSONArray("cl"));phone=bits(x.optJSONArray("pl"));
  }
  /** What came one after the other, the last three. */
  static String then(String old,String now){
   if(old.isEmpty()||old.equals(now))return now;if(old.endsWith(" → "+now))return old;
   String s=old+" → "+now;String[] p=s.split(" → ");return p.length<=3?s:p[p.length-3]+" → "+p[p.length-2]+" → "+p[p.length-1];
  }
  private static BitSet bits(JSONArray a){long[] l=new long[a==null?0:a.length()];for(int i=0;i<l.length;i++)l[i]=new java.math.BigInteger(a.optString(i,"0"),16).longValue();return BitSet.valueOf(l);}
  private static JSONArray bits(BitSet b){JSONArray a=new JSONArray();for(long l:b.toLongArray())a.put(Long.toHexString(l));return a;}
  /** This line was handed to Android Auto, or drawn in Ambient. Whether anybody saw it, the app cannot know. */
  void sent(boolean toCar,int line){if(line>=0)(toCar?car:phone).set(line);}
  void car(boolean on){hadCar|=on;}
  private String json(){
   try{return new JSONObject().put("s",state).put("w",why).put("r",rows).put("f",failures).put("n",net).put("d",drops).put("l",link).put("c",hadCar||!car.isEmpty()?car.cardinality():-1).put("p",phone.cardinality()).put("cl",bits(car)).put("pl",bits(phone)).toString();}catch(JSONException never){return "{}";}
  }
 }
 private static Play last;private static String written="";private static long at;
 private static SharedPreferences store(Context c){return c.getSharedPreferences("lyric-log",0);}
 /** The record of this play, whoever began it. */
 static Play play(Context c,String id){
  if(last!=null&&last.id.equals(id))return last;
  String s=store(c).getString(id,"");if(!s.isEmpty())try{return new Play(id,new JSONObject(s.substring(s.indexOf(' ')+1)));}catch(JSONException|RuntimeException bad){}
  return new Play(id);
 }
 /** At every look; written when it changed, no more than once in five seconds. */
 static void note(Context c,Play p){
  long now=SystemClock.elapsedRealtime();
  if(last!=p){flush(c);last=p;written="";}else if(now-at<GAP)return;
  write(c,now);
 }
 /** What was held back. */
 static void flush(Context c){if(last!=null)write(c,SystemClock.elapsedRealtime());}
 private static void write(Context c,long now){
  String s=last.json();if(s.equals(written))return;written=s;at=now;
  SharedPreferences p=store(c);SharedPreferences.Editor e=p.edit();Map<String,?> all=p.getAll();
  if(!all.containsKey(SINCE))e.putString(SINCE,String.valueOf(System.currentTimeMillis()));
  if(!all.containsKey(last.id)&&all.size()>MOST){
   String old=null;long least=Long.MAX_VALUE;
   for(Map.Entry<String,?> x:all.entrySet())if(!x.getKey().equals(SINCE)){long t=time(String.valueOf(x.getValue()));if(t<least){least=t;old=x.getKey();}}
   if(old!=null)e.remove(old);
  }
  e.putString(last.id,System.currentTimeMillis()+" "+s).apply();
 }
 private static long time(String s){try{return Long.parseLong(s.split(" ",2)[0]);}catch(RuntimeException bad){return 0;}}
 /** For a row of the history; empty for songs from before there was a log, and where the station has no lyrics. */
 static String of(Context c,String id,String station,long when){
  SharedPreferences p=store(c);String s=p.getString(id,"");
  if(!s.isEmpty())try{return tell(new JSONObject(s.substring(s.indexOf(' ')+1)));}catch(JSONException|RuntimeException bad){return "";}
  return !p.contains(SINCE)||when<time(p.getString(SINCE,""))||!stations(station)?"":t("Lyrics: nothing noted","Lirik: tiada rekod");
 }
 private static String t(String en,String bm){return Library.ms?bm:en;}
 private static String tell(JSONObject x){
  String s=x.optString("s"),w=x.optString("w");int f=x.optInt("f"),c=x.optInt("c",-1),p=x.optInt("p");
  StringBuilder b=new StringBuilder(t("Lyrics: ","Lirik: ")).append(
    s.equals("asking")?t("still looking","masih mencari"):s.equals("failed")?t("LRCLIB could not be asked","carian LRCLIB gagal")
   :s.equals("none")?t("nothing usable on LRCLIB","tiada padanan yang boleh diguna di LRCLIB")+(x.optString("r").isEmpty()?"":" ("+x.optString("r")+")"):s.equals("untimed")?t("found, without times","jumpa, tanpa masa")
   :s.equals("differ")?t("found, but the timings differ","jumpa, tapi masa bercanggah"):s.equals("start")?t("found, start of the song not known","jumpa, masa mula lagu belum diketahui")
   :s.equals("title")?t("found, start estimated","jumpa, masa mula anggaran"):s.equals("exact")?t("found, start exact","jumpa, masa mula tepat")
   :s.equals("sung")?t("found, placed by the singing","jumpa, ikut nyanyian"):s.equals("tapped")?t("found, placed by your tap","jumpa, ikut tap"):s);
  if(f>0)b.append(" · ").append(t("failed ","gagal ")).append(f).append("x").append(w.isEmpty()?"":" ("+w+")");
  b.append("\n").append(t("Lines sent: ","Baris dihantar: "));if(c>=0)b.append(t("car ","kereta ")).append(c).append(", ");b.append(t("Ambient ","Ambient ")).append(p);
  return b.append("\n").append(x.optString("n")).append(x.optString("l").isEmpty()?"":" · "+x.optString("l")).append(x.optInt("d")>0?t(" · started anew "," · sambung semula ")+x.optInt("d")+"x":"").toString();
 }
 private static boolean stations(String name){return name.toLowerCase(Locale.ROOT).matches(".*\\b(era|sinar|gegar|mix|hitz|lite|hot|fly|kool|suria)\\b.*");}
 static void erase(Context c){last=null;written="";store(c).edit().clear().apply();}
}
