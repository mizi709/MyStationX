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
 LyricLines lines;StaticLayout[] rows={};        // laid out only once a line comes into view
 int now=-1,last=-1;float from;long since;
 LyricPanel(Context c,float textPx){super(c);paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(textPx);paint.setColor(Color.WHITE);}
 void lines(LyricLines l){if(lines==l)return;lines=l;now=last=-1;from=0;clear();invalidate();}
 private void clear(){rows=new StaticLayout[lines==null||wide()<=0?0:lines.size()];}
 private int wide(){return getWidth()-getPaddingLeft()-getPaddingRight();}
 /** -1 marks no line: a pause in the singing. */
 void line(int i){
  if(lines==null||i==now||i>=rows.length)return;
  if(i>=0&&i!=last){
   // How far the new line is from where it should be; it slides there. After a jump it is simply there.
   from=last<0||Math.abs(i-last)>4?0:drift()+way(last,i);last=i;since=SystemClock.uptimeMillis();
  }
  now=i;invalidate();
 }
 @SuppressWarnings("deprecation") private StaticLayout row(int i){
  if(rows[i]==null)rows[i]=new StaticLayout(lines.shown(i),paint,wide(),Layout.Alignment.ALIGN_NORMAL,1.1f,0,false);return rows[i];
 }
 /** The room a line takes with the gap below it. Lines without words take none. */
 private float room(int i){return lines.shown(i).isEmpty()?0:row(i).getHeight()+Math.round(paint.getTextSize()*.6f);}
 private float way(int a,int b){
  float d=0;for(int i=Math.min(a,b);i<Math.max(a,b);i++)d+=room(i);
  return (b>a?d:-d)+(row(b).getHeight()-row(a).getHeight())/2f;
 }
 private float drift(){float t=Math.min(1,(SystemClock.uptimeMillis()-since)/(float)MOVE);return from*(1-t)*(1-t);}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){clear();from=0;}
 @Override protected void onDraw(Canvas c){
  if(rows.length==0)return;
  float h=getHeight();int i=Math.max(0,last);
  float y=last<0?0:h*.42f-row(i).getHeight()/2f+drift();
  while(i>0&&y>0)y-=room(--i);
  for(;i<rows.length&&y<h;y+=room(i++)){
   if(lines.shown(i).isEmpty())continue;
   float end=y+row(i).getHeight(),edge=Math.max(0,Math.min(1,Math.min(end,h-y)/(paint.getTextSize()*1.5f)));
   paint.setAlpha(Math.round(255*edge*(i==now?1:.36f)));
   c.save();c.translate(getPaddingLeft(),y);row(i).draw(c);c.restore();
  }
  if(SystemClock.uptimeMillis()-since<MOVE)postInvalidateOnAnimation();
 }
}
