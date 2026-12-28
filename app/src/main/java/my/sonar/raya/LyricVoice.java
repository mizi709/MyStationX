package my.sonar.raya;
import java.nio.*;
import java.util.Arrays;
/** Tells singing from music without it, 20 times a second. A small network trained by QA/lyrics; it does not recognise words. */
final class LyricVoice {
 static final int BANDS=24,WIDE=6,F=BANDS+4+WIDE,IN=4*F+WIDE,RATE=20,MAX=RATE*720;
 private static final int N=1024;
 private static final double[] cos=new double[N/2],sin=new double[N/2],window=new double[N];
 private static final int[] from=new int[BANDS];private static final double[][] weight=new double[BANDS][];
 static{
  for(int i=0;i<N/2;i++){cos[i]=Math.cos(2*Math.PI*i/N);sin[i]=Math.sin(2*Math.PI*i/N);}
  for(int i=0;i<N;i++)window[i]=.5-.5*Math.cos(2*Math.PI*i/(N-1));
  double lo=mel(80),hi=mel(7000);double[] edge=new double[BANDS+2];
  for(int i=0;i<edge.length;i++)edge[i]=700*(Math.pow(10,(lo+(hi-lo)*i/(BANDS+1))/2595)-1);
  for(int b=0;b<BANDS;b++){
   int s=(int)Math.ceil(edge[b]*N/LyricEar.HZ),e=(int)Math.floor(edge[b+2]*N/LyricEar.HZ);from[b]=s;weight[b]=new double[Math.max(0,e-s+1)];
   for(int k=0;k<weight[b].length;k++){double f=(s+k)*(double)LyricEar.HZ/N;weight[b][k]=Math.max(0,Math.min((f-edge[b])/(edge[b+1]-edge[b]),(edge[b+2]-f)/(edge[b+2]-edge[b+1])));}
  }
 }
 private static double mel(double f){return 2595*Math.log10(1+f/700);}

 private final float[] mid=new float[N],side=new float[N];private int held;
 private float[][] rows=new float[1200][];private int count;private long first;
 private final int hidden;private final float[] net;
 /** The network as little-endian floats: weights into each hidden node, their biases, weights out, bias. Null: only collects. */
 LyricVoice(byte[] model){
  if(model==null){hidden=0;net=null;return;}
  hidden=(model.length/4-1)/(IN+2);
  if(model.length!=4*(hidden*(IN+2)+1)||hidden<1)throw new IllegalArgumentException("model");
  net=new float[model.length/4];ByteBuffer.wrap(model).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(net);
 }
 int size(){return count;}
 /** Presentation time of row i, in microseconds. */
 long time(int i){return first+i*50000L;}
 int at(long us){return (int)Math.max(0,Math.min(count,(us-first+49999)/50000));}
 float[] row(int i){return rows[i];}
 void clear(){count=0;held=0;}
 /** A block that does not follow on from the last one starts the history again. */
 void add(float[] pcm,long at){
  if(held!=0&&Math.abs(at-time(count+1))>60000)clear();
  if(count>=MAX){int keep=MAX/2;System.arraycopy(rows,count-keep,rows,0,keep);first=time(count-keep);count=keep;}
  if(held==0&&count==0)first=at;
  // A row looks at 1024 samples, 224 more than the step, so it is ready one block later.
  int hop=LyricEar.HOP;if(held>0){System.arraycopy(pcm,0,mid,hop,N-hop);System.arraycopy(pcm,hop,side,hop,N-hop);put(measure(mid,side));}
  System.arraycopy(pcm,0,mid,0,hop);System.arraycopy(pcm,hop,side,0,hop);held=1;
 }
 private void put(float[] r){if(count==rows.length)rows=Arrays.copyOf(rows,Math.min(MAX,count*2));rows[count++]=r;}
 private static float[] measure(float[] x,float[] y){
  double[] re=new double[N],im=new double[N];
  for(int i=0;i<N;i++){int k=Integer.reverse(i)>>>22;re[k]=x[i]*window[i];im[k]=y[i]*window[i];}
  for(int half=1;half<N;half*=2)for(int i=0,step=N/2/half;i<N;i+=2*half)for(int k=0;k<half;k++){
   int a=i+k,b=a+half;double c=cos[k*step],s=-sin[k*step],r=re[b]*c-im[b]*s,q=re[b]*s+im[b]*c;
   re[b]=re[a]-r;im[b]=im[a]-q;re[a]+=r;im[a]+=q;
  }
  // Two real signals went through one transform; their spectra come apart by symmetry.
  double[] p=new double[N/2+1],s=new double[N/2+1];
  for(int i=0;i<p.length;i++){
   int j=(N-i)%N;double a=re[i]+re[j],b=im[i]-im[j],c=im[i]+im[j],d=re[j]-re[i];p[i]=(a*a+b*b)/4;s[i]=(c*c+d*d)/4;
  }
  float[] out=new float[F];double mean=0;double[] band=new double[BANDS];
  for(int b=0;b<BANDS;b++){
   double e=0,o=0;for(int k=0;k<weight[b].length;k++){e+=p[from[b]+k]*weight[b][k];o+=s[from[b]+k]*weight[b][k];}
   band[b]=Math.log(e+1e-4);mean+=band[b]/BANDS;
   // A singer is usually in the middle, so singing makes the sound narrower.
   out[BANDS+4+b*WIDE/BANDS]+=(float)((Math.log(o+1e-4)-band[b])*WIDE/BANDS);
  }
  for(int b=0;b<BANDS;b++)out[b]=(float)(band[b]-mean);
  out[BANDS]=flat(p,200,4000);out[BANDS+1]=flat(p,200,1000);out[BANDS+2]=flat(p,1000,4000);out[BANDS+3]=(float)mean;return out;
 }
 /** Near zero for noise, very negative for clear tones such as a voice. */
 private static float flat(double[] p,int lo,int hi){
  double l=0,s=0;int n=0;
  for(int i=(int)Math.ceil(lo*N/(double)LyricEar.HZ);i<hi*(double)N/LyricEar.HZ;i++){double v=p[i]+1e-6;l+=Math.log(v);s+=v;n++;}
  return (float)(l/n-Math.log(s/n));
 }
 private static float[] smooth(float[] x,int k){
  int n=x.length;double[] c=new double[n+1];for(int i=0;i<n;i++)c[i+1]=c[i]+x[i];
  float[] r=new float[n];for(int i=0;i<n;i++){int a=Math.max(0,i-k),b=Math.min(n,i+k+1);r[i]=(float)((c[b]-c[a])/(b-a));}
  return r;
 }
 /** Rows a to b as the network sees them: against the last and next ten seconds, blurred a little and a lot, what changed, how restless it is, and how wide the sound is. [column][row] */
 float[][] context(int a,int b){
  int n=b-a;float[][] out=new float[IN][];
  for(int f=0;f<F;f++){
   float[] x=new float[n];for(int i=0;i<n;i++)x[i]=rows[a+i][f];
   if(f>=F-WIDE)out[4*F+f-F+WIDE]=smooth(x,2);
   float[] m=smooth(x,200),y=new float[n];for(int i=0;i<n;i++){x[i]-=m[i];y[i]=x[i]*x[i];}
   float[] s=smooth(y,200);for(int i=0;i<n;i++)x[i]/=(float)Math.sqrt(s[i])+.1f;
   float[] near=smooth(x,2),change=new float[n];for(int i=5;i<n;i++)change[i]=near[i]-near[i-5];
   out[f]=near;out[F+f]=smooth(x,8);out[2*F+f]=change;
   float[] slow=smooth(x,10);for(int i=0;i<n;i++)x[i]*=x[i];float[] rest=smooth(x,10);
   for(int i=0;i<n;i++)rest[i]=(float)Math.sqrt(Math.max(0,rest[i]-slow[i]*slow[i]));out[3*F+f]=rest;
  }
  return out;
 }
 /** How much more likely singing is than not, as a logarithm, for rows a to b. */
 float[] sung(int a,int b){
  float[][] x=context(a,b);int in=IN,n=b-a;float[] r=new float[n],line=new float[n];Arrays.fill(r,net[net.length-1]);
  for(int h=0;h<hidden;h++){
   Arrays.fill(line,net[hidden*in+h]);
   for(int f=0;f<in;f++){float w=net[h*in+f];float[] v=x[f];for(int i=0;i<n;i++)line[i]+=w*v[i];}
   float w=net[hidden*in+hidden+h];for(int i=0;i<n;i++)if(line[i]>0)r[i]+=w*line[i];
  }
  for(int i=0;i<n;i++)r[i]=Math.max(-3.892f,Math.min(3.892f,r[i]));
  return r;
 }
}
