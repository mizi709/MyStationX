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
 static String first(String artist){return artist.split("\\s*(?:/|,|;|&|\\(| [Ff](?:ea)?[Tt]\\.? | [Xx] )\\s*",2)[0].trim();}
 /** Without "(feat. X)" and the like, but a version such as "(Live)" stays. */
 static String plain(String title){return title.replaceAll("(?i)\\s*[\\(\\[（](?:feat|ft)\\b[^\\)\\]）]*[\\)\\]）]","").replaceAll("\\s*[（(][^）)]*[《》][^）)]*[）)]","").trim();}

 /** Not on the main thread. A few timings of the text most rows agree on. Empty when there are none; an exception when it is worth asking again. */
 static List<LyricLines> find(String artist,String title,LyricCall c)throws Exception{
  String a=first(artist),t=plain(title),key=a+"|"+t;
  synchronized(ONE){ // one request at a time, so nothing is asked twice
   Kept k=cache.get(key);if(k!=null&&(!k.rows.isEmpty()||SystemClock.elapsedRealtime()-k.at<NONE))return k.rows;
   if(SystemClock.elapsedRealtime()<blocked)throw new IOException("asked to wait");
   try{
    int code=c.get(base+"/api/search?track_name="+URLEncoder.encode(t,"UTF-8")+"&artist_name="+URLEncoder.encode(a,"UTF-8"),15000);HttpURLConnection h=c.h;
    if(code==429||code==503)blocked=SystemClock.elapsedRealtime()+pause(h.getHeaderField("Retry-After"),h.getHeaderFieldDate("Retry-After",0),h.getHeaderFieldDate("Date",System.currentTimeMillis()));
    String type=h.getContentType();
    if(code!=200||type==null||!type.toLowerCase(Locale.ROOT).contains("json"))throw new IOException("HTTP "+code+" "+type);
    List<LyricLines> out=read(new String(Library.read(h.getInputStream(),MAX),StandardCharsets.UTF_8),a,t);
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
   if(!LyricMatch.same(artist,title,s)||!ids.add(s.id))continue;
   try{LyricLines l=LyricLines.parse(x.getString("syncedLyrics"));if(l.size()>=6&&l.size()<=400&&l.time(l.size()-1)<=s.durationMs+10000)out.add(l);}catch(IllegalArgumentException unusable){}
  }
  return agreed(out);
 }
 private static Set<String> pairs(LyricLines l){
  StringBuilder b=new StringBuilder();for(int i=0;i<l.size();i++)b.append(l.text(i).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+",""));
  Set<String> s=new HashSet<>();for(int i=0;i+3<=b.length();i++)s.add(b.substring(i,i+3));return s;
 }
 /** Anyone can add rows, and some hold the words of another song. Rows with the same words back each other up; with a tie there is no telling. */
 static List<LyricLines> agreed(List<LyricLines> all){
  List<Set<String>> p=new ArrayList<>();for(LyricLines l:all)p.add(pairs(l));
  List<LyricLines> best=new ArrayList<>();int rival=0;boolean[] used=new boolean[all.size()];
  for(int i=0;i<all.size();i++){
   if(used[i])continue;
   List<LyricLines> group=new ArrayList<>();
   for(int k=i;k<all.size();k++){
    Set<String> both=new HashSet<>(p.get(i));both.retainAll(p.get(k));
    if(k==i||both.size()*4>=Math.min(p.get(i).size(),p.get(k).size())&&!both.isEmpty()){used[k]=true;group.add(all.get(k));}
   }
   if(group.size()>best.size()){rival=best.size();best=group;}else rival=Math.max(rival,group.size());
  }
  if(best.size()==rival)return new ArrayList<>();
  List<LyricLines> out=new ArrayList<>();
  next:for(LyricLines l:best){
   boolean other=false;
   for(LyricLines o:out){
    boolean times=o.size()==l.size(),words=times;
    for(int i=0;times&&i<l.size();i++){times=Math.abs(o.time(i)-l.time(i))<400;words&=LyricTracker.plain(o.text(i)).equals(LyricTracker.plain(l.text(i)));}
    if(times&&words)continue next;                // only a true copy goes
    other|=times;
   }
   // Six timings are enough, but other words at the same times always stay, so that LyricTracker sees them disagree.
   if(out.size()<6||other&&out.size()<12)out.add(l);
  }
  return out;
 }
}
