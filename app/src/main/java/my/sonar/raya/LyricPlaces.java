package my.sonar.raya;
import android.content.*;
import java.util.*;
/**
 * Where a station starts a song, when that is not where its title says. Stations leave out an intro or play a shorter version, and
 * do so every time. What the listener pointed at, or the singing said at length, is right from the first line the next time.
 * Kept on this device only: per station and song, under a name that cannot be read back, how far off the title was and which
 * of the timings that was for. Gone when lyrics are turned off.
 */
final class LyricPlaces {
 static final int MOST=300,NEAR=2500,FAR=300000;
 private static SharedPreferences store(Context c){return c.getSharedPreferences("lyric-places",0);}
 static String key(String station,String artist,String title){
  try{StringBuilder b=new StringBuilder();byte[] x=java.security.MessageDigest.getInstance("SHA-256").digest((station+"\n"+LyricMemory.key(artist,title)).getBytes("UTF-8"));for(int i=0;i<16;i++)b.append(String.format(Locale.ROOT,"%02x",x[i]));return b.toString();}
  catch(java.security.NoSuchAlgorithmException|java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
 }
 static final class Place {final long off,first;final boolean tapped;Place(long o,long f,boolean t){off=o;first=f;tapped=t;}}
 static Place find(Context c,String key){
  try{String[] x=store(c).getString(key,"").split(" ");if(x.length!=4)return null;long off=Long.parseLong(x[0]);return Math.abs(off)>FAR?null:new Place(off,Long.parseLong(x[1]),x[2].equals("1"));}
  catch(RuntimeException bad){return null;}
 }
 /** What the listener said is not overruled by the singing. Where the title is right there is nothing to keep. */
 static void keep(Context c,String key,long off,LyricLines l,boolean tapped){
  Place old=find(c,key);if(old!=null&&old.tapped&&!tapped||Math.abs(off)>FAR)return;
  SharedPreferences p=store(c);SharedPreferences.Editor e=p.edit();
  if(Math.abs(off)<=NEAR){if(old!=null)e.remove(key).apply();return;}
  if(old!=null&&old.tapped==tapped&&Math.abs(old.off-off)<=300&&old.first==l.time(0))return;
  Map<String,?> all=p.getAll();
  if(!all.containsKey(key)&&all.size()>=MOST){String oldest=null;long age=Long.MAX_VALUE;for(Map.Entry<String,?> x:all.entrySet()){long t=0;try{t=Long.parseLong(String.valueOf(x.getValue()).split(" ")[3]);}catch(RuntimeException bad){}if(t<age){age=t;oldest=x.getKey();}}if(oldest!=null)e.remove(oldest);}
  e.putString(key,off+" "+l.time(0)+" "+(tapped?1:0)+" "+System.currentTimeMillis()).apply();
 }
 /** The row that it was for, or null when LRCLIB has that one no more. */
 static LyricLines row(Place p,List<LyricLines> rows){for(LyricLines l:rows)if(l.size()>0&&Math.abs(l.time(0)-p.first)<=300)return l;return null;}
 static LyricTracker.Range around(LyricTracker.Range r,long off){return new LyricTracker.Range(Math.min(r.lo,r.a+off-25000),Math.max(r.hi,r.b+off+25000),r.a+off,r.b+off,r.spread);}
 static void erase(Context c){store(c).edit().clear().apply();}
}
