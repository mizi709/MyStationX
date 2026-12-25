package my.sonar.raya;
import static my.sonar.raya.RadioHealth.Mode.*;
public final class RadioHealthTest {
 static void check(boolean condition,String message){
  if(!condition)throw new AssertionError(message);
 }
 static void ok(RadioHealth h,long t,long p,RadioHealth.Mode mode){
  check(!h.tick(t,p,mode),"Unexpected recovery at "+t+" mode="+mode);
 }
 public static void main(String[] args){
  RadioHealth h=new RadioHealth();
  // Player resumes between watchdog polls, so position progresses despite audible gaps.
  for(long t=0;t<=1800000;t+=5000)ok(h,t,t,PLAYING);
  for(int i=1;i<=4;i++){
   long t=1800000+i*5000;
   h.underrun(t-1000);
   h.breakStability();
   check(h.tick(t,1800000+i*4000,PLAYING)==(i==4),"Missed recurring gaps at "+t);
  }
  System.out.println("PASS four underruns with short buffering transitions after 30 minutes");

  h.reset();
  for(int i=0;i<=40;i++){
   long t=i*5000;
   if(i%3==0)h.underrun(t);
   h.breakStability();
   ok(h,t,i*4000,PLAYING);
  }
  System.out.println("PASS sparse underruns and buffering do not force reconnect");

  h.reset();
  ok(h,0,0,PLAYING);
  for(int i=1;i<=3;i++){h.underrun(i*5000);ok(h,i*5000,i*5000,PLAYING);}
  ok(h,20000,15000,INACTIVE);
  for(int i=5;i<=8;i++){
   h.underrun(i*5000);
   h.breakStability();
   ok(h,i*5000,i*5000,PLAYING);
  }
  check(h.tick(45000,45000,PLAYING),"Resume needs fresh 20-second grace");
  System.out.println("PASS interruption clears initial playback clock and underrun history");
  h.reset();
  for(long t=0;t<=7200000;t+=5000)ok(h,t,t%1800000,PLAYING);
  System.out.println("PASS 120 virtual minutes with live timeline resets at 30, 60, 90 and 120 minutes");

  h.reset();
  for(long t=0;t<=1800000;t+=5000)ok(h,t,t,PLAYING);
  ok(h,1805000,1800000,PLAYING);
  ok(h,1810000,1800000,PLAYING);
  check(h.tick(1815000,1800000,PLAYING),"Frozen position must recover");
  System.out.println("PASS frozen playback after minute 30 detected on third 5-second interval");

  h.reset();for(int i=0;i<=60000;i+=5000)ok(h,i,i,PLAYING);
  for(int t=65000;t<=2700000;t+=5000)ok(h,t,60000,INACTIVE);
  ok(h,2705000,60000,PLAYING);
  System.out.println("PASS inactive and paused clock never triggers recovery");

  h.reset();
  for(int i=0;i<20000;i+=5000){h.underrun(i);ok(h,i,i,PLAYING);}
  check(h.tick(20000,20000,PLAYING),"Four recent underruns must recover");
  for(int i=25000;i<110000;i+=5000){h.underrun(i);ok(h,i,i,PLAYING);}
  check(h.tick(110000,110000,PLAYING),"Underrun cooldown must expire");
  System.out.println("PASS repeated audio underruns and 90-second cooldown");

  h.reset();for(int d:RadioHealth.DELAYS)check(h.retry()==d,"Incorrect retry delay");
  check(h.retry()==-1,"Retry budget must stop");h.reset();check(h.retry()==1200,"Explicit reset");
  for(int t=0;t<=60000;t+=5000)ok(h,t,t,PLAYING);
  check(h.retry()==1200,"Stable playback replenishes retry budget");
  System.out.println("PASS retry budget and stable session reset");

  // The original isPlaying=false ignored this entire sequence.
  h.reset();for(long t=0;t<=1800000;t+=5000)ok(h,t,t,PLAYING);
  for(long t=1805000;t<=1825000;t+=5000)ok(h,t,1800000,WAITING);
  check(h.tick(1830000,1800000,WAITING),"Prolonged buffering after 30 min");
  System.out.println("PASS prolonged buffering after minute 30 (30s since last progress)");

  h.reset();for(int t=0;t<28000;t+=1000)ok(h,t,0,WAITING);
  check(h.tick(28000,0,WAITING),"Startup timeout at 28 seconds");
  System.out.println("PASS startup buffering threshold (28s simulated samples)");

  h.reset();ok(h,0,0,PLAYING);
  for(int t=5000;t<30000;t+=5000){
   if((t/5000)%3!=0){h.breakStability();ok(h,t,0,WAITING);}
   else ok(h,t,0,PLAYING);
  }
  check(h.tick(30000,0,PLAYING),"READY/BUFFERING flaps hid stall");
  System.out.println("PASS flapping READY/BUFFERING without position progress");

  h.reset();for(int t=0;t<=25000;t+=5000)ok(h,t,t,WAITING);
  check(h.tick(30000,30000,WAITING),"Buffering timeline changes are not valid playback");
  System.out.println("PASS changing position while buffering cannot mask stall");

  h.reset();for(int t=0;t<=20000;t+=5000)ok(h,t,0,WAITING);
  for(int t=25000;t<=60000;t+=5000)ok(h,t,t-20000,PLAYING);
  // A short interruption then actual playback; repeated benign stalls don't accumulate.
  for(int i=0;i<20;i++){
   int start=65000+i*20000;
   h.breakStability();ok(h,start,start-30000,WAITING);
   ok(h,start+5000,start-30000,WAITING);
   ok(h,start+10000,start-20000,PLAYING);
   ok(h,start+15000,start-15000,PLAYING);
  }
  System.out.println("PASS short startup and rebuffer events with genuine progress");

  check(RadioHealth.mode(true,true,false,false)==WAITING,"Active buffering");
  check(RadioHealth.mode(true,true,false,true)==PLAYING,"Active playback");
  for(int mask=0;mask<16;mask++){
   boolean desired=(mask&1)!=0,pwr=(mask&2)!=0,suppressed=(mask&4)!=0,playing=(mask&8)!=0;
   RadioHealth.Mode want=!desired||!pwr||suppressed?INACTIVE:playing?PLAYING:WAITING;
   check(RadioHealth.mode(desired,pwr,suppressed,playing)==want,"Mode truth table "+mask);
  }
  h.reset();check(h.retry()==1200,"Set nonzero budget");
  ok(h,0,0,WAITING);ok(h,25000,0,WAITING);
  for(int t=30000;t<=3600000;t+=5000)ok(h,t,0,RadioHealth.mode(true,true,true,false));
  check(h.attempts()==1,"Suppression must not replenish/consume attempts");
  ok(h,3605000,0,WAITING);ok(h,3610000,0,WAITING);
  check(h.tick(3635000,0,WAITING),"Only new active wait can recover");
  System.out.println("PASS intent/pause/suppression truth table and fresh watchdog after focus return");

  // Simulate six failed attempts, each with brief apparent playback before the stall.
  h.reset();long t=0;int reconnects=0;
  for(int i=0;i<=RadioHealth.DELAYS.length;i++){
   ok(h,t,0,WAITING);ok(h,t+5000,1,PLAYING);ok(h,t+10000,5001,PLAYING);
   h.breakStability();
   for(int j=15;j<40;j+=5)ok(h,t+j*1000L,5001,WAITING);
   check(h.tick(t+40000,5001,WAITING),"Expected recovery signal on attempt "+i);
   int delay=h.retry();
   if(i<RadioHealth.DELAYS.length){
    check(delay==RadioHealth.DELAYS[i],"Budget reset after brief playback");
    check(RadioHealth.canRetry(true,true,true,true),"Valid reconnect");
    reconnects++;t+=40000+delay;
   }else check(delay==-1,"Unbounded reconnect loop");
  }
  check(reconnects==6&&h.attempts()==6,"Exactly six reconnects");
  h.reset();for(int i=0;i<=60000;i+=5000)ok(h,i,i,PLAYING);
  int tries=0,wait=0;for(int d;(d=h.retry())>=0;tries++)wait+=d;
  check(tries==RadioHealth.PATIENT_ATTEMPTS&&wait>=840000&&wait<=960000,"Patient but bounded retries "+tries+" "+wait);
  h.reset();for(int d:RadioHealth.DELAYS)h.retry();
  check(h.retry()==-1,"A new station starts with the short budget");
  System.out.println("PASS "+tries+" bounded retries over "+wait/60000+" min after steady playback; unproven stations stop early");
  for(int m=0;m<32;m++){
   boolean d=(m&1)!=0,r=(m&2)!=0,p=(m&4)!=0,s=(m&8)!=0,x=(m&16)!=0;
   check(RadioHealth.restartAfterFocus(d,r,p,s,x)==(d&&!r&&p&&!s&&x),"Focus restart "+m);
  }
  System.out.println("PASS stream lost during a call restarts on focus return");
  System.out.println("PASS six backoff reconnects then terminal failure despite short READY pulses");

  // Chattering callback between polls must break the 60s stability window.
  h.reset();check(h.retry()==1200,"Nonzero budget");
  for(int i=0;i<=120000;i+=5000){
   if(i>0&&i%25000==0)h.breakStability();
   ok(h,i,i,PLAYING);
  }
  check(h.attempts()==1,"Intermittent buffering refilled retry budget");
  for(int i=125000;i<=185000;i+=5000)ok(h,i,i,PLAYING);
  check(h.attempts()==0,"Continuous 60s progress must reset budget");
  System.out.println("PASS buffering between polls cannot replenish retry budget; stable playback can");

  // A queued reconnect is allowed ONLY for the original request and active play intent.
  for(int mask=0;mask<32;mask++){
   boolean d=(mask&1)!=0,r=(mask&2)!=0,s=(mask&4)!=0,p=(mask&8)!=0,f=(mask&16)!=0;
   boolean valid=(mask&15)==15;
   check(RadioHealth.canRetry(d,r,s,p)==valid,"Delayed retry gate "+mask);
   RadioHealth.RetryAction want=!valid?RadioHealth.RetryAction.CANCEL:
      f?RadioHealth.RetryAction.DEFER:RadioHealth.RetryAction.RECONNECT;
   check(RadioHealth.retryAction(d,r,s,p,f)==want,"Retry decision with suppression "+mask);
  }
  check(!RadioHealth.canRetry(false,false,true,false),"Pause during backoff");
  check(!RadioHealth.canRetry(true,true,false,true),"Stale callback after pause/resume, stop, switch or destroy");
  check(!RadioHealth.canRetry(true,false,true,true),"Duplicate callback once prepare starts");
  h.reset();check(h.retry()==1200,"Set budget");h.interrupt();
  for(int i=0;i<=120000;i+=5000)ok(h,i,0,INACTIVE);
  check(h.attempts()==1,"Pause must not change budget");
  h.reset();check(h.retry()==1200,"Explicit user resume gets fresh budget");
  System.out.println("PASS delayed retry guard, pause during backoff, stale and duplicate callbacks");
 }
}
