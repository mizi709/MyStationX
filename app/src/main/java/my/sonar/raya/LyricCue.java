package my.sonar.raya;
import android.os.SystemClock;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
/** Triton's public log of what Suria FM played. It helps when tuning in to the middle of a song. */
final class LyricCue {
 static String base="https://np.tritondigital.com";
 private static final Pattern FIELD=Pattern.compile("name=\"(\\w+)\"><!\\[CDATA\\[(.{0,1000}?)\\]\\]>",Pattern.DOTALL);
 /** The song's cue time on SystemClock.elapsedRealtime. It goes by the server's clock, so the device's may be wrong. 0: the log does not say. */
 static long began(String mount,String artist,String title,LyricCall c)throws Exception{
  try{
   int code=c.get(base+"/public/nowplaying?mountName="+mount+"&numberToFetch=3&eventType=track",8000);
   HttpURLConnection h=c.h;if(code!=200)return 0;
   long here=SystemClock.elapsedRealtime(),now=h.getHeaderFieldDate("Date",0),age=Math.max(0,h.getHeaderFieldInt("Age",0))*1000L;
   long ago=now==0?0:read(new String(Library.read(h.getInputStream(),65536),StandardCharsets.UTF_8),artist,title,now+500+age);
   return ago==0?0:here-ago;
  }finally{c.done();}
 }
 /** Milliseconds since the cue; 0 when the log has no such song still on, or has it at two times. */
 static long read(String xml,String artist,String title,long now){
  long found=0;String a=LyricMatch.artistKey(artist),t=LyricMatch.normalize(title);
  for(String x:xml.split("<nowplaying-info ")){
   Map<String,String> f=new HashMap<>();Matcher m=FIELD.matcher(x);while(m.find())f.put(m.group(1),m.group(2).trim());
   if(!x.contains("type=\"track\"")||t.isEmpty()||!t.equals(LyricMatch.normalize(f.get("cue_title")))||!a.equals(LyricMatch.artistKey(f.get("track_artist_name"))))continue;
   long at,length;
   try{at=now-Long.parseLong(f.get("cue_time_start"));length=Math.round(1000*Double.parseDouble(f.get("cue_time_duration")));}catch(RuntimeException e){continue;}
   if(length<30000||length>1200000||at<-30000||at>length+30000)continue;
   if(at==0)at=1;
   if(found!=0&&Math.abs(found-at)>3000)return 0;
   found=at;
  }
  return found;
 }
}
