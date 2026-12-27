package my.sonar.raya;
import java.util.*;
import org.json.*;
/** What the prayer widget shows at one moment. Every time comes from a validated JAKIM row for that date. */
final class WidgetPlan{
 static final long MINUTE=60000L,TICK=15*MINUTE,ENTERED=10*MINUTE;
 static final String[] bm={"Subuh","Syuruk","Zohor","Asar","Maghrib","Isyak"},en={"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha"};
 static final String[] daysBm={"Ahad","Isnin","Selasa","Rabu","Khamis","Jumaat","Sabtu"},daysEn={"Sun","Mon","Tue","Wed","Thu","Fri","Sat"};
 static final String[] monthsBm={"Jan","Feb","Mac","Apr","Mei","Jun","Jul","Ogo","Sep","Okt","Nov","Dis"},monthsEn={"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
 static final String[] hijriBm={"Muharam","Safar","Rabiulawal","Rabiulakhir","Jamadilawal","Jamadilakhir","Rejab","Syaaban","Ramadan","Syawal","Zulkaedah","Zulhijah"};
 static final String[] hijriEn={"Muharram","Safar","Rabi al-Awwal","Rabi al-Thani","Jumada al-Ula","Jumada al-Akhirah","Rajab","Shaaban","Ramadan","Shawwal","Dhul Qadah","Dhul Hijjah"};
 /** Always one date: today's. Tomorrow's Fajr after Isha is only in nextTime. */
 String[] times;String nextTime="";
 /** From Fajr to Syuruk "next" is Syuruk, when Fajr ends. It is not a prayer and has no alert. */
 boolean fajr;
 int next,entered=-1,minute,hijriDay;
 long nextAt;
 /** wake: any redraw, such as moving the sun. turn: the next prayer, Syuruk or midnight, when the content becomes wrong. */
 long wake,turn;
 boolean tomorrow;
 String imsak="",dhuha="",hijri="";
 int[] marks;
 static long at(Calendar day,String time){
  Calendar c=(Calendar)day.clone();int m=PrayerMath.minutes(time);
  c.set(11,m/60);c.set(12,m%60);c.set(13,0);c.set(14,0);return c.getTimeInMillis();
 }
 static long midnight(long now){
  Calendar c=Calendar.getInstance(Times.MY,Locale.US);c.setTimeInMillis(now);
  c.set(11,0);c.set(12,0);c.set(13,0);c.set(14,0);c.add(5,1);return c.getTimeInMillis();
 }
 /** Next redraw when there is nothing valid to show. */
 static long retry(long now){return Math.min(now+TICK,midnight(now));}
 static WidgetPlan of(String raw,String zone,long now)throws Exception{
  Calendar day=Calendar.getInstance(Times.MY,Locale.US);day.setTimeInMillis(now);
  WidgetPlan p=new WidgetPlan();
  p.times=Times.read(raw,zone,day);JSONObject row=Times.row(raw,zone,day);
  p.minute=day.get(11)*60+day.get(12);
  p.marks=new int[6];for(int i=0;i<6;i++)p.marks[i]=PrayerMath.minutes(p.times[i]);
  p.fajr=p.minute>=p.marks[0]&&p.minute<p.marks[1];p.next=p.fajr?1:Times.next(p.times,p.minute);
  p.wake=retry(now);p.turn=midnight(now);
  if(p.next<0){
   p.next=0;p.tomorrow=true;
   Calendar after=(Calendar)day.clone();after.add(5,1);
   try{String dawn=Times.read(raw,zone,after)[0];p.nextTime=dawn;p.nextAt=at(after,dawn);}
   catch(Exception missing){}
  }else{p.nextTime=p.times[p.next];p.nextAt=at(day,p.nextTime);}
  if(p.nextAt>0){p.wake=Math.min(p.wake,p.nextAt);p.turn=Math.min(p.turn,p.nextAt);}
  for(int i=0;i<6;i++){
   if(i==1)continue;
   long since=now-at(day,p.times[i]);
   if(since>=0&&since<ENTERED){p.entered=i;p.wake=Math.min(p.wake,now-since+ENTERED);}
  }
  String clock="([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?",v=row.optString("imsak");
  if(v.matches(clock)&&PrayerMath.minutes(v)<=p.marks[0])p.imsak=v.substring(0,5);
  v=row.optString("dhuha");
  if(v.matches(clock)&&PrayerMath.minutes(v)>=p.marks[1]&&PrayerMath.minutes(v)<p.marks[2])p.dhuha=v.substring(0,5);
  v=row.optString("hijri");
  if(v.matches("1[0-9]{3}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|30)")){p.hijri=v;p.hijriDay=Integer.parseInt(v.substring(8));}
  return p;
 }
 String hijri(boolean ms){
  return hijri.isEmpty()?"":hijriDay+" "+(ms?hijriBm:hijriEn)[Integer.parseInt(hijri.substring(5,7))-1]+" "+hijri.substring(0,4)+"H";
 }
 static String date(long now,boolean ms){
  Calendar c=Calendar.getInstance(Times.MY,Locale.US);c.setTimeInMillis(now);
  return (ms?daysBm:daysEn)[c.get(7)-1]+", "+c.get(5)+" "+(ms?monthsBm:monthsEn)[c.get(2)]+" "+c.get(1);
 }
 boolean day(){return minute>=marks[1]&&minute<marks[4];}
 /** Position on the arc from 0 to 1: the sun from Syuruk to Maghrib, the moon from Maghrib to Syuruk. */
 double travel(){
  if(day())return (minute-marks[1])/(double)(marks[4]-marks[1]);
  int length=1440-marks[4]+marks[1];
  return ((minute-marks[4]+1440)%1440)/(double)length;
 }
 static final int[][] SKY={
  {0xff070b1f,0xff17204a},{0xff1a1a4d,0xff5a3a78},{0xff33407f,0xffb0574f},{0xff1a5590,0xff2f77a8},
  {0xff14549a,0xff2d76b2},{0xff1d5488,0xff7a6a52},{0xff3b3a74,0xffb2562c},{0xff2b1f56,0xff8a3a52}};
 /** Top and bottom sky colours, interpolated between today's real prayer times. */
 int[] sky(){
  int[] when={0,marks[0]-25,marks[0]+15,marks[1],marks[1]+50,marks[2],marks[3]+30,marks[4]-25,marks[4]+8,marks[5],1440};
  int[] tone={0,0,1,2,3,4,5,6,7,0,0};
  int i=0;while(i<9&&minute>=when[i+1])i++;
  double f=when[i+1]<=when[i]?0:Math.max(0,Math.min(1,(minute-when[i])/(double)(when[i+1]-when[i])));
  return new int[]{mix(SKY[tone[i]][0],SKY[tone[i+1]][0],f),mix(SKY[tone[i]][1],SKY[tone[i+1]][1],f)};
 }
 static int mix(int a,int b,double f){
  int out=0;
  for(int s=0;s<32;s+=8){int x=a>>>s&255,y=b>>>s&255;out|=(int)Math.round(x+(y-x)*f)<<s;}
  return out;
 }
 /** 1 in full night, 0 in daylight. */
 double dark(){
  if(minute<marks[0]||minute>=marks[5])return 1;
  if(minute<marks[1])return 1-(minute-marks[0])/(double)(marks[1]-marks[0]);
  return minute<marks[4]?0:(minute-marks[4])/(double)(marks[5]-marks[4]);
 }
}
