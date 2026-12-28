package my.sonar.raya;
import java.text.Normalizer;
import java.util.*;
/**
 * The lines of a song that say something: what is compared is what is shown, and nothing else is shown. Two rows are the
 * same only when they have the same lines with the same words, one for one, so there is no judging which difference
 * matters. Only capitals and punctuation are passed over. Cues without words are neither compared nor shown.
 */
final class LyricWords {
 /** A line that nothing follows is taken down after this. */
 static final int STAY=10000;
 final String[] lines;final long[] time;private final int[] cue;
 private LyricWords(LyricLines l){
  String[] s=new String[l.size()];long[] t=new long[s.length];int[] c=new int[s.length];int n=0;
  for(int i=0;i<s.length;i++){String w=words(l.text(i));if(!w.isEmpty()){s[n]=w;t[n]=l.time(i);c[n++]=i;}}
  lines=Arrays.copyOf(s,n);time=Arrays.copyOf(t,n);cue=Arrays.copyOf(c,n);
 }
 static LyricWords of(LyricLines l){LyricWords w=l.words;if(w==null)l.words=w=new LyricWords(l);return w;}
 /** NFC never makes a text more than three times as long. */
 private static String words(String s){
  return Normalizer.normalize(s,Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replace('’','\'').replaceAll("[^\\p{L}\\p{M}\\p{N}']+"," ").replaceAll("(?<![^ ])'+|'+(?![^ ])","").trim();
 }
 /** The cue to show at this time into the song, or -1. */
 int at(long now){
  int i=Arrays.binarySearch(time,now);if(i<0)i=-i-2;
  return i<0||now>=time[i]+STAY?-1:cue[i];
 }
 /** When the last line begins; before everything when there is none. */
 long last(){return time.length==0?Long.MIN_VALUE/2:time[time.length-1];}
 /** Whether two rows, each with its own start, show the same lines, every one within a second. */
 static boolean agree(LyricLines a,long startA,LyricLines b,long startB){
  LyricWords x=of(a),y=of(b);if(x.lines.length==0||!Arrays.equals(x.lines,y.lines))return false;
  for(int i=0;i<x.time.length;i++)if(Math.abs(startA+x.time[i]-startB-y.time[i])>1000)return false;
  return true;
 }
 /** Letters in threes, in order of size and as often as they come. */
 long[] threes(){
  StringBuilder b=new StringBuilder();for(String s:lines)b.append(s).append(' ');
  long[] r=new long[Math.max(0,b.length()-2)];for(int i=0;i<r.length;i++)r[i]=(long)b.charAt(i)<<32|(long)b.charAt(i+1)<<16|b.charAt(i+2);
  Arrays.sort(r);return r;
 }
 /** Whether the shorter of two texts has at least four fifths of its threes in the other. */
 static boolean alike(long[] a,long[] b){
  int same=0;for(int i=0,k=0;i<a.length&&k<b.length;)if(a[i]==b[k]){same++;i++;k++;}else if(a[i]<b[k])i++;else k++;
  return same>0&&same*5>=Math.min(a.length,b.length)*4;
 }
}
