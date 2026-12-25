package my.sonar.raya;
public class GuideTest {
 public static void main(String[] args){
  long hour=3600000L;
  assert !Guide.download(false,0,true,true,-1):"Radio must not fetch the guide on mobile data";
  assert Guide.download(false,0,true,false,-1)&&Guide.download(false,0,false,true,-1);
  assert !Guide.download(true,hour,true,false,-1)&&!Guide.download(true,11*hour,false,false,-1);
  assert Guide.download(true,12*hour,true,false,-1)&&Guide.download(true,-1,true,false,-1);
  assert !Guide.download(false,0,false,false,Guide.RETRY-1)&&Guide.download(false,0,false,false,Guide.RETRY);
  int n=0;long age=-1,since=-1;boolean exists=false;
  for(int t=0;t<24*60;t+=5){
   if(Guide.download(exists,age,true,false,since)){n++;exists=true;age=0;since=0;}
   age+=300000;since=since<0?-1:since+300000;
  }
  assert n==2:n;
  System.out.println("PASS guide downloads: none for radio on mobile data, two per 24 h on Wi-Fi, 30 min failure backoff");
 }
}
