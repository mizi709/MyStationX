package my.sonar.raya;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
/** Replays recorded broadcasts through the app's own classes. See README.md. Recordings and lyrics stay outside the repository. */
public class Replay {
 static LyricVoice listen(String pcm,int rate,double from,double to,byte[] model)throws Exception{
  LyricVoice v=new LyricVoice(model);LyricEar ear=new LyricEar();ear.out=v::add;ear.configure(rate,2);
  try(RandomAccessFile f=new RandomAccessFile(pcm,"r")){
   long a=Math.round(from*rate),b=Math.min(f.length()/4,Math.round(to*rate));byte[] d=new byte[4608*4];f.seek(a*4);
   for(long i=a;i<b;){int n=(int)Math.min(4608,b-i);f.readFully(d,0,n*4);ear.sample(ByteBuffer.wrap(d,0,n*4).order(ByteOrder.LITTLE_ENDIAN),i*1000000L/rate);i+=n;}
  }
  return v;
 }
 public static void main(String[] a)throws Exception{
  if(a[0].equals("features")){ // pcm rate from to out
   LyricVoice v=listen(a[1],Integer.parseInt(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4]),null);
   ByteBuffer o=ByteBuffer.allocate(v.size()*LyricVoice.F*4).order(ByteOrder.LITTLE_ENDIAN);
   for(int i=0;i<v.size();i++)for(float x:v.row(i))o.putFloat(x);
   Files.write(Paths.get(a[5]),o.array());return;
  }
  // model, then jobs on stdin: id pcm rate from to lo hi a b spread first step lrc...
  byte[] model=Files.readAllBytes(Paths.get(a[0]));BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
  for(String row;(row=in.readLine())!=null;){
   String[] j=row.split("\t");double from=Double.parseDouble(j[3]),to=Double.parseDouble(j[4]);
   LyricVoice v=listen(j[1],Integer.parseInt(j[2]),from,to,model);
   LyricTracker.Range r=new LyricTracker.Range(Long.parseLong(j[5]),Long.parseLong(j[6]),Long.parseLong(j[7]),Long.parseLong(j[8]),Double.parseDouble(j[9]));
   List<float[]> m=new ArrayList<>();List<LyricLines> l=new ArrayList<>();for(int i=12;i<j.length;i++)l.add(LyricLines.parse(new String(Files.readAllBytes(Paths.get(j[i])),"UTF-8")));l=LyricWords.settle(l);for(LyricLines x:l)m.add(LyricTracker.sung(x,1200));
   LyricGate gate=new LyricGate();
   for(int n=Integer.parseInt(j[10])*20;n<=v.size();n+=Integer.parseInt(j[11])*20){
    long t=System.nanoTime();LyricTracker.Fit f=LyricTracker.fit(v.sung(0,n),v.time(0)/1000,m,l,r);
    if(f!=null)System.out.println(j[0]+"\t"+(from+n/20.)+"\t"+f.lyrics+"\t"+f.start/1000.+"\t"+f.sure+"\t"+(System.nanoTime()-t)/1000000+"\t"+f.match+"\t"+gate.pass(f.sure(),l.get(f.lyrics),f.start));
   }
  }
 }
}
