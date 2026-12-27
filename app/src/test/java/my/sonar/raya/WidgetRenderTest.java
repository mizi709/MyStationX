package my.sonar.raya;
import static org.junit.Assert.*;
import android.app.Application;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
/** Measures the real RemoteViews with Android's own text engine: every size, font scale and language, and both sides of each limit. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=35,qualifiers="w400dp-h800dp-xhdpi",application=Application.class)
public class WidgetRenderTest{
 static final int[] W={110,150,180,189,190,205,220,234,235,240,250,260,270,280,300,316,359,360,410,600};
 static final int[] H={40,50,65,66,70,87,88,104,107,108,110,122,123,124,143,144,147,148,149,150,159,160,163,167,188,189,190,202,203,234,241,242,260,278,279,300,420};
 static final float[] FONT={1f,1.15f,1.3f,1.5f,2f};
 static final int[][] KEY={{190,148},{205,167},{234,148},{235,148},{235,149},{240,167},{250,167},{260,167},{280,167},{316,167},{359,167},{360,167}};
 Context c;String raw;
 @Before public void start()throws Exception{c=RuntimeEnvironment.getApplication();raw=new String(Files.readAllBytes(Paths.get("../QA/fixtures/KDH04.json")),"UTF-8");}
 @After public void end(){PrayerWidget.autoSize=Build.VERSION.SDK_INT>=26;}
 void look(boolean ms,float font){Reminders.prefs(c).edit().putBoolean("ms",ms).putString("lastRadio","0_era|").putString("radioCard","{\"k\":0,\"t\":\"ERA\",\"u\":\"https://example.org/a\"}").commit();RuntimeEnvironment.setFontScale(font);}
 static final String[] MOMENT={"before Subuh","Subuh begins","during Subuh","at Syuruk","afternoon","after Isyak","long date","two-digit hour","no timetable","no zone"};
 static long time(int k){int[][] t={{5,0},{6,12},{6,45},{7,23},{14,52},{22,15},{12,30},{12,30},{12,0},{12,0}};return PrayerWidgetTest.at(t[k][0],t[k][1]);}
 WidgetPlan plan(int k)throws Exception{
  if(k>7)return null;WidgetPlan p=WidgetPlan.of(raw,"KDH04",time(k));
  if(k==6){p.hijri="1448-06-26";p.hijriDay=26;}
  if(k==7){p.times[2]="12:58";p.nextTime="12:58";}
  return p;
 }
 View render(int k,int w,int h)throws Exception{
  View v=PrayerWidget.build(c,plan(k),k==9?"":"KDH04",time(k),w,h).apply(c,new FrameLayout(c));
  if(Build.VERSION.SDK_INT>=26&&!PrayerWidget.autoSize){PrayerWidgetTest.noAutoSize(v);PrayerWidget.build(c,plan(k),k==9?"":"KDH04",time(k),w,h).reapply(c,v);}
  float d=c.getResources().getDisplayMetrics().density;int pw=Math.round(w*d),ph=Math.round(h*d);
  for(int i=0;i<2;i++){v.measure(View.MeasureSpec.makeMeasureSpec(pw,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(ph,View.MeasureSpec.EXACTLY));v.layout(0,0,pw,ph);}
  return v;
 }
 static boolean seen(View v){for(View x=v;x!=null;x=x.getParent() instanceof View?(View)x.getParent():null)if(x.getVisibility()!=View.VISIBLE)return false;return true;}
 /** Where the ink of every text and button is, on the widget. */
 static void leaves(View root,View v,Map<View,RectF> out){
  if(v.getVisibility()!=View.VISIBLE)return;
  if(v instanceof ViewGroup){for(int i=0;i<((ViewGroup)v).getChildCount();i++)leaves(root,((ViewGroup)v).getChildAt(i),out);return;}
  if(v.getId()==R.id.w_sky||v.getClass()==View.class)return;
  float x=0,y=0;for(View p=v;p!=root;p=(View)p.getParent()){x+=p.getLeft();y+=p.getTop();}
  RectF r=new RectF(x,y,x+v.getWidth(),y+v.getHeight());
  if(v instanceof TextView){TextView t=(TextView)v;if(t.length()==0||t.getLayout()==null)return;float l=t.getLayout().getLineLeft(0)+t.getTotalPaddingLeft();r.left=x+l;r.right=r.left+t.getLayout().getLineWidth(0);}
  out.put(v,r);
 }
 static String say(View v){return v instanceof TextView?"\""+((TextView)v).getText()+"\"":v.getClass().getSimpleName();}
 /** Nothing cut, nothing outside the widget, nothing on top of something else, no time or name below 7 dp. Returns the times shown. */
 int check(String name,View v,int k)throws Exception{
  PrayerWidgetTest.fits(name,v);Map<View,RectF> all=new LinkedHashMap<>();leaves(v,v,all);
  List<View> l=new ArrayList<>(all.keySet());
  for(int i=0;i<l.size();i++){
   RectF a=all.get(l.get(i));assertTrue(name+" "+say(l.get(i))+" outside "+a,a.left>=-1&&a.top>=-1&&a.right<=v.getWidth()+1&&a.bottom<=v.getHeight()+1);
   for(int j=i+1;j<l.size();j++){RectF b=all.get(l.get(j));assertFalse(name+" "+say(l.get(i))+" touches "+say(l.get(j))+" "+a+" "+b,Math.min(a.right,b.right)-Math.max(a.left,b.left)>1&&Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top)>1);}
  }
  String[] label=Reminders.prefs(c).getBoolean("ms",false)?WidgetPlan.bm:WidgetPlan.en;WidgetPlan p=plan(k);int shown=0;
  if(v.findViewById(R.id.w_row).getVisibility()!=View.VISIBLE)return 0;
  boolean two=v.findViewById(R.id.w_line2).getVisibility()==View.VISIBLE;
  for(int n=0;n<6;n++){
   int[] id=two&&n>2?PrayerWidget.line2[n-3]:PrayerWidget.line1[n];View cell=v.findViewById(id[0]);TextView who=v.findViewById(id[1]),when=v.findViewById(id[2]);
   assertTrue(name,seen(who)&&seen(when)&&who.getWidth()>0&&when.getHeight()>0);assertEquals(name,label[n],who.getText().toString());
   String t=p==null?"–":PrayerMath.display(p.times[n]);assertTrue(name+" "+when.getText(),t.startsWith(when.getText().toString()));
   assertEquals(name,p==null?label[n]:label[n]+", "+t,cell.getContentDescription().toString());
   float d=c.getResources().getDisplayMetrics().density;assertTrue(name+" small "+who.getTextSize()/d+" "+when.getTextSize()/d,who.getTextSize()/d>=7&&when.getTextSize()/d>=8);shown++;
  }
  return shown;
 }
 /** Making the widget wider or taller must never take the times away. */
 void matrix(int first,int step)throws Exception{
  int renders=0;
  for(int f=first;f<FONT.length;f+=step)for(boolean ms:new boolean[]{true,false}){
   look(ms,FONT[f]);int[][] times=new int[W.length][H.length];
   for(int i=0;i<W.length;i++)for(int j=0;j<H.length;j++){
    int k=(i*7+j*3+f+(ms?5:0))%10;String name=W[i]+"x"+H[j]+" font "+FONT[f]+(ms?" ms ":" en ")+MOMENT[k];
    times[i][j]=check(name,render(k,W[i],H[j]),k);renders++;
    if(i>0)assertTrue(name+" lost the times by growing wider",times[i][j]>=times[i-1][j]);
    if(j>0)assertTrue(name+" lost the times by growing taller",times[i][j]>=times[i][j-1]);
    if(W[i]>=190&&H[j]>=148)assertEquals(name,6,times[i][j]);
   }
  }
  System.out.println("matrix font "+FONT[first]+": "+renders+" renders");
 }
 @Test @Config(qualifiers="w400dp-h800dp-mdpi") public void matrix100()throws Exception{matrix(0,9);}
 @Test @Config(qualifiers="w400dp-h800dp-mdpi") public void matrix115()throws Exception{matrix(1,9);}
 @Test @Config(qualifiers="w400dp-h800dp-mdpi") public void matrix130()throws Exception{matrix(2,9);}
 @Test @Config(qualifiers="w400dp-h800dp-mdpi") public void matrix150()throws Exception{matrix(3,9);}
 @Test @Config(qualifiers="w400dp-h800dp-mdpi") public void matrix200()throws Exception{matrix(4,9);}
 /** The fixed sizes used before Android 8, measured on Android 15's text engine. That is not a test of Android 5 to 7 itself. */
 @Test @Config(qualifiers="w400dp-h800dp-mdpi") public void matrixFixedSizes()throws Exception{PrayerWidget.autoSize=false;matrix(0,2);}
 /** Every moment at the sizes the audit named, on each Android version whose text engine can run here. */
 @Test @Config(sdk={26,28,30,31,33,34,35}) public void keySizes()throws Exception{
  for(float font:new float[]{1,1.3f,2})for(boolean ms:new boolean[]{true,false}){
   look(ms,font);for(int[] s:KEY)for(int k=0;k<10;k++){String n="API "+Build.VERSION.SDK_INT+" "+s[0]+"x"+s[1]+" font "+font+" "+MOMENT[k];assertEquals(n,6,check(n,render(k,s[0],s[1]),k));}
  }
 }
 static String text(View v,int id){return ((TextView)v.findViewById(id)).getText().toString();}
 static final int[][] ALL={{110,40},{150,167},{205,167},{316,70},{316,110},{316,167},{316,150},{250,200},{316,260}};
 /** Words, target and what TalkBack reads, on every version. No text is measured before Android 8, where the simulator cannot. */
 @Test @Config(sdk={21,23,24,26,28,30,31,33,34,35}) public void words()throws Exception{
  boolean counts=Build.VERSION.SDK_INT>=24;
  for(boolean ms:new boolean[]{true,false}){
   look(ms,1);String rise=(ms?"Syuruk":"Sunrise")+"  7:23 AM";
   String[][] want={{ms?"Seterusnya":"Next prayer",(ms?"Subuh":"Fajr")+"  6:10 AM"},{ms?"Masuk waktu Subuh":"Fajr has begun",rise},
    {counts?ms?"Baki waktu Subuh":"Fajr time remaining":ms?"Subuh berakhir pada":"Fajr ends at",rise},{ms?"Seterusnya":"Next prayer",(ms?"Zohor":"Dhuhr")+"  1:19 PM"}};
   for(int[] s:ALL)for(int k=0;k<4;k++){
    String n="API "+Build.VERSION.SDK_INT+" "+s[0]+"x"+s[1]+" "+MOMENT[k];
    View v=PrayerWidget.build(c,plan(k),"KDH04",time(k),s[0],s[1]).apply(c,new FrameLayout(c));
    assertEquals(n,want[k][0],text(v,R.id.w_kicker));    boolean head=v.findViewById(R.id.w_kicker).getVisibility()==View.VISIBLE;
    String title=!head&&(k==1||k==2)?(ms?"Subuh hingga 7:23":"Fajr until 7:23")+(s[0]<150?"":" AM"):want[k][1];assertEquals(n,title,text(v,R.id.w_next));
    assertEquals(n+": what is hidden is still said",head?title:want[k][0]+", "+title,String.valueOf(v.findViewById(R.id.w_next).getContentDescription()));
    assertEquals(n,counts&&s[1]>=46?View.VISIBLE:View.GONE,v.findViewById(R.id.w_count).getVisibility());
    if(counts){Chronometer x=v.findViewById(R.id.w_count);assertTrue(x.isCountDown());assertEquals(n,plan(k).nextAt-time(k),x.getBase()-android.os.SystemClock.elapsedRealtime(),2500);}
    for(String bad:new String[]{"tamat","Fajr ends  "})assertFalse(n,(text(v,R.id.w_kicker)+text(v,R.id.w_next)).contains(bad));
   }
  }
 }
 @Test public void pictures()throws Exception{
  Object[][] all={{"main-ms",true,1f,2,316,167},{"main-en",false,1f,2,316,167},{"main-en-afternoon",false,1f,4,316,167},{"two-rows",false,1.3f,2,250,200},{"two-rows-small",true,1f,2,205,167},{"key-190x148",true,1.3f,2,190,148},{"key-235x148",false,1.3f,4,235,148},{"strip",true,1f,2,316,110},{"large-font2",false,2f,4,316,300},{"wide-font2",true,2f,2,316,167}};
  for(Object[] a:all){
   look((Boolean)a[1],(Float)a[2]);int w=(Integer)a[4],h=(Integer)a[5];View v=render((Integer)a[3],w,h);
   Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
   File f=new File("build/widget/form-"+a[0]+".png");f.getParentFile().mkdirs();try(OutputStream o=new FileOutputStream(f)){b.compress(Bitmap.CompressFormat.PNG,100,o);}
  }
 }
}
