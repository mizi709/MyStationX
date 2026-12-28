package my.sonar.raya;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
/**
 * Synced lyrics from LRCLIB. Its API is open to all apps, but it states no licence for the lyrics themselves, so a
 * release build does not have this class at all.
 */
final class LyricSource {
 static final int MAX=900000;
 static String base="https://lrclib.net";
 static volatile long blocked;                    // on SystemClock.elapsedRealtime
 private static final long NONE=600000;          // ask again for a song without lyrics after ten minutes
 private static final Object ONE=new Object();
 private static final class Kept {final List<LyricLines> rows;final long at;Kept(List<LyricLines> r,long t){rows=r;at=t;}}
 private static final Map<String,Kept> cache=new LinkedHashMap<String,Kept>(){
  protected boolean removeEldestEntry(Map.Entry<String,Kept> e){return size()>12;}
 };
 /** Stations write "A / B" or "A, B"; the first name finds the song. */
 static String first(String artist){return artist.split(SPLIT,2)[0].trim();}
 /** False when both name someone beside the first artist and nobody is in both: another recording. Stations often leave guests out. */
 static boolean partners(String a,String b){
  List<String> x=guests(a),y=guests(b);if(x.isEmpty()||y.isEmpty())return true;
  for(String p:x)for(String q:y)if(p.startsWith(q)||q.startsWith(p))return true;return false;
 }
 private static List<String> guests(String artist){
  List<String> out=new ArrayList<>();String[] all=artist.split(SPLIT);
  for(int i=1;i<all.length;i++){String s=LyricMatch.normalize(all[i]);if(!s.isEmpty())out.add(s);}return out;
 }
 private static final String SPLIT="\\s*(?:/|,|;|&|\\(| [Ff](?:ea)?[Tt]\\.? | [Xx] )\\s*";
 /** Without "(feat. X)" and the like, but a version such as "(Live)" stays. */
 static String plain(String title){return title.replaceAll("(?i)\\s*[\\(\\[（](?:feat|ft)\\b[^\\)\\]）]*[\\)\\]）]","").replaceAll("\\s*[（(][^）)]*[《》][^）)]*[）)]","").trim();}

 /** Not on the main thread. A few timings of the text most rows agree on. Empty when there are none; an exception when it is worth asking again. */
 static List<LyricLines> find(String artist,String title,LyricCall c)throws Exception{
  String a=first(artist),t=plain(title),key=artist+"|"+title;
  synchronized(ONE){ // one request at a time, so nothing is asked twice
   Kept k=cache.get(key);if(k!=null&&(!k.rows.isEmpty()||SystemClock.elapsedRealtime()-k.at<NONE))return k.rows;
   if(SystemClock.elapsedRealtime()<blocked)throw new IOException("asked to wait");
   try{
    int code=c.get(base+"/api/search?track_name="+URLEncoder.encode(t,"UTF-8")+"&artist_name="+URLEncoder.encode(a,"UTF-8"),15000);HttpURLConnection h=c.h;
    if(code==429||code==503)blocked=SystemClock.elapsedRealtime()+pause(h.getHeaderField("Retry-After"),h.getHeaderFieldDate("Retry-After",0),h.getHeaderFieldDate("Date",System.currentTimeMillis()));
    String type=h.getContentType();
    if(code!=200||type==null||!type.toLowerCase(Locale.ROOT).contains("json"))throw new IOException("HTTP "+code+" "+type);
    List<LyricLines> out=read(new String(Library.read(h.getInputStream(),MAX),StandardCharsets.UTF_8),artist,t);
    cache.put(key,new Kept(out,SystemClock.elapsedRealtime()));return out;
   }finally{c.done();}
  }
 }
 /** Milliseconds to stay away: never less than asked, and up to 30% more so that devices do not all come back at once. */
 static long pause(String after,long until,long now){
  long ms=60000;
  if(after!=null&&after.trim().matches("\\d{1,9}"))ms=Long.parseLong(after.trim())*1000;else if(until>now)ms=until-now;
  return (long)(Math.max(1000,ms)*(1+.3*Math.random()));
 }
 static List<LyricLines> read(String json,String artist,String title)throws JSONException{
  List<LyricLines> out=new ArrayList<>();Set<Long> ids=new HashSet<>();JSONArray rows=new JSONArray(json);
  for(int i=0;i<rows.length()&&i<40;i++){
   JSONObject x=rows.optJSONObject(i);if(x==null||x.optBoolean("instrumental")||x.isNull("syncedLyrics"))continue;
   LyricMatch.Summary s=new LyricMatch.Summary(x.optLong("id"),first(x.optString("artistName")),plain(x.optString("trackName")),x.optString("albumName"),Math.round(x.optDouble("duration",0)*1000),true,false);
   if(!LyricMatch.same(first(artist),title,s)||!partners(artist,x.optString("artistName"))||!ids.add(s.id))continue;
   try{LyricLines l=LyricLines.parse(x.getString("syncedLyrics"));if(l.size()>=6&&l.size()<=400&&l.time(l.size()-1)<=s.durationMs+10000)out.add(l);}catch(IllegalArgumentException unusable){}
  }
  return agreed(out);
 }
 /** Letters in threes; the second time the same three come they count as another. */
 private static Set<String> pairs(LyricLines l){
  StringBuilder b=new StringBuilder();for(int i=0;i<l.size();i++)b.append(l.text(i).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+",""));
  Set<String> s=new HashSet<>();for(int i=0;i+3<=b.length();i++){String x=b.substring(i,i+3);for(int n=2;!s.add(x);n++)x=b.substring(i,i+3)+n;}return s;
 }
 /**
  * Anyone can add rows, and some hold the words of another song. Rows of one song share nearly all their words (544 of
  * 576 pairs looked at share over 95%), so those that share less than 80% are rivals. More than half of all rows must have
  * the same words, each with each; else there is no telling. The order of the rows makes no difference.
  */
 static List<LyricLines> agreed(List<LyricLines> all){
  int n=all.size();List<Set<String>> p=new ArrayList<>();for(LyricLines l:all)p.add(pairs(l));
  List<Integer> best=new ArrayList<>();
  for(int i=0;i<n;i++){List<Integer> g=new ArrayList<>();for(int k=0;k<n;k++)if(k==i||alike(p.get(i),p.get(k)))g.add(k);if(g.size()>best.size())best=g;}
  if(best.size()*2<=n)return new ArrayList<>();
  for(int i:best)for(int k:best)if(i!=k&&!alike(p.get(i),p.get(k)))return new ArrayList<>();
  List<LyricLines> out=new ArrayList<>();
  next:for(int i:best){
   LyricLines l=all.get(i);
   for(LyricLines o:out){
    boolean copy=o.size()==l.size();for(int k=0;copy&&k<l.size();k++)copy=Math.abs(o.time(k)-l.time(k))<400&&LyricTracker.plain(o.text(k)).equals(LyricTracker.plain(l.text(k)));
    if(copy)continue next;
   }
   out.add(l);                                    // none is left out for want of room: it might be the one that disagrees
  }
  return out;
 }
 private static boolean alike(Set<String> a,Set<String> b){
  Set<String> both=new HashSet<>(a);both.retainAll(b);return !both.isEmpty()&&both.size()*5>=Math.min(a.size(),b.size())*4;
 }
}
