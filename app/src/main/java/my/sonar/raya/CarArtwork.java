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
   .appendPath("v1").appendPath(key+".png").build();
 }
 static int resource(Context c,String key){
  if(!CarRadio.iconKey(key))return 0;
  return c.getResources().getIdentifier("car_"+key,"drawable",c.getPackageName());
 }
 static Bitmap bitmap(Context c,String key,int size){
  Bitmap tile=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(tile);
  boolean nav=CarRadio.folder(key);
  canvas.drawColor(nav?0xff281e31:Color.WHITE);
  try{
   int id=resource(c,key);
   if(id==0)throw new IllegalArgumentException();
   Drawable d=c.getDrawable(id).mutate();
   int w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());
   float scale=(nav?.60f:.91f)*size/Math.max(w,h);
   int left=(size-Math.round(w*scale))/2,top=(size-Math.round(h*scale))/2;
   d.setFilterBitmap(true);d.setBounds(left,top,size-left,size-top);d.draw(canvas);
  }catch(RuntimeException ex){
   canvas.drawColor(0xff281e31);
   Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);pen.setColor(0xffff905e);
   pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeWidth(size*.07f);
   for(int i=0;i<5;i++){
    float x=size*(.26f+.12f*i),y=size*(.31f-.1f*Math.abs(i-2));
    canvas.drawLine(x,size*.5f-y,x,size*.5f+y,pen);
   }
  }
  return tile;
 }
 String key(Uri u){
  String path=u.getLastPathSegment();
  if(path==null||!path.endsWith(".png"))return null;
  String k=path.substring(0,path.length()-4);
  return CarRadio.iconKey(k)&&uri(getContext(),k).equals(u)&&resource(getContext(),k)!=0?k:null;
 }
 public boolean onCreate(){return true;}
 public String getType(Uri u){return key(u)==null?null:"image/png";}
 private synchronized ParcelFileDescriptor open(String k)throws IOException{
  Context c=getContext();
  File dest=new File(c.getCacheDir(),"car-v1-"+k+".png");
  if(!dest.isFile()||dest.length()==0){
   File temp=File.createTempFile("station-",".tmp",c.getCacheDir());
   try{
    Bitmap image=bitmap(c,k,256);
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
