package my.sonar.raya;
import java.io.*;
import java.util.*;
import java.net.*;
import org.json.*;
import static my.sonar.raya.Library.*;
final class Playlist {
 static JSONArray m3u(String raw)throws Exception{
  JSONArray rows=new JSONArray();String title="";Set<String> seen=new HashSet<>();
  for(String line:raw.split("\\n")){
   line=line.trim();
   if(line.startsWith("#EXTINF:")){title=line.contains(",")?line.substring(line.lastIndexOf(',')+1).trim():"";continue;}
   if(line.startsWith("#KODIPROP")||line.startsWith("#EXTVLCOPT")){title="";continue;}
   if(line.isEmpty()||line.startsWith("#")||title.isEmpty())continue;
   String t=title;title="";
   try{
    URI uri=new URI(line);
    if(t.length()>75||!line.startsWith("https://")||uri.getHost()==null||uri.getUserInfo()!=null||line.length()>1900||!uri.getPath().matches("(?i).+[.](m3u8|mpd)")||!seen.add(line))continue;
    String z=t.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","").replaceFirst("^[0-9]{3}","");
    Item x=new Item(new JSONObject());x.t=t+" • M3U";x.k=1;x.tag="M3U";x.g=TVSources.group(t);x.u=line;
    if(x.g.isEmpty())continue;
    rows.put(x.json());if(rows.length()>=400)break;
   }catch(URISyntaxException ignored){}
  }
  return rows;
 }
}
