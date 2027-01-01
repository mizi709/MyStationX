package my.sonar.raya;
/**
 * The singing is seldom sure (LyricGate), but what it says three times in a row is nearly always right, and a station that leaves
 * out an intro is off for the whole song. That is enough to move lyrics that are approximate anyway, and they stay approximate.
 * See QA/lyrics.
 */
final class LyricLean {
 static final double SURE=.5,MATCH=.15,KEEP=.8;
 static final int TIMES=3,SAME=1000,HEARD=90;
 private LyricLines last;private long start;private int times;
 void clear(){last=null;times=0;}
 /** True when this is at least the third fit in a row that says so. */
 boolean says(LyricTracker.Fit f,LyricLines l){
  if(f.sure<SURE||f.match<MATCH){clear();return false;}
  times=last==l&&Math.abs(f.start-start)<=SAME?times+1:1;last=l;start=f.start;return times>=TIMES;
 }
}
