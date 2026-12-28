package my.sonar.raya;
/**
 * Decides whether lyrics are up. They come up once two sure fits in a row would show the same words at the same time. That
 * place is then the anchor: a fit that strays from it takes them down, however small the steps that led there.
 */
final class LyricGate {
 static final double SHOW=.9,KEEP=.6;
 /**
  * A place found while another part of the lyrics would have sounded this much the same is not believed, also not later: the
  * parts that follow may be missing from the lyrics, and then the wrong place goes on looking better. See QA/lyrics.
  */
 static final double TWIN=.65;
 private final java.util.List<Object[]> doubted=new java.util.ArrayList<>();
 private LyricLines last,anchor;private long lastStart,anchorStart;
 /** True: show these lyrics from this start. */
 boolean pass(LyricTracker.Fit f,LyricLines l){
  double sure=f.sure();
  if(f.twin>=0){
   if(sure>=SHOW&&f.twin>=TWIN&&!doubted(l,f.start))doubted.add(new Object[]{l,f.start});
   if(doubted(l,f.start))sure=0;
  }
  return pass(sure,l,f.start);
 }
 private boolean doubted(LyricLines l,long start){for(Object[] d:doubted)if(same((LyricLines)d[0],(Long)d[1],l,start))return true;return false;}
 /** The lyrics went down for another reason: two new fits must agree. What is doubted stays so. */
 void down(){anchor=last=null;}
 boolean pass(double sure,LyricLines l,long start){
  if(anchor!=null&&!(sure>=KEEP&&same(anchor,anchorStart,l,start)))anchor=last=null;
  else if(anchor==null&&sure>=SHOW&&last!=null&&same(last,lastStart,l,start)){anchor=l;anchorStart=start;}
  last=sure>=SHOW?l:null;lastStart=start;return anchor!=null;
 }
 private static boolean same(LyricLines a,long startA,LyricLines b,long startB){
  return a==b?Math.abs(startA-startB)<=500:LyricWords.agree(a,startA,b,startB);
 }
}
