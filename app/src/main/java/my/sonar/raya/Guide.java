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
 static final long MALAYSIA=28800000L;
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
 /**
  * What +0000 means in this guide. In December 2026 epg.pw wrote Malaysian time as if it were UTC. That is believed only when
  * three stations say so, TV and radio among them, each on two days, and none shows a programme at its hour in UTC:
  * names alone may be repeats. MALAYSIA then, 0 when the label is right or nobody says anything, and -1 when they contradict
  * each other or too few say so: no programme is better than one of eight hours before.
  */
 static long ahead(Map<String,Set<String>> here,boolean utc){
  int tv=0,radio=0;for(Map.Entry<String,Set<String>> e:here.entrySet())if(e.getValue().size()>1){if(e.getKey().startsWith("tv"))tv++;else radio++;}
  if(tv>0&&radio>0&&tv+radio>2)return utc?-1:MALAYSIA;
  return utc||here.isEmpty()?0:-1;
 }
 /** Milliseconds east of Greenwich, from "20261230160000 +0800"; null when it is not such a time. */
 private static Long zone(String s){
  if(!s.matches("\\d{14} [+-]\\d{4}"))return null;
  long ms=(Integer.parseInt(s.substring(16,18))*60L+Integer.parseInt(s.substring(18,20)))*60000;return s.charAt(15)=='-'?-ms:ms;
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
 /** What carries the internet now, and apart from that whether Android counts it as metered: a phone's hotspot is Wi-Fi and metered. */
 static String network(android.content.Context c){
  boolean ms=Library.ms;String by=ms?"tiada rangkaian":"no network";
  try{
   android.net.ConnectivityManager m=(android.net.ConnectivityManager)c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);boolean cell=false,wifi=false,wire=false,any=false,metered=true;
   if(android.os.Build.VERSION.SDK_INT>=23){
    android.net.NetworkCapabilities n=m.getNetworkCapabilities(m.getActiveNetwork());
    if(n!=null){any=true;metered=!n.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED);cell=n.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR);wifi=n.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);wire=n.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET);}
   }else{
    android.net.NetworkInfo n=m.getActiveNetworkInfo();if(n!=null){any=true;metered=m.isActiveNetworkMetered();int t=n.getType();cell=t==android.net.ConnectivityManager.TYPE_MOBILE;wifi=t==android.net.ConnectivityManager.TYPE_WIFI;wire=t==android.net.ConnectivityManager.TYPE_ETHERNET;}
   }
   if(!any)return by;
   by=cell&&wifi?"Wi-Fi + "+(ms?"data mobile":"mobile data"):cell?ms?"data mobile":"mobile data":wifi?"Wi-Fi":wire?"Ethernet":ms?"rangkaian lain":"another network";
   return by+(metered?ms?" (bermeter)":" (metered)":ms?" (tak bermeter)":" (not metered)");
  }catch(RuntimeException none){return ms?"rangkaian tak diketahui":"network not known";}
 }
 /** Android's Data Saver is on and this is mobile data. Without it nothing is spared: the owner wants lyrics on time in the car. */
 static boolean saving(android.content.Context c){
  try{return android.os.Build.VERSION.SDK_INT>=24&&metered(c)&&((android.net.ConnectivityManager)c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)).getRestrictBackgroundStatus()!=android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED;}
  catch(RuntimeException none){return false;}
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
  return at(key(x.t),utc(now));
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
  Map<String,List<String[]>> next=new HashMap<>();Map<String,Set<String>> here=new HashMap<>();boolean label=false;Map<Long,String[]> window=new HashMap<>();
  Pattern channel=Pattern.compile("<channel id=\"(\\d+)\"");
  Pattern prog=Pattern.compile("<programme channel=\"(\\d+)\" start=\"([^\"]+)\" stop=\"([^\"]+)\"");
  BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"));
  String line,id="",key=null,start="",end="";Long zone=null;int size=0,open=0;boolean closed=false;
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
    zone=zone(start);if(zone!=null&&zone.equals(zone(end)))key=ids.get(m.group(1));
   }else if(key!=null&&line.startsWith("<title")&&line.contains("</title>")){
    String t=line.substring(line.indexOf('>')+1,line.lastIndexOf('<')).replace("&amp;","&").replace("&#39;","'");
    if(zone==0){int v=says(key,start,t);if(v==2)label=true;if(v==1){Set<String> d=here.get(key);if(d==null)here.put(key,d=new HashSet<>());d.add(start.substring(0,8));}}
    // Compared as it is written: another zone's clock is that much ahead. +0000 may be Malaysian time.
    String[] w=window.get(zone);if(w==null)window.put(zone,w=new String[]{utc(now+zone),utc(now+zone+7200000+(zone==0?MALAYSIA:0))});
    if(start.substring(0,14).compareTo(w[1].substring(0,14))<0&&end.substring(0,14).compareTo(w[0].substring(0,14))>0){if(!next.containsKey(key))next.put(key,new ArrayList<>());
    next.get(key).add(new String[]{start,end,t,zone.toString()});}key=null;
   }
  }
  // XML that stops early must not replace a complete guide.
  if(!closed||open!=0||next.isEmpty())return false;
  long ahead=ahead(here,label);
  for(List<String[]> l:next.values())for(Iterator<String[]> i=l.iterator();i.hasNext();){
   String[] e=i.next();long off=Long.parseLong(e[3]);if(off==0){if(ahead<0){i.remove();continue;}off=ahead;}
   if(off!=0){e[0]=utc(time(e[0].substring(0,14)+" +0000")-off);e[1]=utc(time(e[1].substring(0,14)+" +0000")-off);}
  }
  schedule.clear();schedule.putAll(next);return true;
 }
}
