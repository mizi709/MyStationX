package my.sonar.raya;
import android.graphics.*;
import android.content.*;
import android.view.*;
class Art extends View {
    int mode,color;
    Art(Context c,int m,int col){super(c);mode=m;color=col;}
    protected void onDraw(Canvas c){
        int w=getWidth(),h=getHeight();if(w<1||h<1)return;
        Paint p=new Paint(3);
        if(mode==0||mode==10){
            boolean classic=color==0xffff845b;
            int[] tones=classic?new int[]{0xff171322,0xff24152b,0xff542030,0xff230e25}:new int[]{0xff101321,0xff151b2a,0xff121928,0xff070b13};
            p.setShader(new LinearGradient(0,h,w,0,tones,null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
            p.setShader(new RadialGradient(w*.76f,h*.46f,h*.81f,classic?0xb8ff5829:(color&0xffffff)|0x97000000,color&0xffffff,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
            if(mode==10)return;
            p.setShader(new LinearGradient(.24f*w,0,w,0,classic?new int[]{0x008509e2,0xff9e4ef7,0xffff345a,0xffffbe66,0xffff6349}:new int[]{color&0xffffff,color,0xffffffff,color},null,Shader.TileMode.CLAMP));
            p.setStyle(Paint.Style.STROKE);
            Path path=new Path();
            for(int j=0;j<30;j++){
                double z=j/29.;path.reset();p.setAlpha(85+(int)(100*Math.pow(Math.cos(z*9),8)));p.setStrokeWidth(h*.0036f);
                for(int i=0;i<=78;i++){
                    double x=.23+.78*i/78.,t=(x-.68)*10;
                    double y=.55+Math.sin(t*1.5+z*3.4)*(.092+.13*Math.sin(t*1.64+1.3))+.28*Math.cos(t*1.06-z*3.1)+.06*Math.sin(z*4+t*2);
                    y=.53+(y-.53)*Math.min(1,Math.max(0,(x-.30)*2.9));
                    if(i==0)path.moveTo((float)x*w,(float)y*h);else path.lineTo((float)x*w,(float)y*h);
                }c.drawPath(path,p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,0,w*.65f,0,new int[]{0xff181222,0xf3181222,0x00181222},new float[]{0,.39f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
            return;
        }
        if(mode==1){
            p.setColor(0x21ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(h*.012f);
            for(int j=0;j<13;j++)c.drawCircle(w*.89f,h*.85f,h*(.20f+.060f*j),p);return;
        }
        c.translate(w/2f,h/2f);float a=Math.min(w,h)/24f;c.scale(a,a);
        p.setColor(color);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(2.1f);p.setStyle(Paint.Style.STROKE);
        switch(mode){
        case 2: c.drawCircle(-2,-2,6.6f,p);c.drawLine(3,3,9,9,p);break;
        case 3: c.drawCircle(0,0,2,p);for(int i=0;i<2;i++){for(int r:new int[]{6,10})c.drawArc(-r,-r,r,r,-46,92,false,p);c.rotate(180);}break;
        case 4:c.drawRoundRect(-10,-8,10,6,2,2,p);c.drawLine(-4,10,4,10,p);break;
        case 5:Path moon=new Path();moon.moveTo(2,-10);moon.cubicTo(-14,-10,-12,12,3,10);moon.quadTo(9,9,10,4);moon.cubicTo(-1,8,-6,-5,2,-10);c.drawPath(moon,p);c.drawLine(6,-9,6,-3,p);c.drawLine(3,-6,9,-6,p);break;
        case 6:c.drawCircle(0,0,6.8f,p);c.drawCircle(0,0,2.2f,p);for(int i=0;i<8;i++){c.drawLine(0,-7,0,-10,p);c.rotate(45);}break;
        case 7:Path path=new Path();path.moveTo(-7,-9);path.lineTo(7,-9);path.lineTo(7,9);path.lineTo(0,4);path.lineTo(-7,9);path.close();c.drawPath(path,p);break;
        case 8:for(int y=-6;y<=6;y+=6){p.setStyle(Paint.Style.FILL);c.drawCircle(0,y,1.6f,p);}break;
        case 11:c.drawRoundRect(-10,-10,10,10,4,4,p);c.drawCircle(0,0,6,p);c.drawPoint(0,0,p);break;
        case 12:c.drawCircle(0,1,9,p);c.drawLine(0,1,0,-4,p);c.drawLine(0,1,4,3,p);c.drawLine(-3,-11,3,-11,p);break;
        case 9:float[] ht={3,6,10,4,8,4,2};p.setStrokeWidth(2.45f);for(int i=0;i<7;i++){p.setColor(Color.rgb(255,175-i*19,73+i*4));c.drawLine((i-3)*3.5f,-ht[i],(i-3)*3.5f,ht[i],p);}break;
        }
    }
}
