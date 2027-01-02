package my.sonar.raya;
import java.util.*;
import java.net.URI;
import static my.sonar.raya.Library.*;
final class Routes {
 static String name(String t){
  return t.toLowerCase(Locale.ROOT).replaceAll("\\b(malaysia|radio|fm)\\b","").replaceAll("[^a-z0-9]","").replaceFirst("fm$","");
 }
 static boolean matches(Item x,Item y){
  if(x.k!=y.k||x.tag.equals("M3U")||!x.u.startsWith("https://")||y.u.contains("|"))return false;
  if(x.k==0)return !name(x.t).isEmpty()&&name(x.t).equals(name(y.t))&&domain(y.u,"revma.com","streamtheworld.com","zeno.fm","radioking.com","radioca.st","fastcast4u.com","my-control-panel.com");
  if(x.i.isEmpty()||!(x.i.equals(y.i)||!x.i.contains("@")&&y.i.startsWith(x.i+"@")))return false;
  try{return domain(y.u,URI.create(x.u).getHost(),"amagi.tv","cloudfront.net","frequency.stream","wurl.tv","rtm.gov.my","edgenextcdn.net","klowdtv.com","amazonaws.com");}catch(Exception e){return false;}
 }
 static List<String> links(Item x,List<Item> feed,String preferred){
  LinkedHashSet<String> set=new LinkedHashSet<>();set.add(x.u);
  for(String u:x.alt.split("[|]"))if(u.startsWith("https://"))set.add(u);
  if(!x.tag.equals("M3U")){
   for(Item y:feed)if(set.size()<7&&matches(x,y))set.add(y.u);
   String u=x.u;
   if(x.k==0&&u.startsWith("https://stream.rcs.revma.com/")&&u.endsWith("/hls.m3u8"))set.add(u.substring(0,u.length()-9));
   if(x.k==0&&u.startsWith("https://playerservices.streamtheworld.com/api/livestream-redirect/")){
    if(u.endsWith("AAC.aac"))set.add(u.substring(0,u.length()-7)+".mp3");
    if(u.endsWith(".mp3"))set.add(u.substring(0,u.length()-4)+"AAC.aac");
   }
   if(x.k==1&&x.g.equals("RTM")&&u.contains("/playlist.m3u8"))set.add(u.split("/playlist[.]m3u8")[0]+"/manifest.mpd");
  }
  List<String> list=new ArrayList<>(set);
  if(!x.tag.equals("M3U")&&list.remove(preferred))list.add(0,preferred);
  return list;
 }
 static boolean pieces(String u){return u.startsWith("https://stream.rcs.revma.com/")&&u.endsWith("/hls.m3u8");}
 /** The link to try after a failure. One that has just played is tried again, twice at most: in a car it is
  * mostly the road, not the station. When that try stays silent, the next one is the other link. */
 static String next(List<String> links,String now,boolean played,int attempts){
  if(played&&attempts<=2&&pieces(now)&&links.contains(now))return now;
  return links.get((links.indexOf(now)+1)%links.size());
 }
}
