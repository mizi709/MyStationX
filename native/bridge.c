// LGPL 2.1 or later
#include <jni.h>
#include <android/bitmap.h>
#include <libavcodec/avcodec.h>
#include <libswscale/swscale.h>
#include <string.h>
#define FN(n) JNIEXPORT jlong JNICALL Java_my_sonar_raya_Pixels_##n
typedef struct { AVCodecContext*c;AVFrame*f;AVPacket*p;struct SwsContext*w; } State;
#define S State*s=(State*)(intptr_t)ptr;if(!s)return -1;
void destroy(State*s){avcodec_free_context(&s->c);av_frame_free(&s->f);av_packet_free(&s->p);sws_freeContext(s->w);free(s);}
FN(start)(JNIEnv*e,jclass cl,jboolean avc,jbyteArray data){
 State*s=calloc(1,sizeof(State));if(!s)return 0;
 const AVCodec*d=avcodec_find_decoder(avc?AV_CODEC_ID_H264:AV_CODEC_ID_VP8);
 s->c=avcodec_alloc_context3(d);s->p=av_packet_alloc();s->f=av_frame_alloc();
 if(!d||!s->c||!s->p||!s->f)goto fail;
 AVCodecContext*c=s->c;c->thread_count=2;c->thread_type=FF_THREAD_SLICE;c->max_pixels=2304*1296;c->pkt_timebase=(AVRational){1,1000000};
 int n=(*e)->GetArrayLength(e,data);
 if(n>1048576)goto fail;
 if(n){c->extradata=av_mallocz(n+AV_INPUT_BUFFER_PADDING_SIZE);if(!c->extradata)goto fail;c->extradata_size=n;(*e)->GetByteArrayRegion(e,data,0,n,(jbyte*)c->extradata);}
 if(avcodec_open2(c,d,NULL)<0)goto fail;
 return (jlong)(intptr_t)s;
 fail:destroy(s);return 0;
}
FN(put)(JNIEnv*e,jclass cl,jlong ptr,jobject data,jint off,jint len,jlong time){
 S
 if(!data)return avcodec_send_packet(s->c,NULL);
 if(off<0||len<1||len>16777216||(jlong)off+len>(*e)->GetDirectBufferCapacity(e,data))return -1;
 uint8_t*b=(*e)->GetDirectBufferAddress(e,data);if(!b||av_new_packet(s->p,len)<0)return -1;
 memcpy(s->p->data,b+off,len);s->p->pts=time;int r=avcodec_send_packet(s->c,s->p);av_packet_unref(s->p);return r;
}
FN(take)(JNIEnv*e,jclass cl,jlong ptr,jlongArray data){
 S
 int r=avcodec_receive_frame(s->c,s->f);
 if(r==AVERROR_EOF)return 2;if(r==AVERROR(EAGAIN))return 0;if(r<0)return -1;
 AVFrame*f=s->f;if(f->width<1||f->height<1||f->width>2304||f->height>2304)return -1;
 jlong a[]={f->pts,f->width,f->height};(*e)->SetLongArrayRegion(e,data,0,3,a);return 1;
}
FN(draw)(JNIEnv*e,jclass cl,jlong ptr,jobject img){
 S
 AndroidBitmapInfo info;AVFrame*f=s->f;
 if(!f->data[0]||AndroidBitmap_getInfo(e,img,&info)||info.format!=ANDROID_BITMAP_FORMAT_RGBA_8888)return -1;
 int w=info.width,h=info.height;
 if(w<1||h<1||w>1280||h>1280||info.stride<w*4)return -1;
 s->w=sws_getCachedContext(s->w,f->width,f->height,f->format,w,h,AV_PIX_FMT_RGBA,SWS_FAST_BILINEAR,NULL,NULL,NULL);
 void*bits=NULL;if(!s->w||AndroidBitmap_lockPixels(e,img,&bits))return -1;
 uint8_t*dst[4]={bits};int stride[4]={info.stride};
 int r=sws_scale(s->w,(const uint8_t*const*)f->data,f->linesize,0,f->height,dst,stride);
 return AndroidBitmap_unlockPixels(e,img)==0&&r==h?1:-1;
}
FN(reset)(JNIEnv*e,jclass cl,jlong ptr){S avcodec_flush_buffers(s->c);av_frame_unref(s->f);return 0;}
FN(close)(JNIEnv*e,jclass cl,jlong ptr){S destroy(s);return 0;}
