package my.sonar.raya;
import java.util.*;
import java.nio.file.*;
public class WidgetTest{
 static long at(int y,int mo,int d,int h,int m){Calendar c=Calendar.getInstance(Times.MY,Locale.US);c.clear();c.set(y,mo-1,d,h,m);return c.getTimeInMillis();}
 public static void main(String[] a)throws Exception{
  String dec=Files.readString(Path.of("QA/fixtures/KDH04.json")),jan=Files.readString(Path.of("QA/fixtures/KDH04-2027-01.json"));
  Calendar d=Times.now();d.setTimeInMillis(at(2026,12,31,12,0));
  String both=Times.join(dec,jan,"KDH04",Times.nextMonth(d));
  int n=0,dawn=0;
  for(long now=at(2026,12,1,0,0)+17000,end=at(2027,1,31,20,0);now<end;now+=60000,n++){
   WidgetPlan p=WidgetPlan.of(both,"KDH04",now);PrayerPlan.Event e=PrayerPlan.next(both,"KDH04",now,1);
   Calendar today=Times.now();today.setTimeInMillis(now);String[] t=Times.read(both,"KDH04",today);
   long fajr=WidgetPlan.at(today,t[0]),rise=WidgetPlan.at(today,t[1]);
   assert p.fajr==(now>=fajr&&now<rise);
   if(p.fajr){dawn++;assert p.next==1&&p.nextAt==rise&&p.nextTime.equals(t[1])&&!p.tomorrow&&e.at>rise:"Fajr ends at Syuruk";}
   else{assert p.nextAt==e.at:"must agree with the prayer alerts";assert WidgetPlan.en[p.next].equals(e.label(false,1));}
   assert p.turn==Math.min(p.nextAt,WidgetPlan.midnight(now))&&p.wake<=p.turn;
   Calendar c0=Times.now();c0.setTimeInMillis(now);assert Arrays.equals(p.times,Times.read(both,"KDH04",c0)):"the daily row must never mix dates";
   assert p.wake>now&&p.wake<=now+WidgetPlan.TICK&&p.wake<=p.nextAt&&p.wake<=WidgetPlan.midnight(now);
   assert p.travel()>=0&&p.travel()<=1&&p.dark()>=0&&p.dark()<=1;
   for(int c:p.sky())assert c>>>24==255;
   assert !p.hijri.isEmpty()&&!p.imsak.isEmpty()&&!p.dhuha.isEmpty();
  }
  assert dawn>62*60&&dawn<62*90:dawn;System.out.println("PASS Fajr counts down to Syuruk in "+dawn+" minutes, and never at another time");
  System.out.println("PASS widget agrees with prayer alerts for "+n+" minutes across New Year");
  WidgetPlan p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,14,52));
  assert p.next==3&&p.nextAt==at(2026,12,26,16,41)&&p.entered<0&&p.hijri(true).equals("16 Rejab 1448H");
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,16,41));assert p.entered==3&&p.next==4&&p.wake==at(2026,12,26,16,51);
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,16,51));assert p.entered<0;
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,26,23,55));assert p.tomorrow&&p.next==0&&p.nextAt==at(2026,12,27,6,10)&&p.wake==at(2026,12,27,0,0);
  p=WidgetPlan.of(dec,"KDH04",at(2026,12,31,21,0));assert p.nextAt==0&&p.nextTime.isEmpty()&&p.times[0].equals("06:12"):"no guessed Fajr without next month";
  p=WidgetPlan.of(both,"KDH04",at(2026,12,31,20,31));assert p.entered==5&&p.tomorrow&&p.times[0].equals("06:12")&&p.nextTime.equals("06:13")&&p.imsak.equals("06:02"):"31 December keeps its own Fajr";
  for(String[] bad:new String[][]{{dec,"KDH03"},{jan,"KDH04"},{"","KDH04"},{dec,""}}){
   boolean refused=false;try{WidgetPlan.of(bad[0],bad[1],at(2026,12,26,12,0));}catch(Exception ok){refused=true;}
   assert refused:"wrong zone, month or empty data must show no times";
  }
  // One millisecond either side of every change, against a table written here by hand.
  long[] day=new long[6];int[][] hm={{6,10},{7,23},{13,19},{16,41},{19,13},{20,28}};for(int i=0;i<6;i++)day[i]=at(2026,12,26,hm[i][0],hm[i][1]);
  long night=at(2026,12,27,0,0),dawnNext=at(2026,12,27,6,10);TreeSet<Long> when=new TreeSet<>(List.of(at(2026,12,26,0,0),at(2026,12,26,6,45),night-1));
  for(long x:new long[]{day[0],day[1],day[2],day[3],day[4],day[5],at(2026,12,26,6,0),day[0]+600000,day[5]+600000})for(int o=-1;o<2;o++)when.add(x+o);
  int edges=0;
  for(long t:when){
   p=WidgetPlan.of(dec,"KDH04",t);int next=0;while(next<6&&day[next]<=t)next++;boolean tomorrow=next==6;long target=tomorrow?dawnNext:day[next];
   int entered=-1;for(int i=0;i<6;i++)if(i!=1&&t>=day[i]&&t<day[i]+600000)entered=i;
   long wake=Math.min(Math.min(t+900000,night),target);if(entered>=0)wake=Math.min(wake,day[entered]+600000);
   String at="at "+(t-at(2026,12,26,0,0))+" ms";
   assert p.next==next%6&&p.tomorrow==tomorrow&&p.nextAt==target&&p.turn==Math.min(target,night)&&p.wake==wake&&p.entered==entered:at;
   assert p.fajr==(t>=day[0]&&t<day[1])&&p.nextTime.equals(new String[]{"06:10","07:23","13:19","16:41","19:13","20:28","06:10"}[next])&&p.times[0].equals("06:10")&&p.times[1].equals("07:23"):at;
   for(int flags=0;flags<8;flags++){
    PrayerPlan.Event e=PrayerPlan.next(dec,"KDH04",t,flags);
    assert e==null||e.at!=day[1]:"Syuruk has no alert";
    e=PrayerPlan.due(dec,"KDH04",t,t-1,flags);boolean now=(flags&1)!=0&&t!=day[1]&&Arrays.stream(day).anyMatch(x->x==t)||(flags&2)!=0&&t==at(2026,12,26,6,0)||(flags&4)!=0&&t==day[4];
    assert (e!=null)==now:at+" flags "+flags;
   }
   edges++;
  }
  for(String bad:new String[]{"06:05:00","13:30:00"}){
   org.json.JSONObject o=new org.json.JSONObject(dec);
   for(Object x:o.getJSONArray("prayerTime"))if(((org.json.JSONObject)x).getString("date").startsWith("26-"))((org.json.JSONObject)x).put("syuruk",bad);
   boolean refused=false;try{WidgetPlan.of(o.toString(),"KDH04",at(2026,12,26,6,45));}catch(Exception ok){refused=true;}
   assert refused:"times out of order must not be shown";
  }
  System.out.println("PASS "+edges+" moments within 1 ms of a change, all alert choices, no Syuruk alert");
  long d6=at(2026,12,26,6,0),d610=at(2026,12,26,6,10);
  assert PrayerPlan.due(dec,"KDH04",d6-1,0,3)==null&&PrayerPlan.due(dec,"KDH04",d6,0,3).id==0&&PrayerPlan.due(dec,"KDH04",d6,d6,3)==null;
  assert PrayerPlan.due(dec,"KDH04",d610+60000,0,3).id==1&&PrayerPlan.due(dec,"KDH04",d610+60000,d610,3)==null;
  assert PrayerPlan.due(dec,"KDH04",d610+PrayerPlan.LATE-1,0,1)!=null&&PrayerPlan.due(dec,"KDH04",d610+PrayerPlan.LATE,0,1)==null;
  assert PrayerPlan.due(dec,"KDH04",d610-1,0,2).id==0&&PrayerPlan.due(dec,"KDH04",d610,0,2)==null:"Imsak ends at Fajr even with Fajr alerts off";
  // Random wake-ups under 15 minutes apart, for two months: every alert is delivered once and in order.
  Random rnd=new Random(26);long done=at(2026,12,1,0,0),stop=at(2027,1,31,20,0);List<Long> got=new ArrayList<>(),all=new ArrayList<>();
  for(PrayerPlan.Event e=PrayerPlan.next(both,"KDH04",done,1);e!=null&&e.at<stop;e=PrayerPlan.next(both,"KDH04",e.at,1))all.add(e.at);
  for(long t=done;t<stop+PrayerPlan.LATE;t+=1+rnd.nextInt((int)PrayerPlan.LATE-1)){PrayerPlan.Event e=PrayerPlan.due(both,"KDH04",t,done,1);if(e!=null&&e.at<stop){got.add(e.at);done=e.at;}}
  assert got.equals(all)&&all.size()==309:got.size()+" of "+all.size();
  System.out.println("PASS "+all.size()+" alerts delivered once each with random wake-ups");
  // Offline for a week with a redraw every minute: count the syncs that would be allowed.
  long t0=at(2026,12,1,0,0),tried=0;int syncs=0;
  for(long t=t0;t<t0+7*86400000L;t+=60000)if(PrayerPlan.due(t,0,tried,true)){tried=t;syncs++;}
  assert syncs==7*96:syncs;
  assert !PrayerPlan.due(t0,t0-3600000,0,false)&&PrayerPlan.due(t0,t0-7*3600000,0,false)&&!PrayerPlan.due(t0,0,t0-60000,true);
  assert PrayerPlan.due(t0,t0+86400000,t0+86400000,false):"a clock moved back must not block syncing";
  System.out.println("PASS failed syncs are at least 15 minutes apart");
  System.out.println("PASS widget entry notice, midnight, month end, and refusal of wrong or missing timetables");
 }
}
