package my.sonar.raya;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
/**
 * Synced lyrics from LRCLIB. Its API is open to all apps, but it states no licence for the lyrics themselves, so a
 * release build must not use it until the owner has settled that. See Lyrics.allowed.
 */
final class LyricSource {
 static final int MAX=900000;
 static String base="https://lrclib.net";
 static long blocked=Long.MIN_VALUE;
 private static final Map<String,List<LyricLines>> cache=new LinkedHashMap<String,List<LyricLines>>(){
  protected boolean removeEldestEntry(Map.Entry<String,List<LyricLines>> e){return size()>12;}
 };
 /** Stations write "A / B" or "A, B"; the first name finds the song. */
 static String first(String artist){return artist.split("\\s*(?:/|,|;|&|\\(| [Ff](?:ea)?[Tt]\\.? | [Xx] )\\s*",2)[0].trim();}
 /** Without "(feat. X)" and the like, but a version such as "(Live)" stays. */
 static String plain(String title){return title.replaceAll("(?i)\\s*[\\(\\[（](?:feat|ft)\\b[^\\)\\]）]*[\\)\\]）]","").replaceAll("\\s*[（(][^）)]*[《》][^）)]*[）)]","").trim();}

 /** Not on the main thread. At most six timings of the one text most rows agree on. Empty when there are none; an exception when it is worth asking again. */
 static List<LyricLines> find(String artist,String title)throws Exception{
  String a=first(artist),t=plain(title),key=a+"|"+t;
  synchronized(cache){if(cache.containsKey(key))return cache.get(key);}
  if(System.nanoTime()<blocked)throw new IOException("asked to wait");
  HttpURLConnection h=(HttpURLConnection)new URL(base+"/api/search?track_name="+URLEncoder.encode(t,"UTF-8")+"&artist_name="+URLEncoder.encode(a,"UTF-8")).openConnection();
  List<LyricLines> out;
  try{
   h.setRequestProperty("User-Agent","MyStationX (https://github.com/mizi709/MyStationX)");h.setConnectTimeout(8000);h.setReadTimeout(15000);
   int code=h.getResponseCode();
   if(code==429||code==503){
    long wait=60;try{wait=Math.max(1,Math.min(3600,Long.parseLong(h.getHeaderField("Retry-After").trim())));}catch(RuntimeException ignored){}
    blocked=System.nanoTime()+(long)(wait*1.3*1e9);throw new IOException("HTTP "+code);
   }
   if(code!=200)throw new IOException("HTTP "+code);
   out=read(new String(Library.read(h.getInputStream(),MAX),StandardCharsets.UTF_8),a,t);
  }finally{h.disconnect();}
  synchronized(cache){cache.put(key,out);}
  return out;
 }
 static List<LyricLines> read(String json,String artist,String title)throws JSONException{
  List<LyricLines> out=new ArrayList<>();JSONArray rows=new JSONArray(json);
  for(int i=0;i<rows.length()&&i<40;i++){
   JSONObject x=rows.optJSONObject(i);if(x==null||x.optBoolean("instrumental")||x.isNull("syncedLyrics"))continue;
   LyricMatch.Summary s=new LyricMatch.Summary(x.optLong("id"),first(x.optString("artistName")),plain(x.optString("trackName")),x.optString("albumName"),Math.round(x.optDouble("duration",0)*1000),true,false,false);
   if(!LyricMatch.same(artist,title,s))continue;
   try{LyricLines l=LyricLines.parse(x.getString("syncedLyrics"));if(l.size()>=6)out.add(l);}catch(IllegalArgumentException unusable){}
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
   for(LyricLines o:out){
    boolean same=o.size()==l.size();for(int i=0;same&&i<l.size();i++)same=Math.abs(o.time(i)-l.time(i))<400;
    if(same)continue next;
   }
   out.add(l);if(out.size()==6)break;
  }
  return out;
 }
}
