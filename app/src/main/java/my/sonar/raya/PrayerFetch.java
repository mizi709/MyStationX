package my.sonar.raya;
import java.util.*;
import static my.sonar.raya.Library.*;
/** Official e-Solat timetable. Near month end it also holds next month, so 1st day times survive a missed sync. */
final class PrayerFetch {
 interface Net { String read(String url,String form)throws Exception; }
 static final String API="https://www.e-solat.gov.my/index.php?r=esolatApi/takwimsolat&zone=";
 static String month(String zone,String previous)throws Exception{
  return month(zone,previous,Times.now(),(url,form)->{
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   return new String(form==null?get(url,80000):post(url,form,80000),"UTF-8");
  });
 }
 static String month(String zone,String previous,Calendar now,Net net)throws Exception{
  String data=null;
  // The weekly endpoint is a fallback for when the monthly one fails. Both must match the zone and today.
  for(String period:new String[]{"month","week"})try{
   String reply=net.read(API+zone+"&period="+period,null);
   Times.read(reply,zone,now);data=reply;break;
  }catch(Exception unavailable){
   // A saved month that still covers today is better than one week.
   if(period.equals("week")||covers(previous,zone,now))throw unavailable;
  }
  if(now.getActualMaximum(5)-now.get(5)>=7)return data;
  Calendar next=Times.nextMonth(now);
  try{
   String form=String.format(Locale.US,"datestart=%1$tY-%1$tm-01&dateend=%1$tY-%1$tm-%2$02d",next,next.getActualMaximum(5));
   return Times.join(data,net.read(API+zone+"&period=duration",form),zone,next);
  }catch(Exception unavailable){}
  try{return Times.join(data,previous,zone,next);}catch(Exception none){return data;}
 }
 static boolean covers(String saved,String zone,Calendar day){
  try{Times.read(saved,zone,day);return true;}catch(Exception none){return false;}
 }
}
