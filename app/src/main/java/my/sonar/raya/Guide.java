package my.sonar.raya;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import java.text.*;
import static my.sonar.raya.Library.*;
final class Guide {
 static final Map<String,List<String[]>> schedule=new HashMap<>();
 static long until;
 static String key(String t){return t.toLowerCase(Locale.US).replaceAll(" hd$|^thr |fm$|[^a-z0-9]","").replace("ntv7didiktv","ntv7").replace("bloombergasia","bloombergtv");}
 static String utc(long now){
    SimpleDateFormat df=new SimpleDateFormat("yyyyMMddHHmmss Z",Locale.US);
    df.setTimeZone(TimeZone.getTimeZone("UTC"));return df.format(new Date(now));
 }
 static synchronized String lookup(Item x){
  long now=System.currentTimeMillis();
  if(now>=until){
   until=now+300000;
   try{
    byte[] zipped=get("https://epg.pw/xmltv/epg_MY.xml.gz",5000000);
    try(InputStream in=new java.util.zip.GZIPInputStream(new ByteArrayInputStream(zipped))){
     parse(in,now);until=now+3600000;
    }
   }catch(Exception ignored){}
  }
  return at(key(x.t),utc(now));
 }
 static String at(String key,String utc){
  List<String[]> a=schedule.get(key);
  if(a!=null)for(String[] e:a)if(e[0].compareTo(utc)<=0&&e[1].compareTo(utc)>0)return e[2];
  return "";
 }
 static void parse(InputStream in,long now)throws Exception{
  Map<String,String> ids=new HashMap<>();
  Map<String,List<String[]>> next=new HashMap<>();
  Pattern channel=Pattern.compile("<channel id=\"(\\d+)\"");
  Pattern prog=Pattern.compile("<programme channel=\"(\\d+)\" start=\"([^\"]+)\" stop=\"([^\"]+)\"");
  BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"));
  String line,id="",key=null,start="",end="",low=utc(now),high=utc(now+7200000);int size=0;
  while((line=reader.readLine())!=null){
   if((size+=line.length())>32000000)throw new IOException("EPG size");
   line=line.trim();
   if(line.startsWith("<channel ")){Matcher m=channel.matcher(line);if(m.find())id=m.group(1);}
   else if(line.startsWith("<display-name")&&line.contains("</display-name>"))ids.put(id,key(line.substring(line.indexOf('>')+1,line.lastIndexOf('<'))));
   else if(line.startsWith("<programme ")){
    key=null;Matcher m=prog.matcher(line);if(!m.find())continue;
    start=m.group(2);end=m.group(3);
    if(start.endsWith("+0000")&&end.endsWith("+0000")&&start.compareTo(high)<0&&end.compareTo(low)>0)key=ids.get(m.group(1));
   }else if(key!=null&&line.startsWith("<title")&&line.contains("</title>")){
    String t=line.substring(line.indexOf('>')+1,line.lastIndexOf('<')).replace("&amp;","&").replace("&#39;","'");
    if(!next.containsKey(key))next.put(key,new ArrayList<>());
    next.get(key).add(new String[]{start,end,t});key=null;
   }
  }
  if(!next.isEmpty()){schedule.clear();schedule.putAll(next);}
 }
}
