package my.sonar.raya;
public final class RadioHealthTest {
 public static void main(String[] args){
  RadioHealth h=new RadioHealth();
  for(long t=0;t<=7200000;t+=5000)assert !h.tick(t,t%1800000,true):t;
  System.out.println("PASS 120 virtual minutes with live timeline resets at 30, 60, 90 and 120 minutes");
  h.reset();
  for(long t=0;t<=1800000;t+=5000)assert !h.tick(t,t,true);
  assert !h.tick(1805000,1800000,true);
  assert !h.tick(1810000,1800000,true);
  assert h.tick(1815000,1800000,true);
  System.out.println("PASS frozen playback after minute 30 detected on third 5-second interval");
  h.reset();for(int i=0;i<=60000;i+=5000)assert !h.tick(i,i,true);
  for(int t=65000;t<=2700000;t+=5000)assert !h.tick(t,60000,false);
  assert !h.tick(2705000,60000,true);
  System.out.println("PASS inactive and paused clock never triggers recovery");
  h.reset();
  for(int i=0;i<20000;i+=5000){h.underrun(i);assert !h.tick(i,i,true);}
  assert h.tick(20000,20000,true);
  for(int i=25000;i<110000;i+=5000){h.underrun(i);assert !h.tick(i,i,true);}
  assert h.tick(110000,110000,true);
  System.out.println("PASS repeated audio underruns and 90-second cooldown");
  h.reset();for(int delay:new int[]{1200,2500,5000,9000,15000,25000})assert h.retry()==delay;
  assert h.retry()==-1;h.reset();assert h.retry()==1200;
  for(int t=0;t<=60000;t+=5000)assert !h.tick(t,t,true);
  assert h.retry()==1200;
  System.out.println("PASS retry budget and stable session reset");
 }
}
