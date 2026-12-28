package my.sonar.raya;
import java.text.Normalizer;
import java.util.*;
/**
 * The lines of a song that say something: what is compared is what is shown, and nothing else is shown. Two rows are the
 * same only when they have the same lines with the same words, one for one, so there is no judging which difference
 * matters. Only capitals and punctuation are passed over. Cues without words are neither compared nor shown.
 */
final class LyricWords {
 /** A line that nothing follows is no longer the current one after this. */
 static final int STAY=10000;
 final String[] lines;final long[] time;private final int[] cue;
 private LyricWords(LyricLines l){
  String[] s=new String[l.size()];long[] t=new long[s.length];int[] c=new int[s.length];int n=0;
  for(int i=0;i<s.length;i++){String w=words(l.shown(i));if(!w.isEmpty()){s[n]=w;t[n]=l.time(i);c[n++]=i;}}
  lines=Arrays.copyOf(s,n);time=Arrays.copyOf(t,n);cue=Arrays.copyOf(c,n);
 }
 static LyricWords of(LyricLines l){LyricWords w=l.words;if(w==null)l.words=w=new LyricWords(l);return w;}
 /** Words with one space between them, in one pass. An apostrophe counts inside a word only. NFC never makes a text more than three times as long. */
 private static String words(String s){
  s=Normalizer.normalize(s,Normalizer.Form.NFC).toLowerCase(Locale.ROOT);StringBuilder b=new StringBuilder(s.length());boolean gap=false,mark=false;
  for(int i=0,c;i<s.length();i+=Character.charCount(c)){
   c=s.codePointAt(i);
   if(!part(c)){if(c=='\''||c=='’')mark=true;else gap=true;continue;}
   if(b.length()>0&&(gap||mark))b.append(gap?' ':'\'');
   b.appendCodePoint(c);gap=mark=false;
  }
  return b.toString();
 }
 private static boolean part(int c){
  if(Character.isLetter(c))return true;int t=Character.getType(c);
  return t==Character.NON_SPACING_MARK||t==Character.COMBINING_SPACING_MARK||t==Character.ENCLOSING_MARK||t==Character.DECIMAL_DIGIT_NUMBER||t==Character.LETTER_NUMBER||t==Character.OTHER_NUMBER;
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
 /**
  * Puts rows that nearly agree in groups. In a group only the lines that all its rows have, in the same order and at the same
  * time once laid side by side, may be shown; the others are in doubt. A row that would cost any of them more than a quarter
  * of its lines is not of the group. Groups stay each other's rivals, and no row is dropped.
  */
 static List<LyricLines> settle(List<LyricLines> rows){
  List<List<LyricLines>> groups=new ArrayList<>();
  next:for(LyricLines l:rows){
   for(List<LyricLines> g:groups){g.add(l);if(shared(g)!=null)continue next;g.remove(g.size()-1);}
   groups.add(new ArrayList<>(Collections.singletonList(l)));
  }
  List<LyricLines> out=new ArrayList<>();for(List<LyricLines> g:groups)out.addAll(shared(g));return out;
 }
 /** The rows of a group with their doubts, or null when they are no group. */
 private static List<LyricLines> shared(List<LyricLines> rows){
  String[] all=null;for(LyricLines l:rows)all=all==null?of(l).lines:common(all,of(l).lines);
  int n=all.length;long[] lo=new long[n],hi=new long[n];int[][] cue=new int[rows.size()][n];long[] first=null;
  for(int r=0;r<cue.length;r++){
   LyricWords w=of(rows.get(r));long[] t=new long[n],d=new long[n];
   for(int i=0,k=0;k<n;i++)if(all[k].equals(w.lines[i])){t[k]=w.time[i];cue[r][k++]=w.cue[i];}
   if(first==null)first=t;for(int k=0;k<n;k++)d[k]=t[k]-first[k];
   long[] o=d.clone();Arrays.sort(o);for(int k=0;k<n;k++){long x=d[k]-o[n/2];lo[k]=Math.min(lo[k],x);hi[k]=Math.max(hi[k],x);}
  }
  List<LyricLines> out=new ArrayList<>();
  for(int r=0;r<cue.length;r++){
   LyricWords w=of(rows.get(r));BitSet doubt=new BitSet();for(int c:w.cue)doubt.set(c);
   for(int k=0;k<n;k++)if(hi[k]-lo[k]<=APART)doubt.clear(cue[r][k]);
   if(doubt.cardinality()*4>w.cue.length)return null;
   out.add(doubt.isEmpty()?rows.get(r):rows.get(r).doubting(doubt));
  }
  return out;
 }
 /** Less than the second that agree() allows, as each row's start is found on its own. */
 static final int APART=700;
 /** The longest run of lines, with gaps, that both have. */
 private static String[] common(String[] a,String[] b){
  if(Arrays.equals(a,b))return a;
  int[][] n=new int[a.length+1][b.length+1];
  for(int i=a.length-1;i>=0;i--)for(int k=b.length-1;k>=0;k--)n[i][k]=a[i].equals(b[k])?n[i+1][k+1]+1:Math.max(n[i+1][k],n[i][k+1]);
  String[] out=new String[n[0][0]];
  for(int i=0,k=0,m=0;m<out.length;)if(a[i].equals(b[k])){out[m++]=a[i++];k++;}else if(n[i+1][k]>=n[i][k+1])i++;else k++;
  return out;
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
