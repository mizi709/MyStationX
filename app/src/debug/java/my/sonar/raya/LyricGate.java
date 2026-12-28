package my.sonar.raya;
/**
 * Decides whether lyrics are up. They come up once two sure fits in a row would show the same words at the same time. That
 * place is then the anchor: a fit that strays from it takes them down, however small the steps that led there.
 */
final class LyricGate {
 static final double SHOW=.9,KEEP=.6;
 private LyricLines last,anchor;private long lastStart,anchorStart;
 /** True: show these lyrics from this start. */
 boolean pass(double sure,LyricLines l,long start){
  if(anchor!=null&&!(sure>=KEEP&&same(anchor,anchorStart,l,start)))anchor=last=null;
  else if(anchor==null&&sure>=SHOW&&last!=null&&same(last,lastStart,l,start)){anchor=l;anchorStart=start;}
  last=sure>=SHOW?l:null;lastStart=start;return anchor!=null;
 }
 private static boolean same(LyricLines a,long startA,LyricLines b,long startB){
  return a==b?Math.abs(startA-startB)<=500:LyricTracker.agree(a,startA,b,startB);
 }
}
