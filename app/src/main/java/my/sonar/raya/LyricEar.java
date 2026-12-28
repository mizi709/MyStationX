package my.sonar.raya;
import java.nio.ByteBuffer;
/** Takes PCM16/PCM float audio on its way to the speaker and hands out 50 ms blocks at 16 kHz: what both sides share, then what they do not. Runs on the playback thread, so it only averages and copies. */
final class LyricEar {
 static final int HZ=16000,HOP=800;
 /** at: presentation time of the block's first sample, in microseconds. */
 interface Out {void block(float[] pcm,long at);}
 volatile Out out;
 /** A fault happened. Nothing listens again until Ambient is opened anew. */
 volatile boolean broken;
 /** Presentation time at the speaker, in microseconds. Long.MIN_VALUE: not known. */
 volatile long cursor=Long.MIN_VALUE;
 /** Goes up when the sound breaks off: a flush, or a jump of more than a second. Times from before then mean nothing. */
 volatile int breaks;
 long heard(){long us=cursor;return us==Long.MIN_VALUE?us:us/1000;}
 volatile int rate,channels,bytesPerSample=2;
 volatile long blocks;
 private float[] block=new float[2*HOP];private int fill;
 private double need,sum,side;        // input samples still missing from the output sample, and what it has so far
 private long base=Long.MIN_VALUE,read;private volatile boolean fresh=true;
 synchronized void configure(int hz,int ch){configure(hz,ch,2);}
 synchronized void configure(int hz,int ch,int bytes){rate=hz;channels=ch;bytesPerSample=bytes;clear();}
 boolean supported(){return rate>=HZ&&channels>=1&&channels<=8&&(bytesPerSample==2||bytesPerSample==4);}
 synchronized void clear(){base=cursor=Long.MIN_VALUE;fresh=true;blocks=0;breaks++;}
 /** Never throws: a fault in the lyrics must not reach the sound. After one, it stops listening. */
 void sample(ByteBuffer pcm,long pts){
  Out o=out;if(o==null){fresh=true;return;}
  try{read(o,pcm,pts);}catch(RuntimeException fault){broken=true;out=null;fresh=true;}
 }
 private synchronized void read(Out o,ByteBuffer pcm,long pts){
  if(!supported())return;
  long jump=fresh||base==Long.MIN_VALUE?Long.MAX_VALUE:Math.abs(pts-base-read*1000000L/rate);
  if(jump>60000){
   if(!fresh&&jump>1000000)breaks++;
   base=pts;read=0;fill=0;fresh=false;need=rate/(double)HZ;sum=side=0;}
  int stride=channels*bytesPerSample;double step=rate/(double)HZ;
  for(int i=pcm.position();i<=pcm.limit()-stride;i+=stride){
   float l=sampleAt(pcm,i,bytesPerSample),r=channels==1?l:sampleAt(pcm,i+bytesPerSample,bytesPerSample);
   float x=(l+r)*.5f,y=(l-r)*.5f;read++;
   if(need>1){sum+=x;side+=y;need-=1;continue;}
   block[fill]=(float)((sum+x*need)/step);block[HOP+fill++]=(float)((side+y*need)/step);
   double rest=1-need;sum=x*rest;side=y*rest;need=step-rest;
   if(fill==HOP){
    blocks++;o.block(block,base+Math.round((read*(double)HZ/rate-HOP)*1e6/HZ));
    block=new float[2*HOP];fill=0;
   }
  }
 }
 private static float sampleAt(ByteBuffer b,int i,int bytes){
  if(bytes==2)return ((b.get(i)&255)|(b.get(i+1)<<8))/32768f;
  int bits=(b.get(i)&255)|((b.get(i+1)&255)<<8)|((b.get(i+2)&255)<<16)|(b.get(i+3)<<24);
  float f=Float.intBitsToFloat(bits);return Float.isNaN(f)||Float.isInfinite(f)?0:Math.max(-1,Math.min(1,f));
 }
}
