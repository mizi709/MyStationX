package my.sonar.raya;
import java.util.*;
import static my.sonar.raya.Library.*;
/** Official e-Solat timetable. Near month end it also holds next month, so 1st day times survive a missed sync. */
final class PrayerFetch {
 static final String API="https://www.e-solat.gov.my/index.php?r=esolatApi/takwimsolat&zone=";
 static String month(String zone,String previous)throws Exception{
  Calendar now=Times.now();
  String data=new String(get(API+zone+"&period=month",80000),"UTF-8");
  Times.read(data,zone,now);
  if(now.getActualMaximum(5)-now.get(5)>=7)return data;
  Calendar next=Times.nextMonth(now);
  try{
   String form=String.format(Locale.US,"datestart=%1$tY-%1$tm-01&dateend=%1$tY-%1$tm-%2$02d",next,next.getActualMaximum(5));
   return Times.join(data,new String(post(API+zone+"&period=duration",form,80000),"UTF-8"),zone,next);
  }catch(Exception unavailable){}
  try{return Times.join(data,previous,zone,next);}catch(Exception none){return data;}
 }
}
