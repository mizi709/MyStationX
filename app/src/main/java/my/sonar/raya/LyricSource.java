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
 /** Twenty rows with the time of every word, which is not used here, came to 939 kB for "Good Life" (G-Eazy, Kehlani). Above this an answer is not read at all. */
 static final int MAX=4000000;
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
 /**
  * Who of the row is the station's artist: the first name of one must be among the names of the other, in whatever order they
  * stand. Null when both also name someone else and nobody of those is in both: another recording. Stations often leave guests
  * out, and cut long names short, so a guest of two words or more may be the beginning of the other.
  */
 static String partner(String station,String row,int how){
  List<String> x=names(station),y=names(row);if(x.isEmpty()||y.isEmpty())return null;
  int i=-1,k=-1;
  for(int n=0;n<y.size()&&k<0;n++)if(one(x.get(0),y.get(n),how)){i=0;k=n;}
  for(int n=1;n<x.size()&&k<0;n++)if(one(x.get(n),y.get(0),how)){i=n;k=0;}
  if(k<0)return null;
  if(x.size()>1&&y.size()>1){boolean both=false;for(int p=0;p<x.size();p++)for(int q=0;q<y.size();q++)if(p!=i&&q!=k){String a=LyricMatch.bareArtist(x.get(p)),b=LyricMatch.bareArtist(y.get(q));both|=a.equals(b)||a.contains(" ")&&b.startsWith(a)||b.contains(" ")&&a.startsWith(b);}if(!both)return null;}
  return y.get(k);
 }
 private static boolean one(String a,String b,int how){if(how==LyricMatch.EXACT)return LyricMatch.artistKey(a).equals(LyricMatch.artistKey(b));String x=LyricMatch.tight(LyricMatch.bareArtist(a)),y=LyricMatch.tight(LyricMatch.bareArtist(b));return x.equals(y)||how==LyricMatch.TYPO&&LyricMatch.typo(x,y);}
 private static List<String> names(String artist){
  List<String> out=new ArrayList<>();for(String s:artist.replaceAll("(?i) - topic$","").split(SPLIT))if(!LyricMatch.normalize(s).isEmpty())out.add(s.trim());return out;
 }
 private static final String SPLIT="\\s*(?:/|,|;|&|\\[\\+\\]|\\+|\\(|(?i: f(?:ea)?t\\.? | featuring | x | and | dan | with | bersama ))\\s*";
 /** Without "(feat. X)" and the like, but a version such as "(Live)" stays. */
 static String plain(String title){return title.replaceAll("(?i)\\s*[\\(\\[（](?:feat|ft)\\b[^\\)\\]）]*[\\)\\]）]","").replaceAll("\\s*[（(][^）)]*[《》][^）)]*[）)]","").trim();}
 private static final java.util.regex.Pattern ASIDE=java.util.regex.Pattern.compile("(?i)\\s*(?:[\\(\\[]([^\\)\\]]*)[\\)\\]]|\\s[-–—|]\\s+(.*)$)"),
  NOTE=java.util.regex.Pattern.compile("(?i)\\b(?:from|ost|o\\.s\\.t|soundtrack|official|remaster(?:ed)?|lyrics?|lirik|music video|audio|visuali[sz]er|video|mv|m/v|radio edit|(?:radio|album|single|original) version|theme|tema|explicit|clean)\\b"),
  LIVE=java.util.regex.Pattern.compile("(?i)\\s*[\\(\\[]\\s*live\\s+(?:at|in|from|di|on)\\b[^\\)\\]]*[\\)\\]]");
 /** Also without remarks that name no other song: the film it is from, "Official Video", "2011 Remaster". What says "live", "remix" and so on stays, but not where the concert was. */
 static String bare(String title){
  String t=LIVE.matcher(plain(title)).replaceAll(" (Live)");java.util.regex.Matcher m=ASIDE.matcher(t);StringBuffer b=new StringBuffer();
  while(m.find()){String s=m.group(1)!=null?m.group(1):m.group(2);boolean off=NOTE.matcher(s).find()&&!LyricMatch.version(s);m.appendReplacement(b,off?"":java.util.regex.Matcher.quoteReplacement(m.group()));}
  t=m.appendTail(b).toString().trim();return LyricMatch.normalize(t).isEmpty()?plain(title):t;
 }

 /** "Lagu (Live)" as "Lagu"; anything else as it is. */
 static String studio(String bare){String t=bare.replaceAll("(?i)\\s*[\\(\\[]\\s*(?:live|unplugged|acoustic|akustik)\\s*[\\)\\]]\\s*$","").trim();return t.isEmpty()?bare:t;}
 /** The artist and the longest word of the title, or the next longest. Of a title of one word there is only the artist. */
 private static String word(String artist,String title,int n){
  List<String> w=new ArrayList<>(new LinkedHashSet<>(Arrays.asList(LyricMatch.titleKey(title).split(" "))));if(w.size()<2)return n==0?LyricMatch.bareArtist(artist):"";
  Collections.sort(w,(x,y)->y.length()-x.length());return LyricMatch.bareArtist(artist)+" "+w.get(n);
 }
 /** Not on the main thread. A few timings of the text most rows agree on. Empty when there are none; an exception when it is worth asking again. */
 static List<LyricLines> find(String artist,String title,LyricCall c)throws Exception{
  String a=first(artist),t=plain(title),key=artist+"|"+title;
  synchronized(ONE){
   Kept k=cache.get(key);if(k!=null&&(!k.rows.isEmpty()||SystemClock.elapsedRealtime()-k.at<NONE)){c.detail="Cache · "+k.detail;return k.rows;}
   List<LyricLines> shelf=LyricShelf.take(key,false);if(shelf!=null){cache.put(key,new Kept(shelf,SystemClock.elapsedRealtime(),"Kept"));c.detail="Kept";return shelf;}
   try{out(key,artist,title,a,t,c);return cache.get(key).rows;}
   catch(Exception e){shelf=LyricShelf.take(key,true);if(shelf==null)throw e;c.detail="Kept, old";return shelf;}
  }
 }
 /** How many rows there were when none could be used, and why, as far as it is known. */
 static String none(String detail){java.util.regex.Matcher m=java.util.regex.Pattern.compile("API (\\d+).*? usable \\d+(?: · (.*))?$").matcher(detail);return m.find()?m.group(1)+(Library.ms?" rekod":" rows")+(m.group(2)==null?"":", "+m.group(2)):"";}
 /** In a word why a look-up failed. What the server answered is one thing, that there was no answer another. */
 static String why(String detail,Exception e){
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("HTTP (\\d+)").matcher(detail+" "+e.getMessage());if(detail.contains("Rate limited"))return Library.ms?"server minta tunggu":"server asked to wait";
  if(m.find()&&!m.group(1).equals("200"))return "HTTP "+m.group(1);
  if(e instanceof SocketTimeoutException)return "timeout";
  if(e instanceof UnknownHostException||e instanceof ConnectException||e instanceof NoRouteToHostException)return Library.ms?"tiada sambungan":"no connection";
  return e.getClass().getSimpleName();
 }
 private static void out(String key,String artist,String title,String a,String t,LyricCall c)throws Exception{
   if(SystemClock.elapsedRealtime()<blocked){c.detail="Rate limited";throw new IOException("asked to wait");}
   List<LyricLines> out=Collections.emptyList();LyricLines words=null;Set<String> asked=new HashSet<>();
   // How a station writes a name can leave the search without an answer. So it is asked in other ways, then without the
   // artist, and at last for the artist with one word of the title, in case another is spelled otherwise. What is accepted does not depend on how it was asked, see read().
   String bt=bare(title);String[][] ways={{a,t},{LyricMatch.artistKey(a),LyricMatch.titleKey(t)},{LyricMatch.bareArtist(a),LyricMatch.titleKey(bt)},{"",LyricMatch.titleKey(bt)},{"",word(a,bt,0)},{"",word(a,bt,1)},
    // A concert that nobody wrote down has the words of the studio recording, though not its times.
    {LyricMatch.bareArtist(a),LyricMatch.titleKey(studio(bt))}};
   for(int i=0;i<ways.length;i++){
    String[] w=ways[i];boolean other=i==ways.length-1;boolean any=i==4||i==5;if(w[1].isEmpty()||w[0].isEmpty()&&i<3||other&&studio(bt).equals(bt)||!asked.add(w[0].toLowerCase(Locale.ROOT).trim()+"\n"+w[1].toLowerCase(Locale.ROOT).trim()))continue;
    if(i>0)c.check();Stats stats=new Stats();
    out=query(any,w[0],w[1],artist,other?studio(bt):title,c,stats);if(other){for(LyricLines l:out){l.rival=true;l.guess=false;}}if(i>0)c.detail=(i==1?"Normalized":"Way "+(i+1))+" · "+c.detail;
    if(words==null)words=stats.words;
    if(!out.isEmpty()||stats.eligible>0||!stats.validResponse)break;
   }
   if(out.isEmpty()&&words!=null){out=Collections.singletonList(words);c.detail="No times · "+c.detail;}
   cache.put(key,new Kept(out,SystemClock.elapsedRealtime(),c.detail));LyricShelf.keep(key,out);
 }
 private static List<LyricLines> query(boolean any,String a,String t,String artist,String title,LyricCall c,Stats stats)throws Exception{
  try{
   int code=c.get(base+"/api/search?"+(any?"q=":"track_name=")+URLEncoder.encode(t,"UTF-8")+(a.isEmpty()?"":"&artist_name="+URLEncoder.encode(a,"UTF-8")),15000);HttpURLConnection h=c.h;
   c.detail="HTTP "+code;
   if(code==429||code==503)blocked=SystemClock.elapsedRealtime()+pause(h.getHeaderField("Retry-After"),h.getHeaderFieldDate("Retry-After",0),h.getHeaderFieldDate("Date",System.currentTimeMillis()));
   String type=h.getContentType();
   if(code!=200||type==null||!type.toLowerCase(Locale.ROOT).contains("json"))throw new IOException("HTTP "+code+" "+type);
   List<LyricLines> out=read(new String(Library.read(h.getInputStream(),MAX),StandardCharsets.UTF_8),artist,title,stats);
   c.detail="API "+stats.raw+" · matched "+stats.eligible+" · majority "+stats.majority+" · usable "+out.size()+(stats.reason.isEmpty()?"":" · "+stats.reason);
   return out;
  }finally{c.done();}
 }
 static final class Stats {int raw,eligible,majority;boolean validResponse;String reason="";/** Lyrics that came without times, if any. */LyricLines words;}
 /** Milliseconds to stay away: never less than asked, and up to 30% more so that devices do not all come back at once. */
 static long pause(String after,long until,long now){
  long ms=60000;
  if(after!=null&&after.trim().matches("\\d{1,9}"))ms=Long.parseLong(after.trim())*1000;else if(until>now)ms=until-now;
  return (long)(Math.max(1000,ms)*(1+.3*Math.random()));
 }
 static List<LyricLines> read(String json,String artist,String title)throws JSONException{return read(json,artist,title,new Stats());}
 static List<LyricLines> read(String json,String artist,String title,Stats stats)throws JSONException{
  Set<Long> ids=new HashSet<>();JSONArray rows=new JSONArray(json);
  stats.raw=rows.length();
  if(rows.length()>ROWS){stats.reason="row limit";return new ArrayList<>();}               // LRCLIB gives 20. Never a part of an answer
  for(int i=0;i<rows.length();i++){               // an answer that names a row twice contradicts itself, or may
   JSONObject x=rows.optJSONObject(i);long id=x==null?0:x.optLong("id");if(id>0&&!ids.add(id)){stats.reason="duplicate ID";return new ArrayList<>();}
  }
  // The names as they are; only when nothing has them, those written otherwise: "Now Here" is not "Nowhere" where there are both.
  List<LyricLines> out=new ArrayList<>();
  for(int how=LyricMatch.EXACT;how<=LyricMatch.TYPO&&out.isEmpty();how++){out=rows(rows,artist,title,how,stats);if(out==null)return new ArrayList<>();}
  stats.validResponse=true;stats.eligible=out.size();
  if(out.isEmpty())for(int how=LyricMatch.EXACT;how<=LyricMatch.TYPO&&stats.words==null;how++)stats.words=words(rows,artist,title,how);
  List<LyricLines> majority=most(out);stats.majority=majority.size();
  List<LyricLines> result=LyricWords.settle(majority);if(result.isEmpty())result=vote(out);if(result.isEmpty())result=one(majority,out);
  boolean elsewhere=false;for(LyricLines l:out)elsewhere|=l.rival;result=timed(result,out);if(elsewhere)for(LyricLines l:result){l.rival=true;l.guess=false;}
  result=whole(result,out);
  if(out.isEmpty())stats.reason="no eligible rows";
  else if(majority.isEmpty())stats.reason="majority rejected";
  else if(result.isEmpty())stats.reason="text disagreement";
  return result;
 }
 /** Whether a row is of this song, whatever lyrics it has. */
 private static LyricMatch.Summary match(JSONObject x,String artist,String title,int how){
  if(x==null||x.optBoolean("instrumental"))return null;
  if(x.optString("artistName").length()>NAME||x.optString("trackName").length()>NAME||x.optString("albumName").length()>NAME)return null; // names this long are not of this song, and must not be worked on
  String who=partner(artist,x.optString("artistName"),how);if(who==null)return null;String of=null;
  for(String s:names(artist))if(one(s,who,how)){of=s;break;}
  LyricMatch.Summary s=new LyricMatch.Summary(x.optLong("id"),who,how==LyricMatch.EXACT?plain(x.optString("trackName")):bare(x.optString("trackName")),x.optString("albumName"),Math.round(x.optDouble("duration",0)*1000),true,false);
  return of!=null&&LyricMatch.same(of,how==LyricMatch.EXACT?plain(title):bare(title),s,how)?s:null;
 }
 /**
  * The words of a song that nobody has timed yet: the text that most releases have. The lines get even times that only say
  * when the song must be over; untimed says that they mean nothing else.
  */
 private static LyricLines words(JSONArray rows,String artist,String title,int how){
  Map<String,Set<String>> votes=new LinkedHashMap<>();Map<String,LyricLines> texts=new HashMap<>();int left=LETTERS;
  for(int i=0;i<rows.length();i++){
   JSONObject x=rows.optJSONObject(i);LyricMatch.Summary s=match(x,artist,title,how);if(s==null||x.isNull("plainLyrics"))continue;
   String text=x.optString("plainLyrics");if((left-=text.length())<0)return null;
   LyricLines l=LyricLines.untimed(text,s.durationMs);if(l==null||l.size()<6||l.size()>400)continue;
   String key=LyricMatch.normalize(text);Set<String> v=votes.get(key);if(v==null){votes.put(key,v=new HashSet<>());texts.put(key,l);}v.add(LyricMatch.normalize(x.optString("albumName")));
  }
  String best=null;for(String k:votes.keySet())if(best==null||votes.get(k).size()>votes.get(best).size()||votes.get(k).size()==votes.get(best).size()&&(k.length()>best.length()||k.length()==best.length()&&k.compareTo(best)<0))best=k;
  return best==null?null:texts.get(best);
 }
 /**
  * Most rows have the same words but break or spell too many lines in their own way: then one of these texts is shown as it is,
  * the one that most releases have, and of two the fuller. Before, there were no lyrics for such a song. The words shown are
  * then those of one text, not of a majority, but more than half of all votes are for texts that share four fifths with it.
  */
 private static List<LyricLines> one(List<LyricLines> majority,List<LyricLines> rows){
  List<LyricLines> all=new ArrayList<>();for(LyricLines l:rows)for(LyricLines m:majority)if(compare(l,m)==0){all.add(l);break;}
  Collections.sort(all,LyricSource::compare);List<LyricLines> best=null;
  for(List<LyricLines> g:texts(all))if(best==null||weight(g)>weight(best)||weight(g)==weight(best)&&letters(g.get(0))>letters(best.get(0)))best=g;
  if(best==null)return new ArrayList<>();
  List<LyricLines> out=new ArrayList<>();for(LyricLines l:best)if(out.isEmpty()||compare(out.get(out.size()-1),l)!=0)out.add(l);
  List<LyricLines> r=LyricWords.settle(out);if(!r.isEmpty())return r;
  for(LyricLines l:out)r.addAll(LyricWords.settle(Collections.singletonList(l)));
  return r;
 }
 /**
  * Nearly every second song had gaps: one row in twenty that spelled a line in its own way, or had it three seconds earlier,
  * hid that line in all of them. It is sung all the same, so it is shown, in the words of the row that is on screen, when more
  * than half of the votes have something sung there. Before the first line that is certain they must have that line, or one with half of its words:
  * that is where rows put their credits.
  */
 static List<LyricLines> whole(List<LyricLines> rows,List<LyricLines> all){
  List<LyricLines> sorted=new ArrayList<>(all),out=new ArrayList<>();Collections.sort(sorted,LyricSource::compare);List<List<LyricLines>> texts=texts(sorted);int total=0;for(List<LyricLines> g:texts)total+=weight(g);
  for(LyricLines l:rows){
   LyricWords w=LyricWords.of(l.doubting(new BitSet()));int n=w.lines.length,sure=0;while(sure<n&&l.hidden(w.cue(sure)))sure++;
   int[] votes=new int[n];
   for(List<LyricLines> g:texts){
    LyricWords o=LyricWords.of(g.get(0));long late=w.later(o);if(late==Long.MIN_VALUE)continue;int h=weight(g);Set<String> has=new HashSet<>(Arrays.asList(o.lines));
    for(int i=0;i<n;i++)if(l.hidden(w.cue(i))&&(i<sure?has.contains(w.lines[i])||o.about(w.lines[i],w.time[i]-late):has.contains(w.lines[i])||o.sings(w.time[i]-late)))votes[i]+=h;
   }
   BitSet hide=new BitSet();for(int i=0;i<n;i++)if(l.hidden(w.cue(i))&&(votes[i]*2<=total||JUNK.matcher(l.text(w.cue(i))).find()))hide.set(w.cue(i));
   out.add(l.hiding(hide));
  }
  return out;
 }
 /** An address, or a time that ended up in the words. */
 private static final java.util.regex.Pattern JUNK=java.util.regex.Pattern.compile("(?i)https?:|www\\.|\\.com\\b|\\p{Nd}{4,}[ .]?\\p{Nd}*\\s");
 private static List<LyricLines> rows(JSONArray rows,String artist,String title,int how,Stats stats)throws JSONException{
  List<LyricLines> out=new ArrayList<>();int left=LETTERS;
  // Two concerts have the same words but not the same times.
  String place=LIVE.matcher(title).find()?LyricMatch.titleKey(plain(title)):null;
  for(int i=0;i<rows.length();i++){
   JSONObject x=rows.optJSONObject(i);if(x==null||x.isNull("syncedLyrics"))continue;
   LyricMatch.Summary s=match(x,artist,title,how);if(s==null)continue;
   try{LyricLines l=LyricLines.parse(x.getString("syncedLyrics"));if(l.size()>=6&&l.size()<=400&&l.time(l.size()-1)<=s.durationMs+10000){if((left-=letters(l))<0){stats.reason="text limit";return null;}l.album=x.optString("albumName");l.length=s.durationMs;l.rival=place!=null&&!place.equals(LyricMatch.titleKey(plain(x.optString("trackName"))));out.add(l);}}catch(IllegalArgumentException unusable){}
  }
  return out;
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
  * A song that starts elsewhere, after a long intro, has other times too. Without such a kind they are rivals (LyricLines.rival), and
  * the first is of the kind that most releases have, copies and all: stations mostly play that one, not the video with its long intro.
  * With enough of those it is a guess (LyricLines.guess), good enough to begin with until the singing or the listener says otherwise;
  * without, the title alone must not place any.
  */
 static List<LyricLines> timed(List<LyricLines> rows){return timed(rows,rows);}
 static List<LyricLines> timed(List<LyricLines> rows,List<LyricLines> releases){
  List<List<LyricLines>> kinds=new ArrayList<>();for(LyricLines l:rows)if(l.places.length==0)return new ArrayList<>(); // times and no words
  for(LyricLines l:rows){List<LyricLines> at=null;for(List<LyricLines> g:kinds)if(same(g.get(0).places,l.places)){at=g;break;}if(at==null)kinds.add(at=new ArrayList<>());at.add(l);}
  Map<List<LyricLines>,Integer> size=new IdentityHashMap<>();int all=0;for(List<LyricLines> g:kinds){int n=different(g);size.put(g,n);all+=n;}
  Collections.sort(kinds,(x,y)->size.get(y)-size.get(x));
  boolean rival=kinds.size()>1&&size.get(kinds.get(0))*2<=all,guess=false;
  Map<List<LyricLines>,Integer> have=new IdentityHashMap<>();if(kinds.size()>1){ // now every release has a say, also where it is a copy
   for(List<LyricLines> g:kinds)have.put(g,0);
   for(LyricLines l:releases){
    List<LyricLines> of=null;long least=START+1;LyricWords w=LyricWords.of(l.doubting(new BitSet()));
    for(List<LyricLines> g:kinds){long late=w.later(LyricWords.of(g.get(0).doubting(new BitSet())));if(late!=Long.MIN_VALUE&&Math.abs(late)<least){least=Math.abs(late);of=g;}}
    if(of!=null)have.put(of,have.get(of)+1);
   }
  }
  if(rival){Collections.sort(kinds,(x,y)->have.get(y)-have.get(x));int most=have.get(kinds.get(0));guess=most>=RELEASES&&most>have.get(kinds.get(1));}
  // A recording of more than five minutes is the album's: stations play the single, when there is one.
  if(kinds.size()>1&&length(kinds.get(0))>ALBUM){
   List<LyricLines> single=null;for(List<LyricLines> g:kinds)if(length(g)>=SHORT&&length(g)<=length(kinds.get(0))-CUT&&have.get(g)>=2&&(single==null||have.get(g)>have.get(single)))single=g;
   if(single!=null){kinds.remove(single);kinds.add(0,single);rival=guess=true;}
  }
  List<LyricLines> out=new ArrayList<>();for(List<LyricLines> g:kinds){List<LyricLines> one=new ArrayList<>(),copies=new ArrayList<>();next:for(LyricLines l:g){for(LyricLines x:one)if(Arrays.equals(x.places,l.places)){copies.add(l);continue next;}one.add(l);}central(one);out.addAll(one);out.addAll(copies);}
  if(rival)for(LyricLines l:out){l.rival=true;l.guess=guess;}
  return out;
 }
 private static final long START=5000;private static final int RELEASES=3,ALBUM=300000,SHORT=150000,CUT=20000;
 private static long length(List<LyricLines> g){long[] t=new long[g.size()];for(int i=0;i<t.length;i++)t[i]=g.get(i).length;Arrays.sort(t);return t[t.length/2];}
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
 /** What bounds the work on a slow device, counted before any of it is done. Real answers had 20 rows, and "Rap God" has close to 8,000 letters in each. */
 static final int ROWS=40,TIMINGS=20,LETTERS=200000,NAME=300;
}
