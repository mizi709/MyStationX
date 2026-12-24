package my.sonar.raya;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.json.*;
import static my.sonar.raya.Library.*;

final class SongLog {
 static final java.util.concurrent.Executor worker=android.os.AsyncTask.SERIAL_EXECUTOR;
 static final String KEY="heard50";
 String last="",id="";
 Bitmap previous;
 static JSONArray entries(SharedPreferences p){
  try{return new JSONArray(p.getString(KEY,"[]"));}catch(Exception ignored){return new JSONArray();}
 }
 static File file(Context c,String id){return new File(c.getCacheDir(),"heard-"+id+".jpg");}
 void record(Audio a){
  if(a.item==null||a.item.k!=0||!a.p.isPlaying()||a.song.label.isEmpty())return;
  String name=a.item.t,track=a.song.label,key=name+"\n"+track;
  Bitmap art=a.song.cover;
  boolean add=!key.equals(last);
  if(add){last=key;id=UUID.randomUUID().toString();previous=null;}
  if(!add&&(art==null||previous==art))return;
  previous=art;
  String token=id;long time=System.currentTimeMillis();
  Context app=a.getApplicationContext();
  worker.execute(()->{
   try{
    SharedPreferences prefs=Reminders.prefs(app);
    JSONArray old=entries(prefs);
    if(add){
     JSONObject row=new JSONObject().put("id",token).put("track",track).put("station",name).put("time",time);
     JSONArray list=Smart.recentSongs(old,row);
     prefs.edit().putString(KEY,list.toString()).apply();
     if(old.length()>=50)file(app,old.getJSONObject(49).getString("id")).delete();
    }else if(old.length()==0||!token.equals(old.getJSONObject(0).getString("id")))return;
    if(art!=null&&!art.isRecycled()){
     Bitmap small=Bitmap.createScaledBitmap(art,96,96,true);
     try(FileOutputStream out=new FileOutputStream(file(app,token))){small.compress(Bitmap.CompressFormat.JPEG,78,out);}
     if(small!=art)small.recycle();
    }
   }catch(Exception ignored){}
  });
 }
 static void show(Main a){
  JSONArray rows=entries(a.prefs);
  if(rows.length()==0){a.toast(ms?"Belum ada lagu dikenal pasti":"No identified songs yet");return;}
  BaseAdapter adapter=new BaseAdapter(){
   final java.text.SimpleDateFormat date=new java.text.SimpleDateFormat("dd MMM · h:mm a",Locale.getDefault());
   public int getCount(){return rows.length();}
   public long getItemId(int i){return i;}
   public JSONObject getItem(int i){return rows.optJSONObject(i);}
   public View getView(int i,View old,ViewGroup parent){
    LinearLayout row=(LinearLayout)old;
    if(row==null){
     row=a.line(false);row.setPadding(a.dp(14),a.dp(8),a.dp(14),a.dp(8));
     ImageView image=new ImageView(a);row.addView(image,a.dp(48),a.dp(48));a.space(row,12);
     LinearLayout lines=a.line(true);
     TextView song=a.txt("",14,a.white,true);song.setSingleLine(false);song.setMaxLines(2);
     lines.addView(song);lines.addView(a.txt("",12,a.muted,false));row.addView(lines,a.weight(-2));
    }
    JSONObject r=getItem(i);String key=r.optString("id");
    ImageView image=(ImageView)row.getChildAt(0);
    LinearLayout lines=(LinearLayout)row.getChildAt(2);
    ((TextView)lines.getChildAt(0)).setText(r.optString("track"));
    ((TextView)lines.getChildAt(1)).setText(r.optString("station")+"  ·  "+date.format(new Date(r.optLong("time"))));
    image.setTag(key);image.setImageDrawable(null);image.setBackground(a.shape(a.card,10));image.setClipToOutline(true);
    File thumb=file(a,key);
    worker.execute(()->{
     Bitmap b=BitmapFactory.decodeFile(thumb.getPath());
     if(b!=null)a.runOnUiThread(()->{if(key.equals(image.getTag()))image.setImageBitmap(b);});
    });
    return row;
   }
  };
  new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert)
   .setTitle((ms?"Sejarah lagu":"Song history")+"  ·  "+rows.length())
   .setAdapter(adapter,(dialog,i)->{
     JSONObject r=rows.optJSONObject(i);
     new AlertDialog.Builder(a).setTitle(r.optString("station")).setMessage(r.optString("track"))
      .setPositiveButton(ms?"Salin":"Copy",(d,n)->{
       android.content.ClipboardManager c=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
       c.setPrimaryClip(android.content.ClipData.newPlainText("MyStationX",r.optString("track")));
      }).setNegativeButton(android.R.string.cancel,null).show();
   }).setNegativeButton(ms?"Tutup":"Close",null)
   .setNeutralButton(ms?"Padam semua":"Clear all",(d,n)->new AlertDialog.Builder(a)
     .setMessage(ms?"Padam sejarah lagu pada peranti ini?":"Clear song history on this device?")
     .setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(q,k)->{
      SharedPreferences p=a.prefs;Context app=a.getApplicationContext();
      worker.execute(()->{
       JSONArray all=entries(p);p.edit().remove(KEY).apply();
       for(int i=0;i<all.length();i++){JSONObject r=all.optJSONObject(i);if(r!=null)file(app,r.optString("id")).delete();}
      });
     }).show()).show();
 }
}
