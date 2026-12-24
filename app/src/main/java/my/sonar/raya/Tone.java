package my.sonar.raya;
import android.content.*;
import android.media.audiofx.Equalizer;
import android.media.audiofx.AudioEffect;

final class Tone {
 static final String[] names={"Off","Flat","Bass","Speech","Cinema","Treble","Custom"};
 static final String[] hz={"60 Hz","230 Hz","910 Hz","3.6 kHz","14 kHz"};
 static final int[][] curves={{0,0,0,0,0},{0,0,0,0,0},{5,3,0,-1,0},{-3,-1,3,4,1},{4,1,-1,2,3},{-1,0,0,2,4}};
 static int gain(SharedPreferences p,int preset,int band){
  return preset==6?p.getInt("band"+band,0):curves[preset][band];
 }
 static int closest(int milliHz){
  int[] mid={117000,458000,1810000,7100000};int i=0;
  while(i<4&&milliHz>=mid[i])i++;return i;
 }
 Equalizer effect;
 void close(){if(effect!=null){try{effect.release();}catch(RuntimeException ignored){}effect=null;}}
 boolean car;
 boolean apply(Context c,int id){
  close();SharedPreferences p=c.getSharedPreferences("sona",0);int preset=p.getInt("eq",0);
  if(car&&p.getInt("carPreset",0)>0)preset=p.getInt("carPreset",0);
  if(preset==0||id<=0)return true;
  try{
   effect=new Equalizer(0,id);short[] range=effect.getBandLevelRange();
   for(short b=0;b<effect.getNumberOfBands();b++){
    int mb=100*gain(p,preset,closest(effect.getCenterFreq(b)));
    effect.setBandLevel(b,(short)Math.max(range[0],Math.min(range[1],mb)));
   }
   if(effect.setEnabled(true)==AudioEffect.SUCCESS)return true;
  }catch(RuntimeException ignored){}
  close();return false;
 }
}
