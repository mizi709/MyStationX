package my.sonar.raya;

/** Monotonic clock in milliseconds. Never treats a user pause as a network failure. */
final class RadioHealth {
 static final int[] DELAYS={1200,2500,5000,9000,15000,25000};
 private long lastPosition=-1,unchangedSince=-1,stableSince=-1,lastRecovery=-1;
 private final long[] recent=new long[4];
 private int underruns,attempt;
 void reset(){attempt=0;lastRecovery=-1;interrupt();}
 void interrupt(){lastPosition=unchangedSince=stableSince=-1;underruns=0;}
 int retry(){interrupt();return attempt<DELAYS.length?DELAYS[attempt++]:-1;}
 void underrun(long now){
  recent[underruns++%recent.length]=now;
 }
 boolean tick(long now,long position,boolean playing){
  if(!playing){interrupt();return false;}
  if(stableSince<0)stableSince=now;
  if(position!=lastPosition){lastPosition=position;unchangedSince=now;}
  if(now-stableSince>=60000&&now-unchangedSince<5000)attempt=0;
  boolean stalled=unchangedSince>=0&&now-unchangedSince>=15000;
  boolean repeated=underruns>=recent.length&&now-recent[underruns%recent.length]<=30000;
  if(stalled||(repeated&&now-stableSince>=20000&&(lastRecovery<0||now-lastRecovery>=90000))){
   lastRecovery=now;interrupt();return true;
  }
  return false;
 }
}
