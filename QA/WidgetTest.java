package my.sonar.raya;
import java.util.*;
import java.nio.file.*;
public class WidgetTest{
 static long at(int y,int mo,int d,int h,int m){Calendar c=Calendar.getInstance(Times.MY,Locale.US);c.clear();c.set(y,mo-1,d,h,m);return c.getTimeInMillis();}
 public static void main(String[] a)throws Exception{
  String dec=Files.readString(Path.of("QA/fixtures/KDH04.json")),jan=Files.readString(Path.of("QA/fixtures/KDH04-2027-01.json"));
  Calendar d=Times.now();d.setTimeInMillis(at(2026,12,31,12,0));
  String both=Times.join(dec,jan,"KDH04",Times.nextMonth(d));
  int n=0;
  for(long now=at(2026,12,1,0,0)+17000,end=at(2027,1,31,20,0);now<end;now+=60000,n++){
   WidgetPlan p=WidgetPlan.of(both,"KDH04",now);PrayerPlan.Event e=PrayerPlan.next(both,"KDH04",now,1);
   assert p.nextAt==e.at:"must agree with the prayer alerts";
   assert WidgetPlan.en[p.next].equals(e.label(false,1));
   assert p.wake>now&&p.wake<=now+WidgetPlan.TICK&&p.wake<=p.nextAt&&p.wake<=WidgetPlan.midnight(now);
   assert p.travel()>=0&&p.travel()<=1&&p.dark()>=0&&p.dark()<=1;
   for(int c:p.sky())assert c>>>24==255;
   assert !p.hijri.isEmpty()&&!p.imsak.isEmpty()&&!p.dhuha.isEmpty();
  }
  System.out.println("PASS widget agrees with prayer alerts for "+n+" minutes across New Year");
  WidgetPlan p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,14,52));
  assert p.next==3&&p.nextAt==at(2026,12,26,16,41)&&p.entered<0&&p.hijri(true).equals("16 Rejab 1448H");
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,16,41));assert p.entered==3&&p.next==4&&p.wake==at(2026,12,26,16,51);
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,16,51));assert p.entered<0;
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,23,55));assert p.tomorrow&&p.next==0&&p.nextAt==at(2026,12,27,6,10)&&p.wake==at(2026,12,27,0,0);
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,31,21,0));assert p.nextAt==0&&p.times[0].isEmpty():"no guessed Fajr without next month";
  for(String[] bad:new String[][]{{dec,"KDH03"},{jan,"KDH04"},{"","KDH04"},{dec,""}}){
   boolean refused=false;try{WidgetPlan.of(bad[0],bad[1],at(2026,12,26,12,0));}catch(Exception ok){refused=true;}
   assert refused:"wrong zone, month or empty data must show no times";
  }
  System.out.println("PASS widget entry notice, midnight, month end, and refusal of wrong or missing timetables");
 }
}
