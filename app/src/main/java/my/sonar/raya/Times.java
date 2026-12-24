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
 static int next(String[] times,int minute){
  for(int j=0;j<times.length;j++)if(j!=1&&minute<Integer.parseInt(times[j].substring(0,2))*60+Integer.parseInt(times[j].substring(3)))return j;
  return -1;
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
