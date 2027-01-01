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
 final String[] lines;final long[] time;private final long[] end;private final int[] cue;
 private LyricWords(LyricLines l){
  String[] s=new String[l.size()];long[] t=new long[s.length],e=new long[s.length];int[] c=new int[s.length];int n=0;
  for(int i=0;i<s.length;i++){String w=words(l.shown(i));if(!w.isEmpty()){s[n]=w;t[n]=l.time(i);e[n]=t[n]+STAY;c[n++]=i;}else if(n>0&&!l.text(i).equals(l.shown(i)))e[n-1]=Math.min(e[n-1],l.time(i));}
  lines=Arrays.copyOf(s,n);time=Arrays.copyOf(t,n);end=Arrays.copyOf(e,n);cue=Arrays.copyOf(c,n);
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
 /** The line being sung at this time into the song, or -1: in a pause, and while a line in doubt is sung. */
 int at(long now){
  int i=Arrays.binarySearch(time,now);if(i<0)i=-i-2;
  return i<0||now>=end[i]?-1:cue[i];
 }
 /** Whether anything is sung about then, three seconds either way. */
 boolean sings(long t){return at(t)>=0||at(t+3000)>=0||at(t-3000)>=0;}
 /** Whether a line within five seconds of then has at least half of these words: the same line, spelled otherwise. */
 boolean about(String line,long t){
  List<String> w=Arrays.asList(line.split(" "));
  for(int i=0;i<lines.length;i++)if(Math.abs(time[i]-t)<=5000){List<String> o=new ArrayList<>(Arrays.asList(lines[i].split(" ")));int both=0;for(String x:w)if(o.remove(x))both++;if(both>0&&both*2>=w.size())return true;}
  return false;
 }
 int cue(int line){return cue[line];}
 /** How much later than in the other row this one's lines come, by the middle of those that both have; or MIN_VALUE when they have none. */
 long later(LyricWords other){
  java.util.Map<String,java.util.ArrayDeque<Long>> at=new HashMap<>();for(int i=0;i<other.lines.length;i++){java.util.ArrayDeque<Long> q=at.get(other.lines[i]);if(q==null)at.put(other.lines[i],q=new java.util.ArrayDeque<>());q.add(other.time[i]);}
  long[] d=new long[lines.length];int n=0;for(int i=0;i<lines.length;i++){java.util.ArrayDeque<Long> q=at.get(lines[i]);if(q!=null&&!q.isEmpty())d[n++]=time[i]-q.poll();}
  if(n==0)return Long.MIN_VALUE;d=Arrays.copyOf(d,n);Arrays.sort(d);return d[n/2];
 }
 /** When the last line begins; before everything when there is none. */
 long last(){return time.length==0?Long.MIN_VALUE/2:time[time.length-1];}
 /**
  * Whether two rows, each with its own start, do not contradict each other: every line that either may show, the other has
  * within a second. Rows settled together have the same words there; which of them are hidden for their time may differ.
  */
 static boolean agree(LyricLines a,long startA,LyricLines b,long startB){
  if(a.places!=null&&b.places!=null&&a.places.length==b.places.length){
   int n=0;for(int k=0;k<a.places.length;k++)if(a.showing.get(k)||b.showing.get(k)){n++;if(Math.abs(startA+a.places[k]-startB-b.places[k])>1000)return false;}
   return n>0;
  }
  LyricWords x=of(a),y=of(b);if(x.lines.length==0||!Arrays.equals(x.lines,y.lines))return false;
  for(int i=0;i<x.time.length;i++)if(Math.abs(startA+x.time[i]-startB-y.time[i])>1000)return false;
  return true;
 }
 /**
  * Only the lines that all rows have, with the same words, in the same order and at the same place in the song, may be shown.
  * The rhythm of the singing says when, never which of two texts is right. The other lines are in doubt. When a row would lose
  * more than a quarter of its lines there are no lyrics at all.
  * Rows whose lines are also at the same time are put in groups; a line that strays in time is in doubt in its whole group, by
  * the same limit. Groups are left for the rhythm to choose between, and no row is dropped.
  */
 static List<LyricLines> settle(List<LyricLines> rows){
  String[] all=null;for(LyricLines l:rows)all=all==null?of(l).lines:common(all,of(l).lines);
  long[] place=all==null?null:spread(rows,all,new int[rows.size()][all.length]);
  for(LyricLines l:rows)if(shared(Collections.singletonList(l),all,place)==null)return new ArrayList<>();
  List<List<LyricLines>> groups=new ArrayList<>();
  next:for(LyricLines l:rows){
   for(List<LyricLines> g:groups){g.add(l);if(shared(g,all,place)!=null)continue next;g.remove(g.size()-1);}
   groups.add(new ArrayList<>(Collections.singletonList(l)));
  }
  List<LyricLines> out=new ArrayList<>();for(List<LyricLines> g:groups)out.addAll(shared(g,all,place));return out;
 }
 /** How far apart in time the rows have each line, once laid side by side by their middle difference. Notes the cues too. */
 private static long[] spread(List<LyricLines> rows,String[] all,int[][] cue){
  int n=all.length;long[] lo=new long[n],hi=new long[n],first=null;
  for(int r=0;r<cue.length;r++){
   LyricWords w=of(rows.get(r));long[] t=new long[n],d=new long[n];
   for(int i=0,k=0;k<n;i++)if(all[k].equals(w.lines[i])){t[k]=w.time[i];cue[r][k++]=w.cue[i];}
   if(first==null)first=t;for(int k=0;k<n;k++)d[k]=t[k]-first[k];
   long[] o=d.clone();Arrays.sort(o);for(int k=0;k<n;k++){long x=d[k]-o[n/2];lo[k]=Math.min(lo[k],x);hi[k]=Math.max(hi[k],x);}
  }
  for(int k=0;k<n;k++)hi[k]-=lo[k];return hi;
 }
 /** The rows of a group with their doubts, or null when too much of one would be in doubt. */
 private static List<LyricLines> shared(List<LyricLines> rows,String[] all,long[] place){
  int[][] cue=new int[rows.size()][all.length];long[] apart=spread(rows,all,cue);
  List<LyricLines> out=new ArrayList<>();
  for(int r=0;r<cue.length;r++){
   LyricWords w=of(rows.get(r));BitSet doubt=new BitSet(),show=new BitSet();for(int c:w.cue)doubt.set(c);
   for(int k=0;k<all.length;k++)if(apart[k]<=APART&&place[k]<=PLACE){doubt.clear(cue[r][k]);show.set(k);}
   if(doubt.cardinality()*4>w.cue.length)return null;
   LyricLines l=rows.get(r).doubting(doubt);l.showing=show;l.places=new long[all.length];for(int k=0;k<all.length;k++)l.places[k]=l.time(cue[r][k]);out.add(l);
  }
  return out;
 }
 /** Less than the second that agree() allows, as each row's start is found on its own. And less than a line takes: further off, the same words are another line. */
 static final int APART=700,PLACE=2000;
 String[] words(){return String.join(" ",lines).split(" ");}
 /**
  * One more vote for each line of which the other text has all words, with none between. When whole is set, neither may there
  * be one before or after them on the same line: "satu dua" is not "satu dua tiga". Where the two only break the lines elsewhere, all words are there.
  */
 void count(String[] mine,LyricWords text,boolean whole,int weight,int[] votes){
  String[] other=text.words();BitSet edge=new BitSet();int e=0;for(String l:text.lines){edge.set(e);e+=l.split(" ").length;}edge.set(e);
  int[] at=new int[mine.length];Arrays.fill(at,-1);int a=0,az=mine.length,bz=other.length; // where each word is in the other
  while(a<az&&a<bz&&mine[a].equals(other[a])){at[a]=a;a++;}       // mostly the same: what is left is little work
  while(az>a&&bz>a&&mine[az-1].equals(other[bz-1]))at[--az]=--bz;
  int n=az-a,m=bz-a;if((long)n*m>WORK)return;
  int[][] c=new int[n+1][m+1];
  for(int i=n-1;i>=0;i--)for(int k=m-1;k>=0;k--)c[i][k]=mine[a+i].equals(other[a+k])?c[i+1][k+1]+1:Math.max(c[i+1][k],c[i][k+1]);
  for(int i=0,k=0;i<n&&k<m;)if(mine[a+i].equals(other[a+k])){at[a+i]=a+k;i++;k++;}else if(c[i+1][k]>=c[i][k+1])i++;else k++;
  for(int l=0,i=0;l<lines.length;l++){boolean every=true;for(int s=i,z=i+lines[l].split(" ").length;i<z;i++)every&=at[i]>=0&&(i==s?!whole||i>0&&at[i-1]==at[i]-1||edge.get(at[i]):at[i]==at[i-1]+1);if(whole&&every&&(i==mine.length||at[i]!=at[i-1]+1)&&!edge.get(at[i-1]+1))every=false;if(every)votes[l]+=weight;}
 }
 private static final long WORK=4000000;
 /** Whether two rows with one text have all but an eighth of the lines at the same place in the song, wherever the song itself starts. */
 static boolean near(LyricLines a,LyricLines b){return near(of(a).time,of(b).time);}
 static boolean near(long[] x,long[] y){
  long[] d=new long[x.length];for(int i=0;i<d.length;i++)d[i]=x[i]-y[i];
  long[] o=d.clone();Arrays.sort(o);int off=0;for(long v:d)if(Math.abs(v-o[o.length/2])>PLACE/2)off++;return off*8<=d.length;
 }
 /** Rows with one text, of which only the lines are shown that more than half of all have. */
 static List<LyricLines> settle(List<LyricLines> rows,int[] votes,int all){
  List<LyricLines> out=new ArrayList<>();
  for(LyricLines l:settle(rows)){
   BitSet doubt=new BitSet(),show=(BitSet)l.showing.clone();
   for(int k=0;k<l.places.length;k++)if(votes[k]*2<=all)show.clear(k);
   if((votes.length-show.cardinality())*4>votes.length)return new ArrayList<>();
   LyricLines from=null;for(LyricLines r:rows)if(LyricSource.compare(r,l)==0)from=r;if(from==null)return new ArrayList<>();
   int[] cue=of(from).cue;for(int k=0;k<cue.length;k++)if(!show.get(k))doubt.set(cue[k]);
   LyricLines x=from.doubting(doubt);x.showing=show;x.places=l.places;out.add(x);
  }
  return out;
 }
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
