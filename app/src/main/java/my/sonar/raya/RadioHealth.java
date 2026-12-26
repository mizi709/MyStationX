package my.sonar.raya;

/** Monotonic clock in milliseconds; intent, actual playback and suppression are distinct. */
final class RadioHealth {
 static final int[] DELAYS={1200,2500,5000,9000,15000,25000};
 static final long FROZEN_MS=15000, WAITING_MS=28000, STABLE_MS=60000;
 enum Mode { INACTIVE, WAITING, PLAYING }
 enum RetryAction { CANCEL, DEFER, RECONNECT }
 static Mode mode(boolean desired,boolean playWhenReady,boolean suppressed,boolean playing){
  if(!desired||!playWhenReady||suppressed)return Mode.INACTIVE;
  return playing?Mode.PLAYING:Mode.WAITING;
 }
 /** A delayed reconnect must still belong to the same active request. */
 static boolean canRetry(boolean desired,boolean recovering,boolean sameRequest,boolean playWhenReady){
  return desired&&recovering&&sameRequest&&playWhenReady;
 }
 static RetryAction retryAction(boolean desired,boolean recovering,boolean sameRequest,boolean playWhenReady,boolean suppressed){
  if(!canRetry(desired,recovering,sameRequest,playWhenReady))return RetryAction.CANCEL;
  return suppressed?RetryAction.DEFER:RetryAction.RECONNECT;
 }

 private long lastPosition=-1,lastProgress=-1,playingSince=-1,stableSince=-1,lastRecovery=-1;
 // Grace starts at first playback in this attempt. Short buffering only breaks stability.
 private long firstPlaying=-1;
 private final long[] recent=new long[4];
 private int underruns,attempt;
 // A stream that has already played steadily gets patient retries for weak coverage.
 static final int SLOW_MS=30000, PATIENT_ATTEMPTS=DELAYS.length+28;
 private boolean proven;
 void reset(){attempt=0;proven=false;lastRecovery=-1;interrupt();}
 /** User pause, suppression, or a new attempt: clear samples, not the retry budget. */
 void interrupt(){firstPlaying=lastPosition=lastProgress=-1;breakStability();underruns=0;}
 /** A short buffering transition must not erase the no-progress clock or underrun history. */
 void breakStability(){playingSince=stableSince=-1;}
 int attempts(){return attempt;}
 int retry(){
  interrupt();
  if(attempt<DELAYS.length)return DELAYS[attempt++];
  if(!proven||attempt>=PATIENT_ATTEMPTS)return -1;
  attempt++;return SLOW_MS;
 }
 /** The player stopped while focus was lost. Restart as soon as focus returns. */
 static boolean restartAfterFocus(boolean desired,boolean recovering,boolean playWhenReady,boolean suppressed,boolean stopped){
  return desired&&!recovering&&playWhenReady&&!suppressed&&stopped;
 }
 void underrun(long now){
  recent[underruns++%recent.length]=now;
 }
 boolean tick(long now,long position,Mode mode){
  if(mode==Mode.INACTIVE){interrupt();return false;}
  if(lastProgress<0){lastProgress=now;lastPosition=position;}
  boolean progressed=mode==Mode.PLAYING&&position!=lastPosition;
  // Buffering positions can change on a live timeline; don't count them as playback.
  lastPosition=position;
  if(progressed)lastProgress=now;
  if(mode==Mode.PLAYING){
   if(firstPlaying<0)firstPlaying=now;
   if(playingSince<0){playingSince=now;stableSince=now;}
   else if(!progressed)stableSince=-1;
   else if(stableSince<0)stableSince=now;
   if(stableSince>=0&&now-stableSince>=STABLE_MS){attempt=0;proven=true;}
  }else breakStability();

  boolean frozen=mode==Mode.PLAYING&&now-Math.max(playingSince,lastProgress)>=FROZEN_MS;
  // Also covers startup and BUFFERING/READY oscillations without actual progress.
  boolean waiting=now-lastProgress>=WAITING_MS;
  boolean repeated=underruns>=recent.length&&now-recent[underruns%recent.length]<=30000;
  if(frozen||waiting||(repeated&&mode==Mode.PLAYING&&firstPlaying>=0&&now-firstPlaying>=20000&&(lastRecovery<0||now-lastRecovery>=90000))){
   lastRecovery=now;interrupt();return true;
  }
  return false;
 }
}
