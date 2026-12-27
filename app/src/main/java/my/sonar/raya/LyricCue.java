package my.sonar.raya;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;
/** Triton's public log of what two stations played. It helps when tuning in to the middle of a song. */
final class LyricCue {
 /** Milliseconds since the song's cue time by the server's own clock, so the device's clock may be wrong. 0: not in the log. */
 static long began(String mount,String artist,String title)throws Exception{
  HttpURLConnection h=(HttpURLConnection)new URL("https://np.tritondigital.com/public/nowplaying?mountName="+mount+"&numberToFetch=3&eventType=track").openConnection();
  try{
   h.setConnectTimeout(6000);h.setReadTimeout(8000);
   if(h.getResponseCode()!=200)return 0;
   long now=h.getHeaderFieldDate("Date",0),age=Math.max(0,h.getHeaderFieldInt("Age",0))*1000L;
   return now==0?0:read(new String(Library.read(h.getInputStream(),65536),StandardCharsets.UTF_8),title,now+500+age);
  }finally{h.disconnect();}
 }
 static long read(String xml,String title,long now){
  for(String x:xml.split("<nowplaying-info ")){
   if(!value(x,"cue_title").trim().equalsIgnoreCase(title.trim()))continue;
   long at;try{at=now-Long.parseLong(value(x,"cue_time_start"));}catch(NumberFormatException e){continue;}
   if(at>-30000&&at<900000)return Math.max(1,at);
  }
  return 0;
 }
 private static String value(String x,String key){
  Matcher m=Pattern.compile("name=\""+key+"\"><!\\[CDATA\\[(.*?)\\]\\]>",Pattern.DOTALL).matcher(x);return m.find()?m.group(1):"";
 }
}
