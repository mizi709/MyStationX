package my.sonar.raya;
import android.content.*;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.UUID;

/** Only the current cover, at an opaque URI. Never opens caller-supplied paths. */
public final class CoverProvider extends ContentProvider {
 private static Bitmap image;
 private static Uri address;
 static synchronized String display(Context c,Bitmap art){
  if(image!=art){
   image=art;
   address=art==null?null:new Uri.Builder().scheme("content").authority(c.getPackageName()+".cover")
     .appendPath(UUID.randomUUID().toString()).build();
  }
  return address==null?null:address.toString();
 }
 public boolean onCreate(){return true;}
 public String getType(Uri u){return "image/png";}
 public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  String caller=getCallingPackage();
  if(Binder.getCallingUid()!=android.os.Process.myUid()&&Binder.getCallingUid()!=1000&&
     !"com.google.android.projection.gearhead".equals(caller)&&!"com.android.systemui".equals(caller)&&
     !"com.google.android.apps.automotive.templates.host".equals(caller))throw new FileNotFoundException();
  Bitmap source;
  synchronized(CoverProvider.class){
   if(!"r".equals(mode)||image==null||!uri.equals(address))throw new FileNotFoundException();
   source=image;
  }
  return openPipeHelper(uri,"image/png",null,source,(out,u,m,o,picture)->{
   try(OutputStream stream=new ParcelFileDescriptor.AutoCloseOutputStream(out)){
    picture.compress(Bitmap.CompressFormat.PNG,100,stream);
   }catch(Exception ignored){}
  });
 }
 public Cursor query(Uri u,String[] cols,String where,String[] args,String order){return null;}
 public Uri insert(Uri u,ContentValues values){throw new UnsupportedOperationException();}
 public int delete(Uri u,String where,String[] args){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String where,String[] args){throw new UnsupportedOperationException();}
}
