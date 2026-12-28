package my.sonar.raya;
import java.text.Normalizer;
import java.util.*;
/**
 * The words of a song in order, and where in them each line begins. Two texts are the same only when every word is, one
 * after the other, so a repeated chorus cannot stand in for another. Only what never changes the meaning is passed over:
 * case, punctuation, accents on Latin letters, how a character is stored, spaces, line breaks, "in'" for "ing", and calls
 * such as "oh" and "yeah".
 */
final class LyricWords {
 final String all;private final int[] from;private final long[] time;
 private LyricWords(LyricLines l){
  StringBuilder b=new StringBuilder();int n=0;int[] f=new int[l.size()];long[] t=new long[f.length];
  for(int i=0;i<f.length;i++){int at=b.length();add(b,l.text(i));if(b.length()>at){f[n]=at;t[n++]=l.time(i);}}
  all=b.toString();from=Arrays.copyOf(f,n);time=Arrays.copyOf(t,n);
 }
 static LyricWords of(LyricLines l){LyricWords w=l.words;if(w==null)l.words=w=new LyricWords(l);return w;}
 private static void add(StringBuilder out,String s){
  s=Normalizer.normalize(s,Normalizer.Form.NFKD).toLowerCase(Locale.ROOT).replaceAll("(?<=\\p{IsLatin})[\\u0300-\\u036f]+","");
  s=s.replaceAll("in['’](?![\\p{L}\\p{N}])","ing").replaceAll("['’]","");
  for(String w:s.split("[^\\p{L}\\p{M}\\p{N}]+"))if(!w.matches("o+h+|oo+|a+h+|u+h+|h+m+|mm+|y+e+a+h*|he+y+|whoa+h*|woah+|woo+h*"))out.append(w);
 }
 /** Whether two timings, each with its own start, show the same words within a second all the way through. */
 static boolean agree(LyricLines a,long startA,LyricLines b,long startB){
  LyricWords x=of(a),y=of(b);return !x.all.isEmpty()&&x.all.equals(y.all)&&x.beside(y,startA-startB)&&y.beside(x,startB-startA);
 }
 private boolean beside(LyricWords o,long shift){
  for(int i=0,k=0;i<from.length;i++){
   while(k+1<o.from.length&&o.from[k+1]<=from[i])k++;
   long t=time[i]+shift;
   // A line that begins inside a line of the other may come up at any time while that one is there, ten seconds at most.
   long end=o.from[k]==from[i]?o.time[k]:Math.min(o.time[k]+10000,k+1<o.time.length?o.time[k+1]:Long.MAX_VALUE);
   if(t<o.time[k]-1000||t>end+1000)return false;
  }
  return true;
 }
 /** Letters in threes, in order of size and as often as they come. */
 long[] threes(){
  long[] r=new long[Math.max(0,all.length()-2)];for(int i=0;i<r.length;i++)r[i]=(long)all.charAt(i)<<32|(long)all.charAt(i+1)<<16|all.charAt(i+2);
  Arrays.sort(r);return r;
 }
 /** Whether the shorter of two texts has at least four fifths of its threes in the other. */
 static boolean alike(long[] a,long[] b){
  int same=0;for(int i=0,k=0;i<a.length&&k<b.length;)if(a[i]==b[k]){same++;i++;k++;}else if(a[i]<b[k])i++;else k++;
  return same>0&&same*5>=Math.min(a.length,b.length)*4;
 }
}
