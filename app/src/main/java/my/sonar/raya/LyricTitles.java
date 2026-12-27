package my.sonar.raya;
import androidx.media3.common.*;
import androidx.media3.extractor.metadata.icy.IcyInfo;
import androidx.media3.extractor.metadata.id3.TextInformationFrame;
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
  /** Adverts, talk and jingles come without an artist or a title. */
  boolean song(){return !artist.isEmpty()&&!title.isEmpty()&&!title.startsWith("ADBREAK")&&!artist.startsWith("ADBREAK");}
 }
 /** How long after a song began its title arrives, in milliseconds, measured by QA/lyrics. */
 static final class Timing {
  final long early,late;final double spread;final String triton;
  Timing(long e,long l,double s,String t){early=e;late=l;spread=s;triton=t;}
 }
 /** Null for a station without lyrics. The owner chose these eleven, and only they have been measured. */
 static Timing timing(String url){
  Matcher m=Pattern.compile("https://(?:stream\\.rcs\\.revma\\.com/([a-z0-9]+)/hls\\.m3u8|playerservices\\.streamtheworld\\.com/api/livestream-redirect/SURIA_FM\\.\\w+)").matcher(url==null?"":url);
  if(!m.matches())return null;
  if(m.group(1)==null)return new Timing(0,24000,2000,"SURIA_FM");
  // HLS names a song only at the start of a ten-second segment, up to 6.5 s after the title really changed.
  switch(m.group(1)){
   case "gs7xxfmbv4uvv": // ERA
   case "azatk0tbv4uvv": // SINAR
   case "5k0z5ssbv4uvv": // GEGAR
   case "7ww2a4tbv4uvv": // ZAYAN
   case "v5pq3htbv4uvv": // MIX
   case "488kt4sbv4uvv": // HITZ
   case "bn4ex8sbv4uvv":return new Timing(-2500,6500,1000,null); // LITE
   case "drakdf8mtd3vv":return new Timing(14500,23500,1000,null); // Hot FM
   case "3930238mtd3vv": // Kool 101
   case "q17aka9mtd3vv":return new Timing(-9500,29500,1500,null); // Fly FM
   default:return null;
  }
 }
 interface Clock {long heard();}
 final Clock clock;Title now;
 LyricTitles(Clock c){clock=c;}
 void clear(){now=null;}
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
}
