package my.sonar.raya;
import android.content.*;import android.os.*;import android.util.Log;import java.io.*;import java.net.*;import java.util.*;
/** Emulator only, never in a build that is given out: real service, session and lyric engine; the player's titles, its clock and LRCLIB are made up. */
public final class Probe extends BroadcastReceiver {
 static final Handler h=new Handler(Looper.getMainLooper());static int n;static long base;static ServerSocket web;
 static void log(String s){Log.i("PROBE",s+" @"+SystemClock.uptimeMillis());}
 /** run.sh puts this into the only setMetadata with something in it, in its copy. Every metadata gets a number. */
 /** How much longer than usual a song lasts, for an emulator that needs long to find the lyrics. */
 static long pace;
 static int number;static volatile boolean voted;
 static android.media.MediaMetadata sent(android.media.MediaMetadata m){log("PUT "+m.getString("android.media.metadata.TITLE")+"|"+String.valueOf(m.getString("android.media.metadata.ARTIST")).replace("\n"," / ")+"|"+m.getString("android.media.metadata.ALBUM")+"|art="+(m.getBitmap("android.media.metadata.ALBUM_ART")!=null)+"|#"+(++number));return new android.media.MediaMetadata.Builder(m).putLong("probe.number",number).build();}
 /** As the player tells its listeners, in the order they were added. */
 static void name(Audio a,String t){androidx.media3.common.MediaMetadata m=new androidx.media3.common.MediaMetadata.Builder().setArtist("Ana").setTitle(t).build();log("SONG "+t+"|Ana  •  "+t);a.onMediaMetadataChanged(m);a.lyricMode.titles.onMediaMetadataChanged(m);}
 static final Runnable run=new Runnable(){public void run(){Audio a=Audio.live;if(a==null)return;a.lyricMode.ear.cursor=1_000_000_000_000L+(SystemClock.elapsedRealtime()-base)*1000;h.postDelayed(this,20);}};
 /** In the process that plays: Android may have ended the one before. */
 static void serve()throws Exception{if(web!=null)return;web=new ServerSocket(0,50,InetAddress.getByName("127.0.0.1"));LyricSource.base="http://127.0.0.1:"+web.getLocalPort();
  new Thread(()->{while(true)try{Socket s=web.accept();new Thread(()->{try(Socket c=s){byte[] b=new byte[4096];int k=c.getInputStream().read(b);String q=new String(b,0,k,"UTF-8"),t=q.substring(q.indexOf("track_name=")+11).split("&")[0];
   if(t.startsWith("L"))Thread.sleep(6000); // a slow answer
   // Five rows, each with other words in another ninth of the lines: only the vote finds the text of the first.
   org.json.JSONArray all=new org.json.JSONArray();
   for(int r=0;r<5;r++){StringBuilder l=new StringBuilder();for(int i=0;i<90;i++)l.append(String.format(Locale.ROOT,i%5==4?"[%02d:%02d.00]\n":"[%02d:%02d.00]%s-%d\n",i*2/60,i*2%60,r>0&&i%9==r?"other":t,i)); // every fifth has no words
    all.put(new org.json.JSONObject().put("id",r+1).put("artistName","Ana").put("trackName",t).put("albumName","").put("duration",200).put("instrumental",false).put("syncedLyrics",l.toString()));}
   byte[] o=all.toString().getBytes("UTF-8");
   OutputStream w=c.getOutputStream();w.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "+o.length+"\r\nConnection: close\r\n\r\n").getBytes());w.write(o);w.flush();c.close(); // the answer first: on a slow emulator this check takes longer than the app waits
   if(!voted){voted=true;List<LyricLines> x=new ArrayList<>();for(int r=0;r<5;r++)x.add(LyricLines.parse(all.getJSONObject(r).getString("syncedLyrics")));log("VOTE without "+LyricWords.settle(LyricSource.most(x)).size()+" with "+LyricSource.read(all.toString(),"Ana",t).size());}}catch(Exception e){Log.w("PROBE","web "+e);}}).start();}catch(Exception e){Log.w("PROBE","web "+e);}}).start();}
 @Override public void onReceive(Context c,Intent i){try{pace=1000L*Integer.parseInt(i.getStringExtra("pace"));go(c,i.getStringExtra("do"));}catch(Exception e){log("FAULT "+e);}}
 static void go(Context c,String d)throws Exception{
  Audio a=Audio.live;SharedPreferences p=c.getSharedPreferences("sona",0);
  if(d.equals("prefs")){serve();p.edit().putBoolean("lyrics",true).putBoolean("ms",true).putBoolean("daily",false).putBoolean("showArt",true).putBoolean("onlineArt",false).putBoolean("car_lyrics",true).commit();log("prefs");return;}
  if(a==null){log("no service");return;}
  if(d.equals("radio")){serve();base=SystemClock.elapsedRealtime();h.removeCallbacks(run);run.run();a.item=new Library.Item(new org.json.JSONObject().put("k",0).put("t","ERA").put("u","https://stream.rcs.revma.com/gs7xxfmbv4uvv"));a.stream=a.item.u;a.desired=true;a.song.cover=SongInfo.card(new String[]{"Ana","Kulit"});a.metadata();a.changed();name(a,"Mula");}
  if(d.equals("status"))log("connected="+a.lyricCar.connected+" engine="+(a.lyricCar.follow!=null)+" choice="+LyricCar.on(a)+" line="+a.lyricCar.line.replace("\n"," / "));
  if(d.equals("trust")){StringBuilder b=new StringBuilder();for(byte y:java.security.MessageDigest.getInstance("SHA-256").digest(c.getPackageManager().getPackageInfo(LyricCar.AUTO,64).signatures[0].toByteArray()))b.append(String.format("%02x",y));LyricCar.KEYS[0]=b.toString();log("trust the stand-in");} // here only: the app itself knows Google's key and nothing else
  if(d.equals("off")||d.equals("on")){p.edit().putBoolean("car_lyrics",d.equals("on")).commit();log("choice "+d);}
  if(d.equals("lines")){name(a,"S1");h.postDelayed(()->log("lines done"),32000+pace);}
  if(d.equals("songs")){n=0;songs(a);}
  if(d.equals("late")){name(a,"L1");h.postDelayed(()->name(a,"L2"),3000);} // the answer for L1 comes when L2 is on
  if(d.equals("mixed")){ // Dot's case: the next title is, letter by letter, what the plain stream called this song
   LyricTitles t=a.lyricMode.titles;androidx.media3.common.MediaMetadata one=new androidx.media3.common.MediaMetadata.Builder().setTitle("Ana - M1").build(),two=one.buildUpon().setArtist("Budi").build();
   log("SONG M1|Ana  •  M1");a.onMediaMetadataChanged(one);t.onMediaMetadataChanged(one);t.onMetadata(new androidx.media3.common.Metadata(new androidx.media3.extractor.metadata.icy.IcyInfo(new byte[0],"Ana - M1",null)));
   h.postDelayed(()->{log("SONG other|Budi  •  Ana - M1");a.onMediaMetadataChanged(two);t.onMediaMetadataChanged(two);t.settle();},9000+pace);
   // and the player keeps Budi, whose song is over, beside a title that names both
   androidx.media3.common.MediaMetadata kept=one.buildUpon().setTitle("Ana - M2").setArtist("Budi").build();
   h.postDelayed(()->{log("SONG M2|Ana  •  M2");a.onMediaMetadataChanged(kept);t.onMediaMetadataChanged(kept);t.onMetadata(new androidx.media3.common.Metadata(new androidx.media3.extractor.metadata.icy.IcyInfo(new byte[0],"Ana - M2",null)));},14000+2*pace);
  }
 }
 /** Only an artist, as Dot described: nothing of the song before may come back in the 2.5 s until the title is there. */
 static void half(Audio a){androidx.media3.common.MediaMetadata m=new androidx.media3.common.MediaMetadata.Builder().setArtist("Budi"+n).build();log("SONG half|");a.onMediaMetadataChanged(m);a.lyricMode.titles.onMediaMetadataChanged(m);}
 /** The next song 11 to 12.4 s after the one before: at any moment since the last line went out. An emulator without acceleration needs up to 6 s to find the lyrics. */
 static void songs(Audio a){if(n>=20){log("songs done");return;}half(a);h.postDelayed(()->{name(a,"N"+(++n));h.postDelayed(()->songs(a),11000+pace+(n*7%15)*100);},2500);}
}
