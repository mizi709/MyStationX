package my.sonar.raya;
import androidx.media3.common.*;
import androidx.media3.exoplayer.hls.HlsManifest;
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist;
import androidx.media3.extractor.metadata.icy.IcyInfo;
import androidx.media3.extractor.metadata.id3.TextInformationFrame;
import java.util.Locale;
import java.util.regex.*;
/** Notes at which point of the audio a station changed its song title. Reads what the player already reports; sends nothing. */
final class LyricTitles implements Player.Listener {
 static final class Title {
  final String artist,title;
  /** Presentation time heard when the title arrived, in milliseconds. Long.MIN_VALUE until sound comes out: the first title is quicker. */
  long at;
  /** False for the first title after tuning in: that song was already on. */
  final boolean began;
  /** The place is that where the plain stream gave the title, not the start of the piece that named it. */
  boolean exact;
  /** Tuned in halfway, and this is the latest that the song may have begun. */
  long before=Long.MAX_VALUE;
  /** When this title was first seen, by the device's own clock. */
  final long seen;
  Title(String a,String t,long at,boolean b){this(a,t,at,b,android.os.SystemClock.elapsedRealtime());}
  Title(String a,String t,long at,boolean b,long s){artist=a;title=t;this.at=at;began=b;seen=s;}
  /** Adverts, talk and jingles mostly come without an artist or a title, or the station itself is the artist: "HOT-FM - Masih Nombor 1". */
  boolean song(){return usable(artist)&&usable(title)&&!SELF.matcher(LyricMatch.normalize(artist)).matches();}
  private static final Pattern SELF=Pattern.compile("era|sinar|gegar|mix|hitz|lite|(?:thr )?(?:era|sinar|gegar|mix|hitz|lite|hot|fly|kool|suria) ?(?:fm|101)(?: fm)?|thr gegar");
  private static boolean usable(String s){
   if(s.isEmpty()||s.length()>200||s.toLowerCase(Locale.ROOT).startsWith("adbreak"))return false;
   for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))return false;
   return true;
  }
 }
 /** How long after a song began its title arrives, in milliseconds, measured by QA/lyrics. */
 static final class Timing {
  final long early,late;final double spread;final String triton;
  Timing plain=this;                             // for a title of which the exact place is known
  Timing(long e,long l,double s,String t){early=e;late=l;spread=s;triton=t;}
 }
 private static final Pattern STATION=Pattern.compile("https://(?:stream\\.rcs\\.revma\\.com/([a-z0-9]+)(/hls\\.m3u8)?|playerservices\\.streamtheworld\\.com/api/livestream-redirect/SURIA_FM(?:AAC)?\\.\\w+)");
 /** Null for a station without lyrics. The owner chose these ten, and only they have been measured. */
 static Timing timing(String url){
  Matcher m=STATION.matcher(url==null?"":url);
  if(!m.matches())return null;
  if(m.group(1)==null)return new Timing(3000,4000,2000,"SURIA_FM");
  long early,late;double spread=1000;
  switch(m.group(1)){
   case "gs7xxfmbv4uvv": // ERA
   case "azatk0tbv4uvv": // SINAR
   case "5k0z5ssbv4uvv": // GEGAR
   case "v5pq3htbv4uvv": // MIX
   case "488kt4sbv4uvv": // HITZ
   case "bn4ex8sbv4uvv":early=0;late=0;break; // LITE
   case "drakdf8mtd3vv":early=late=17000;break; // Hot FM
   case "3930238mtd3vv":early=-4500;late=-3500;spread=1500;break; // Kool 101: the title comes before the song
   case "q17aka9mtd3vv":early=6000;late=7000;spread=2000;break; // Fly FM
   default:return null;
  }
  // HLS names a song only at the start of a ten-second segment: 2.5 s before to 6.5 s after the title changes in the plain stream.
  Timing plain=new Timing(early-2500,late+2500,spread,null);if(m.group(2)==null)return plain;
  Timing hls=new Timing(early-2500,late+6500,spread,null);hls.plain=plain;return hls;
 }
 interface Clock {long heard();}
 final Clock clock;Title now;
 /** False while the station gives half a name only: something changed, but nobody knows to what. */
 boolean whole;
 Runnable moved=()->{};                          // told when either changes
 /**
  * An artist beside a title such as "Ana - Song" can be read in two ways: that is the title, or the plain stream names both in it
  * and the player kept the artist of some song before. ExoPlayer tells its merged names first and what came in the stream right
  * after, in one go. So it waits for that, and without it takes the names as they stand. What an earlier song said proves nothing.
  */
 private String[] both,meant;private boolean open; // as the player wrote them; what that turned out to be; not known yet
 LyricTitles(Clock c){clock=c;}
 void clear(){both=meant=null;open=false;set(null,false);}
 private void set(Title t,boolean w){if(t==now&&w==whole)return;now=t;whole=w;moved.run();}
 /** The same song, but its place in the sound must be found again. */
 void restart(){if(now!=null)set(new Title(now.artist,now.title,Long.MIN_VALUE,false,now.seen),whole);}
 @Override public void onMediaItemTransition(MediaItem item,int why){clear();}
 @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_IDLE)clear();}
 @Override public void onMetadata(Metadata m){
  String artist=null,title=null;
  for(int i=0;i<m.length();i++){
   Metadata.Entry e=m.get(i);
   if(e instanceof IcyInfo){
    String s=((IcyInfo)e).title;if(s==null)continue;
    String[] pair=control(s)?null:Smart.song("",s);
    // ICY is a complete update, including talk/ad metadata that must clear the old track.
    artist=pair==null?"":pair[0];title=pair==null?"":pair[1];
   }else if(e instanceof TextInformationFrame){
    TextInformationFrame f=(TextInformationFrame)e;String s=f.values.isEmpty()?"":f.values.get(0);
    if(f.id.equals("TIT2"))title=s;else if(f.id.equals("TPE1"))artist=s;
   }
  }
  // Separate ID3 frames can arrive independently. The merged MediaMetadata event below
  // is the same source used by the main UI; never erase its complete pair on a partial frame.
  if(title==null||artist==null)return;
  // Written the same way as the merged pair, or one song would count as two and the second as just begun.
  String[] pair=control(artist)||control(title)?null:Smart.song(artist,title);if(pair==null)pair=new String[]{artist.trim(),title.trim()};
  if(both!=null)meant=pair;open=false;put(pair[0],pair[1]);
 }
 @Override public void onMediaMetadataChanged(MediaMetadata m){
  String artist=m.artist==null?"":m.artist.toString(),title=m.title==null?"":m.title.toString();
  String[] pair=control(artist)||control(title)?null:Smart.song(artist,title);
  if(pair!=null&&!artist.trim().isEmpty()&&Smart.song("",title)!=null){
   if(both==null||!both[0].equals(artist)||!both[1].equals(title)){both=new String[]{artist,title};meant=null;}
   if(meant==null){open=true;set(now,false);}else put(meant[0],meant[1]); // the same words again, such as with a new cover
   return;
  }
  both=meant=null;open=false;
  if(pair!=null)put(pair[0],pair[1]);
  else if(!title.isEmpty()&&title.toLowerCase(Locale.ROOT).startsWith("adbreak"))put("","");
  else if(artist.isEmpty()&&!title.isEmpty()&&!title.equals(now==null?"":now.title))put("","");
  else set(now,false);
 }
 /** The player has told all that belongs together. */
 @Override public void onEvents(Player p,Player.Events e){settle();}
 void settle(){if(!open)return;open=false;meant=Smart.song(both[0],both[1]);put(meant[0],meant[1]);}
 private static boolean control(String s){for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))return true;return false;}
 void put(String artist,String title){
  set(now!=null&&one(now.artist,artist,true)&&one(now.title,title,false)?now:new Title(artist,title,clock.heard(),now!=null),true);
 }
 /** The same name in another spelling, as the catalogue judges it: accents, capitals and marks, never where a word ends. */
 private static boolean one(String a,String b,boolean artist){
  return a.equals(b)||!a.isEmpty()&&!b.isEmpty()&&(artist?LyricMatch.artistKey(a).equals(LyricMatch.artistKey(b)):same(a,b));
 }
 /** The song that was on already when we tuned in began then. */
 Title began(Title t,long at){if(t!=now)return null;Title n=new Title(t.artist,t.title,at,true,t.seen);set(n,whole);return n;}
 /** What is on, once it can be placed in the audio. */
 Title current(){
  if(now!=null&&now.at==Long.MIN_VALUE)now.at=clock.heard();
  return now==null||now.at==Long.MIN_VALUE?null:now;
 }
 private static final Pattern NAMED=Pattern.compile("title=\"(.*?)\"(?:,|$)"),BY=Pattern.compile("artist=\"(.*?)\"(?:,|$)");
 /**
  * Milliseconds from now until another song by the names in the HLS playlist, 0 when it is on already, or -1 when nothing
  * downloaded says so. The playlist names segments that are not heard yet, which matters where titles come late.
  * It says 10 s for segments of 9.985 s, so after a while a segment that is past still seems to be on. Whatever comes before
  * a segment of this song is therefore not the next one.
  */
 static long change(Object manifest,long positionMs,Title t){
  if(!(manifest instanceof HlsManifest)||t==null)return -1;
  long next=-1;
  for(HlsMediaPlaylist.Segment s:((HlsManifest)manifest).mediaPlaylist.segments){
   long in=s.relativeStartTimeUs/1000-positionMs;if(in+s.durationUs/1000<=0)continue;
   Matcher m=NAMED.matcher(s.title),b=BY.matcher(s.title);
   String title=m.find()?m.group(1):null,artist=b.find()?b.group(1):null;if(title==null&&artist==null)continue;
   String[] pair=title==null||artist==null?null:Smart.song(artist,title);if(pair!=null){artist=pair[0];title=pair[1];} // as the title was read
   if((title==null||same(title,t.title))&&(artist==null||LyricMatch.artistKey(artist).equals(LyricMatch.artistKey(t.artist))))next=-1;
   else if(next<0)next=Math.max(0,in);
  }
  return next;
 }
 /**
  * The playlist and the sound may disagree for a moment while the playlist is renewed, so lyrics only go down at first.
  * After a second it is certain, and stays so until the station gives a title, however late.
  */
 static final class Edge {
  private long since=-1;private boolean ended;
  boolean over(long in,long late,long clock){
   if(ended)return true;
   if(in<0||in>late){since=-1;return false;}
   if(since<0)since=clock;ended=clock-since>=1000;return true;
  }
 }
 private static boolean same(String a,String b){return LyricMatch.normalize(a).equals(LyricMatch.normalize(b));}
}
