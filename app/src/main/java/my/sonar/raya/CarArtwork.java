package my.sonar.raya;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Only packaged, public radio and navigation icons. No user data or arbitrary paths. */
public final class CarArtwork extends ContentProvider {
 static Uri uri(Context c,String key){
  return new Uri.Builder().scheme("content").authority(c.getPackageName()+".stations")
   .appendPath("v4").appendPath(key+".png").build();
 }
 static Bitmap bitmap(Context c,String key,int size){
  boolean nav=CarRadio.folder(key);
  int id=CarIcons.id(key);
  if(id==0){id=R.drawable.car_radio;nav=true;}
  Bitmap tile=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(tile);
  // The host tints navigation icons using the alpha mask. Only station tiles need a matte.
  if(!nav){
   canvas.drawColor(Color.WHITE);
   try(InputStream in=c.getAssets().open(key)){
    Bitmap source=BitmapFactory.decodeStream(in);
    if(source!=null){
     try{
      int w=source.getWidth(),h=source.getHeight();
      boolean full=CarRadio.fullBleed(source.getPixel(1,1),source.getPixel(w-2,1),source.getPixel(1,h-2),source.getPixel(w-2,h-2));
      float scale=full?(float)size/Math.min(w,h):.92f*size/Math.max(w,h);
      float x=(size-w*scale)/2f,y=(size-h*scale)/2f;
      canvas.drawBitmap(source,null,new RectF(x,y,size-x,size-y),new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG));
      return tile;
     }finally{source.recycle();}
    }
   }catch(IOException|RuntimeException ignored){}
  }
  // Independent fallback for packaged logos and the four transparent navigation vectors.
  Drawable d=c.getDrawable(id).mutate();
  int w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());
  float scale=(nav?1f:.92f)*size/Math.max(w,h);
  int left=(size-Math.round(w*scale))/2,top=(size-Math.round(h*scale))/2;
  d.setBounds(left,top,size-left,size-top);d.draw(canvas);
  return tile;
 }
 /** Pixels travel to the host as shared memory instead of inside the Binder transaction. */
 static Bitmap shared(Bitmap b){
  if(android.os.Build.VERSION.SDK_INT<31)return b;
  Bitmap s=b.asShared();
  if(s!=b)b.recycle();
  return s;
 }
 String key(Uri u){
  String path=u.getLastPathSegment();
  if(path==null||!path.endsWith(".png"))return null;
  String k=path.substring(0,path.length()-4);
  return CarRadio.iconKey(k)&&uri(getContext(),k).equals(u)&&CarIcons.id(k)!=0?k:null;
 }
 public boolean onCreate(){return true;}
 public String getType(Uri u){return key(u)==null?null:"image/png";}
 private synchronized ParcelFileDescriptor open(String k)throws IOException{
  Context c=getContext();
  File dest=new File(c.getCacheDir(),"car-v4-"+k+".png");
  if(!dest.isFile()||dest.length()==0){
   File temp=File.createTempFile("station-",".tmp",c.getCacheDir());
   try{
    Bitmap image=bitmap(c,k,400);
    try(FileOutputStream stream=new FileOutputStream(temp)){
     if(!image.compress(Bitmap.CompressFormat.PNG,100,stream))throw new IOException();
    }finally{image.recycle();}
    if(!temp.renameTo(dest))throw new IOException();
   }finally{temp.delete();}
  }
  return ParcelFileDescriptor.open(dest,ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  String k=key(u);
  if(k==null||!"r".equals(mode))throw new FileNotFoundException();
  try{return open(k);}catch(IOException e){throw new FileNotFoundException("Station icon unavailable");}
 }
 public Cursor query(Uri u,String[] cols,String where,String[] args,String order){
  String k=key(u);if(k==null)return null;
  if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
  MatrixCursor cursor=new MatrixCursor(cols,1);
  MatrixCursor.RowBuilder row=cursor.newRow();
  for(String col:cols)row.add(OpenableColumns.DISPLAY_NAME.equals(col)?k+".png":null);
  return cursor;
 }
 public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
 public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException();}
 public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException();}
}
