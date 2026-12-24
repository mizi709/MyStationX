package my.sonar.raya;
import java.util.*;
import java.time.*;
import java.time.format.*;
public class PrayerTest {
 public static void main(String[] args){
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
