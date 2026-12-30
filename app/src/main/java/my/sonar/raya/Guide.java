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
 /** How far the clock that the guide is written in runs ahead of the +0000 it claims. In December 2026 epg.pw wrote Malaysian time as if it were UTC. */
 static long ahead;static final long MALAYSIA=28800000L;
 /** Programmes that are live at a fixed time here, by station: weekday mornings at six on the radio, the news at eight in the evening on TV. */
 private static final Map<String,String> LIVE=new HashMap<>();
 static{for(String[] x:new String[][]{{"era","3 pagi era"},{"sinar","pagi di sinar"},{"gegar","bro pagi gegar"},{"mix","mix breakfast with"},{"hitz","hitz morning crew with"},{"lite","the lite breakfast with"},{"tv1","berita perdana"},{"tv3","buletin utama"}})LIVE.put(x[0],x[1]);}
 /** 1 when such a programme begins at its hour by Malaysian time, 2 when at that hour by UTC, else 0: repeats, other names and other stations tell nothing. */
 static int says(String key,String start,String title){
  String name=LIVE.get(key),t=title.toLowerCase(Locale.US).replaceFirst("^\\(l\\) *","");if(name==null||!t.startsWith(name))return 0;
  boolean tv=key.startsWith("tv");String at=start.substring(8,12);
  if(at.equals(tv?"2000":"0600"))return tv||weekday(start)?1:0;
  // Six on Monday morning is ten on Sunday evening.
  return at.equals(tv?"1200":"2200")&&(tv||weekday(utc(time(start)+MALAYSIA)))?2:0;
 }
 private static long time(String s){try{return new SimpleDateFormat("yyyyMMddHHmmss Z",Locale.US).parse(s).getTime();}catch(java.text.ParseException e){return 0;}}
 private static boolean weekday(String s){Calendar c=Calendar.getInstance(TimeZone.getTimeZone("UTC"));c.setTimeInMillis(time(s));int d=c.get(Calendar.DAY_OF_WEEK);return d!=Calendar.SATURDAY&&d!=Calendar.SUNDAY;}
 /** One station has one say, and none when it contradicts itself. Three must say Malaysian time and not one UTC; else the label is believed. */
 static long ahead(Map<String,Integer> said){
  int here=0;for(int v:said.values()){if(v==2)return 0;if(v==1)here++;}
  return here>=3?MALAYSIA:0;
 }
 static String key(String t){return t.toLowerCase(Locale.US).replaceAll(" hd$|^thr |fm$|[^a-z0-9]","").replace("ntv7didiktv","ntv7").replace("bloombergasia","bloombergtv");}
 static String utc(long now){
    SimpleDateFormat df=new SimpleDateFormat("yyyyMMddHHmmss Z",Locale.US);
    df.setTimeZone(TimeZone.getTimeZone("UTC"));return df.format(new Date(now));
 }
 static final long PARSE=3600000L, FRESH=43200000L, RETRY=1800000L;
 // Own thread: a slow guide download must not hold up stream failover on the shared pool.
 static final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
 static long lastTry;
 /** Twice a day at most, half an hour between failures, and never for radio on metered data. */
 static boolean download(boolean exists,long age,boolean radio,boolean metered,long sinceTry){
  if(radio&&metered)return false;
  if(exists&&age>=0&&age<FRESH)return false;
  return sinceTry<0||sinceTry>=RETRY;
 }
 static boolean metered(android.content.Context c){
  try{return ((android.net.ConnectivityManager)c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)).isActiveNetworkMetered();}
  catch(RuntimeException e){return true;}
 }
 static synchronized String lookup(android.content.Context c,Item x){
  long now=System.currentTimeMillis();
  File cache=new File(c.getCacheDir(),"epg_MY.xml.gz");
  long tick=android.os.SystemClock.elapsedRealtime();
  boolean fetched=false;
  if(download(cache.isFile(),now-cache.lastModified(),x.k==0,metered(c),lastTry==0?-1:tick-lastTry)){
   lastTry=tick;
   File temp=new File(c.getCacheDir(),"epg.part");
   try{
    byte[] zipped=get("https://epg.pw/xmltv/epg_MY.xml.gz",5000000);
    try(OutputStream out=new FileOutputStream(temp)){out.write(zipped);}
    fetched=install(temp,cache,now);
   }catch(Exception ignored){}finally{temp.delete();}
  }
  if(fetched)until=now+PARSE;
  else if(now>=until){
   until=now+PARSE;
   if(cache.isFile())try(InputStream in=new java.util.zip.GZIPInputStream(new BufferedInputStream(new FileInputStream(cache)))){
    parse(in,now);
   }catch(Exception broken){cache.delete();}
  }
  return at(key(x.t),utc(now+ahead));
 }
 /** Replaces the cache only when the download is complete and holds current programmes. */
 static boolean install(File temp,File cache,long now){
  try(InputStream in=new java.util.zip.GZIPInputStream(new BufferedInputStream(new FileInputStream(temp)))){
   if(!parse(in,now))return false;
  }catch(Exception broken){return false;}
  return temp.renameTo(cache);
 }
 static String at(String key,String utc){
  List<String[]> a=schedule.get(key);
  if(a!=null)for(String[] e:a)if(e[0].compareTo(utc)<=0&&e[1].compareTo(utc)>0)return e[2];
  return "";
 }
 static boolean parse(InputStream in,long now)throws Exception{
  Map<String,String> ids=new HashMap<>();
  Map<String,List<String[]>> next=new HashMap<>();Map<String,Integer> said=new HashMap<>();
  Pattern channel=Pattern.compile("<channel id=\"(\\d+)\"");
  Pattern prog=Pattern.compile("<programme channel=\"(\\d+)\" start=\"([^\"]+)\" stop=\"([^\"]+)\"");
  BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"));
  String line,id="",key=null,start="",end="",low=utc(now),high=utc(now+MALAYSIA+7200000);int size=0,open=0;boolean closed=false;
  while((line=reader.readLine())!=null){
   if((size+=line.length())>32000000)throw new IOException("EPG size");
   line=line.trim();
   if(line.isEmpty())continue;
   closed=line.endsWith("</tv>");
   if(line.contains("<programme "))open++;
   if(line.contains("</programme>"))open--;
   if(line.startsWith("<channel ")){Matcher m=channel.matcher(line);if(m.find())id=m.group(1);}
   else if(line.startsWith("<display-name")&&line.contains("</display-name>"))ids.put(id,key(line.substring(line.indexOf('>')+1,line.lastIndexOf('<'))));
   else if(line.startsWith("<programme ")){
    key=null;Matcher m=prog.matcher(line);if(!m.find())continue;
    start=m.group(2);end=m.group(3);
    if(start.endsWith("+0000")&&end.endsWith("+0000")&&start.length()==20)key=ids.get(m.group(1));
   }else if(key!=null&&line.startsWith("<title")&&line.contains("</title>")){
    String t=line.substring(line.indexOf('>')+1,line.lastIndexOf('<')).replace("&amp;","&").replace("&#39;","'");
    int v=says(key,start,t);if(v!=0){Integer w=said.get(key);said.put(key,w==null?v:w|v);}
    if(start.compareTo(high)<0&&end.compareTo(low)>0){if(!next.containsKey(key))next.put(key,new ArrayList<>());
    next.get(key).add(new String[]{start,end,t});}key=null;
   }
  }
  // XML that stops early must not replace a complete guide.
  if(!closed||open!=0||next.isEmpty())return false;
  schedule.clear();schedule.putAll(next);ahead=ahead(said);return true;
 }
}
