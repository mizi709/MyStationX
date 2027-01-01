package my.sonar.raya;
import java.io.*;
import java.util.*;
/**
 * Lyrics found before, kept on the device. Stations play the same songs again and again, and in a car the connection comes and
 * goes: a song heard last week needs neither. What was found counts for a month; after that it is asked for again and
 * serves only when nobody answers. Under a name that cannot be read back, gone when lyrics are turned off.
 */
final class LyricShelf {
 private static final int MAGIC=0x4C530001,FILES=400;private static final long BYTES=12000000,FRESH=30L*86400000;
 static volatile File dir;                        // null: nothing is kept
 static volatile int version;                     // of the app: what another one chose is asked for again
 private static int erased;
 private static File file(File d,String key)throws IOException{
  try{StringBuilder b=new StringBuilder();byte[] x=java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes("UTF-8"));for(int i=0;i<16;i++)b.append(String.format(Locale.ROOT,"%02x",x[i]));return new File(d,b.toString());}
  catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
 }
 /** Null when there is nothing, or when it is old and old will not do. */
 static List<LyricLines> take(String key,boolean old){
  File d=dir;if(d==null)return null;File f=null;
  try{
   f=file(d,key);if(!f.exists())return null;
   try(DataInputStream i=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
    if(i.readInt()!=MAGIC)throw new IOException("other version");long age=System.currentTimeMillis()-i.readLong();boolean mine=i.readInt()==version;if(!old&&(age<0||age>FRESH||!mine))return null;
    int n=i.readInt();if(n<1||n>64)throw new IOException("rows");List<LyricLines> out=new ArrayList<>();for(int k=0;k<n;k++)out.add(LyricLines.read(i));
    f.setLastModified(System.currentTimeMillis());return out;
   }
  }catch(IOException|RuntimeException bad){if(f!=null)f.delete();return null;}
 }
 static void keep(String key,List<LyricLines> rows){
  File d=dir;if(d==null||rows.isEmpty()||rows.size()>64)return;int was;synchronized(LyricShelf.class){was=erased;}File t=null;
  try{
   ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream o=new DataOutputStream(b);o.writeInt(MAGIC);o.writeLong(System.currentTimeMillis());o.writeInt(version);o.writeInt(rows.size());for(LyricLines l:rows)l.write(o);
   synchronized(LyricShelf.class){
    if(was!=erased)return;if(!d.isDirectory()&&!d.mkdirs())return;
    t=File.createTempFile("new",null,d);try(FileOutputStream f=new FileOutputStream(t)){b.writeTo(f);}if(!t.renameTo(file(d,key)))t.delete();tidy(d);
   }
  }catch(IOException|RuntimeException full){if(t!=null)t.delete();}
 }
 static synchronized void erase(File d){erased++;File[] all=d.listFiles();if(all!=null)for(File f:all)f.delete();d.delete();}
 private static void tidy(File d){
  File[] all=d.listFiles();if(all==null)return;long size=0;for(File f:all)size+=f.length();if(all.length<=FILES&&size<=BYTES)return;
  final Map<File,Long> age=new HashMap<>();for(File f:all)age.put(f,f.lastModified());Arrays.sort(all,(x,y)->Long.compare(age.get(x),age.get(y)));
  for(int i=0;i<all.length&&(all.length-i>FILES||size>BYTES);i++){size-=all[i].length();all[i].delete();}
 }
}
