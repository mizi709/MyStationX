package my.sonar.raya;
import static my.sonar.raya.Library.*;
import java.util.*;
import java.nio.*;
import org.json.*;

final class Smart {
 static final class Idle {
  long deadline;
  Object current;
  int minutes;
  void clear(){deadline=0;current=null;minutes=0;}
  boolean arm(long now,int delay,Object radio,boolean input){
   if(delay<=0||radio==null){clear();return false;}
   if(!input&&current==radio&&minutes==delay&&deadline!=0)return false;
   current=radio;minutes=delay;deadline=now+delay*60000L;return true;
  }
 }
 static boolean shouldPause(int mins,long delay,int type,boolean playing,boolean recovering){
  return mins>=1&&mins<=60&&delay>=0&&delay<60000&&type==0&&playing&&!recovering;
 }
 static boolean mayResume(int ticket,int version,int mins,long delay,boolean paused,boolean expired,boolean routeLost){
  return ticket==version&&mins>=1&&mins<=60&&delay>=0&&delay<120000&&paused&&!expired&&!routeLost;
 }
 static JSONArray recentSongs(JSONArray old,JSONObject row)throws Exception{
  JSONArray list=new JSONArray();
  Set<String> ids=new HashSet<>();
  Map<String,Long> seen=new HashMap<>();
  for(int i=-1;i<old.length()&&list.length()<50;i++){
   JSONObject entry=i<0?row:old.optJSONObject(i);
   if(entry==null||!ids.add(entry.optString("id")))continue;
   long time=entry.optLong("time");
   String station=key(entry.optString("station")),track=key(entry.optString("track"));
   if(!station.isEmpty()&&!track.isEmpty()&&time>0){
    String k=station+"|"+track;
    Long previous=seen.put(k,time);
    if(previous!=null&&Math.abs(previous-time)<=600000L)continue;
   }
   list.put(entry);
  }
  return list;
 }
 static int paneHeight(int width,int height,boolean tv){
  if(height>=640)return tv||width>=755?160:164;
  if(width>=440)return height<460?72:104;
  return 106;
 }
 static List<Item> picks(List<Item> base,List<Item> fav,List<Item> recent,String last){
  Map<String,Integer> groups=new HashMap<>(),langs=new HashMap<>();
  Set<String> known=new HashSet<>();known.add(last);
  for(List<Item> list:Arrays.asList(fav,recent)){
   int n=0;
   for(Item x:list)if(x.k==0){
    if(++n>15)break;
    int points=list==fav?3:1;
    known.add(x.id());add(groups,x.g,points);add(langs,x.l,points);
   }
  }
  List<Item> candidates=new ArrayList<>(),played=new ArrayList<>();
  for(Item x:base)if(x.k==0&&x.u.startsWith("https://"))(known.contains(x.id())?played:candidates).add(x);
  Collections.sort(candidates,(a,b)->Integer.compare(score(b,groups,langs),score(a,groups,langs)));
  candidates.addAll(played);return new ArrayList<>(candidates.subList(0,Math.min(8,candidates.size())));
 }
 static void add(Map<String,Integer> m,String k,int n){if(!k.isEmpty())m.put(k,points(m,k)+n);}
 static int points(Map<String,Integer> m,String k){Integer n=m.get(k);return n==null?0:n;}
 static int score(Item x,Map<String,Integer> g,Map<String,Integer> l){return points(g,x.g)*2+points(l,x.l)*3;}
 static String clean(String s){return s.trim().replaceAll("[\\p{Cntrl}]+"," ").replaceAll(" +"," ");}
 static String key(String s){return clean(s).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 static String[] song(String artist,String title){
  String a=clean(artist),t=clean(title);
  if(a.isEmpty()){
   String[] parts=t.split("\\s+[-–—•·]\\s+",2);if(parts.length!=2)return null;
   a=parts[0];t=parts[1];
  }
  if(a.length()>96||t.length()>120||key(a).isEmpty()||key(t).isEmpty()||t.contains("://")||a.contains("://"))return null;
  return new String[]{a,t};
 }
 static String cover(JSONArray rows,String[] pair){
  for(int i=0;i<rows.length();i++){
   JSONObject row=rows.optJSONObject(i);if(row==null)continue;
   String a=key(row.optString("artistName")),t=key(row.optString("trackName"));
   if(!(a.equals(key(pair[0]))&&t.equals(key(pair[1]))||a.equals(key(pair[1]))&&t.equals(key(pair[0]))))continue;
   String url=row.optString("artworkUrl100");
   if(url.matches("https://is[0-9]+(-ssl)?[.]mzstatic[.]com/[^ ]+"))return url;
  }
  return "";
 }
 static String larger(String url){
  return url.endsWith("/100x100bb.jpg")?url.replace("/100x100bb.jpg","/300x300bb.jpg"):url;
 }
 static long delay(long previous,long now){
  return previous<=0?0:Math.max(0,4000-(now-previous));
 }
 static boolean recoverDisplay(boolean keep,boolean selected,boolean desired,boolean busy,boolean ready,boolean suppressed){
  return keep&&selected&&desired&&!busy&&ready&&!suppressed;
 }
 static boolean expired(long deadline,long now){return deadline>0&&now>=deadline;}
 static boolean waitOffline(boolean connected,boolean enabled,long since,long now){
  return enabled&&!connected&&now>=since&&now-since<15*60000L;
 }
 /** Levels stations against each other. Slow enough not to follow words or beats; -6 dB at most. */
 static float gain(float old,float rms){
  if(rms<.02f)return old;
  float target=Math.max(.5f,Math.min(1f,.2f/rms));
  return old+(target-old)*(target<old?.06f:.012f);
 }
 static final class Level {
  volatile boolean enabled;
  volatile float rms;
  int frames;double sum;
  void clear(){rms=0;sum=0;frames=0;}
  void sample(ByteBuffer data,int rate,int channels){
   if(!enabled||rate<8000||channels<1||channels>16)return;
   int stride=channels*8;
   for(int i=data.position();i<=data.limit()-stride;i+=stride){
    for(int j=i;j<i+channels*2;j+=2){
     double x=((data.get(j)&255)|(data.get(j+1)<<8))/32768.0;
     sum+=x*x;
    }
    if(++frames>=rate/20){rms=(float)Math.sqrt(sum/(frames*channels));frames=0;sum=0;}
   }
  }
 }
}
