package my.sonar.raya;
import java.util.*;
import org.json.*;

final class PrayerPlan {
 static final String[] names={"imsak","fajr","dhuhr","asr","maghrib","isha"};
 static final String[] en={"Imsak","Fajr","Dhuhr","Asr","Maghrib","Isha"};
 static final String[] bm={"Imsak","Subuh","Zohor","Asar","Maghrib","Isyak"};
 static final class Event{
  final int id;final long at;
  Event(int id,long at){this.id=id;this.at=at;}
  String label(boolean ms,int flags){
   if(id==6)return ms?"Imsak • Subuh":"Imsak • Fajr";
   if(id==4&&(flags&4)!=0)return (flags&1)!=0?(ms?"Maghrib • Buka puasa":"Maghrib • Iftar"):(ms?"Buka puasa":"Iftar");
   return (ms?bm:en)[id];
  }
 }
 static final long REFRESH=21600000L,PAUSE=900000L;
 /** One background sync decision for every caller. A failed try blocks another for 15 minutes, even when forced. */
 static boolean due(long now,long updated,long tried,boolean force){
  long age=now-updated,rest=now-tried;
  return (force||age<0||age>REFRESH)&&(rest<0||rest>=PAUSE);
 }
 static final long LATE=900000L;
 /**
  * The newest alert that has come due after "done" and is less than 15 minutes old, or null. When a late alarm covers
  * two alerts, such as Imsak and Fajr, only the newer one is still true.
  */
 static Event due(String raw,String zone,long now,long done,int flags)throws Exception{
  Event last=null;
  for(Event e=next(raw,zone,Math.max(done,now-LATE),flags);e!=null&&e.at<=now;e=next(raw,zone,e.at,flags))last=e;
  if(last!=null&&last.id==0){
   // Imsak ends when Fajr begins, also for someone who has Fajr alerts turned off.
   Event fajr=next(raw,zone,last.at-1,1);
   if(fajr==null||fajr.at<=now&&(fajr.at>last.at||now-last.at>=60000L))return null;
  }
  return last;
 }
 static Event next(String raw,String zone,long after,int flags)throws Exception{
  if(flags==0||zone.isEmpty())return null;
  Calendar date=Calendar.getInstance(Times.MY,Locale.US);date.setTimeInMillis(after);
  for(int d=0;d<2;d++,date.add(Calendar.DAY_OF_MONTH,1)){
   JSONObject row;
   try{row=Times.row(raw,zone,date);}catch(Exception missing){continue;}
   String[] verified=Times.read(raw,zone,date);
   int[] ix={-1,0,2,3,4,5};
   for(int i=0;i<6;i++){
    if(i==0?(flags&2)==0:((flags&1)==0&&(i!=4||(flags&4)==0)))continue;
    String t=i==0?row.optString("imsak"):verified[ix[i]];
    if(!t.matches("([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?"))continue;
    if(i==0&&PrayerMath.minutes(t)>PrayerMath.minutes(verified[0]))continue;
    date.set(11,PrayerMath.minutes(t)/60);date.set(12,PrayerMath.minutes(t)%60);date.set(13,0);date.set(14,0);
    if(date.getTimeInMillis()>after)return new Event(i==0&&(flags&1)!=0&&PrayerMath.minutes(t)==PrayerMath.minutes(verified[0])?6:i,date.getTimeInMillis());
   }
  }
  return null;
 }
}
