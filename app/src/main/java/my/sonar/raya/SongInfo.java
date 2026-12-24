package my.sonar.raya;
import android.graphics.*;
import java.net.URLEncoder;
import org.json.JSONObject;
import static my.sonar.raya.Library.*;

final class SongInfo {
 final Audio a;
 String label="";
 Bitmap cover;
 int revision;
 long lookup;
 SongInfo(Audio service){a=service;}
 void clear(){revision++;label="";cover=null;CoverProvider.display(a,null);}
 static Bitmap decode(byte[] data){
  if(data==null||data.length==0||data.length>1200000)return null;
  BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
  BitmapFactory.decodeByteArray(data,0,data.length,o);
  if(o.outWidth<1||o.outHeight<1||o.outWidth>8000||o.outHeight>8000)return null;
  o.inJustDecodeBounds=false;o.inSampleSize=1;
  while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>300)o.inSampleSize*=2;
  return BitmapFactory.decodeByteArray(data,0,data.length,o);
 }
 void update(androidx.media3.common.MediaMetadata m){
  String artist=m.artist==null?"":m.artist.toString(),title=m.title==null?"":m.title.toString();
  String[] song=Smart.song(artist,title);
  String next=song==null?"":song[0]+"  •  "+song[1];
  boolean same=label.equals(next);
  if(!same){clear();label=next;}
  if(!a.tools.prefs.getBoolean("showArt",true)||song==null)return;
  byte[] data=m.artworkData;
  long now=android.os.SystemClock.elapsedRealtime();
  boolean online=a.tools.prefs.getBoolean("onlineArt",false)&&(!same||cover==null)&&(lookup==0||now-lookup>30000);
  if(data==null&&!online)return;
  if(online)lookup=now;
  final int key=++revision;
  images.execute(()->{
   try{
    Bitmap image=decode(data);
    if(image==null&&online){
     String query=URLEncoder.encode(song[0]+" "+song[1],"UTF-8");
     JSONObject json=new JSONObject(new String(get("https://itunes.apple.com/search?country=MY&entity=song&limit=5&term="+query,120000),"UTF-8"));
     String url=Smart.cover(json.getJSONArray("results"),song);
     if(!url.isEmpty())image=decode(get(url,500000));
    }
    final Bitmap art=image;
    if(art!=null)a.tools.ui.post(()->{
     if(Audio.live==a&&a.item!=null&&revision==key&&a.tools.prefs.getBoolean("showArt",true)){
      cover=art;a.metadata();a.changed();
     }
    });
   }catch(Exception ignored){}
  });
 }
}
