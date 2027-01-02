package my.sonar.raya;
import android.content.*;
import java.util.*;
/**
 * What became of the lyrics of each song, for the song history: found or not, how they were placed, over which connection. So that
 * a drive with empty screens can be explained afterwards. On this device only, the last 60, gone with the history.
 */
final class LyricLog {
 static final int MOST=60;private static final String SINCE="since";
 private static String last="",song="";private static long wrote;
 private static SharedPreferences store(Context c){return c.getSharedPreferences("lyric-log",0);}
 static String key(String track){return LyricMatch.normalize(track.replace('•',' ').replace('\n',' '));}
 static void note(Context c,String artist,String title,String what){
  String k=key(artist+" "+title),now=k+"\n"+what;long at=android.os.SystemClock.elapsedRealtime();if(k.isEmpty()||now.equals(last)||k.equals(song)&&at-wrote<5000)return;last=now;song=k;wrote=at; // the phone and the car can differ: they do not write in turns
  SharedPreferences p=store(c);SharedPreferences.Editor e=p.edit();Map<String,?> all=p.getAll();
  if(!all.containsKey(SINCE))e.putString(SINCE,String.valueOf(System.currentTimeMillis()));
  if(!all.containsKey(k)&&all.size()>MOST){String old=null;long least=Long.MAX_VALUE;for(Map.Entry<String,?> x:all.entrySet()){if(x.getKey().equals(SINCE))continue;long t=time(String.valueOf(x.getValue()));if(t<least){least=t;old=x.getKey();}}if(old!=null)e.remove(old);}
  e.putString(k,System.currentTimeMillis()+" "+what).apply();
 }
 private static long time(String s){try{return Long.parseLong(s.split(" ",2)[0]);}catch(RuntimeException bad){return 0;}}
 /** For a row of the history; empty for songs from before there was a log, and where the station has no lyrics. */
 static String of(Context c,String station,String track,long when){
  SharedPreferences p=store(c);String s=p.getString(key(track),"");
  if(!s.isEmpty()&&Math.abs(time(s)-when)<1200000)return (Library.ms?"Lirik: ":"Lyrics: ")+s.substring(s.indexOf(' ')+1);
  return !p.contains(SINCE)||when<time(p.getString(SINCE,""))||!stations(station)?"":Library.ms?"Lirik: tidak dicari":"Lyrics: not looked for";
 }
 private static boolean stations(String name){return name.toLowerCase(Locale.ROOT).matches(".*(era|sinar|gegar|mix|hitz|lite|hot|fly|kool|suria).*");}
 static void erase(Context c){last=song="";store(c).edit().clear().apply();}
}
