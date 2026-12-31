package my.sonar.raya;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
/**
 * Synced lyrics from LRCLIB. Its API is open to all apps, but it states no licence for the lyrics themselves.
 */
final class LyricSource {
 static final int MAX=900000;
 static String base="https://lrclib.net";
 static volatile long blocked;                    // on SystemClock.elapsedRealtime
 private static final long NONE=600000;          // ask again for a song without lyrics after ten minutes
 private static final Object ONE=new Object();
 private static final class Kept {final List<LyricLines> rows;final long at;final String detail;Kept(List<LyricLines> r,long t,String d){rows=r;at=t;detail=d;}}
 private static final Map<String,Kept> cache=new LinkedHashMap<String,Kept>(){
  protected boolean removeEldestEntry(Map.Entry<String,Kept> e){return size()>12;}
 };
 /** Stations write "A / B" or "A, B"; the first name finds the song. */
 static String first(String artist){return artist.split(SPLIT,2)[0].trim();}
 /** Stations cut long names short, so one of two words or more may be the beginning of the other. False when both name someone beside the first artist and nobody is in both: another recording. Stations often leave guests out. */
 static boolean partners(String a,String b){
  List<String> x=guests(a),y=guests(b);if(x.isEmpty()||y.isEmpty())return true;
  for(String p:x)for(String q:y)if(p.equals(q)||p.contains(" ")&&q.startsWith(p)||q.contains(" ")&&p.startsWith(q))return true;return false;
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
  synchronized(ONE){
   Kept k=cache.get(key);if(k!=null&&(!k.rows.isEmpty()||SystemClock.elapsedRealtime()-k.at<NONE)){c.detail="Cache · "+k.detail;return k.rows;}
   if(SystemClock.elapsedRealtime()<blocked){c.detail="Rate limited";throw new IOException("asked to wait");}
   Stats stats=new Stats();
   List<LyricLines> out=query(a,t,artist,t,c,stats);
   // Punctuation/typography in broadcast metadata can cause a zero-result search.
   // Only retry the query, never relax exact artist/title or consensus validation.
   String na=LyricMatch.artistKey(a),nt=LyricMatch.titleKey(t);
   if(out.isEmpty()&&stats.eligible==0&&stats.validResponse&&(!na.equals(a.toLowerCase(Locale.ROOT).trim())||!nt.equals(t.toLowerCase(Locale.ROOT).trim()))&&!na.isEmpty()&&!nt.isEmpty()){
    c.check();stats=new Stats();out=query(na,nt,artist,t,c,stats);c.detail="Normalized · "+c.detail;
   }
   cache.put(key,new Kept(out,SystemClock.elapsedRealtime(),c.detail));return out;
  }
 }
 private static List<LyricLines> query(String a,String t,String artist,String title,LyricCall c,Stats stats)throws Exception{
  try{
   int code=c.get(base+"/api/search?track_name="+URLEncoder.encode(t,"UTF-8")+"&artist_name="+URLEncoder.encode(a,"UTF-8"),15000);HttpURLConnection h=c.h;
   c.detail="HTTP "+code;
   if(code==429||code==503)blocked=SystemClock.elapsedRealtime()+pause(h.getHeaderField("Retry-After"),h.getHeaderFieldDate("Retry-After",0),h.getHeaderFieldDate("Date",System.currentTimeMillis()));
   String type=h.getContentType();
   if(code!=200||type==null||!type.toLowerCase(Locale.ROOT).contains("json"))throw new IOException("HTTP "+code+" "+type);
   List<LyricLines> out=read(new String(Library.read(h.getInputStream(),MAX),StandardCharsets.UTF_8),artist,title,stats);
   c.detail="API "+stats.raw+" · matched "+stats.eligible+" · majority "+stats.majority+" · usable "+out.size()+(stats.reason.isEmpty()?"":" · "+stats.reason);
   return out;
  }finally{c.done();}
 }
 static final class Stats {int raw,eligible,majority;boolean validResponse;String reason="";}
 /** Milliseconds to stay away: never less than asked, and up to 30% more so that devices do not all come back at once. */
 static long pause(String after,long until,long now){
  long ms=60000;
  if(after!=null&&after.trim().matches("\\d{1,9}"))ms=Long.parseLong(after.trim())*1000;else if(until>now)ms=until-now;
  return (long)(Math.max(1000,ms)*(1+.3*Math.random()));
 }
 static List<LyricLines> read(String json,String artist,String title)throws JSONException{return read(json,artist,title,new Stats());}
 static List<LyricLines> read(String json,String artist,String title,Stats stats)throws JSONException{
  List<LyricLines> out=new ArrayList<>();Set<Long> ids=new HashSet<>();JSONArray rows=new JSONArray(json);
  int left=LETTERS;
  stats.raw=rows.length();
  if(rows.length()>ROWS){stats.reason="row limit";return out;}               // LRCLIB gives 20. Never a part of an answer
  for(int i=0;i<rows.length();i++){               // an answer that names a row twice contradicts itself, or may
   JSONObject x=rows.optJSONObject(i);long id=x==null?0:x.optLong("id");if(id>0&&!ids.add(id)){stats.reason="duplicate ID";return out;}
  }
  for(int i=0;i<rows.length();i++){
   JSONObject x=rows.optJSONObject(i);if(x==null||x.optBoolean("instrumental")||x.isNull("syncedLyrics"))continue;
   // Names this long are not of this song, and must not be worked on.
   if(x.optString("artistName").length()>NAME||x.optString("trackName").length()>NAME||x.optString("albumName").length()>NAME)continue;
   LyricMatch.Summary s=new LyricMatch.Summary(x.optLong("id"),first(x.optString("artistName")),plain(x.optString("trackName")),x.optString("albumName"),Math.round(x.optDouble("duration",0)*1000),true,false);
   if(!LyricMatch.same(first(artist),title,s)||!partners(artist,x.optString("artistName")))continue;
   try{LyricLines l=LyricLines.parse(x.getString("syncedLyrics"));if(l.size()>=6&&l.size()<=400&&l.time(l.size()-1)<=s.durationMs+10000){if((left-=letters(l))<0){stats.reason="text limit";return new ArrayList<>();}l.album=x.optString("albumName");out.add(l);}}catch(IllegalArgumentException unusable){}
  }
  stats.validResponse=true;stats.eligible=out.size();
  List<LyricLines> majority=most(out);stats.majority=majority.size();
  List<LyricLines> result=LyricWords.settle(majority);if(result.isEmpty())result=vote(out);result=timed(result);
  if(out.isEmpty())stats.reason="no eligible rows";
  else if(majority.isEmpty())stats.reason="majority rejected";
  else if(result.isEmpty())stats.reason="text disagreement";
  return result;
 }
 /**
  * Anyone can add rows, and some hold the words of another song. Rows of one song share nearly all their words (544 of
  * 576 pairs looked at share over 95%), so those that share less than 80% are rivals. More than half of the
  * votes (weight()) must be for the same words, each with each; else there is no telling. The order of the rows makes no difference.
  */
 static List<LyricLines> most(List<LyricLines> rows){
  int n=rows.size(),left=LETTERS;for(LyricLines l:rows)if((left-=letters(l))<0)return new ArrayList<>();
  // In an order of their own, so that the server's makes no difference. Copies come side by side.
  List<LyricLines> all=new ArrayList<>(rows);Collections.sort(all,LyricSource::compare);
  List<List<LyricLines>> texts=texts(all);n=texts.size();
  long[][] p=new long[n][];for(int i=0;i<n;i++)p[i]=LyricWords.of(texts.get(i).get(0)).threes();
  int[] w=new int[n];for(int i=0;i<n;i++)w[i]=weight(texts.get(i));
  List<Integer> best=new ArrayList<>();int heavy=0;
  for(int i=0;i<n;i++){List<Integer> g=new ArrayList<>();for(int k=0;k<n;k++)if(k==i||LyricWords.alike(p[i],p[k]))g.add(k);int h=0;for(int k:g)h+=w[k];if(h>heavy){heavy=h;best=g;}}
  int total=0;for(int x:w)total+=x;if(heavy*2<=total)return new ArrayList<>();
  for(int i:best)for(int k:best)if(i!=k&&!LyricWords.alike(p[i],p[k]))return new ArrayList<>();
  List<LyricLines> in=new ArrayList<>(),out=new ArrayList<>();for(int i:best)in.addAll(texts.get(i));Collections.sort(in,LyricSource::compare);
  for(LyricLines l:in)if(out.isEmpty()||compare(out.get(out.size()-1),l)!=0)out.add(l);
  // More than any song needs. None is left out to make room: it might be the one that disagrees.
  return out.size()>TIMINGS?new ArrayList<>():out;
 }
 /**
  * Rows with the same words, line by line, stand together. Anyone can send in a text twice, so such a group has one vote for
  * each release that its rows name, and one only when they name none: seventeen albums with the same words are not outvoted by a
  * single odd row, and eighteen copies of one row are not seventeen albums.
  */
 private static List<List<LyricLines>> texts(List<LyricLines> all){
  List<List<LyricLines>> texts=new ArrayList<>();
  next:for(LyricLines l:all){
   for(List<LyricLines> g:texts)if(Arrays.equals(LyricWords.of(g.get(0)).lines,LyricWords.of(l).lines)){g.add(l);continue next;}
   texts.add(new ArrayList<>(Collections.singletonList(l)));
  }
  return texts;
 }
 private static int weight(List<LyricLines> text){Set<String> of=new HashSet<>();for(LyricLines l:text)of.add(LyricMatch.normalize(l.album));if(of.size()>1)of.remove("");return of.size();}
 /**
  * Some rows spell a line in their own way or break it elsewhere, so that few lines are left which all rows have. Then every
  * line is put to the vote. Each text has as many votes as releases (weight()), whatever the number of its copies, their IDs or
  * times: a line is shown when its words, with none between, have more than half of the votes. When there are two texts, a line
  * must be the same to its end to count for both. When more than a quarter would be hidden there are no lyrics, as always.
  */
 static List<LyricLines> vote(List<LyricLines> rows){
  int n=rows.size(),left=LETTERS;for(LyricLines l:rows)if((left-=letters(l))<0)return new ArrayList<>();
  List<LyricLines> all=new ArrayList<>(rows),out=new ArrayList<>();Collections.sort(all,LyricSource::compare);
  int kinds=0;for(int i=0;i<n;i++)if(i==0||compare(all.get(i-1),all.get(i))!=0)kinds++;
  List<List<LyricLines>> texts=texts(all);
  if(kinds>TIMINGS)return out;
  List<LyricLines> best=null;int[] votes=null;int most=0,total=0;for(List<LyricLines> g:texts)total+=weight(g);
  for(List<LyricLines> g:texts){
   LyricWords t=LyricWords.of(g.get(0));int[] v=new int[t.lines.length];String[] words=t.words();
   for(List<LyricLines> o:texts)t.count(words,LyricWords.of(o.get(0)),texts.size()==2,weight(o),v);
   int shown=0;for(int x:v)if(x*2>total)shown++;
   if(shown>most||shown==most&&best!=null&&weight(g)>weight(best)){most=shown;best=g;votes=v;}
  }
  if(best==null)return out;
  // Other times, as of a live recording, stay rivals: only the singing chooses between them.
  List<List<LyricLines>> times=new ArrayList<>();
  for(LyricLines l:best){List<LyricLines> at=null;for(List<LyricLines> g:times)if(LyricWords.near(g.get(0),l)){at=g;break;}if(at==null)times.add(at=new ArrayList<>());if(at.isEmpty()||compare(at.get(at.size()-1),l)!=0)at.add(l);}
  for(List<LyricLines> g:times){List<LyricLines> r=LyricWords.settle(g,votes,total);if(r.isEmpty())return r;out.addAll(r);}
  return out;
 }
 /**
  * Until the singing has chosen, the first row is on screen by the time that the title gives. When rows have the lines at clearly
  * different times, that is one of the kind that more than half of the different timings are of; copies count as one, however their words are written.
  * A song that starts elsewhere, after a long intro, has other times too. Without
  * such a kind the title alone must not place any (LyricLines.rival).
  */
 static List<LyricLines> timed(List<LyricLines> rows){
  List<List<LyricLines>> kinds=new ArrayList<>();for(LyricLines l:rows)if(l.places.length==0)return new ArrayList<>(); // times and no words
  for(LyricLines l:rows){List<LyricLines> at=null;for(List<LyricLines> g:kinds)if(same(g.get(0).places,l.places)){at=g;break;}if(at==null)kinds.add(at=new ArrayList<>());at.add(l);}
  Map<List<LyricLines>,Integer> size=new IdentityHashMap<>();int all=0;for(List<LyricLines> g:kinds){int n=different(g);size.put(g,n);all+=n;}
  Collections.sort(kinds,(x,y)->size.get(y)-size.get(x));
  List<LyricLines> out=new ArrayList<>();for(List<LyricLines> g:kinds){List<LyricLines> one=new ArrayList<>(),copies=new ArrayList<>();next:for(LyricLines l:g){for(LyricLines x:one)if(Arrays.equals(x.places,l.places)){copies.add(l);continue next;}one.add(l);}central(one);out.addAll(one);out.addAll(copies);}
  if(kinds.size()>1&&size.get(kinds.get(0))*2<=all)for(LyricLines l:out)l.rival=true;
  return out;
 }
 private static final long START=5000;
 private static boolean same(long[] x,long[] y){long[] d=new long[x.length];for(int i=0;i<d.length;i++)d[i]=x[i]-y[i];Arrays.sort(d);return Math.abs(d[d.length/2])<=START&&LyricWords.near(x,y);}
 private static int different(List<LyricLines> rows){int n=0;next:for(int i=0;i<rows.size();i++){for(int k=0;k<i;k++)if(Arrays.equals(rows.get(i).places,rows.get(k).places))continue next;n++;}return n;}
 /** The one whose times are nearest the middle of all comes first, not a long intro that only one has. */
 private static void central(List<LyricLines> rows){
  int n=rows.size();if(n<3)return;int lines=rows.get(0).places.length,first=0;long least=Long.MAX_VALUE;long[] off=new long[n],t=new long[n];
  for(int k=0;k<lines;k++){for(int i=0;i<n;i++)t[i]=rows.get(i).places[k];long[] o=t.clone();Arrays.sort(o);for(int i=0;i<n;i++)off[i]+=Math.abs(t[i]-o[n/2]);}
  for(int i=0;i<n;i++)if(off[i]<least){least=off[i];first=i;}
  Collections.swap(rows,0,first);
 }
 /** Those rows, with every line hidden that they do not all have. */
 static List<LyricLines> agreed(List<LyricLines> rows){List<LyricLines> r=LyricWords.settle(most(rows));return r.isEmpty()?vote(rows):r;}
 /** Zero only for the same times with the same texts, cue by cue. */
 static int compare(LyricLines a,LyricLines b){
  if(a.size()!=b.size())return a.size()<b.size()?-1:1;
  for(int i=0;i<a.size();i++)if(a.time(i)!=b.time(i))return a.time(i)<b.time(i)?-1:1;
  for(int i=0,c;i<a.size();i++)if((c=a.text(i).compareTo(b.text(i)))!=0)return c;
  return 0;
 }
 private static int letters(LyricLines l){int n=0;for(int i=0;i<l.size();i++)n+=l.text(i).length();return n;}
 /** What bounds the work on a slow device, counted before any of it is done. Real answers had 20 rows and real songs at most 4,200 letters. */
 static final int ROWS=40,TIMINGS=20,LETTERS=100000,NAME=300;
}
