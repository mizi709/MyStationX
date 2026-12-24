package my.sonar.raya;

import android.graphics.*;
import android.view.View;
import android.content.Context;

/** One shared frame clock in Main. Fixed paths, no per-frame allocation. */
final class RadioWave extends View {
    private final boolean small;
    private final float[] levels;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line=new Path();
    private final Rect bounds=new Rect();
    private final int[] colors={0xffffd59f,0xffffb790,0xffff9690,0xffff7f98,0xffff6397,0xffff468f,0xffff3096};
    float phase;
    RadioWave(Context context,boolean compact,float[] values){
        super(context);small=compact;levels=values;
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    boolean visible(){return isShown()&&getLocalVisibleRect(bounds);}
    protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(!small&&w>0)pen.setShader(new LinearGradient(w*.27f,0,w,0,
            new int[]{0x00a881ff,0xffab8aff,0xffff8bdd,0xffffe8c7,0x66ffbea1},
            new float[]{0,.28f,.55f,.79f,1},Shader.TileMode.CLAMP));
    }
    protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),mid=h*.5f;
        if(small){
            float dx=w/7f;pen.setStrokeWidth(dx*.74f);
            for(int i=0;i<7;i++){
                float x=dx*(i+.5f),r=h*(.028f+.40f*levels[i]);
                pen.setColor(colors[i]);c.drawLine(x,mid-r,x,mid+r,pen);
            }
            return;
        }
        float bass=(levels[0]+levels[1])*.5f,voice=(levels[2]+levels[3]+levels[4])/3f,air=(levels[5]+levels[6])*.5f;
        float peak=Math.max(bass,Math.max(voice,air));
        mid=.54f*h;
        if(peak<.006f){
            pen.setAlpha(130);pen.setStrokeWidth(Math.max(1,h*.005f));c.drawLine(.27f*w,mid,w,mid,pen);return;
        }
        float left=w*.27f,span=w-left;
        for(int i=0;i<18;i++){
            float t=i/17f,z=2*t-1;
            float swing=(float)Math.sin(phase+z*1.7f),twist=(float)Math.cos(phase*.68f+z*2.2f);
            float a=h*(voice*.23f*z+swing*.19f*peak);
            float b=h*(bass*.47f*z+twist*.30f*peak);
            float d=h*(air*.21f*z+swing*.12f*peak);
            line.rewind();line.moveTo(left,mid);
            line.cubicTo(left+.15f*span,mid,left+.22f*span,mid-a,left+.32f*span,mid-a*.52f);
            line.cubicTo(left+.47f*span,mid+a,left+.52f*span,mid+b,left+.65f*span,mid+.64f*b);
            line.cubicTo(left+.78f*span,mid-.9f*b,left+.87f*span,mid-d,w,mid+d*.42f);
            pen.setStrokeWidth(Math.max(1,h*.004f));
            pen.setAlpha((int)((42+125*peak)*(1-.33f*Math.abs(z))));
            c.drawPath(line,pen);
        }
    }
}
