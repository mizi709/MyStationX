package my.sonar.raya;
import java.nio.*;
import java.util.*;
public final class SpectrumTest {
 // Numerical filter response only. No device audio or files.
 static void check(int rate,int channels,int band){
  Spectrum meter=new Spectrum();meter.configure(rate,channels);meter.enabled=true;
  float[] levels=new float[7];
  int n=rate/32;
  ByteBuffer frame=ByteBuffer.allocateDirect(n*channels*2+6).order(ByteOrder.LITTLE_ENDIAN);
  for(int i=0;i<9;i++){
   frame.clear();frame.position(6);
   for(int j=0;j<n;j++){
    short test=(short)(11000*Math.sin(2*Math.PI*Spectrum.HZ[band]*(n*i+j)/rate));
    frame.putShort(test);
    if(channels==2)frame.putShort((short)-test);
   }
   frame.position(6);
   ByteBuffer saved=ByteBuffer.allocate(frame.remaining());saved.put(frame.duplicate());saved.flip();
   long pts=5000000L+n*i*1000000L/rate;
   meter.sample(frame,pts);
   assert frame.position()==6&&frame.equals(saved);
   meter.cursor=pts+n*1000000L/rate;
   assert meter.read(levels);
  }
  for(int j=0;j<7;j++)if(j!=band)assert levels[band]>levels[j]:Arrays.toString(levels);
  assert levels[band]>.5;
  meter.cursor+=250000;assert !meter.read(levels);
  meter.clear();assert !meter.read(levels);
 }
 public static void main(String[] args){
  for(int hz:new int[]{22050,44100,48000}){
   for(int ch=1;ch<=2;ch++)for(int i=0;i<7;i++)check(hz,ch,i);
   System.out.println("PASS "+hz+" Hz: seven bands, mono and opposite-phase stereo, unchanged buffers, stale frames rejected");
  }
  Spectrum meter=new Spectrum();meter.configure(48000,2);
  ByteBuffer blank=ByteBuffer.allocate(6000);
  float[] values=new float[7];meter.sample(blank,0);meter.cursor=31250;
  assert !meter.read(values);
  meter.enabled=true;meter.sample(blank,0);meter.cursor=31250;
  assert meter.read(values)&&Arrays.equals(values,new float[7]);
  System.out.println("PASS disabled analysis and silence");
  float value=Spectrum.ease(0,1);assert value>0&&value<1;
  int ticks=0;
  while(value>0&&ticks<35){float before=value;value=Spectrum.ease(value,0);assert before>value;ticks++;}
  assert ticks>1&&ticks<=22&&value==0;
  System.out.println("PASS smooth decay reaches rest in "+ticks+" ticks");
  meter.configure(0,2);meter.sample(blank,5000000);meter.cursor=5031250;
  assert !meter.read(values);
  System.out.println("PASS unsupported format stays idle");
 }
}
