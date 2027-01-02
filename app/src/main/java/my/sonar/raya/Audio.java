package my.sonar.raya;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.MediaMetadata;
import android.media.session.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import static my.sonar.raya.Library.*;
import org.json.*;
import java.util.*;
import android.service.media.MediaBrowserService;
import android.media.browse.MediaBrowser;
import android.media.MediaDescription;

public final class Audio extends MediaBrowserService implements Player.Listener {
    final Tone tone=new Tone();
    public void onAudioSessionIdChanged(int id){
        if(id>0&&!tone.apply(this,id))android.widget.Toast.makeText(this,ms?"Equalizer tidak disokong pada output ini":"Equalizer unavailable on this output",android.widget.Toast.LENGTH_SHORT).show();
    }

    static Audio live;
    static Runnable observer;
    final Spectrum meter=new Spectrum();
    final LyricMode lyricMode=new LyricMode();
    final LyricCar lyricCar=new LyricCar(this);
    PlayerTools tools;
    final SongInfo song=new SongInfo(this);
    final SongLog history=new SongLog();
    ExoPlayer p;
    Item item;
    MediaSession session;
    Handler h=new Handler(Looper.getMainLooper());
    boolean desired,recovering;
    long since;
    int dry,reconnects,buffering;
    String diagnostics(){
        if(item==null)return "";
        long seconds=(SystemClock.elapsedRealtime()-since)/1000;
        return "\n\n"+item.t+"  •  "+(seconds/60)+" min"+
            "\nBuffering  "+buffering+"   •   Underruns  "+dry+
            "\n"+(ms?"Sambungan semula":"Reconnects")+"  "+reconnects+
            "   •   Buffer  "+(p.getTotalBufferedDuration()/1000)+" s";
    }
    final RadioHealth health=new RadioHealth();
    RadioHealth.Mode healthMode(){
        return RadioHealth.mode(desired,p.getPlayWhenReady(),
            p.getPlaybackSuppressionReason()!=Player.PLAYBACK_SUPPRESSION_REASON_NONE,p.isPlaying());
    }
    final Runnable monitor=new Runnable(){
        public void run(){
            if(!desired||recovering||item==null||live!=Audio.this)return;
            if(health.tick(SystemClock.elapsedRealtime(),p.getCurrentPosition(),healthMode())){
                fail();return;
            }
            h.postDelayed(this,5000);
        }
    };
    void monitorStart(){h.removeCallbacks(monitor);if(desired&&!recovering)h.post(monitor);}
    boolean requested(){return desired&&item!=null;}
    void end(){
        lyricCar.stopped();lyricCar.drop();
        tools.stop();song.clear();artwork=null;track="";
        version++;desired=recovering=false;health.interrupt();item=null;queue.clear();track=program=error="";
        h.removeCallbacksAndMessages(null);guideTimer.removeCallbacksAndMessages(null);
        tone.close();p.stop();p.clearMediaItems();session.setMetadata(null);
        idle();
        stopForeground(true);stopSelf();if(observer!=null)observer.run();PrayerWidget.radio(this,this);
    }
    String error="";
    static final String CHANNEL="radio";
    static final String token=UUID.randomUUID().toString();
    List<Item> base=new ArrayList<>(),queue=new ArrayList<>();
    int idx;String track="",program="";
    static final long ACTIONS=PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_PLAY_FROM_MEDIA_ID|PlaybackState.ACTION_PLAY_FROM_SEARCH;
    void idle(){
        session.setPlaybackState(new PlaybackState.Builder().setActions(ACTIONS).setState(PlaybackState.STATE_STOPPED,0,0).build());
    }
    public BrowserRoot onGetRoot(String pkg,int uid,Bundle extras){
        if(LyricCar.AUTO.equals(pkg))lyricCar.nudge();
        if(uid==getApplicationInfo().uid||uid==1000||"com.google.android.projection.gearhead".equals(pkg)||"com.google.android.googlequicksearchbox".equals(pkg)||"com.google.android.carassistant".equals(pkg)||"com.google.android.apps.automotive.templates.host".equals(pkg))return new BrowserRoot("home",grid());
        return null;
    }
    List<Item> stations(String id){
        if(id.equals("radio"))return CarRadio.groups(base);
        if(id.equals("quick")){
            List<Item> fav=stations("fav"),recent=stations("recent");
            String last=tools.prefs.getString("lastRadio","");
            List<Item> quick=CarRadio.quick(base,fav,recent,last);
            if(tools.prefs.getBoolean("recommend",true)){
                for(Item x:Smart.picks(base,fav,recent,last)){
                    boolean found=false;for(Item q:quick)if(x.id().equals(q.id()))found=true;
                    if(!found)quick.add(x);
                    if(quick.size()==12)break;
                }
            }
            return quick;
        }
        List<Item> out=new ArrayList<>();
        if(id.equals("recent")||id.equals("fav"))try{
            for(Item x:unpack(new JSONArray(getSharedPreferences("sona",0).getString(id,"[]"))))
                if(x.k==0&&x.u.startsWith("https://"))out.add(x);
        }catch(Exception ignored){}
        return out;
    }
    Bundle grid(){
        Bundle b=new Bundle();
        b.putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED",true);
        b.putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT",2);
        b.putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT",2);
        return b;
    }
    android.net.Uri logo(Item x){return CarArtwork.uri(this,CarRadio.iconName(base,x));}
    MediaDescription.Builder carIcon(String key,int size){
        MediaDescription.Builder b=new MediaDescription.Builder().setIconUri(CarArtwork.uri(this,key));
        if(size>0)b.setIconBitmap(CarArtwork.shared(CarArtwork.bitmap(this,key,size)));
        return b;
    }
    public void onLoadChildren(String id,Result<List<MediaBrowser.MediaItem>> result){
        lyricCar.nudge();
        if(id.equals("home")){
            List<MediaBrowser.MediaItem> list=new ArrayList<>();
            String[] labels={ms?"Pantas":"Quick picks","Radio",ms?"Kegemaran":"Favourites",ms?"Terkini":"Recent"};
            int n=0;
            for(String k:new String[]{"quick","radio","fav","recent"})
                list.add(new MediaBrowser.MediaItem(carIcon(k,64).setMediaId(k).setTitle(labels[n++]).setExtras(grid()).build(),MediaBrowser.MediaItem.FLAG_BROWSABLE));
            result.sendResult(list);return;
        }
        List<Item> rows=new ArrayList<>(stations(id)),seed=new ArrayList<>(base);
        if(rows.isEmpty()){result.sendResult(Collections.emptyList());return;}
        int size=CarRadio.thumbSize(rows.size(),Build.VERSION.SDK_INT>=31);
        result.detach();
        android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(()->{
            List<MediaBrowser.MediaItem> list=new ArrayList<>();
            for(Item x:rows){
                Bundle b=grid();
                if(id.equals("quick"))b.putString("android.media.browse.CONTENT_STYLE_GROUP_TITLE_HINT",list.size()<8?(ms?"Pantas":"Quick picks"):(ms?"Untuk anda":"For you"));
                if(id.equals("radio"))b.putString("android.media.browse.CONTENT_STYLE_GROUP_TITLE_HINT",tr(x.g));
                String key=CarRadio.iconName(seed,x);
                list.add(new MediaBrowser.MediaItem(carIcon(key,size).setMediaId(id+"/"+x.id()).setTitle(x.t).setSubtitle(x.meta()).setExtras(b).build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));
            }
            result.sendResult(list);
        });
    }
    void recordRadio(){
        SharedPreferences prefs=getSharedPreferences("sona",0);
        JSONArray recent=new JSONArray();recent.put(item.json());
        try{
            for(Item x:unpack(new JSONArray(prefs.getString("recent","[]"))))
                if(!x.id().equals(item.id())&&recent.length()<30)recent.put(x.json());
        }catch(Exception ignored){}
        prefs.edit().putString("lastRadio",item.id()).putString("radioCard",item.json().toString()).putString("recent",recent.toString()).apply();
        notifyChildrenChanged("quick");notifyChildrenChanged("recent");
    }
    void toggleCarFavourite(){
        if(item==null||item.k!=0)return;
        SharedPreferences prefs=getSharedPreferences("sona",0);
        try{
            List<Item> all=unpack(new JSONArray(prefs.getString("fav","[]")));
            boolean found=false;
            for(Iterator<Item> i=all.iterator();i.hasNext();)if(i.next().id().equals(item.id())){i.remove();found=true;}
            if(!found)all.add(0,item);
            JSONArray result=new JSONArray();
            for(Item x:all)if(result.length()<250)result.put(x.json());
            prefs.edit().putString("fav",result.toString()).apply();
            notifyChildrenChanged("fav");notifyChildrenChanged("quick");changed();
        }catch(Exception ignored){}
    }
    void drive(List<Item> items,Item choice){
        if(choice==null){
            if(!desired)session.setPlaybackState(new PlaybackState.Builder().setActions(ACTIONS).setState(PlaybackState.STATE_ERROR,0,0).setErrorMessage(ms?"Stesen tidak ditemui":"Station not found").build());
            return;
        }
        Intent start=new Intent(this,Audio.class).setAction("car").putExtra("auth",token);
        if(Build.VERSION.SDK_INT>=26)startForegroundService(start);else startService(start);
        tone.car=true;queue=new ArrayList<>(items);select(choice);lyricCar.pressed();
    }
    void voice(String q){
        List<Item> all=stations("radio");Set<String> ids=new HashSet<>();
        for(Item x:all)ids.add(x.id());
        for(String k:new String[]{"fav","recent"})for(Item x:stations(k))if(ids.add(x.id()))all.add(x);
        drive(all,CarRadio.match(all,q,getSharedPreferences("sona",0).getString("lastRadio","")));
    }
    final List<String> links=new ArrayList<>();
    String stream;int version,recoveryVersion;
    void discover(Item x,boolean force){
        int ticket=version;
        io.execute(()->{
            List<String> found=Daily.routes(this,x,force);
            h.post(()->{if(ticket!=version||live!=this||item!=x)return;
                for(String u:found)if(!links.contains(u))links.add(u);
            });
        });
    }
    void select(Item x){
        if(x==null||x.u.isEmpty())return;
        lyricCar.drop();history.last="";history.previous=null;
        tools.prayer.cancel();song.clear();song.lookup=0;tools.waiting=-1;
        tone.apply(this,p.getAudioSessionId());
        version++;links.clear();links.addAll(Routes.links(x,Collections.emptyList(),getSharedPreferences("sona",0).getString("best:"+x.id(),"")));
        stream=links.get(0);discover(x,false);
        since=SystemClock.elapsedRealtime();dry=reconnects=buffering=0;health.reset();desired=true;recovering=false;item=x;idx=queue.indexOf(x);track=program="";error="";
        artwork=null;startForeground(9,note());metadata();prepare();tools.prayer.plan();
        if(x.img.matches("local:[a-zA-Z0-9]+"))images.execute(()->{
            try(java.io.InputStream src=getAssets().open(x.img.substring(6))){
                android.graphics.Bitmap logo=android.graphics.BitmapFactory.decodeStream(src);
                if(logo!=null)h.post(()->{if(live==this&&item==x){artwork=logo;metadata();}});
            }catch(Exception ignored){}
        });
        guideTimer.removeCallbacksAndMessages(null);if(x.k==0)guide(x);
    }
    void guide(Item x){Guide.worker.execute(()->{String t=Guide.lookup(this,x);h.post(()->{
        if(live==this&&item==x){program=t;metadata();changed();guideTimer.postDelayed(()->{if(item==x&&live==this)guide(x);},150000);}
    });});}
    android.graphics.Bitmap artwork;
    void metadata(){
        if(item==null||session==null)return;
        ordinary=described();line();
    }
    private MediaMetadata ordinary; // the radio's own, with the cover that is already there
    /** Sends what is on. While the car has a line of the lyrics, the song stands above it: Android Auto shows a title and an artist and nothing else. */
    void line(){if(item!=null&&session!=null&&ordinary!=null)session.setMetadata(shown());}
    MediaMetadata shown(){
        if(lyricCar.line.isEmpty())return ordinary;
        MediaMetadata.Builder b=new MediaMetadata.Builder(ordinary).putString(MediaMetadata.METADATA_KEY_ARTIST,lyricCar.line);
        if(!lyricCar.name.isEmpty())b.putString(MediaMetadata.METADATA_KEY_TITLE,lyricCar.name).putString(MediaMetadata.METADATA_KEY_ALBUM,item.t);
        return b.build();
    }
    MediaMetadata described(){
        MediaMetadata.Builder b=new MediaMetadata.Builder();
        String art=CoverProvider.display(this,song.cover);
        String artUri=art==null?logo(item).toString():art;
        b.putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI,artUri);
        b.putString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,artUri);
        b.putString(MediaMetadata.METADATA_KEY_ART_URI,artUri);
        return b.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,song.cover==null?artwork:song.cover).putString(MediaMetadata.METADATA_KEY_MEDIA_ID,item.id()).putString(MediaMetadata.METADATA_KEY_TITLE,item.t).putString(MediaMetadata.METADATA_KEY_ARTIST,!track.isEmpty()?track:!program.isEmpty()?program:item.meta()).build();
    }
    public void onMediaMetadataChanged(androidx.media3.common.MediaMetadata m){
        if(item==null||item.k!=0)return;
        lyricCar.song(m);song.update(m);
        history.record(this);
        track=!song.label.isEmpty()?song.label:m.title==null?"":join(m.artist==null?"":m.artist.toString(),m.title.toString());
        metadata();changed();
    }
    void skip(int d){if(queue.size()>1)select(queue.get((idx+d+queue.size())%queue.size()));}
    final Handler guideTimer=new Handler(Looper.getMainLooper());
    
    public void onCreate(){
        super.onCreate();live=this;initLang(this);
        try{for(Item x:seed(this))if(x.k==0&&!x.u.isEmpty())base.add(x);}catch(Exception ignored){}
        if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Radio",NotificationManager.IMPORTANCE_LOW));
        p=new ExoPlayer.Builder(this,MeterSink.factory(this,meter)).setLoadControl(new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(18000,36000,1800,4800).build()).build();
        p.addAnalyticsListener(new androidx.media3.exoplayer.analytics.AnalyticsListener(){
            public void onAudioUnderrun(EventTime time,int size,long duration,long elapsed){
                if(item!=null&&!recovering&&healthMode()!=RadioHealth.Mode.INACTIVE){dry++;health.underrun(SystemClock.elapsedRealtime());}
            }
        });
        tools=new PlayerTools(this);tools.start();
        p.setWakeMode(getApplicationContext().getSystemService(WIFI_SERVICE)==null?C.WAKE_MODE_LOCAL:C.WAKE_MODE_NETWORK);
        p.setAudioAttributes(AudioAttributes.DEFAULT,true);p.addListener(this);lyricMode.start(this);onAudioSessionIdChanged(p.getAudioSessionId());
        session=new MediaSession(this,"MyStationX");
        session.setCallback(new MediaSession.Callback(){
            public void onPlay(){if(item!=null){resume();lyricCar.pressed();}else voice("");}
            public void onPlayFromSearch(String query,Bundle extras){voice(query);}
            public void onPause(){pause();}
            public void onStop(){end();}
            public void onPlayFromMediaId(String id,Bundle b){
                if(id==null||!id.contains("/"))return;
                String folder=id.substring(0,id.indexOf('/'));List<Item> items=stations(folder);
                for(Item x:items)if((folder+"/"+x.id()).equals(id)){drive(items,x);return;}
            }
            public void onCustomAction(String action,Bundle args){if("my.sonar.FAV".equals(action))toggleCarFavourite();
                if("my.sonar.LYRICS".equals(action)&&lyricCar.allowed())lyricCar.press();
                if("my.sonar.SLEEP".equals(action)&&item!=null)tools.sleep(tools.until>0?0:30);}
            public void onSkipToNext(){skip(1);lyricCar.pressed();}
            public void onSkipToPrevious(){skip(-1);lyricCar.pressed();}

        });
        setSessionToken(session.getSessionToken());idle();session.setActive(true);lyricCar.start();
    }
    void pause(){
        tools.prayer.cancel();
        if(item==null)return;
        tools.waiting=-1;
        version++;desired=recovering=false;error="";health.interrupt();h.removeCallbacksAndMessages(null);
        p.pause();p.stop();changed();
    }
    void resume(){if(item==null||desired)return;tools.prayer.cancel();tools.waiting=-1;version++;desired=true;health.reset();discover(item,false);prepare();tools.prayer.plan();}
    void toggle(){if(requested())pause();else resume();}
    private boolean sounded;                     // since it was last prepared
    void prepare(){
        if(!desired||item==null||live!=this)return;
        sounded=false;
        recovering=false;error="";health.interrupt();h.removeCallbacksAndMessages(null);
        MediaItem.Builder media=new MediaItem.Builder().setUri(stream);
        if(stream.contains(".m3u8")){
            media.setLiveConfiguration(new MediaItem.LiveConfiguration.Builder()
                .setTargetOffsetMs(20000).setMinPlaybackSpeed(1f).setMaxPlaybackSpeed(1f).build());
        }
        final int ticket=version;
        p.setMediaItem(media.build(),C.TIME_UNSET);
        if(!desired||recovering||version!=ticket||live!=this)return;
        p.prepare();
        if(!desired||recovering||version!=ticket||live!=this)return;
        p.play();changed();
        if(desired&&!recovering&&version==ticket&&live==this)monitorStart();
    }
    public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||!token.equals(intent.getStringExtra("auth"))||"car".equals(intent.getAction()))return START_NOT_STICKY;
        if("stop".equals(intent.getAction()))end();
        else if("toggle".equals(intent.getAction())&&item!=null)toggle();
        else try{
            Item first=new Item(new JSONObject(intent.getStringExtra("item")));
            queue=unpack(new JSONArray(intent.getStringExtra("queue")));
            Item selected=null;
            for(Item q:queue)if(first.id().equals(q.id()))selected=q;
            if(selected==null){queue.clear();queue.add(first);selected=first;}
            tone.car=false;select(selected);
        }catch(Exception e){stopSelf();}
        return START_NOT_STICKY;
    }
    PendingIntent action(String a){return PendingIntent.getService(this,0,new Intent(this,Audio.class).setAction(a).putExtra("auth",token),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    Notification note(){
        Notification.Builder n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        boolean play=requested();
        if(song.cover!=null)n.setLargeIcon(song.cover);
        return n.setContentTitle(item.t).setContentText(status()).setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1))
            .addAction(play?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,play?tr("Jeda"):tr("Main"),action("toggle"))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,tr("Tutup"),action("stop")).setOngoing(play).build();
    }
    String status(){
        if(tools!=null&&tools.prayer.until>0)return tools.prayer.status();
        if(!error.isEmpty())return error;
        if(!p.getPlayWhenReady())return tr("Dijeda");
        if(!p.isPlaying())return health.attempts()>0?tr("Menyambung semula…"):tr("Menyambung…");
        Format f=p.getAudioFormat();
        if(!track.isEmpty())return track;
        if(!program.isEmpty())return "EPG • "+program;
        return join("LIVE",f!=null&&f.sampleRate>0?(f.sampleRate/1000f)+" kHz":item.g,f!=null&&f.bitrate>0?(f.bitrate/1000)+" kbps":"");
    }
    void changed(){
        if(item==null||live!=this||session==null)return;
        if(!desired)lyricCar.stopped();
        lyricCar.sync();h.removeCallbacks(publish);h.postDelayed(publish,90);
    }
    final Runnable publish=()->publishNow();
    void publishNow(){
        if(item==null||live!=this)return;
        if(p.isPlaying()&&item.k==0&&!item.id().equals(getSharedPreferences("sona",0).getString("lastRadio","")))
            recordRadio();
        PlaybackState.Builder controls=new PlaybackState.Builder();
        boolean saved=false;
        for(Item f:stations("fav"))if(f.id().equals(item.id())){saved=true;break;}
        if(item.k==0)controls.addCustomAction("my.sonar.FAV",saved?(ms?"Buang kegemaran":"Unfavourite"):(ms?"Simpan kegemaran":"Favourite"),saved?R.drawable.car_fav:R.drawable.car_star);
        if(item.k==0)controls.addCustomAction("my.sonar.SLEEP",tools.until==0?(ms?"Tidur 30 min":"Sleep 30 min"):(ms?"Batal pemasa":"Cancel timer"),R.drawable.car_recent);
        if(lyricCar.offered())controls.addCustomAction("my.sonar.LYRICS",lyricCar.label(),LyricCar.on(this)?R.drawable.car_lyrics_on:R.drawable.car_lyrics);
        session.setPlaybackState(controls.setActions(ACTIONS|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_PLAY_PAUSE|(queue.size()>1?PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS:0))
           .setState(p.isPlaying()?PlaybackState.STATE_PLAYING:desired?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED,PlaybackState.PLAYBACK_POSITION_UNKNOWN,p.isPlaying()?1:0).build());
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(9,note());if(observer!=null)observer.run();PrayerWidget.radio(this,this);
    }
    void fail(){
        if(item==null||recovering||live!=this||healthMode()==RadioHealth.Mode.INACTIVE||links.isEmpty())return;
        recovering=true;h.removeCallbacksAndMessages(null);
        int delay=health.retry();
        final Item expected=item;
        final int ticket=version,attemptTicket=++recoveryVersion;
        p.stop();
        // A synchronous play-intent change during stop must win over auto-recovery.
        if(!RadioHealth.canRetry(desired,recovering,live==this&&item==expected&&version==ticket&&recoveryVersion==attemptTicket,p.getPlayWhenReady()))return;
        if(delay>=0){
            error=tr("Menyambung semula…");
            if(health.attempts()==1)discover(expected,true);
            h.postDelayed(new Runnable(){
                public void run(){
                    RadioHealth.RetryAction action=RadioHealth.retryAction(desired,recovering,
                        live==Audio.this&&item==expected&&version==ticket&&recoveryVersion==attemptTicket,
                        p.getPlayWhenReady(),p.getPlaybackSuppressionReason()!=Player.PLAYBACK_SUPPRESSION_REASON_NONE||tools.inCall());
                    if(action==RadioHealth.RetryAction.CANCEL)return;
                    // Audio focus/output suppression is not a bad stream. Wait without consuming retries.
                    if(action==RadioHealth.RetryAction.DEFER){h.postDelayed(this,5000);return;}
                    if(tools.defer()){
                        String offline=ms?"Menunggu rangkaian…":"Waiting for network…";
                        if(!offline.equals(error)){error=offline;changed();}
                        h.postDelayed(this,4000);return;
                    }
                    reconnects++;stream=Routes.next(links,stream,sounded,health.attempts());prepare();
                }
            },delay);
        }else{
            desired=recovering=false;p.pause();error=tr("Tiada siaran • Cuba lagi");
            h.postDelayed(()->{if(!desired&&version==ticket&&item==expected&&live==Audio.this)end();},90000);
        }
        changed();
    }
    public void onPlayerError(PlaybackException e){fail();}
    public void onPlaybackStateChanged(int state){
        if(item==null)return;
        if(state==Player.STATE_BUFFERING&&desired){buffering++;health.breakStability();}
        if(state==Player.STATE_ENDED)fail();else changed();
    }
    public void onIsPlayingChanged(boolean b){
        if(b){sounded=true;history.record(this);}
        Updates.activityChanged(this);
        if(tools!=null)tools.tickSoon();
        if(b&&desired&&!recovering&&item!=null)Daily.success(this,item,stream);
        else if(!b&&!recovering)health.breakStability();
        changed();
    }
    public void onPlaybackSuppressionReasonChanged(int reason){
        if(reason!=Player.PLAYBACK_SUPPRESSION_REASON_NONE)health.interrupt();
        else{
            // fail() ignores errors during a call or prompt, so an ended stream needs a restart here.
            // Posted because prepare() can also clear suppression before the player leaves IDLE.
            final int ticket=version;
            h.post(()->{
                int state=p.getPlaybackState();
                if(live==this&&version==ticket&&item!=null&&RadioHealth.restartAfterFocus(desired,recovering,p.getPlayWhenReady(),
                    p.getPlaybackSuppressionReason()!=Player.PLAYBACK_SUPPRESSION_REASON_NONE,
                    state==Player.STATE_IDLE||state==Player.STATE_ENDED))fail();
            });
        }
        changed();
    }
    public void onPlayWhenReadyChanged(boolean play,int reason){
        if(!play&&desired){
            // Includes a pause/noisy-output event while a reconnect is pending.
            version++;desired=recovering=false;error="";h.removeCallbacksAndMessages(null);health.interrupt();
        }
        changed();
    }
    public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=10)pics.trimToSize(800000);
    }
    public void onDestroy(){lyricCar.close();if(tools!=null)tools.close();song.clear();live=null;PrayerWidget.radio(this,null);Updates.activityChanged(this);guideTimer.removeCallbacksAndMessages(null);h.removeCallbacksAndMessages(null);p.removeListener(this);session.release();tone.close();p.release();stopForeground(true);if(observer!=null)observer.run();super.onDestroy();}
}
