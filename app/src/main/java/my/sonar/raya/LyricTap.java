package my.sonar.raya;
import androidx.media3.common.*;
import androidx.media3.exoplayer.audio.*;
import java.nio.ByteBuffer;
/** Lets LyricEar hear what goes to the speaker. Whatever happens in there, the sound goes on. */
final class LyricTap extends ForwardingAudioSink {
 private final LyricEar ear;private ByteBuffer pending;
 LyricTap(AudioSink s,LyricEar e){super(s);ear=e;}
 @Override public void configure(Format f,int size,int[] map)throws ConfigurationException{
  super.configure(f,size,map);pending=null;ear.configure(f.sampleRate,f.channelCount,f.pcmEncoding==C.ENCODING_PCM_16BIT?2:f.pcmEncoding==C.ENCODING_PCM_FLOAT?4:0);
 }
 @Override public boolean handleBuffer(ByteBuffer data,long pts,int units)throws InitializationException,WriteException{
  if(pending!=data){pending=data;ear.sample(data,pts);}
  boolean done=super.handleBuffer(data,pts,units);if(done)pending=null;return done;
 }
 @Override public long getCurrentPositionUs(boolean ended){long us=super.getCurrentPositionUs(ended);ear.cursor=us;return us;}
 @Override public void flush(){pending=null;ear.clear();super.flush();}
 @Override public void reset(){pending=null;ear.clear();super.reset();}
}
