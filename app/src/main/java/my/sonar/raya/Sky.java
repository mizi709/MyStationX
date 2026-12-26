package my.sonar.raya;
import android.graphics.*;
import java.util.Random;
/** Paints the widget background: sky, stars, the arc with sun or moon, and a mosque silhouette. */
final class Sky{
 /** All sizes in dp. An arc with right<=left is left out. */
 static Bitmap draw(WidgetPlan p,float w,float h,float left,float right,float top,float base,float density){
  float s=Math.min(density,Math.min(1000/w,900/h));
  Bitmap out=Bitmap.createBitmap(Math.max(1,Math.round(w*s)),Math.max(1,Math.round(h*s)),Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(out);c.scale(out.getWidth()/w,out.getHeight()/h);
  Paint a=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
  int[] sky=p==null?new int[]{0xff14202f,0xff25364a}:p.sky();
  RectF all=new RectF(0,0,w,h);
  a.setShader(new LinearGradient(0,0,0,h,sky[0],sky[1],Shader.TileMode.CLAMP));
  c.drawRoundRect(all,24,24,a);a.setShader(null);a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
  if(p==null)return out;
  double dark=p.dark();
  if(dark>0){
   Random r=new Random(1448);
   for(int i=0;i<w*h/900;i++){
    float x=r.nextFloat()*w,y=r.nextFloat()*h*.72f,size=.4f+r.nextFloat()*.8f;
    double clear=right>left&&x>left-12?1:.3; // faint behind text
    a.setColor(Color.argb((int)(dark*clear*(60+r.nextInt(150))),255,255,255));c.drawCircle(x,y,size,a);
   }
  }
  if(right<=left)return out;
  float cx=(left+right)/2,rx=(right-left)/2,ry=base-top;
  RectF oval=new RectF(cx-rx,top,cx+rx,base+ry);
  double t=p.travel();
  float x=(float)(cx-rx*Math.cos(Math.PI*t)),y=(float)(base-ry*Math.sin(Math.PI*t));
  boolean day=p.day();
  a.setShader(new RadialGradient(x,y,day?58:40,day?0x88ffdf8a:0x55cfdcff,0x00ffffff,Shader.TileMode.CLAMP));
  c.drawCircle(x,y,day?58:40,a);a.setShader(null);
  a.setStyle(Paint.Style.STROKE);a.setStrokeCap(Paint.Cap.ROUND);
  a.setStrokeWidth(1.4f);a.setColor(0x4dffffff);c.drawArc(oval,180,180,false,a);
  a.setStrokeWidth(2.4f);a.setColor(day?0xffffd166:0xffc9d6ff);c.drawArc(oval,180,(float)(180*t),false,a);
  a.setStyle(Paint.Style.FILL);
  if(day)for(int i=2;i<4;i++){
   double m=(p.marks[i]-p.marks[1])/(double)(p.marks[4]-p.marks[1]);
   a.setColor(m<=t?0xffffe7ae:0xccffffff);
   c.drawCircle((float)(cx-rx*Math.cos(Math.PI*m)),(float)(base-ry*Math.sin(Math.PI*m)),2.6f,a);
  }
  mosque(c,a,cx,base,Math.min(1.15f,ry/52),WidgetPlan.mix(sky[1],0xff050914,.62));
  a.setColor(0x40ffffff);c.drawRect(left-6,base-.5f,right+6,base+.5f,a);
  if(day){
   a.setColor(0xffffd166);c.drawCircle(x,y,9,a);a.setColor(0xfffff0c2);c.drawCircle(x,y,6,a);
  }else moon(c,a,x,y,9,p.hijriDay==0?14:p.hijriDay);
  return out;
 }
 static void moon(Canvas c,Paint a,float x,float y,float r,int day){
  a.setColor(0xff39406a);c.drawCircle(x,y,r,a);
  double k=Math.cos(2*Math.PI*day/29.53);boolean waxing=day<15;
  Path lit=new Path(),oval=new Path();
  lit.addArc(new RectF(x-r,y-r,x+r,y+r),waxing?-90:90,180);lit.close();
  float e=(float)Math.abs(k)*r;oval.addOval(new RectF(x-e,y-r,x+e,y+r),Path.Direction.CW);
  lit.op(oval,k>0?Path.Op.DIFFERENCE:Path.Op.UNION);
  a.setColor(0xfff4f1de);c.drawPath(lit,a);
 }
 static void mosque(Canvas c,Paint a,float cx,float base,float s,int color){
  c.save();c.translate(cx,base);c.scale(s,s);a.setColor(color);
  c.drawRect(-19,-11,19,0,a);
  Path dome=new Path();dome.moveTo(-12,-11);dome.cubicTo(-16,-21,-5,-25,0,-31);dome.cubicTo(5,-25,16,-21,12,-11);dome.close();c.drawPath(dome,a);
  c.drawRect(-.5f,-35,.5f,-30,a);
  for(int side=-1;side<2;side+=2){
   float m=side*25;
   c.drawRect(m-2,-27,m+2,0,a);c.drawRect(m-3.2f,-22,m+3.2f,-20,a);
   Path tip=new Path();tip.moveTo(m-2.4f,-27);tip.lineTo(m,-35);tip.lineTo(m+2.4f,-27);tip.close();c.drawPath(tip,a);
  }
  c.restore();
 }
}
