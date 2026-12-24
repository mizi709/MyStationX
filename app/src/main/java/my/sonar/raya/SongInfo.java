package my.sonar.raya;
import android.graphics.*;
import android.os.SystemClock;
import java.net.URLEncoder;
import org.json.JSONObject;
import static my.sonar.raya.Library.*;

final class SongInfo {
 final Audio a;
 String label="";
 Bitmap cover;
 volatile int revision;
 long lookup;
 Runnable queued;
 enum State {STATION, LOCAL, WAIT, EMBEDDED, ALBUM, MISS, ERROR}
 State state=State.STATION;
 SongInfo(Audio service){a=service;}
 void clear(){
  if(queued!=null)a.tools.ui.removeCallbacks(queued);
  queued=null;revision++;label="";cover=null;state=State.STATION;CoverProvider.display(a,null);
 }
 static Bitmap decode(byte[] data){
  if(data==null||data.length==0||data.length>1200000)return null;
  BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(data,0,data.length,o);
  if(o.outWidth<1||o.outHeight<1||o.outWidth>8000||o.outHeight>8000)return null;
  o.inJustDecodeBounds=false;o.inSampleSize=1;
  while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>320)o.inSampleSize*=2;
  return BitmapFactory.decodeByteArray(data,0,data.length,o);
 }
 // Local artwork is marked as a track card, never as an official album cover.
 static Bitmap card(String[] pair){
  Bitmap bitmap=Bitmap.createBitmap(240,240,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(bitmap);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  float hue=(float)((pair[0]+"|"+pair[1]).hashCode()&0x7fffffff)%360;
  int first=Color.HSVToColor(new float[]{hue,.77f,.87f});
  int second=Color.HSVToColor(new float[]{(hue+72)%360,.84f,.39f});
  p.setShader(new LinearGradient(0,0,210,220,first,second,Shader.TileMode.CLAMP));canvas.drawPaint(p);p.setShader(null);
  p.setColor(0xff151420);canvas.drawCircle(174,55,100,p);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);p.setColor(0x40ffffff);
  for(int r=34;r<100;r+=6)canvas.drawCircle(174,55,r,p);
  p.setStyle(Paint.Style.FILL);p.setColor(first);canvas.drawCircle(174,55,29,p);
  p.setColor(0xffffffff);canvas.drawCircle(174,55,5,p);
  p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(21);canvas.drawText("MX",16,34,p);
  p.setTextSize(24);canvas.drawText(android.text.TextUtils.ellipsize(pair[1],new android.text.TextPaint(p),210,android.text.TextUtils.TruncateAt.END).toString(),15,188,p);
  p.setTextSize(17);p.setColor(0xffeeeeff);canvas.drawText(android.text.TextUtils.ellipsize(pair[0],new android.text.TextPaint(p),210,android.text.TextUtils.TruncateAt.END).toString(),15,216,p);
  return bitmap;
 }
 void deliver(int key,Bitmap image,State result){
  a.tools.ui.post(()->{
   if(Audio.live!=a||a.item==null||revision!=key||!a.tools.prefs.getBoolean("showArt",true))return;
   if(image!=null)cover=image;
   state=result;a.history.record(a);a.metadata();a.changed();
  });
 }
 void update(androidx.media3.common.MediaMetadata m){
  String artist=m.artist==null?"":m.artist.toString(),title=m.title==null?"":m.title.toString();
  String[] song=Smart.song(artist,title);
  String next=song==null?"":song[0]+"  •  "+song[1];
  boolean same=label.equals(next);
  if(!same){clear();label=next;}
  if(!a.tools.prefs.getBoolean("showArt",true))return;
  byte[] data=m.artworkData;
  if(song==null&&data==null)return;
  if(same&&state!=State.STATION&&(data==null||state==State.EMBEDDED))return;
  final int key=++revision;
  boolean online=song!=null&&a.tools.prefs.getBoolean("onlineArt",true);
  state=online?State.WAIT:State.LOCAL;
  images.execute(()->{
   if(revision!=key)return;
   Bitmap embedded=null;
   try{embedded=decode(data);}catch(RuntimeException ignored){}
   if(embedded!=null){deliver(key,embedded,State.EMBEDDED);return;}
   if(song==null){deliver(key,null,State.STATION);return;}
   deliver(key,card(song),online?State.WAIT:State.LOCAL);
   if(!online)return;
   a.tools.ui.post(()->{
    if(key!=revision||a!=Audio.live)return;
    queued=()->{
     if(key!=revision||!a.tools.prefs.getBoolean("onlineArt",true))return;
     lookup=SystemClock.elapsedRealtime();
     images.execute(()->lookup(key,song));
    };
    a.tools.ui.postDelayed(queued,Smart.delay(lookup,SystemClock.elapsedRealtime()));
   });
  });
 }
 void lookup(int key,String[] pair){
  if(key!=revision||!a.tools.prefs.getBoolean("onlineArt",true))return;
  try{
   String query=URLEncoder.encode(pair[0]+" "+pair[1],"UTF-8");
   JSONObject json=new JSONObject(new String(get("https://itunes.apple.com/search?country=MY&entity=song&limit=15&term="+query,220000),"UTF-8"));
   String url=Smart.cover(json.getJSONArray("results"),pair);
   if(key!=revision)return;
   if(url.isEmpty()){deliver(key,null,State.MISS);return;}
   Bitmap image=null;
   if(!Smart.larger(url).equals(url))try{image=decode(get(Smart.larger(url),700000));}catch(Exception ignored){}
   if(image==null&&key==revision)image=decode(get(url,500000));
   deliver(key,image,image==null?State.ERROR:State.ALBUM);
  }catch(Exception failed){deliver(key,null,State.ERROR);}
 }
}
