package my.sonar.raya;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
/**
 * The lyrics in Ambient mode. Four lines are bright: the one that should be sung now, the one before and the two after it, so
 * being a few seconds off does no harm. All of it can be scrolled, and a tap (or OK) on a line says that it is sung now.
 */
final class LyricSheet extends ScrollView {
 /** Nothing known about the time; a time from the title; a time the listener gave or the singing confirmed. */
 static final int FREE=0,ABOUT=1,EXACT=2,BRIGHT=4;
 interface Pick {void line(LyricLines l,int i);}
 private static final int REST=6000;             // how long it leaves the listener alone after a touch or a key
 final LinearLayout box;private final float size;private final int gap;private final Pick pick;
 LyricLines lines;TextView[] rows={};private int[] cue={};
 int first=-1;private int now=-1,mode=FREE;private long touched=-REST;private boolean fresh;
 /** pick is null where a touch closes Ambient. */
 LyricSheet(Context c,float sp,int gap,Pick p){
  super(c);size=sp;this.gap=gap;pick=p;box=new LinearLayout(c);box.setOrientation(LinearLayout.VERTICAL);addView(box,-1,-2);
  setFocusable(false);setVerticalScrollBarEnabled(false);setOverScrollMode(OVER_SCROLL_NEVER);
 }
 void lines(LyricLines l){
  if(l==lines)return;lines=l;box.removeAllViews();first=now=-1;touched=-REST;fresh=true;scrollTo(0,0);
  ArrayList<TextView> v=new ArrayList<>();ArrayList<Integer> k=new ArrayList<>();
  if(l!=null)for(int i=0;i<l.size();i++)if(!l.shown(i).trim().isEmpty()){
   TextView t=new TextView(getContext());t.setText(l.shown(i));t.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);t.setTextColor(Color.WHITE);t.setTypeface(Typeface.DEFAULT_BOLD);
   t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setPadding(gap,gap/2,gap,gap/2);
   if(pick!=null){
    GradientDrawable on=new GradientDrawable();on.setColor(0x40FFFFFF);on.setCornerRadius(gap);StateListDrawable s=new StateListDrawable();
    s.addState(new int[]{android.R.attr.state_focused},on);s.addState(new int[]{android.R.attr.state_pressed},on);s.addState(new int[]{},new ColorDrawable(0));
    t.setBackground(s);t.setFocusable(true);final int line=i;t.setOnClickListener(x->{touched=-REST;pick.line(l,line);});
   }
   box.addView(t,-1,-2);v.add(t);k.add(i);
  }
  rows=v.toArray(new TextView[0]);cue=new int[k.size()];for(int i=0;i<cue.length;i++)cue[i]=k.get(i);light();
 }
 /** Line i is or was the last to begin, -1 before the first. */
 void at(int i,int how){
  int n=-1;while(n+1<cue.length&&cue[n+1]<=i)n++;
  if(n==now&&how==mode&&first>=0){follow(true);return;}
  now=n;mode=how;first=Math.max(0,Math.min(n-1,rows.length-BRIGHT));light();follow(true);
 }
 boolean bright(int row){return mode==FREE||row>=first&&row<first+BRIGHT;}
 private void light(){for(int i=0;i<rows.length;i++)rows[i].setAlpha(!bright(i)?.25f:mode==EXACT&&i!=now?.6f:1);}
 private void follow(boolean smooth){
  if(mode==FREE||first<0||rows.length==0||SystemClock.uptimeMillis()-touched<REST||box.getHeight()==0)return;
  int y=Math.min(rows[first].getTop(),Math.max(0,box.getHeight()-getHeight()));
  if(smooth&&!fresh){if(y!=getScrollY())smoothScrollTo(0,y);}else scrollTo(0,y);fresh=false;
 }
 @Override protected void onLayout(boolean changed,int l,int t,int r,int b){super.onLayout(changed,l,t,r,b);if(changed||fresh)follow(false);}
 @Override public boolean dispatchTouchEvent(MotionEvent e){touched=SystemClock.uptimeMillis();return super.dispatchTouchEvent(e);}
 @Override public boolean onInterceptTouchEvent(MotionEvent e){return pick!=null&&super.onInterceptTouchEvent(e);}
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  // Left and right lead back to the buttons; down would take forty presses.
  if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_LEFT||e.getKeyCode()==KeyEvent.KEYCODE_DPAD_RIGHT){if(e.getAction()==KeyEvent.ACTION_DOWN&&back!=null)back.requestFocus();return true;}
  touched=SystemClock.uptimeMillis();return super.dispatchKeyEvent(e);
 }
 @Override public void requestChildFocus(View c,View f){touched=SystemClock.uptimeMillis();super.requestChildFocus(c,f);}
 /** Where the focus goes when it leaves. */
 View back;
 /** The focus comes in at the line that should be sung now. */
 @Override public void addFocusables(ArrayList<View> v,int direction,int how){
  if(rows.length==0||getVisibility()!=VISIBLE)return;
  if(hasFocus())super.addFocusables(v,direction,how);else if(pick!=null)rows[Math.max(0,Math.min(rows.length-1,mode==FREE?0:now))].addFocusables(v,direction,how);
 }
}
