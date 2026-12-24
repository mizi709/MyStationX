package my.sonar.raya;
import java.util.Locale;
final class PrayerMath {
 static final class Stability {
  double reference;
  long start=-1,previous=-1;
  void reset(){start=previous=-1;}
  boolean sample(double value,int quality,boolean flat,long now){
   if(quality<2||!flat||Double.isNaN(value)||Double.isInfinite(value)){reset();return false;}
   if(start<0||previous>now||now-previous>300||Math.abs(delta(reference,value))>2){
    start=now;reference=value;
   }
   previous=now;return now-start>=2000;
  }
 }
 static final class Alignment {
  static final double WINDOW=3;
  long inside=-1,outside=-1,last=-1;
  boolean locked,confirmed;
  void interrupt(){inside=outside=last=-1;confirmed=false;}
  void reset(){interrupt();locked=false;}
  boolean sample(double target,double filtered,double raw,boolean valid,long now){
   double error=Math.abs(delta(target,filtered)),instant=Math.abs(delta(target,raw));
   if(!valid||Double.isNaN(error)||Double.isNaN(instant)){interrupt();return false;}
   if(last>=0&&(now<last||now-last>250))interrupt();
   last=now;
   if(error<=WINDOW&&instant<=WINDOW){
    outside=-1;
    if(inside<0)inside=now;
    confirmed=now-inside>=300;
    if(confirmed&&!locked){locked=true;return true;}
   }else{
    confirmed=false;inside=-1;
    if(error>=7&&instant>=7){
     if(outside<0)outside=now;
     if(now-outside>=300)locked=false;
    }else outside=-1;
   }
   return false;
  }
 }
 static String clock(int h,int m){
  return String.format(Locale.US,"%d:%02d %s",h%12==0?12:h%12,m,h<12?"AM":"PM");
 }
 static int minutes(String time){return Integer.parseInt(time.substring(0,2))*60+Integer.parseInt(time.substring(3,5));}
 static String display(String time){int value=minutes(time);return clock(value/60,value%60);}
 static double norm(double d){return (d%360+360)%360;}
 static double delta(double target,double heading){return norm(target-heading+180)-180;}
 static double bearing(double lat,double lon){
  if(!(Math.abs(lat)<90&&Math.abs(lon)<=180))return Double.NaN;
  double p=Math.toRadians(lat),k=Math.toRadians(21.4225),d=Math.toRadians(39.8262-lon);
  double x=Math.cos(p)*Math.sin(k)-Math.sin(p)*Math.cos(k)*Math.cos(d);
  double y=Math.sin(d)*Math.cos(k);
  if(Math.hypot(x,y)<1e-8)return Double.NaN;
  return norm(Math.toDegrees(Math.atan2(y,x)));
 }
}
