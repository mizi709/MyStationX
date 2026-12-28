package my.sonar.raya;
import java.util.*;
/** Finds when a song began by laying the times of its lyric lines over where singing was heard. */
final class LyricTracker {
 /** 0.1 s steps. */
 static final int STEP=100;
 /** Evidence is divided by this, because neighbouring rows repeat each other. */
 static final double CARE=20;
 /** Twenty seconds either way. */
 static final int NEAR=200;
 static final class Fit {
  /** Which lyrics, when the song began (presentation time, ms) and how sure, 0 to 1. */
  final int lyrics;final long start;final double sure;
  /** How alike the lyric lines and the singing are at all, 0 to 1. The words of another song fit nowhere well. */
  final double match;
  /** What counts: sure of the place, and only when the lyrics fit the singing at all. */
  double sure(){return match>=MATCH?sure:0;}
  Fit(int l,long s,double p,double m){lyrics=l;start=s;sure=p;match=m;}
 }
 /** Where the song may have begun, in presentation milliseconds: most likely between a and b, give or take spread; possibly from lo to hi. */
 static final class Range {
  final long lo,hi,a,b;final double spread;
  Range(long lo,long hi,long a,long b,double spread){this.lo=lo;this.hi=hi;this.a=a;this.b=b;this.spread=spread;}
  static Range flat(long lo,long hi){return new Range(lo,hi,0,0,0);}
  double log(long t){
   double all=.2/Math.max(1,(hi-lo)/STEP);
   if(spread<=0)return Math.log(all*5);
   double w=b-a<STEP?STEP*Math.exp(-.5*sq((t-a)/spread))/(spread*2.5066):STEP*(phi((t-a)/spread)-phi((t-b)/spread))/(b-a);
   return Math.log(.8*Math.max(0,w)+all);
  }
  private static double sq(double x){return x*x;}
  private static double phi(double x){return 1/(1+Math.exp(-1.7*x));}
 }
 private static boolean ideograph(int c){return c>=0x3400&&c<=0x9FFF||c>=0xAC00&&c<=0xD7A3||c>=0x3040&&c<=0x30FF;}
 static int words(String s){
  int n=0;boolean in=false;
  for(int i=0,c;i<s.length();i+=Character.charCount(c)){c=s.codePointAt(i);if(ideograph(c)){n++;in=false;}else if(Character.isLetterOrDigit(c)){if(!in)n++;in=true;}else if(c!='\''&&c!='’')in=false;}
  return n;
 }
 /** Per 0.1 s of the song: 1 sung, 0 not, one half unsure. */
 static float[] sung(LyricLines l,int extra){
  List<double[]> x=new ArrayList<>();
  for(int i=0;i<l.size();i++)if(!l.text(i).trim().isEmpty())x.add(new double[]{l.time(i),i+1<l.size()?l.time(i+1):l.time(i)+4000,Math.max(2,words(l.text(i)))});
  if(x.isEmpty())return new float[0];
  double[] pace=new double[Math.max(1,x.size()-1)];Arrays.fill(pace,350);
  for(int i=0;i+1<x.size();i++)pace[i]=(x.get(i+1)[0]-x.get(i)[0])/x.get(i)[2];
  Arrays.sort(pace);double k=Math.max(180,Math.min(900,pace[(int)(.4*(pace.length-1))]));
  float[] m=new float[(int)(x.get(x.size()-1)[0]/STEP)+extra];
  for(double[] v:x){
   double z=v[1]-v[0],d=Math.max(Math.min(z,.95*k*v[2]),Math.min(z,600));
   int a=(int)Math.round(v[0]/STEP),b=(int)Math.round((v[0]+d)/STEP),e=(int)Math.round(Math.min(v[1],v[0]+d+2*k)/STEP);
   for(int i=a;i<e&&i<m.length;i++)m[i]=i<b?1:Math.max(m[i],.5f);
  }
  return local(m);
 }
 /** Takes away what lasts longer than a verse line or two, such as a chorus that sounds fuller than the verse. */
 private static float[] local(float[] x){
  int n=x.length;double[] c=new double[n+1];for(int i=0;i<n;i++)c[i+1]=c[i]+x[i];
  float[] r=new float[n];for(int i=0;i<n;i++){int a=Math.max(0,i-NEAR),b=Math.min(n,i+NEAR+1);r[i]=x[i]-(float)((c[b]-c[a])/(b-a));}
  return r;
 }
 /**
  * Whether two timings, each with its own start, show the same words within a second all the way through. Spelling and
  * where a line is broken may differ. One line with other words is enough to say no.
  */
 static boolean agree(LyricLines a,long startA,LyricLines b,long startB){return covers(a,startA-startB,b)&&covers(b,startB-startA,a);}
 private static boolean covers(LyricLines a,long shift,LyricLines b){
  int all=0,lost=0;
  for(int i=0;i<a.size();i++){
   List<String> x=tokens(a.text(i));if(x.isEmpty())continue;
   long t=a.time(i)+shift;boolean found=false,other=false;all+=x.size();
   for(int k=Math.max(0,b.indexAt(t-1000));k<b.size()&&b.time(k)<=t+1000&&!found;k++){
    if(b.time(k)<t-1000){                         // a longer line that is still up: this may be its second half
     String y=plain(b.text(k)),z=plain(a.text(i));found=y.length()>z.length()&&y.contains(z);continue;
    }
    List<String> y=tokens(b.text(k)),left=new ArrayList<>(y);if(y.isEmpty())continue;
    int same=0;for(String w:x)if(left.remove(w))same++;
    int least=Math.min(x.size(),y.size());found=same*5>=least*3;other|=!found&&least>=3;
   }
   if(!found){if(other)return false;lost+=x.size();}
  }
  return lost*7<=all;
 }
 private static List<String> tokens(String s){
  List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();s=s.toLowerCase(Locale.ROOT);
  for(int i=0,c;i<=s.length();i+=Character.charCount(c)){
   c=i<s.length()?s.codePointAt(i):' ';if(c=='\''||c=='’')continue;
   boolean one=ideograph(c),part=!one&&(Character.isLetterOrDigit(c)||Character.getType(c)==Character.NON_SPACING_MARK||Character.getType(c)==Character.COMBINING_SPACING_MARK);
   if(part){b.appendCodePoint(c);continue;}
   if(b.length()>0){out.add(b.toString());b.setLength(0);}
   if(one)out.add(new String(Character.toChars(c)));
  }
  return out;
 }
 static String plain(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+","");}
 /** @param heard  log-likelihoods, 20 a second, the first at presentation time at (ms) */
 /** On 48 recorded songs the right lyrics had .25 to .77 and those of another song mostly less than .29. See QA/lyrics. */
 static final double MATCH=.3;
 static Fit fit(float[] heard,long at,List<float[]> songs,List<LyricLines> lines,Range r){
  int n=heard.length/2;if(n<100||songs.isEmpty())return null;
  float[] e=new float[n];for(int i=0;i<n;i++)e[i]=heard[2*i]+heard[2*i+1];e=local(e);
  int steps=(int)((r.hi-r.lo)/STEP)+1;double[][] q=new double[songs.size()][steps];double top=-1e18;
  for(int v=0;v<q.length;v++){
   float[] m=songs.get(v);
   for(int s=0;s<steps;s++){
    long start=r.lo+s*(long)STEP;int o=(int)Math.round((at-start)/(double)STEP);double sum=0;
    // Nothing is sung before the song or long after its last line.
    for(int i=Math.max(0,-o),z=Math.min(n,m.length-o);i<z;i++)sum+=e[i]*m[o+i];
    q[v][s]=sum/CARE+r.log(start);top=Math.max(top,q[v][s]);
   }
  }
  double[] all=new double[q.length];int bv=0,bs=0;
  for(int v=0;v<q.length;v++){for(int i=0;i<steps;i++)all[v]+=q[v][i]=Math.exp(q[v][i]-top);if(all[v]>all[bv])bv=v;}
  double best=-1,near=0;for(int s=-5;s<steps;s++){if(s+5<steps)near+=q[bv][s+5];if(s-6>=0)near-=q[bv][s-6];if(s>=0&&near>best){best=near;bs=s;}}
  double w=0,c=0;for(int s=Math.max(0,bs-5);s<=Math.min(steps-1,bs+5);s++){w+=q[bv][s];c+=q[bv][s]*s;}
  long start=r.lo+Math.round(c/w*STEP);double rest=all[bv];
  // Lyrics that would show something else count against these; the same words at the same time do not.
  for(int v=0;v<q.length;v++)if(v!=bv&&all[v]>1e-3*all[bv]){
   int k=0;for(int s=0;s<steps;s++)if(q[v][s]>q[v][k])k=s;
   if(!agree(lines.get(bv),start,lines.get(v),r.lo+k*(long)STEP))rest+=all[v];
  }
  float[] m=songs.get(bv);int o=(int)Math.round((at-start)/(double)STEP);double em=0,ee=1e-9,mm=1e-9;
  for(int i=Math.max(0,-o),z=Math.min(n,m.length-o);i<z;i++){em+=e[i]*m[o+i];ee+=e[i]*e[i];mm+=m[o+i]*m[o+i];}
  return new Fit(bv,start,best/rest,em/Math.sqrt(ee*mm));
 }
}
