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
 static void save(Context app,SharedPreferences prefs,JSONArray old,JSONArray list){
  prefs.edit().putString(KEY,list.toString()).apply();
  Set<String> keep=new HashSet<>();
  for(int i=0;i<list.length();i++)keep.add(list.optJSONObject(i).optString("id"));
  for(int i=0;i<old.length();i++){
   JSONObject r=old.optJSONObject(i);
   if(r!=null&&!keep.contains(r.optString("id")))file(app,r.optString("id")).delete();
  }
 }
 static void clean(Context app){
  worker.execute(()->{
   try{
    SharedPreferences p=Reminders.prefs(app);
    JSONArray old=entries(p),list=Smart.recentSongs(old,null);
    if(old.length()!=list.length())save(app,p,old,list);
   }catch(Exception ignored){}
  });
 }
 /** The row of what is on now is gone: nothing more is noted of this play. */
 void cleared(){id="";}
 void record(Audio a){
  if(a.p.isPlaying())heard(a);
 }
 /** The ID of the row of what is on now, if it is this song; otherwise empty. */
 String play(Audio a,String artist,String title){
  return a.item!=null&&!id.isEmpty()&&last.equals(a.item.t+"\n"+a.song.label)&&LyricMatch.normalize(a.song.label.replace('•',' ')).equals(LyricMatch.normalize(artist+" "+title))?id:"";
 }
 void heard(Audio a){
  if(a.item==null||a.item.k!=0||a.song.label.isEmpty())return;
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
     save(app,prefs,old,list);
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
  class History implements SharedPreferences.OnSharedPreferenceChangeListener{
   JSONArray rows=entries(a.prefs);
   BaseAdapter adapter;
   AlertDialog dialog;
   String title(){return (ms?"Sejarah lagu":"Song history")+"  ·  "+rows.length();}
   public void onSharedPreferenceChanged(SharedPreferences p,String k){
    if(!KEY.equals(k)||!dialog.isShowing())return;
    rows=entries(p);adapter.notifyDataSetChanged();dialog.setTitle(title());
   }
  }
  History history=new History();
  clean(a.getApplicationContext());
  if(history.rows.length()==0){a.toast(ms?"Belum ada lagu dikenal pasti":"No identified songs yet");return;}
  history.adapter=new BaseAdapter(){
   final java.text.SimpleDateFormat date=new java.text.SimpleDateFormat("dd MMM · h:mm a",Locale.getDefault());
   public int getCount(){return history.rows.length();}
   public long getItemId(int i){return i;}
   public JSONObject getItem(int i){return history.rows.optJSONObject(i);}
   public View getView(int i,View old,ViewGroup parent){
    LinearLayout row=(LinearLayout)old;
    if(row==null){
     row=a.line(false);row.setPadding(a.dp(14),a.dp(8),a.dp(14),a.dp(8));
     ImageView image=new ImageView(a);row.addView(image,a.dp(48),a.dp(48));a.space(row,12);
     LinearLayout lines=a.line(true);
     TextView song=a.txt("",14,a.white,true);song.setSingleLine(false);song.setMaxLines(2);
     TextView more=a.txt("",12,a.muted,false);more.setSingleLine(false);more.setMaxLines(8);more.setEllipsize(null); // what became of the lyrics must not be cut
     lines.addView(song);lines.addView(more);row.addView(lines,a.weight(-2));
    }
    JSONObject r=getItem(i);String key=r.optString("id");
    ImageView image=(ImageView)row.getChildAt(0);
    LinearLayout lines=(LinearLayout)row.getChildAt(2);
    String lyric=LyricLog.of(a,key,r.optString("station"),r.optLong("time"));
    ((TextView)lines.getChildAt(0)).setText(r.optString("track"));
    ((TextView)lines.getChildAt(1)).setText(r.optString("station")+"  ·  "+date.format(new Date(r.optLong("time")))+(lyric.isEmpty()?"":"\n"+lyric));
    image.setTag(key);image.setImageDrawable(null);image.setBackground(a.shape(a.card,10));image.setClipToOutline(true);
    File thumb=file(a,key);
    worker.execute(()->{
     Bitmap b=BitmapFactory.decodeFile(thumb.getPath());
     if(b!=null)a.runOnUiThread(()->{if(key.equals(image.getTag()))image.setImageBitmap(b);});
    });
    return row;
   }
  };
  history.dialog=new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert)
   .setTitle((ms?"Sejarah lagu":"Song history")+"  ·  "+history.rows.length())
   .setAdapter(history.adapter,(dialog,i)->{
     JSONObject r=history.rows.optJSONObject(i);
     new AlertDialog.Builder(a).setTitle(r.optString("station")).setMessage(r.optString("track")+"\n\n"+LyricLog.of(a,r.optString("id"),r.optString("station"),r.optLong("time")))
      .setPositiveButton(ms?"Salin":"Copy",(d,n)->{
       android.content.ClipboardManager c=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
       c.setPrimaryClip(android.content.ClipData.newPlainText("MyStationX",r.optString("track")));
      }).setNegativeButton(android.R.string.cancel,null).show();
   }).setNegativeButton(ms?"Tutup":"Close",null)
   .setNeutralButton(ms?"Padam semua":"Clear all",(d,n)->new AlertDialog.Builder(a)
     .setMessage(ms?"Padam sejarah lagu pada peranti ini?":"Clear song history on this device?")
     .setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(q,k)->{
      SharedPreferences p=a.prefs;Context app=a.getApplicationContext();LyricLog.erase(app);Audio on=Audio.live;if(on!=null)on.history.cleared(); // here, for the record is of this thread
      worker.execute(()->{
       JSONArray all=entries(p);p.edit().remove(KEY).apply();
       for(int i=0;i<all.length();i++){JSONObject r=all.optJSONObject(i);if(r!=null)file(app,r.optString("id")).delete();}
      });
     }).show()).show();
  a.prefs.registerOnSharedPreferenceChangeListener(history);
  history.dialog.setOnDismissListener(dialog->a.prefs.unregisterOnSharedPreferenceChangeListener(history));
 }
}
