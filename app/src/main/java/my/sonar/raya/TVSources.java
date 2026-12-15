package my.sonar.raya;
import java.util.*;
import static my.sonar.raya.Library.*;
final class TVSources {
 static String key(String t){
  return t.toLowerCase(Locale.ROOT).replace(" • m3u","").trim().replaceFirst("^[0-9]{3} +","").replaceFirst(" +(sd|hd|fhd|uhd|4k|malaysia)$","").replaceAll("[^a-z0-9]","");
 }
 static String group(String t){
  String k=key(t);
  if(k.matches(".*(mediaprima|tv3|tv9|ntv7|8tv|didiktv).*"))return "";
  if(k.matches("tv1|tv2|tvokey|okey|beritartm|sukanrtm|tvsukan|tv6|rtm.*"))return "RTM";
  if(k.equals("astroawani"))return "Astro";
  if(k.matches(".*(anime|animax|aniplus|retrocrush|crunchyroll|yugioh).*"))return "Anime";
  if(k.matches(".*(action|thriller|axn|kungfu).*"))return "Action";
  if(k.matches(".*(movie|cinema|hbo|film|cinemax|artflix|cinevault).*"))return "Movies";
  return "";
 }
 static boolean allowed(Item x){
  return x.k==1&&(x.g.equals("RTM")||x.t.equals("Astro AWANI")||!group(x.t).isEmpty())&&!x.g.equals("Media Prima");
 }
 static void backups(List<Item> all,List<Item> feed){
  for(int n=0;n<all.size();n++){
   Item x=all.get(n);if(!x.tag.equals("IPTV-org"))continue;
   for(Item f:feed)if(x.i.equals(f.i)&&!x.u.equals(f.u)&&domain(f.u,java.net.URI.create(x.u).getHost())){
    Item copy=new Item(x.json());copy.alt=f.u;all.set(n,copy);break;
   }
  }
 }
 static List<Item> merge(List<Item> base,List<Item> imports){
  List<Item> result=new ArrayList<>(base);
  Set<String> replaced=new HashSet<>();
  for(Item x:imports){
   if(!allowed(x)||!x.u.startsWith("https://"))continue;
   String k=key(x.t);int n=0;
   for(;n<result.size();n++)if(result.get(n).k==1&&key(result.get(n).t).equals(k))break;
   if(n==result.size()){result.add(x);replaced.add(k);continue;}
   Item copy=new Item(result.get(n).json());
   if(copy.u.equals(x.u))continue;
   if(replaced.add(k)){copy.alt=copy.u+(copy.alt.isEmpty()?"":"|"+copy.alt);copy.u=x.u;}
   else if(copy.alt.split("[|]").length<5)copy.alt=x.u+(copy.alt.isEmpty()?"":"|"+copy.alt);
   copy.tag="M3U";result.set(n,copy);
  }return result;
 }
}
