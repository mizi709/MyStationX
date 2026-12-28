package my.sonar.raya;
/** Decides whether lyrics are up. They come up once two sure fits in a row would show the same words at the same time. */
final class LyricGate {
 static final double SHOW=.9,KEEP=.6;
 private LyricLines last,up;private long lastStart,upStart;
 /** True: show these lyrics from this start. While up, another place or other words take them down until two fits agree again. */
 boolean pass(double sure,LyricLines l,long start){
  boolean again=last!=null&&same(last,lastStart,l,start);
  last=sure>=SHOW?l:null;lastStart=start;
  boolean on=up!=null?sure>=KEEP&&same(up,upStart,l,start):last!=null&&again;
  up=on?l:null;upStart=start;return on;
 }
 private static boolean same(LyricLines a,long startA,LyricLines b,long startB){
  return a==b?Math.abs(startA-startB)<=500:LyricTracker.agree(a,startA,b,startB)&&LyricTracker.agree(b,startB,a,startA);
 }
}
