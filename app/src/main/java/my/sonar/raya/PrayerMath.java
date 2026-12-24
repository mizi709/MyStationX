package my.sonar.raya;
import java.util.Locale;
final class PrayerMath {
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
