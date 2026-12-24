package my.sonar.raya;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Seven band-pass filters on decoded PCM. No samples leave the playback thread. */
final class Spectrum {
    static final int[] HZ={80,180,400,900,2000,4400,9500};
    static final int N=7, SIZE=96;
    final Smart.Level level=new Smart.Level();
    private final float[] a=new float[N],b=new float[N],c=new float[N];
    private final float[] z1=new float[N*2],z2=new float[N*2],energy=new float[N];
    private final long[] time=new long[SIZE];
    private final float[][] values=new float[SIZE][N];
    private int rate,channels,window,frames,head,count;
    private long previous=Long.MIN_VALUE;
    volatile boolean enabled;
    volatile long cursor=Long.MIN_VALUE;
    void configure(int hz,int ch){
        level.clear();
        rate=hz;channels=ch;window=Math.max(1,hz/32);
        for(int k=0;k<N;k++){
            if(HZ[k]>=hz*.47){a[k]=b[k]=c[k]=0;continue;}
            double w=2*Math.PI*HZ[k]/hz,alpha=Math.sin(w)/2.4;
            a[k]=(float)(alpha/(1+alpha));
            b[k]=(float)(2*Math.cos(w)/(1+alpha));
            c[k]=(float)((alpha-1)/(1+alpha));
        }
        clear();
    }
    synchronized void clear(){
        Arrays.fill(z1,0);Arrays.fill(z2,0);Arrays.fill(energy,0);
        frames=head=count=0;previous=cursor=Long.MIN_VALUE;
    }
    void sample(ByteBuffer pcm,long pts){
        level.sample(pcm,rate,channels);
        if(!enabled||rate<8000||channels<1||channels>32||pts==Long.MIN_VALUE)return;
        if(pts<previous||pts-previous>300000L)clear();
        previous=pts;
        int stride=channels*2,n=Math.min(2,channels),frame=0;
        for(int i=pcm.position();i<=pcm.limit()-stride;i+=stride,frame++){
            for(int ch=0;ch<n;ch++){
                int pos=i+ch*2;
                float x=((pcm.get(pos)&255)|(pcm.get(pos+1)<<8))/32768f;
                for(int k=0;k<N;k++){
                    int j=k+ch*N;
                    float v=a[k]*x, y=v+z1[j];
                    z1[j]=b[k]*y+z2[j];z2[j]=c[k]*y-v;
                    energy[k]+=y*y;
                }
            }
            if(++frames==window){
                for(int k=0;k<N;k++){
                    double rms=Math.sqrt(energy[k]/(frames*n));
                    energy[k]=(float)Math.min(1,Math.log1p(32*rms)/3.1);
                }
                save(pts+frame*1000000L/rate);
                Arrays.fill(energy,0);frames=0;
            }
        }
    }
    private synchronized void save(long us){
        time[head]=us;System.arraycopy(energy,0,values[head],0,N);
        head=(head+1)%SIZE;count=Math.min(count+1,SIZE);
    }
    synchronized boolean read(float[] levels){
        long now=cursor;
        if(now==Long.MIN_VALUE)return false;
        for(int i=1;i<=count;i++){
            int j=(head+SIZE-i)%SIZE;
            long age=now-time[j];
            if(age>140000)return false;
            if(age>=-16000){System.arraycopy(values[j],0,levels,0,N);return true;}
        }
        return false;
    }
    static float ease(float old,float value){
        float next=old+(value-old)*(value>old?.58f:.22f);
        return next<.006f?0:next;
    }
}
