package my.sonar.raya;
import java.util.*;
import java.io.*;
import org.json.*;
final class Times{
 static final TimeZone MY=TimeZone.getTimeZone("Asia/Kuala_Lumpur");
 static final String[] keys={"fajr","syuruk","dhuhr","asr","maghrib","isha"};
 static final String[] months={"jan","feb","mac|mar","apr","mei|may","jun","jul","ogo|aug","sep","okt|oct","nov","dis|dec"};
 static Calendar now(){return Calendar.getInstance(MY,Locale.US);}
 static JSONObject row(String raw,String code,Calendar date)throws Exception{
  JSONObject data=new JSONObject(raw);
  if(!code.equals(data.getString("zone")))throw new IOException("zone");
  JSONArray rows=data.getJSONArray("prayerTime");
  for(int i=0;i<rows.length();i++){
   JSONObject row=rows.getJSONObject(i);String[] d=row.getString("date").toLowerCase(Locale.US).split("-");
   if(d.length!=3||Integer.parseInt(d[0])!=date.get(5)||!d[1].matches(months[date.get(2)])||Integer.parseInt(d[2])!=date.get(1))continue;
   return row;
  }throw new IOException("date");
 }
 static String[] read(String raw,String code,Calendar date)throws Exception{
   JSONObject row=row(raw,code,date);
   String[] out=new String[6];
   for(int j=0;j<6;j++){
    String t=row.getString(keys[j]);
    if(!t.matches("([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?"))throw new IOException("time");
    out[j]=t.substring(0,5);
    if(j>0&&out[j-1].compareTo(out[j])>=0)throw new IOException("sequence");
   }return out;
 }
 static Calendar nextMonth(Calendar now){
  Calendar next=(Calendar)now.clone();next.set(5,1);next.add(2,1);return next;
 }
 /** Adds a complete, validated following month from the same zone. Throws rather than keep partial data. */
 static String join(String month,String source,String code,Calendar next)throws Exception{
  JSONObject data=new JSONObject(month);
  if(!code.equals(data.getString("zone")))throw new IOException("zone");
  JSONArray rows=data.getJSONArray("prayerTime");
  Calendar day=(Calendar)next.clone();
  for(int d=1,last=next.getActualMaximum(5);d<=last;d++){
   day.set(5,d);read(source,code,day);rows.put(row(source,code,day));
  }
  return data.toString();
 }
 /** What comes next on a screen: Syuruk while Fajr lasts, as in the widget; else the next prayer, or -1 after Isha. */
 static int coming(String[] times,int minute){return minute>=PrayerMath.minutes(times[0])&&minute<PrayerMath.minutes(times[1])?1:next(times,minute);}
 static int next(String[] times,int minute){
  for(int j=0;j<times.length;j++)if(j!=1&&minute<Integer.parseInt(times[j].substring(0,2))*60+Integer.parseInt(times[j].substring(3)))return j;
  return -1;
 }
 /** Other zones within the given distance. District lines are approximate, so the user should confirm near them. */
 static String near(byte[] map,double lat,double lon,double metres)throws IOException{
  String own=locate(new ByteArrayInputStream(map),lat,lon);
  Set<String> found=new TreeSet<>();
  for(int ring=1;ring<=2;ring++)for(int i=0;i<12;i++){
   double angle=Math.PI*i/6,r=metres*ring/2/111320;
   String z=locate(new ByteArrayInputStream(map),lat+r*Math.cos(angle),lon+r*Math.sin(angle)/Math.cos(Math.toRadians(lat)));
   if(!z.isEmpty()&&!z.equals(own))found.add(z);
  }
  return String.join(", ",found);
 }
 static String locate(InputStream source,double lat,double lon)throws IOException{
  double px=lon*1e6,py=lat*1e6;
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(source))){
   for(String zone=in.readUTF();!zone.isEmpty();zone=in.readUTF()){
    boolean inside=false;
    for(int r=in.readInt();r>0;r--){
     int n=in.readInt();double x=in.readInt(),y=in.readInt();
     for(int i=1;i<n;i++){
      double a=in.readInt(),b=in.readInt();
      if((b>py)!=(y>py)&&px<(x-a)*(py-b)/(y-b)+a)inside=!inside;
      x=a;y=b;
     }
    }if(inside)return zone;
   }
  }return "";
 }
}
