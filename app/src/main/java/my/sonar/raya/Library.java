package my.sonar.raya;
import android.content.*;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import java.util.concurrent.*;
import java.text.*;
import android.graphics.*;
import android.widget.*;
import android.util.LruCache;

final class Library {
    static boolean ms;
    static void initLang(Context c){ms=c.getSharedPreferences("sona",0).getBoolean("ms",false);}
    static String tr(String s){
        if(ms&&"Movies".equals(s))return "Filem";if(ms&&"Action".equals(s))return "Aksi";if(ms||s==null)return s;
        switch(s){
            case "Movies":return "Movies";
            case "Import M3U":return "Import M3U";case "Filem":return "Movies";
            case "Muzik":return "Music";
            case "Koleksi":return "Library";
            case "Radio Malaysia":return "Malaysian radio";
            case "Siaran TV":return "Live TV";
            case "Pilihan filem":return "Movies";
            case "Pilihan muzik":return "Music";
            case "Koleksi saya":return "My library";
            case "Semua":return "All";
            case "Tempatan":return "Local";
            case "Bahasa":return "Language";
            case "Dunia":return "World";
            case "Dalam app":return "In app";
            case "Negara":return "Country";
            case "Kategori":return "Category";
            case "Filem terbuka":return "Open movies";
            case "Fail saya":return "My files";
            case "Radio muzik":return "Music radio";
            case "Disimpan":return "Saved";
            case "Terkini":return "Recent";
            case "Cari":return "Search";
            case "Tetapan dan sumber":return "Settings and sources";
            case "Katalog tidak dapat dibuka":return "Could not open catalogue";
            case "Kemas kini sedang berjalan":return "Update in progress";
            case "Dikeluarkan daripada koleksi":return "Removed from library";
            case "Disimpan dalam koleksi":return "Saved to library";
            case "Padam":return "Clear";
            case "Tekan lama atau pilih Simpan pada siaran kegemaran.":return "Long press a card to save it to your library.";
            case "Tiada hasil. Cuba carian atau penapis lain.":return "No results. Try another search or filter.";
            case "TV   /   MALAYSIA":return "TV   /   MALAYSIA";
            case "FILEM   /   PILIHAN":return "MOVIES   /   SPOTLIGHT";
            case "MUZIK   /   DEKAD":return "MUSIC   /   DECADES";
            case "  ▶   Tonton  ":return "  ▶   Watch  ";
            case "  ▶   Dengar  ":return "  ▶   Listen  ";
            case "FILEM":return "MOVIE";
            case "Contoh: Perlis FM":return "Try Perlis FM";
            case "Nama saluran atau negara":return "Channel or country";
            case "Tajuk filem":return "Movie title";
            case "Tajuk atau artis":return "Song or artist";
            case "Tutup":return "Close";
            case "Dibuang daripada playlist":return "Removed from playlist";
            case "Ditambah ke playlist":return "Added to playlist";
            case "▶   Tonton dalam MyStationX":return "▶   Watch in MyStationX";
            case "▶   Dengar dalam MyStationX":return "▶   Listen in MyStationX";
            case "Buang daripada playlist":return "Remove from playlist";
            case "Tambah ke playlist":return "Add to playlist";
            case "Keluarkan daripada koleksi":return "Remove from library";
            case "Simpan dalam koleksi":return "Save to library";
            case "Info / kredit":return "Info and credits";
            case "Auto-tune sekarang":return "Auto-tune now";
            case "Buka fail audio / video":return "Open audio or video file";
            case "Status katalog":return "Catalogue status";
            case "Tentang MyStationX":return "About MyStationX";
            case "Kosongkan sejarah":return "Clear history";
            case "Uji stereo • VP8 + Opus":return "Stereo test • VP8 + Opus";
            case "Uji stereo • H.264 + AAC":return "Stereo test • H.264 + AAC";
            case "Paparan video":return "Video output";
            case "Sedang mengemas kini…":return "Updating…";
            case "Katalog terbina":return "Built-in catalogue";
            case "Ujian stereo":return "Stereo test";
            case "SurfaceView • TV dan 4K":return "SurfaceView • TV and 4K";
            case "Digunakan apabila video seterusnya dibuka":return "Applies to the next video";
            case "Padam sejarah pada peranti ini?":return "Clear history on this device?";
            case "Batal":return "Cancel";
            case "File picker tidak tersedia pada peranti ini":return "No file picker on this device";
            case "Peranti":return "Device";
            case "Simpan":return "Save";
            case "Main atau jeda":return "Play or pause";
            case "Audio dan sumber":return "Audio and sources";
            case "Buka fail SRT / VTT":return "Open SRT / VTT file";
            case "Butiran stream":return "Stream details";
            case "Cuba lagi":return "Retry";
            case "File picker tidak tersedia":return "File picker unavailable";
            case "Had pilihan video":return "Video quality limit";
            case "Had resolusi":return "Resolution limit";
            case "Ikut trek yang tersedia":return "Depends on available tracks";
            case "Kembali":return "Back";
            case "Matikan sari kata":return "Subtitles off";
            case "Mencari sumber lain…":return "Finding another source…";
            case "Muat semula":return "Reload";
            case "Mula semula":return "Restart";
            case "Pilih audio":return "Choose audio";
            case "RGB aktif":return "RGB enabled";
            case "Sari kata":return "Subtitles";
            case "Skrin hijau? Guna RGB":return "Green screen? Use RGB";
            case "Sumber tidak menjawab":return "Source timed out";
            case "Tiada sari kata terbina":return "No embedded subtitles";
            case "Tiada sumber lain":return "No other sources";
            case "Trek audio":return "Audio tracks";
            case "Tukar sumber":return "Switch source";
            case "Tutup player":return "Close player";
            case "Uji VP8":return "Test VP8";
            case "Auto • hingga 4K UHD":return "Auto • up to 4K UHD";
            case "Dijeda":return "Paused";
            case "Jeda":return "Pause";
            case "Main":return "Play";
            case "Mencuba semula…":return "Retrying…";
            case "Menyambung semula…":return "Reconnecting…";
            case "Menyambung…":return "Connecting…";
            case "Radio & muzik":return "Radio and music";
            case "Tiada siaran • Cuba lagi":return "Unavailable • Retry";
            case "Melayu":return "Malay";
            case "Inggeris":return "English";
            case "Belanda":return "Netherlands";
            case "Tanpa dialog":return "No dialogue";
            case "Cina":return "Chinese";
            case "Pelbagai":return "Various";
        }
        return s;
    }
    static final String[] feeds={
        "https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/MY",
        "https://iptv-org.github.io/iptv/categories/movies.m3u",
        "https://iptv-org.github.io/iptv/categories/animation.m3u","https://iptv-org.github.io/iptv/countries/my.m3u"};
    static final ExecutorService io=Executors.newFixedThreadPool(3);
    static final ExecutorService images=Executors.newFixedThreadPool(2);
    static final LruCache<String,Bitmap> pics=new LruCache<String,Bitmap>(3000000){
        protected int sizeOf(String s,Bitmap b){return b.getByteCount();}
    };
    static class Item {
        int k;
        String t,g,c,l,y,u,w,a,img,d,i,alt,tag="";
        Item(JSONObject o) {
            k=o.optInt("k");t=o.optString("t");g=o.optString("g");c=o.optString("c");l=o.optString("l");
            y=o.optString("y");u=o.optString("u");w=o.optString("w");a=o.optString("a");img=o.optString("img");d=o.optString("d");i=o.optString("i");alt=o.optString("alt");tag=o.optString("tag");
        }
        JSONObject json() {
            JSONObject j=new JSONObject();
            try {j.put("k",k).put("t",t).put("g",g).put("c",c).put("l",l).put("y",y).put("u",u).put("w",w).put("a",a).put("img",img).put("d",d).put("i",i).put("tag",tag).put("alt",alt);}catch(Exception ignored){}
            return j;
        }
        String id(){return k+"_"+(t+"|"+(k==3?a:k==2?y:k==1?c:"")).toLowerCase(Locale.ROOT);}
        String meta(){return join(tr(k==3?a:k==1?c:g),tr(k<2?(k==1?g:l):y));}
        boolean video(){return k==1||k==2;}
        String key(){return (t+" "+g+" "+a+" "+l+" "+c+" "+y+" "+tag).toLowerCase(Locale.ROOT);}
        String decade(){return y.length()>=4?y.substring(0,3)+"0-an":"";}
    }
    static String join(String... vals){StringBuilder b=new StringBuilder();for(String v:vals)if(v!=null&&!v.isEmpty()){if(b.length()>0)b.append("  ·  ");b.append(v);}return b.toString();}
    static byte[] read(InputStream src,int max)throws IOException{
        try(InputStream in=src;ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] data=new byte[16384];int n;
            while((n=in.read(data))!=-1){if(buf.size()+n>max)throw new IOException("Saiz");buf.write(data,0,n);}
            return buf.toByteArray();
        }
    }
    static byte[] get(String url,int max)throws Exception {return request(url,null,max);}
    static byte[] post(String url,String form,int max)throws Exception {return request(url,form,max);}
    /** Receives each connection before it is used, so another thread can disconnect it. */
    interface Opened { void on(HttpURLConnection h)throws IOException; }
    private static byte[] request(String url,String form,int max)throws Exception {return request(url,form,max,h->{});}
    static byte[] request(String url,String form,int max,Opened opened)throws Exception {
        HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();opened.on(h);
        try{
            h.setRequestProperty("User-Agent","MyStationX/0.6 Android");
            h.setConnectTimeout(7500);h.setReadTimeout(12000);
            if(form!=null){
                h.setDoOutput(true);h.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
                try(OutputStream out=h.getOutputStream()){out.write(form.getBytes("UTF-8"));}
            }
            if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());
            return read(h.getInputStream(),max);
        }finally{h.disconnect();}
    }
    static void art(ImageView iv,String url){
        iv.setTag(url);iv.setImageDrawable(null);
        boolean local=url.matches("local:[a-zA-Z0-9]+");
        if(!local&&!domain(url,"i.imgur.com","wikimedia.org","jiotvimages.cdn.jio.com","manyfm.com","open-audio-validator.com","monophonic.digital","figment.io","radio-online.my","rtm.gov.my","syok.my","ikimhub.my","radioplayer.org","iptv-org.github.io","i.postimg.cc","static.wikia.nocookie.net","images.metahub.space","mzstatic.com"))return;
        Bitmap b=pics.get(url);if(b!=null){iv.setImageBitmap(b);return;}
        images.execute(()->{try{
            if(!url.equals(iv.getTag()))return;
            byte[] data=local?read(iv.getContext().getAssets().open(url.substring(6)),500000):get(url,1500000);BitmapFactory.Options op=new BitmapFactory.Options();op.inSampleSize=1;op.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(data,0,data.length,op);
            if(op.outWidth<1||op.outHeight<1)return;
            while(Math.max(op.outWidth,op.outHeight)/op.inSampleSize>256)op.inSampleSize*=2;
            op.inJustDecodeBounds=false;
            Bitmap bitmap=BitmapFactory.decodeByteArray(data,0,data.length,op);if(bitmap==null)return;
            pics.put(url,bitmap);iv.post(()->{if(url.equals(iv.getTag()))iv.setImageBitmap(bitmap);});
        }catch(Exception ignored){}});
    }
    static List<Item> unpack(JSONArray arr) throws Exception{
        ArrayList<Item> out=new ArrayList<>();for(int i=0;i<arr.length();i++)out.add(new Item(arr.getJSONObject(i)));return out;
    }
    static List<Item> seed(Context c) throws Exception {
        return unpack(new JSONArray(new String(read(c.getAssets().open("seed.json"),1200000),"UTF-8")));
    }
    static String country(String code){
        String c=code.toUpperCase(Locale.ROOT);
        if(c.equals("MY"))return "Malaysia";
        return new Locale("",c).getDisplayCountry(new Locale("ms","MY"));
    }
    static final Pattern ID=Pattern.compile("tvg-id=\"([^\"@]+)\\.([a-z]{2})(?:@([^\"]+))?\"");
    static final Pattern CAT=Pattern.compile("group-title=\"([^\"]+)\"");
    static boolean domain(String url,String... valid) {
        try{URI u=new URI(url);String host=u.getHost();
            if(!"https".equals(u.getScheme())||host==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return false;
            for(String v:valid)if(host.equals(v)||host.endsWith("."+v))return true;
        }catch(Exception ignored){}return false;
    }
    static final Pattern ID_FULL=Pattern.compile("tvg-id=\"([^\"]+)\"");
    static List<Item> tv(String s)throws Exception{
        List<Item> out=new ArrayList<>();String id="";
        for(String line:s.split("\n")){
            line=line.trim();
            if(line.startsWith("#KODIPROP")||line.startsWith("#EXT-X-KEY")){id="";continue;}
            if(line.startsWith("#EXTINF:")){Matcher m=ID_FULL.matcher(line);id=m.find()?m.group(1):"";}
            else if(!line.startsWith("#")&&!line.isEmpty()){
                if(!id.isEmpty()&&line.startsWith("https://")&&(line.contains(".m3u8")||line.contains(".mpd"))&&line.length()<2048&&!line.contains("|")){
                    Item x=new Item(new JSONObject());x.k=1;x.i=id;x.u=line;out.add(x);
                }id="";
            }
        }return out;
    }
    static List<Item> radio(String s)throws Exception{
        ArrayList<Item> out=new ArrayList<>();JSONArray a=new JSONArray(s);
        for(int i=0;i<a.length();i++){
            JSONObject o=a.getJSONObject(i);String name=o.optString("name").trim(),u=o.optString("url");
            if(o.optInt("lastcheckok")!=1||!o.optString("countrycode").equals("MY")||name.length()>48||!domain(u,"revma.com","streamtheworld.com","zeno.fm","radioking.com","radioca.st","fastcast4u.com","my-control-panel.com")||u.contains("rj-tok")||name.contains("Sandakan")||name.equalsIgnoreCase("Wadah FM")||name.equalsIgnoreCase("GOXUAN"))continue;
            out.add(new Item(new JSONObject().put("k",0).put("t",name).put("img",o.optString("favicon")).put("g","Radio Browser").put("u",u).put("c","Malaysia").put("l",o.optString("language"))));
        }return out;
    }
    static synchronized List<Item> cache(File f)throws Exception{
        return unpack(new JSONArray(new String(new AtomicFile(f).readFully(),"UTF-8")));
    }
    static synchronized void save(File f,List<Item> items)throws Exception{
        JSONArray a=new JSONArray();for(Item i:items)a.put(i.json());AtomicFile af=new AtomicFile(f);
        FileOutputStream os=af.startWrite();
        try{os.write(a.toString().getBytes("UTF-8"));af.finishWrite(os);}catch(Exception e){af.failWrite(os);throw e;}
    }
    static List<Item> load(File f,int k,boolean force)throws Exception{
        if(!force&&f.exists()&&System.currentTimeMillis()-f.lastModified()<24*3600000L)try{return cache(f);}catch(Exception ignored){}
        String s;
        try{s=new String(get(feeds[k],7000000),"UTF-8");}catch(Exception err){
            if(k!=0)throw err;
            s=new String(get(feeds[0].replace("de1.","de2."),1500000),"UTF-8");
        }
        List<Item> list=k==0?radio(s):tv(s+"\n"+new String(get(feeds[2],1200000),"UTF-8"));
        if(list.size()<3)throw new IOException("Data");save(f,list);return list;
    }
}
