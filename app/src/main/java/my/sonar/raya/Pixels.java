package my.sonar.raya;
import android.content.Context;
import android.graphics.*;
import android.view.Surface;
import android.os.*;
import androidx.media3.common.*;
import androidx.media3.decoder.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.video.*;
import java.nio.ByteBuffer;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
final class Pixels extends DecoderVideoRenderer {
 static native long start(boolean h264,byte[] extra);
 static native long put(long ptr,ByteBuffer bytes,int off,int len,long time);
 static native long take(long ptr,long[] info);
 static native long draw(long ptr,Bitmap image);
 static native long reset(long ptr);
 static native long close(long ptr);
 static boolean available;
 static {try{System.loadLibrary("sonapixel");available=true;}catch(UnsatisfiedLinkError e){android.util.Log.w("SONA","RGB unavailable",e);}}
 static boolean emulator(){return Build.HARDWARE.matches("ranchu|goldfish");}
 static final class Factory extends DefaultRenderersFactory{
  Layer layer;
  Factory(Context ctx,Layer l){super(ctx);layer=l;setEnableDecoderFallback(true);}
  protected void buildVideoRenderers(Context c,int mode,MediaCodecSelector sel,boolean enabled,Handler h,VideoRendererEventListener l,long j,ArrayList<Renderer> out){
   if(layer!=null&&available)out.add(new Pixels(j,h,l,layer));
   super.buildVideoRenderers(c,mode,sel,true,h,l,j,out);
  }
 }
 static class Layer extends android.view.View {
  Bitmap frame;final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);final Rect area=new Rect();
  Layer(Context c){super(c);}
  synchronized boolean show(long ptr,int w,int h){
   int m=Math.max(w,h);if(m>1280){w=Math.max(1,w*1280/m);h=Math.max(1,h*1280/m);}
   if(frame==null||frame.getWidth()!=w||frame.getHeight()!=h){frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);frame.setHasAlpha(false);}
   if(Pixels.draw(ptr,frame)!=1)return false;
   postInvalidateOnAnimation();return true;
  }
  synchronized void clearFrame(){frame=null;postInvalidate();}
  protected synchronized void onDraw(Canvas c){if(frame!=null){area.set(0,0,getWidth(),getHeight());c.drawBitmap(frame,null,area,paint);}}
 }
 Layer layer; Codec codec;
 Pixels(long j,Handler h,VideoRendererEventListener l,Layer layer){super(j,h,l,30);this.layer=layer;}
 public String getName(){return "SONA RGB";}
 public int supportsFormat(Format f){
  if(!MimeTypes.VIDEO_H264.equals(f.sampleMimeType)&&!MimeTypes.VIDEO_VP8.equals(f.sampleMimeType))return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_TYPE);
  if(f.drmInitData!=null||f.cryptoType!=C.CRYPTO_TYPE_NONE)return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_DRM);
  if(f.width>2304||f.height>2304||(long)f.width*f.height>2304*1296)return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE);
  return RendererCapabilities.create(C.FORMAT_HANDLED,RendererCapabilities.ADAPTIVE_NOT_SEAMLESS,RendererCapabilities.TUNNELING_NOT_SUPPORTED);
 }
 protected Codec createDecoder(Format f,CryptoConfig crypto)throws DecoderException{
  if(crypto!=null)throw new DecoderException("DRM");return codec=new Codec(f);
 }
 protected void setDecoderOutputMode(int mode){}
 protected void renderOutputBufferToSurface(VideoDecoderOutputBuffer out,Surface surface)throws DecoderException{
  try{if(surface.isValid()&&!layer.show(codec.ptr,out.width,out.height))throw new DecoderException("RGB");}finally{out.release();}
 }
 static class Codec implements Decoder<DecoderInputBuffer,VideoDecoderOutputBuffer,DecoderException>{
  long ptr,from=Long.MIN_VALUE;final long[] result=new long[3];
  boolean sent,input,held,drain,end;final Format format;
  final DecoderInputBuffer in=new DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT);
  final VideoDecoderOutputBuffer out=new VideoDecoderOutputBuffer(b->held=false);
  Codec(Format f)throws DecoderException{
   format=f;ByteArrayOutputStream extra=new ByteArrayOutputStream();
   for(byte[] b:f.initializationData)extra.write(b,0,b.length);
   ptr=start(MimeTypes.VIDEO_H264.equals(f.sampleMimeType),extra.toByteArray());
   if(ptr==0)throw new DecoderException("RGB init");
  }
  public String getName(){return "FFmpeg RGB";}
  public void setOutputStartTimeUs(long time){from=time;}
  public DecoderInputBuffer dequeueInputBuffer(){if(sent||input||held||drain||end)return null;input=true;in.clear();return in;}
  public void queueInputBuffer(DecoderInputBuffer b)throws DecoderException{
   input=false;drain=b.isEndOfStream();ByteBuffer src=b.data;
   if(!drain&&(src==null||!src.hasRemaining()))return;
   long r=drain?put(ptr,null,0,0,0):put(ptr,src,src.position(),src.remaining(),b.timeUs);
   if(r<0)throw new DecoderException("RGB packet "+r);sent=true;
  }
  public VideoDecoderOutputBuffer dequeueOutputBuffer()throws DecoderException{
   if(held||end||ptr==0)return null;sent=false;
   while(true){
    long r=take(ptr,result);if(r==0)return null;if(r<0)throw new DecoderException("RGB decode");out.clear();
    if(r==2){end=true;out.addFlag(C.BUFFER_FLAG_END_OF_STREAM);return out;}
    if(result[0]<from)continue;
    out.init(result[0],C.VIDEO_OUTPUT_MODE_SURFACE_YUV,null);
    out.initForPrivateFrame((int)result[1],(int)result[2]);out.format=format;held=true;return out;
   }
  }
  public void flush(){input=held=sent=end=drain=false;reset(ptr);}
  public void release(){close(ptr);ptr=0;}
 }
}
