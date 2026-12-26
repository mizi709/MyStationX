package my.sonar.raya;
import java.util.*;
import org.json.*;
import java.time.*;
import java.time.format.*;
public class PrayerTest {
 /** Official JAKIM rows for 26 December 2026, checked against e-Solat on that day. */
 static void jakim()throws Exception{
  Calendar day=Calendar.getInstance(Times.MY,Locale.US);day.clear();day.set(2026,11,26,12,0);
  String[][] want={{"KDH04","06:10 07:23 13:19 16:41 19:13 20:28"},{"KDH01","06:13 07:25 13:21 16:42 19:13 20:28"},{"PLS01","06:12 07:27 13:21 16:42 19:13 20:28"}};
  for(String[] w:want){
   String raw=java.nio.file.Files.readString(java.nio.file.Path.of("QA/fixtures/"+w[0]+".json"));
   assert String.join(" ",Times.read(raw,w[0],day)).equals(w[1]):w[0];
   boolean mixed=false;try{Times.read(raw,"KDH03",day);}catch(java.io.IOException ok){mixed=true;}
   assert mixed:"a timetable for another zone must be refused";
  }
  System.out.println("PASS JAKIM timetable for KDH04, KDH01 and PLS01, and refusal of another zone");
  String dec=java.nio.file.Files.readString(java.nio.file.Path.of("QA/fixtures/KDH04.json")),jan=java.nio.file.Files.readString(java.nio.file.Path.of("QA/fixtures/KDH04-2027-01.json"));
  day.set(2026,11,31,21,0);Calendar next=Times.nextMonth(day);
  assert next.get(1)==2027&&next.get(2)==0&&next.get(5)==1;
  assert PrayerPlan.next(dec,"KDH04",day.getTimeInMillis(),1)==null;
  String both=Times.join(dec,jan,"KDH04",next);
  PrayerPlan.Event dawn=PrayerPlan.next(both,"KDH04",day.getTimeInMillis(),1);
  Calendar at1=Calendar.getInstance(Times.MY,Locale.US);at1.setTimeInMillis(dawn.at);
  assert dawn.id==1&&at1.get(1)==2027&&at1.get(2)==0&&at1.get(5)==1&&at1.get(11)==6&&at1.get(12)==13;
  assert String.join(" ",Times.read(both,"KDH04",day)).equals(String.join(" ",Times.read(dec,"KDH04",day)));
  assert Times.join(dec,both,"KDH04",next).equals(both):"a saved next month is reused when the refresh fails";
  for(String bad:new String[]{dec,"",jan.replace("KDH04","KDH01"),jan.replace("17-Jan-2027","17-Jan-2028"),jan.replaceFirst("\"fajr\":\"06","\"fajr\":\"16")}){
   boolean refused=false;try{Times.join(dec,bad,"KDH04",next);}catch(Exception ok){refused=true;}
   assert refused;
  }
  Calendar noon=(Calendar)day.clone();noon.set(2026,11,28,12,0);
  JSONObject w=new JSONObject(dec);JSONArray days=new JSONArray();
  for(int d=26;d<31;d++)days.put(w.getJSONArray("prayerTime").get(d));
  String week=w.put("prayerTime",days).toString();
  String[] seen={""};
  PrayerFetch.Net monthDown=(url,form)->{
   seen[0]+=url.replaceAll(".*period=","")+" ";
   if(url.endsWith("period=week"))return week;
   if(url.endsWith("period=duration")&&"datestart=2027-01-01&dateend=2027-01-31".equals(form))return jan;
   throw new java.io.IOException("HTTP 503");
  };
  String rescued=PrayerFetch.month("KDH04","",noon,monthDown);
  assert Times.read(rescued,"KDH04",noon)[0].equals("06:11")&&PrayerPlan.next(rescued,"KDH04",day.getTimeInMillis(),1).at==dawn.at;
  assert seen[0].equals("month week duration "):seen[0];
  boolean kept=false;try{PrayerFetch.month("KDH04",both,noon,monthDown);}catch(java.io.IOException ok){kept=true;}
  assert kept:"a saved month that covers today must not shrink to one week";
  for(String reply:new String[]{"<html>",week.replace("KDH04","KDH01"),week.replace("2026","2025")}){
   boolean refused=false;try{PrayerFetch.month("KDH04","",noon,(url,form)->reply);}catch(Exception ok){refused=true;}
   assert refused;
  }
  assert PrayerFetch.month("KDH04","",noon,(url,form)->{if(form!=null)throw new java.io.IOException();return dec;}).equals(dec);
  System.out.println("PASS weekly timetable when the monthly service fails, with zone and date checks");
  Calendar leap=Calendar.getInstance(Times.MY,Locale.US);leap.clear();leap.set(2027,0,31,12,0);
  assert Times.nextMonth(leap).get(2)==1&&Times.nextMonth(leap).getActualMaximum(5)==28;
  System.out.println("PASS 31 December to 1 January with official data, reuse offline, and refusal of partial, wrong zone or wrong year rows");
  byte[] map=java.nio.file.Files.readAllBytes(java.nio.file.Path.of("app/src/main/assets/areas.bin"));
  double[][] at={{5.70,100.70},{5.68,100.92},{6.12,100.37},{6.44,100.20},{3.14,101.69}};
  String[] zone={"KDH03","KDH04","KDH01","PLS01","WLY01"};
  for(int i=0;i<at.length;i++)assert Times.locate(new java.io.ByteArrayInputStream(map),at[i][0],at[i][1]).equals(zone[i]):zone[i];
  assert Times.near(map,5.70,100.70,3000).contains("KDH04"):Times.near(map,5.70,100.70,3000);
  assert Times.near(map,6.44,100.20,3000).isEmpty()&&Times.near(map,6.12,100.37,3000).isEmpty();
  assert !Times.near(map,5.70,100.70,3000).contains("KDH03");
  System.out.println("PASS zone lookup and named neighbours near a zone border");
 }
 public static void main(String[] args)throws Exception{
  jakim();
  PrayerMath.Alignment gate=new PrayerMath.Alignment();
  PrayerMath.Stability stable=new PrayerMath.Stability();
  for(int i=0;i<2000;i+=100)assert !stable.sample(i%200==0?359:1,3,true,i);
  assert stable.sample(0,3,true,2000);
  assert !stable.sample(0,1,true,2100);
  assert !stable.sample(1,3,false,2200);
  assert !stable.sample(Double.NaN,3,true,2300);
  System.out.println("PASS compass stability across true north and invalid sensor conditions");
  stable.reset();
  for(int i=0;i<5000;i+=100)assert !stable.sample(i%200==0?291:295,2,true,i);
  assert !stable.sample(295,2,true,6500);
  for(int i=6600;i<8500;i+=100)assert !stable.sample(295,2,true,i);
  assert stable.sample(295,2,true,8500);
  System.out.println("PASS calibration movement and sensor gap restart the two second check");
  assert !gate.sample(359,2,1,true,0);
  assert !gate.sample(359,1,0,true,150);
  assert !gate.sample(359,0,1,true,299);
  assert gate.sample(359,0,1,true,300)&&gate.confirmed;
  for(int i=301;i<3000;i+=60)assert !gate.sample(359,359,359,true,i);
  System.out.println("PASS north wrap, inclusive 3 degree edge, 300 ms dwell and one pulse on sustained alignment");
  for(int i=3000;i<=3400;i+=100)assert !gate.sample(359,4,4,true,i);
  for(int i=3500;i<=3900;i+=100)assert !gate.sample(359,359,359,true,i);
  assert gate.locked&&gate.confirmed;
  assert !gate.sample(359,7,7,true,4000);
  assert !gate.sample(359,7,7,true,4200);
  assert !gate.sample(359,359,359,true,4300)&&gate.locked;
  for(int i=4400;i<=4700;i+=100)assert !gate.sample(359,6,6,true,i);
  assert !gate.locked;
  for(int i=4800;i<5100;i+=100)assert !gate.sample(359,359,359,true,i);
  assert gate.sample(359,359,359,true,5100);
  System.out.println("PASS jitter, short departure and deliberate 7 degree re-arm");
  gate.reset();
  for(int i=0;i<=900;i+=100){
   assert !gate.sample(291,291,291,false,i);
   assert !gate.sample(Double.NaN,291,291,true,i);
   assert !gate.sample(291,Double.NaN,291,true,i);
   assert !gate.sample(291,291,Double.NaN,true,i);
   assert !gate.sample(291,291,298,true,i);
  }
  assert !gate.confirmed;
  assert !gate.sample(291,291,291,true,1000);
  assert !gate.sample(291,291,291,true,1400);
  assert !gate.sample(291,291,291,true,1550);
  gate.interrupt();
  assert !gate.sample(291,291,291,true,1700);
  assert !gate.sample(291,291,291,true,1850);
  assert gate.sample(291,291,291,true,2000);
  gate.interrupt();
  for(int i=2100;i<=2600;i+=100)assert !gate.sample(291,291,291,true,i);
  System.out.println("PASS invalid location, sensor dropout, raw heading disagreement, stale samples and lock retention");
  DateTimeFormatter f=DateTimeFormatter.ofPattern("h:mm a",Locale.US);
  for(int m=0;m<1440;m++){
   LocalTime t=LocalTime.of(m/60,m%60);
   assert PrayerMath.display(t.toString()).equals(t.format(f)):t;
  }
  System.out.println("PASS 1440 clock minutes including noon and midnight");
  for(double[] r:new double[][]{{6.4414,100.1986,291.042},{3.139,101.687,292.538},{5.98,116.07,290.618},{51.507,-.128,118.987},{-33.87,151.2,277.504},{40.71,-74,58.486}}){
   double b=PrayerMath.bearing(r[0],r[1]);
   assert Math.abs(b-r[2])<.001:b;
   System.out.println("PASS bearing "+Arrays.toString(r));
  }
  assert Double.isNaN(PrayerMath.bearing(21.4225,39.8262));
  assert Double.isNaN(PrayerMath.bearing(90,0));
  assert Double.isNaN(PrayerMath.bearing(0,-181));
  assert Double.isNaN(PrayerMath.bearing(Double.NaN,10));
  assert PrayerMath.delta(1,359)==2&&PrayerMath.delta(359,1)==-2;
  System.out.println("PASS invalid coordinates and north wrap");
 }
}
