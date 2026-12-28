package my.sonar.raya;
import java.util.Arrays;
/**
 * What a piece of sound looks like to a machine: ten times a second, which of 24 bands get louder and which softer. No
 * sound can be made from it. The same recording gives nearly the same print on another day or another station, so it says
 * how far into that recording we are. The method and its limits are Dot's (AnchorMatch); QA/lyrics has our own measurements.
 */
final class LyricPrint {
 static final int ROWS=2,WINDOW=100;              // rows of LyricVoice for each step; steps compared at a time: ten seconds
 private static final int LEAST=400;private static final double SCORE=.67,MARGIN=.11,CLEAR=.12;
 /** Low 24 bits: louder. */
 final int[] up,known;
 LyricPrint(int[] u,int[] k){if(u.length!=k.length)throw new IllegalArgumentException("print");up=u;known=k;}
 int size(){return up.length;}
 LyricPrint part(int a,int b){return new LyricPrint(Arrays.copyOfRange(up,a,b),Arrays.copyOfRange(known,a,b));}
 static LyricPrint of(LyricVoice v,int from,int to){
  int n=(to-from)/ROWS;int[] u=new int[n],k=new int[n];
  for(int i=2;i<n;i++){
   float[] a=v.row(from+2*i),b=v.row(from+2*i+1),c=v.row(from+2*i-4),d=v.row(from+2*i-3);
   for(int j=0;j<LyricVoice.BANDS;j++){float x=(a[j]+b[j]-c[j]-d[j])/2;if(!(Math.abs(x)>=CLEAR))continue;k[i]|=1<<j;if(x>0)u[i]|=1<<j;}
  }
  return new LyricPrint(u,k);
 }
 /** How alike they are with the other one beginning at step o, 0 to 1; by chance about a half. 0 when there is too little to compare. */
 double score(LyricPrint q,int o){
  int same=0,all=0;for(int i=2;i<q.size();i++){int m=q.known[i]&known[o+i];all+=Integer.bitCount(m);same+=Integer.bitCount(~(q.up[i]^up[o+i])&m);}
  return all<LEAST?0:same/(double)all;
 }
 /** Where in this print the other one is, in steps; -1 when it is nowhere, or in two places. */
 int find(LyricPrint q){
  int best=0;double[] s=new double[Math.max(0,size()-q.size()+1)];if(s.length==0)return -1;
  for(int o=0;o<s.length;o++){s[o]=score(q,o);if(s[o]>s[best])best=o;}
  if(s[best]<SCORE)return -1;
  for(int o=0;o<s.length;o++)if(Math.abs(o-best)>=10&&s[best]-s[o]<MARGIN)return -1;
  return best;
 }
}
