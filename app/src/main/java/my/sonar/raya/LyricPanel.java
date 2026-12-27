package my.sonar.raya;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.*;
import android.view.View;
/** Lyrics for Ambient mode: the line now is bright, the lines around it are dim. It takes no touch or keys, so those still close Ambient mode. */
final class LyricPanel extends View {
 static final long MOVE=350;
 final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
 LyricLines lines;StaticLayout[] rows={};int[] tops={};
 int now=-1,last=-1;float from,to;long since;
 LyricPanel(Context c,float textPx){super(c);paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(textPx);paint.setColor(Color.WHITE);}
 void lines(LyricLines l){if(lines==l)return;lines=l;now=last=-1;from=to=0;build();invalidate();}
 /** -1 marks no line: a pause in the singing. */
 void line(int i){
  if(lines==null||i==now||i>=rows.length)return;
  boolean first=last<0;now=i;
  if(i>=0&&i!=last){from=first?target(i):offset();to=target(i);if(Math.abs(to-from)>2*getHeight())from=to;last=i;since=SystemClock.uptimeMillis();}
  invalidate();
 }
 @SuppressWarnings("deprecation") private void build(){
  int w=getWidth()-getPaddingLeft()-getPaddingRight(),y=0,n=lines==null||w<=0?0:lines.size();rows=new StaticLayout[n];tops=new int[n];
  for(int i=0;i<n;i++){
   String s=lines.text(i);rows[i]=new StaticLayout(s,paint,w,Layout.Alignment.ALIGN_NORMAL,1.1f,0,false);
   tops[i]=y;y+=s.isEmpty()?0:rows[i].getHeight()+Math.round(paint.getTextSize()*.6f);
  }
 }
 private float target(int i){return tops[i]+rows[i].getHeight()/2f-getHeight()*.42f;}
 private float offset(){float t=Math.min(1,(SystemClock.uptimeMillis()-since)/(float)MOVE);return from+(to-from)*(1-(1-t)*(1-t));}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){build();if(last>=0&&last<rows.length)from=to=target(last);}
 @Override protected void onDraw(Canvas c){
  float y=offset(),h=getHeight(),soft=paint.getTextSize()*1.5f;
  for(int i=0;i<rows.length;i++){
   float top=tops[i]-y,end=top+rows[i].getHeight();if(end<0||lines.text(i).isEmpty())continue;if(top>h)break;
   float edge=Math.max(0,Math.min(1,Math.min(end,h-top)/soft));
   paint.setAlpha(Math.round(255*edge*(i==now?1:.36f)));
   c.save();c.translate(getPaddingLeft(),top);rows[i].draw(c);c.restore();
  }
  if(SystemClock.uptimeMillis()-since<MOVE)postInvalidateOnAnimation();
 }
}
