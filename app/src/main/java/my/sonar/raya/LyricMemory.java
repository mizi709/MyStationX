package my.sonar.raya;
import java.io.*;
import java.util.*;
/**
 * Songs this device has heard before, by artist and title. Stations play the same recordings again and again. Once ten
 * seconds, twice, are recognised as a recording heard earlier, the singing noted then counts as heard now: the whole song,
 * also when we tuned in halfway. It never says which words are sung or when a line comes; that is still up to the fit.
 * Only songs heard from beginning to end are kept. With half a song in memory, its second chorus would be taken for the
 * first: in our recordings that put lyrics in the wrong place in 13 of 185
 * tries. A station may also cut a song short, so one that ends well before its lyrics do is not used either.
 * Kept are prints and how likely singing was, 20 kB for a song; no sound and no lyrics. Worker thread only.
 */
final class LyricMemory {
 private static final int MAGIC=0x4C4D3031,KINDS=3,FILES=200,BYTES=4000000,LONGEST=LyricVoice.RATE*480,SHORTEST=LyricVoice.RATE*100,STEP=50,STRIDE=LyricPrint.WINDOW*LyricPrint.ROWS;
 /** Below this, ten seconds are not the ones remembered for that place; twice in a row, and it is another version after all. */
 private static final double OTHER=.6;private static final int MISSES=2;
 static final class Song {
  File file;LyricPrint print;float[] voice;
  /** Where it may begin, from its first row. */
  LyricTracker.Range began;
 }
 final File dir;private String key;private final List<Song> songs=new ArrayList<>();
 private Song on;private long zero;               // the song recognised, and when its first row was or will be heard
 private Song maybe;private long maybeZero,next=Long.MIN_VALUE;private int misses;
 LyricMemory(File d){dir=d;synchronized(LyricMemory.class){since=erased;}}
 static String key(String artist,String title){return LyricMatch.artistKey(LyricSource.first(artist))+"\n"+LyricMatch.normalize(LyricSource.plain(title));}
 /** Raised by every erase. A memory from before it may still have songs waiting to be written, and writes none of them. */
 private static int erased;private final int since;
 static synchronized void erase(File dir){erased++;File[] all=dir.listFiles();if(all!=null)for(File f:all)f.delete();dir.delete();}
 boolean known(){return on!=null;}
 int kinds(){return songs.size();}
 LyricTracker.Range began(){return on==null?null:shift(on.began,zero);}
 private static LyricTracker.Range shift(LyricTracker.Range r,long by){return new LyricTracker.Range(r.lo+by,r.hi+by,r.a+by,r.b+by,r.spread);}
 private void lost(){on=maybe=null;misses=0;}
 /** The sound broke off: what was recognised may have moved. */
 void restart(){lost();next=Long.MIN_VALUE;}
 void open(String k){
  if(k.equals(key))return;key=k;songs.clear();restart();
  for(int i=0;i<KINDS;i++){File f=file(k,i);if(f.exists())try{songs.add(read(f));}catch(IOException|RuntimeException bad){f.delete();}}
 }
 /** Looks at every ten seconds that have come in since the last time. True when what was recognised no longer holds. */
 boolean hear(LyricVoice v,int from,int to,List<LyricLines> lines){
  boolean gone=false;if(songs.isEmpty()||to<=from)return false;
  int i=next==Long.MIN_VALUE||next<v.time(from)?from:v.at(next);
  for(;i+STRIDE<=to;i+=STRIDE){
   next=v.time(i+STRIDE);LyricPrint q=LyricPrint.of(v,i,i+STRIDE);long at=v.time(i)/1000;
   if(on!=null){if(!differs(on,q,at,zero))misses=0;else if(++misses>=MISSES){lost();gone=true;}continue;}
   Song s=null;long z=0;for(Song x:songs){if(!whole(x,lines))continue;int o=x.print.find(q);if(o>=0){s=x;z=at-o*(long)(STEP*LyricPrint.ROWS);break;}}
   if(s==null)continue;
   if(maybe==s&&Math.abs(z-maybeZero)<=300&&holds(s,z,v,from,i)){on=s;zero=z;misses=0;}
   maybe=s;maybeZero=z;
  }
  return gone;
 }
 /** Whether it goes on until the last line of the lyrics, give or take a refrain that fades out. */
 private static boolean whole(Song s,List<LyricLines> lines){
  long last=Long.MAX_VALUE;for(LyricLines l:lines)last=Math.min(last,LyricWords.of(l).last());
  return !lines.isEmpty()&&s.voice.length*(long)STEP-s.began.a>=last-20000;
 }
 /** Whether everything heard so far, not only the last twenty seconds, is what is remembered for its place. */
 private static boolean holds(Song s,long zero,LyricVoice v,int from,int to){
  int other=0,all=0;for(int i=to-STRIDE;i>=from;i-=STRIDE){all++;if(differs(s,LyricPrint.of(v,i,i+STRIDE),v.time(i)/1000,zero))other++;}
  return other*4<=all;
 }
 /** False also where nothing is remembered, or where the song before may still be on. */
 private static boolean differs(Song s,LyricPrint q,long at,long zero){
  int o=(int)Math.round((at-zero)/(double)(STEP*LyricPrint.ROWS));if(o<s.began.b/(STEP*LyricPrint.ROWS)||o<0||o+q.size()>s.print.size())return false;
  double x=s.print.score(q,o);return x>0&&x<OTHER;
 }
 /** How likely singing was, 20 times a second: now where we heard it, and as remembered where we did not (yet). */
 static final class Heard {final float[] voice;final long at;Heard(float[] v,long a){voice=v;at=a;}}
 Heard with(float[] voice,long at){
  if(on==null)return new Heard(voice,at);
  int shift=(int)Math.round((zero-at)/(double)STEP),a=Math.min(0,shift),b=Math.max(voice.length,shift+on.voice.length);
  float[] r=new float[b-a];System.arraycopy(on.voice,0,r,shift-a,on.voice.length);System.arraycopy(voice,0,r,-a,voice.length);
  return new Heard(r,at+a*(long)STEP);
 }
 /** Notes a song that is over and was heard from beginning to end. */
 void keep(LyricVoice v,int from,int to,LyricTracker.Range began){
  if(key==null)return;
  if(on!=null){on.file.setLastModified(System.currentTimeMillis());return;}
  if(to-from<SHORTEST||to-from>LONGEST)return;
  try{
   Song s=new Song();s.print=LyricPrint.of(v,from,to);s.voice=v.sung(from,from+s.print.size()*LyricPrint.ROWS);s.began=shift(began,-v.time(from)/1000);
   if(songs.size()<KINDS){s.file=file(key,songs.size());songs.add(s);}
   else{Song old=songs.get(0);for(Song x:songs)if(x.file.lastModified()<old.file.lastModified())old=x;s.file=old.file;songs.set(songs.indexOf(old),s);}
   synchronized(LyricMemory.class){if(since!=erased)return;write(s);tidy();}
  }catch(IOException|RuntimeException full){}
 }
 private File file(String k,int i){
  try{StringBuilder b=new StringBuilder();for(byte x:java.security.MessageDigest.getInstance("SHA-256").digest(k.getBytes("UTF-8")))b.append(String.format(Locale.ROOT,"%02x",x));return new File(dir,b.substring(0,32)+"-"+i);}
  catch(java.security.NoSuchAlgorithmException|UnsupportedEncodingException e){throw new IllegalStateException(e);}
 }
 private void write(Song s)throws IOException{
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("folder");
  File t=File.createTempFile("new",null,dir);
  try(DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(t)))){
   o.writeInt(MAGIC);o.writeInt(s.print.size());LyricTracker.Range r=s.began;
   o.writeLong(r.lo);o.writeLong(r.hi);o.writeLong(r.a);o.writeLong(r.b);o.writeDouble(r.spread);
   for(int i=0;i<s.print.size();i++){int u=s.print.up[i],k=s.print.known[i];o.writeByte(u>>16);o.writeShort(u);o.writeByte(k>>16);o.writeShort(k);o.writeByte(Math.round(s.voice[2*i]*32));o.writeByte(Math.round(s.voice[2*i+1]*32));}
  }
  if(!t.renameTo(s.file)){t.delete();throw new IOException("name");}
 }
 private static Song read(File f)throws IOException{
  try(DataInputStream i=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
   if(i.readInt()!=MAGIC)throw new IOException("other version");int n=i.readInt();if(n<LyricPrint.WINDOW||n>LONGEST/LyricPrint.ROWS)throw new IOException("size");
   Song s=new Song();s.file=f;s.began=new LyricTracker.Range(i.readLong(),i.readLong(),i.readLong(),i.readLong(),i.readDouble());
   if(s.began.hi<=s.began.lo||s.began.hi-s.began.lo>300000||!(s.began.spread>0))throw new IOException("range");
   int[] u=new int[n],k=new int[n];s.voice=new float[2*n];
   for(int j=0;j<n;j++){u[j]=i.readUnsignedByte()<<16|i.readUnsignedShort();k[j]=i.readUnsignedByte()<<16|i.readUnsignedShort();s.voice[2*j]=i.readByte()/32f;s.voice[2*j+1]=i.readByte()/32f;}
   s.print=new LyricPrint(u,k);return s;
  }
 }
 private void tidy(){
  File[] all=dir.listFiles();if(all==null)return;long size=0;for(File f:all)size+=f.length();if(all.length<=FILES&&size<=BYTES)return;
  final Map<File,Long> age=new HashMap<>();for(File f:all)age.put(f,f.lastModified());
  Arrays.sort(all,(x,y)->Long.compare(age.get(x),age.get(y)));for(int i=0;i<all.length&&(all.length-i>FILES||size>BYTES);i++){size-=all[i].length();all[i].delete();}
 }
}
