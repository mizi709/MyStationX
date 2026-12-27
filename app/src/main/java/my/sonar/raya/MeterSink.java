package my.sonar.raya;
import android.content.Context;
import androidx.media3.common.*;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.audio.*;
import java.nio.ByteBuffer;

final class MeterSink extends ForwardingAudioSink {
    final Spectrum levels;
    final LyricEar ear;
    private ByteBuffer pending;
    MeterSink(AudioSink delegate,Spectrum meter,LyricEar lyrics){super(delegate);levels=meter;ear=lyrics;}
    static DefaultRenderersFactory factory(Context context,Spectrum meter,LyricEar ear){
        return new DefaultRenderersFactory(context){
            @Override protected AudioSink buildAudioSink(Context ctx,boolean floating,boolean playback){
                AudioSink original=super.buildAudioSink(ctx,floating,playback);
                return original==null?null:new MeterSink(original,meter,ear);
            }
        };
    }
    @Override public void configure(Format f,int size,int[] map)throws ConfigurationException{
        super.configure(f,size,map);
        pending=null;
        levels.configure(f.pcmEncoding==C.ENCODING_PCM_16BIT?f.sampleRate:0,f.channelCount);
        ear.configure(f.pcmEncoding==C.ENCODING_PCM_16BIT?f.sampleRate:0,f.channelCount);
    }
    @Override public boolean handleBuffer(ByteBuffer data,long pts,int units)throws InitializationException,WriteException{
        if(pending!=data){
            pending=data;
            levels.sample(data,pts);
            ear.sample(data,pts);
        }
        boolean done=super.handleBuffer(data,pts,units);
        if(done)pending=null;
        return done;
    }
    @Override public long getCurrentPositionUs(boolean ended){
        long us=super.getCurrentPositionUs(ended);
        levels.cursor=us;
        return us;
    }
    @Override public void flush(){pending=null;levels.clear();ear.clear();super.flush();}
    @Override public void reset(){pending=null;levels.clear();ear.clear();super.reset();}
}
