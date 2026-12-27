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
  Title(String a,String t,long at,boolean b){artist=a;title=t;this.at=at;began=b;}
  /** Adverts, talk and jingles mostly come without an artist or a title. */
  boolean song(){return usable(artist)&&usable(title);}
  private static boolean usable(String s){
   if(s.isEmpty()||s.length()>200||s.toLowerCase(Locale.ROOT).startsWith("adbreak"))return false;
   for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))return false;
   return true;
  }
 }
 /** How long after a song began its title arrives, in milliseconds, measured by QA/lyrics. */
 static final class Timing {
  final long early,late;final double spread;final String triton;
  Timing(long e,long l,double s,String t){early=e;late=l;spread=s;triton=t;}
 }
 private static final Pattern STATION=Pattern.compile("https://(?:stream\\.rcs\\.revma\\.com/([a-z0-9]+)(/hls\\.m3u8)?|playerservices\\.streamtheworld\\.com/api/livestream-redirect/SURIA_FM(?:AAC)?\\.\\w+)");
 /** Null for a station without lyrics. The owner chose these eleven, and only they have been measured. */
 static Timing timing(String url){
  Matcher m=STATION.matcher(url==null?"":url);
  if(!m.matches())return null;
  if(m.group(1)==null)return new Timing(0,24000,2000,"SURIA_FM");
  long early,late;double spread=1000;
  switch(m.group(1)){
   case "gs7xxfmbv4uvv": // ERA
   case "azatk0tbv4uvv": // SINAR
   case "5k0z5ssbv4uvv": // GEGAR
   case "7ww2a4tbv4uvv": // ZAYAN
   case "v5pq3htbv4uvv": // MIX
   case "488kt4sbv4uvv": // HITZ
   case "bn4ex8sbv4uvv":early=0;late=0;break; // LITE
   case "drakdf8mtd3vv":early=late=17000;break; // Hot FM
   case "3930238mtd3vv": // Kool 101
   case "q17aka9mtd3vv":early=-7000;late=23000;spread=1500;break; // Fly FM
   default:return null;
  }
  // HLS names a song only at the start of a ten-second segment: 2.5 s before to 6.5 s after the title changes in the plain stream.
  return m.group(2)==null?new Timing(early-2500,late+2500,spread,null):new Timing(early-2500,late+6500,spread,null);
 }
 interface Clock {long heard();}
 final Clock clock;Title now;
 LyricTitles(Clock c){clock=c;}
 void clear(){now=null;}
 /** The same song, but its place in the sound must be found again. */
 void restart(){if(now!=null)now=new Title(now.artist,now.title,Long.MIN_VALUE,false);}
 @Override public void onMediaItemTransition(MediaItem item,int why){clear();}
 @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_IDLE)clear();}
 @Override public void onMetadata(Metadata m){
  String artist=null,title=null;
  for(int i=0;i<m.length();i++){
   Metadata.Entry e=m.get(i);
   if(e instanceof IcyInfo){
    String s=((IcyInfo)e).title;if(s==null)continue;
    int k=s.indexOf(" - ");artist=k<0?"":s.substring(0,k);title=k<0?"":s.substring(k+3);
   }else if(e instanceof TextInformationFrame){
    TextInformationFrame f=(TextInformationFrame)e;String s=f.values.isEmpty()?"":f.values.get(0);
    if(f.id.equals("TIT2"))title=s;else if(f.id.equals("TPE1"))artist=s;
   }
  }
  if(title!=null||artist!=null)put(artist==null?"":artist.trim(),title==null?"":title.trim());
 }
 void put(String artist,String title){
  if(now!=null&&now.artist.equals(artist)&&now.title.equals(title))return;
  now=new Title(artist,title,clock.heard(),now!=null);
 }
 /** What is on, once it can be placed in the audio. */
 Title current(){
  if(now!=null&&now.at==Long.MIN_VALUE)now.at=clock.heard();
  return now==null||now.at==Long.MIN_VALUE?null:now;
 }
 private static final Pattern NAMED=Pattern.compile("title=\"(.*?)\"(?:,|$)");
 /**
  * Milliseconds from now until the station's title changes, or -1 when nothing downloaded says so. An HLS playlist names
  * the songs of segments that are not heard yet, which matters where titles come late.
  */
 static long change(Object manifest,long positionMs,Title t){
  if(!(manifest instanceof HlsManifest)||t==null)return -1;
  HlsMediaPlaylist p=((HlsManifest)manifest).mediaPlaylist;
  for(HlsMediaPlaylist.Segment s:p.segments){
   long in=s.relativeStartTimeUs/1000-positionMs;if(in<=0)continue;
   Matcher m=NAMED.matcher(s.title);if(m.find()&&!m.group(1).trim().equals(t.title))return in;
  }
  return -1;
 }
}
