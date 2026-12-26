package my.sonar.raya;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Color;
import android.net.Uri;
import android.provider.OpenableColumns;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.ui.PlayerView;
import org.json.JSONObject;
import static my.sonar.raya.Library.*;
import java.util.*;

public class Watch extends Activity implements Player.Listener {
    final Tone tone=new Tone();
    public void onAudioSessionIdChanged(int id){
        if(id>0&&!tone.apply(this,id))android.widget.Toast.makeText(this,ms?"Equalizer tidak disokong pada output ini":"Equalizer unavailable on this output",android.widget.Toast.LENGTH_SHORT).show();
    }

    boolean preferSoftware; TextView playControl;
    Item it; PlayerView screen; ExoPlayer p; LinearLayout bar;TextView title;
    Pixels.Layer layer;boolean rgb,refreshing;int generation;
    String source="",program="",metadata="";List<String> mirrors=new ArrayList<>();
    long position;
    void label(){
        if(title==null)return;
        String now=metadata.isEmpty()?(program.isEmpty()?"":"EPG • "+program):metadata;
        Format f=p==null?null:p.getVideoFormat();
        title.setText("  "+it.t+(now.isEmpty()?(f==null?"":" • "+f.height+"p"):"  •  "+now));
    }
    final Handler updates=new Handler(Looper.getMainLooper());
    void schedule(){
        Guide.worker.execute(()->{String name=Guide.lookup(this,it);runOnUiThread(()->{
            if(isDestroyed()||isFinishing()||p==null)return;program=name;label();updates.postDelayed(this::schedule,150000);
        });});
    }
    public void onMediaMetadataChanged(MediaMetadata m){if(it.k==1){metadata=m.title==null?"":m.title.toString();label();}}
    String sub="",mime=MimeTypes.APPLICATION_SUBRIP;
    Handler h=new Handler(Looper.getMainLooper());boolean wanted=true,failed=false;
    int dp(int v){return (int)(getResources().getDisplayMetrics().density*v);}
    void full(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    TextView button(String label,Runnable action){
        TextView b=new TextView(this);b.setText(label);b.setTextColor(Color.WHITE);
        b.setTextSize(14);b.setGravity(17);b.setPadding(dp(11),0,dp(11),0);b.setFocusable(true);
        b.setBackgroundColor(0xff272733);b.setOnClickListener(v->action.run());
        b.setOnFocusChangeListener((v,f)->v.setBackgroundColor(f?0xffcb4929:0xff272733));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(43));lp.leftMargin=dp(4);bar.addView(b,lp);
        return b;
    }
    protected void onCreate(Bundle state){
        super.onCreate(state);initLang(this);full();
        try{it=new Item(new JSONObject(getIntent().getStringExtra("data")));}catch(Exception e){finish();return;}
        if(Audio.live!=null)Audio.live.end();else stopService(new Intent(this,Audio.class));
        FrameLayout root=new FrameLayout(this);
        int surface=getSharedPreferences("sona",0).getInt("surface",0);
        source=it.u;loadBackups();rgb=Pixels.available&&surface==3;preferSoftware=surface==4;
        if(!rgb)getWindow().addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        boolean texture=surface==2&&!rgb;
        screen=texture?(PlayerView)getLayoutInflater().inflate(R.layout.texture,root,false):new PlayerView(this);screen.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        layer=new Pixels.Layer(this);
        FrameLayout content=screen.findViewById(androidx.media3.ui.R.id.exo_content_frame);
        content.addView(layer,1,new FrameLayout.LayoutParams(-1,-1));
        root.addView(screen,-1,-1);screen.setKeepScreenOn(true);screen.setFocusable(true);
        bar=new LinearLayout(this);bar.setGravity(16);bar.setBackgroundColor(0xba090915);bar.setPadding(dp(6),dp(8),dp(6),dp(8));
        button("‹",this::finish).setContentDescription(tr("Kembali"));
        title=new TextView(this);title.setText("  "+it.t);title.setTextSize(14);title.setTextColor(Color.WHITE);title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(it.k==1){
            playControl=button("Ⅱ",()->{if(p!=null){if(p.getPlayWhenReady())p.pause();else p.play();}});
            playControl.setContentDescription(tr("Main atau jeda"));
            button("■",()->{if(p!=null)p.stop();finish();}).setContentDescription(ms?"Henti":"Stop");
        }
        button("HD",this::quality).setContentDescription(tr("Had resolusi"));
        button("CC",this::captions).setContentDescription(tr("Sari kata"));
        button("⋯",this::options).setContentDescription(tr("Audio dan sumber"));
        root.addView(bar,new FrameLayout.LayoutParams(-1,-2,48));setContentView(root);
        screen.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)visibility->{bar.setVisibility(visibility);if(visibility!=0)full();});
        if(screen.getSubtitleView()!=null)screen.getSubtitleView().setBottomPaddingFraction(.14f);screen.setControllerShowTimeoutMs(5000);screen.requestFocus();
        if(it.k==2&&it.u.startsWith("https:"))position=getSharedPreferences("sona",0).getLong("time:"+it.id(),0);
    }
    final Set<String> attempted=new HashSet<>();
    void loadBackups(){
        attempted.clear();mirrors.clear();refreshing=false;
        mirrors.addAll(Routes.links(it,Collections.emptyList(),getSharedPreferences("sona",0).getString("best:"+it.id(),"")));
        source=mirrors.remove(0);
        if(it.k==1)io.execute(()->{
            List<String> list=Daily.routes(this,it,false);
            runOnUiThread(()->{if(!isDestroyed())for(String u:list)if(!attempted.contains(u)&&!mirrors.contains(u)&&!source.equals(u))mirrors.add(u);});
        });
    }
    void play(){
        attempted.add(source);generation++;failed=false;layer.clearFrame();title.setText("  "+it.t);
        MediaItem.Builder mb=new MediaItem.Builder().setUri(source);
        if(!sub.isEmpty())mb.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub)).setMimeType(mime).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).setLanguage("ms").build()));
        p.setMediaItem(mb.build());if(position>0&&it.k==2)p.seekTo(position);
        p.prepare();p.setPlayWhenReady(wanted);
        monitorBuffer();
    }
    public void onPlayWhenReadyChanged(boolean play,int reason){
        if(playControl!=null)playControl.setText(play?"Ⅱ":"▶");
    }
    public boolean onKeyDown(int code,KeyEvent event){
        if(code==KeyEvent.KEYCODE_MEDIA_STOP){if(p!=null)p.stop();finish();return true;}
        if(p!=null&&code==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){if(event.getRepeatCount()==0){if(p.getPlayWhenReady())p.pause();else p.play();}return true;}
        return super.onKeyDown(code,event);
    }
    public void onPlaybackStateChanged(int state){monitorBuffer();}
    void monitorBuffer(){
        h.removeCallbacksAndMessages(null);
        if(p==null||p.getPlaybackState()!=Player.STATE_BUFFERING||!it.u.startsWith("https://"))return;
        h.postDelayed(()->{
            if(p!=null&&p.getPlaybackState()==Player.STATE_BUFFERING){
                recover(tr("Sumber tidak menjawab"));
            }
        },it.k==2?55000:18000);
    }
    protected void onStart(){super.onStart();if(it==null)return;Updates.video=true;Updates.activityChanged(this);build();if(it.k==1)schedule();
    }
    void build(){
        Pixels.Factory factory=new Pixels.Factory(this,rgb?layer:null);
        if(preferSoftware&&!rgb){
            factory.setMediaCodecSelector((mime,secure,tunnel)->{
                List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> options=new ArrayList<>(androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(mime,secure,tunnel));
                if(!secure&&!tunnel&&mime.equals(MimeTypes.VIDEO_H264))Collections.sort(options,(a,b)->Boolean.compare(b.softwareOnly,a.softwareOnly));
                return options;
            });
        }
        p=new ExoPlayer.Builder(this,factory).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(15000,35000,1000,2400).build()).build();p.setAudioAttributes(AudioAttributes.DEFAULT,true);
        p.setHandleAudioBecomingNoisy(true);p.addListener(this);onAudioSessionIdChanged(p.getAudioSessionId());screen.setPlayer(p);
        limit(getSharedPreferences("sona",0).getInt("res",2160));
        int subs=getSharedPreferences("sona",0).getInt("subs",0);
        p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,subs==3).setPreferredTextLanguages((subs==2||subs==0&&ms)?new String[]{"ms","msa","may","en"}:new String[]{"en","ms","msa","may"}).build());
        play();
    }
    void limit(int res){
        if(rgb)res=Math.min(res,1080);else if(preferSoftware)res=Math.min(res,720);
        p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().clearViewportSizeConstraints().setMaxVideoSize(((res*16+17)/18)*2,res).build());
    }
    void quality(){
        final int[] modes={2160,1080,720,480};
        new AlertDialog.Builder(this).setTitle(tr("Had pilihan video")).setItems(new String[]{tr("Auto • hingga 4K UHD"),"1080p","720p","480p"},(d,i)->{
            limit(modes[i]);getSharedPreferences("sona",0).edit().putInt("res",modes[i]).apply();
            Toast.makeText(this,tr("Ikut trek yang tersedia"),Toast.LENGTH_SHORT).show();
        }).show();
    }
    void captions(){tracks(C.TRACK_TYPE_TEXT);}
    void tracks(int type){
        boolean text=type==C.TRACK_TYPE_TEXT;
        List<String> names=new ArrayList<>();List<TrackSelectionOverride> ov=new ArrayList<>();
        names.add(text?tr("Matikan sari kata"):"Auto");ov.add(null);
        for(Tracks.Group g:p.getCurrentTracks().getGroups())if(g.getType()==type)for(int i=0;i<g.length;i++){
            if(!g.isTrackSupported(i))continue;
            Format f=g.getTrackFormat(i);String lang=f.language==null?"":f.language;
            String name=lang.matches("ms|msa|may|ms-MY")?"Bahasa Melayu":lang.startsWith("en")?"English":lang;
            names.add(join(f.label,name,f.sampleMimeType,f.channelCount>0?f.channelCount+" ch":""));ov.add(new TrackSelectionOverride(g.getMediaTrackGroup(),i));
        }
        if(text)names.add(tr("Buka fail SRT / VTT"));
        new AlertDialog.Builder(this).setTitle(text?(ov.size()==1?tr("Tiada sari kata terbina"):tr("Sari kata")):tr("Trek audio"))
          .setItems(names.toArray(new String[0]),(d,n)->{
              if(n==ov.size()){try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),7);}catch(Exception e){Toast.makeText(this,tr("File picker tidak tersedia"),1).show();}return;}
              TrackSelectionParameters.Builder t=p.getTrackSelectionParameters().buildUpon().clearOverridesOfType(type).setTrackTypeDisabled(type,text&&n==0);
              if(n>0)t.setOverrideForType(ov.get(n));p.setTrackSelectionParameters(t.build());
          }).show();
    }
    protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();String name=uri.toString();
        try(android.database.Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}
        sub=uri.toString();mime=name.toLowerCase(Locale.ROOT).endsWith(".vtt")?MimeTypes.TEXT_VTT:MimeTypes.APPLICATION_SUBRIP;
        if(p!=null){position=p.getCurrentPosition();wanted=p.getPlayWhenReady();play();}
    }
    void options(){
        new AlertDialog.Builder(this).setTitle(it.t).setItems(new String[]{tr("Pilih audio"),tr("Mula semula"),tr("Butiran stream"),tr("Tutup player"),rgb?tr("RGB aktif"):preferSoftware?tr("Skrin hijau? Guna RGB"):(ms?"Skrin hijau? Cuba decoder perisian":"Green screen? Try software decoding"),(!mirrors.isEmpty())?tr("Tukar sumber"):tr("Muat semula")},(d,n)->{
            if(p==null)return;
            if(n==0)tracks(C.TRACK_TYPE_AUDIO);
            if(n==1){position=0;wanted=true;play();}
            if(n==2){Format a=p.getAudioFormat(),v=p.getVideoFormat();new AlertDialog.Builder(this).setTitle("Playback").setMessage(join(it.t,layer.frame==null?"MediaCodec":"RGB • 1280 px max",v==null?"":v.width+" × "+v.height,v==null?"":v.codecs,a==null?"":a.sampleMimeType,a==null?"":a.channelCount+" ch",it.d)).setPositiveButton("OK",null).show();}
            if(n==3)finish();
            if(n==4&&!rgb)switchRgb();
            if(n==5){if(!mirrors.isEmpty())recover(tr("Tiada sumber lain"));else{keep();play();}}
        }).show();
    }
    void keep(){if(p!=null&&it.k==2&&p.getCurrentPosition()>0)position=p.getCurrentPosition();}
    void switchRgb(){
        if(p==null||rgb)return;
        keep();wanted=p.getPlayWhenReady();
        if(!preferSoftware)preferSoftware=true;
        else if(Pixels.available)rgb=true;else{recover(tr("Tiada sumber lain"));return;}
        layer.clearFrame();
        screen.setPlayer(null);p.removeListener(this);tone.close();p.release();p=null;build();
    }
    public void onRenderedFirstFrame(){
        Daily.success(this,it,source);
        if(it.k==1)getSharedPreferences("sona",0).edit().putString("lastTV",it.id()).putString("tvCard",it.json().toString()).apply();
        android.util.Log.i("SONA","First frame "+(layer.frame!=null?"RGB":"platform"));if((getApplicationInfo().flags&2)!=0)for(int delay:new int[]{1200,3600,8500})screen.postDelayed(()->{if(p!=null)android.util.Log.i("DIRECTQA","position="+p.getCurrentPosition()+" playing="+p.isPlaying()+" "+p.getVideoFormat());},delay);}
    public void onPlayerError(PlaybackException e){
        final int ticket=generation;
        updates.post(()->{if(p==null||ticket!=generation)return;
            if(!rgb&&Pixels.available&&e.errorCode>=4001&&e.errorCode<=4006){switchRgb();return;}
            String reason=e.getErrorCodeName();
            for(Throwable cause=e;cause!=null;cause=cause.getCause()){
                if(cause instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException){
                    int status=((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)cause).responseCode;
                    reason="HTTP "+status+" • "+(status==403?(ms?"Akses ditolak":"Access denied"):status==503?(ms?"Sumber tidak tersedia":"Source unavailable"):status==400?(ms?"Permintaan ditolak":"Request rejected"):reason);break;
                }
            }
            recover(reason);
        });
    }
    void recover(String msg){
        if(p==null||failed||isFinishing())return;
        keep();p.stop();int ticket=++generation;
        if(!mirrors.isEmpty()){source=mirrors.remove(0);android.util.Log.i("SONA","Alternative source");play();return;}
        if(!refreshing&&it.k==1&&it.u.startsWith("https://")&&Daily.on(this)){
            refreshing=true;title.setText(ms?"Menyemak sumber…":"Checking sources…");screen.showController();
            io.execute(()->{
                List<String> list=Daily.routes(this,it,true);
                runOnUiThread(()->{
                    if(p==null||ticket!=generation||isFinishing())return;
                    for(String u:list)if(!attempted.contains(u)&&!mirrors.contains(u))mirrors.add(u);
                    if(mirrors.isEmpty())problem(msg);
                    else{source=mirrors.remove(0);play();}
                });
            });return;
        }
        problem(msg);
    }
    void problem(String msg){
        if(failed||isFinishing()||p==null)return;failed=true;
        AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(it.t).setMessage(msg).setPositiveButton(tr("Cuba lagi"),(x,n)->{refreshing=false;source=it.u;loadBackups();wanted=true;play();}).setNegativeButton(tr("Kembali"),(x,n)->finish()).setOnCancelListener(x->finish());
        if(it.u.endsWith("stereo.mp4"))d.setNeutralButton(tr("Uji VP8"),(x,n)->{source=it.u="asset:///stereo.webm";it.d="VP8 • Opus • 48 kHz";position=0;wanted=true;play();});
        d.show();
    }
    public void onVideoSizeChanged(VideoSize v){label();}
    protected void onPause(){
        if(getIntent().getBooleanExtra("parked",false)){
            wanted=false;generation++;updates.removeCallbacksAndMessages(null);h.removeCallbacksAndMessages(null);
            if(p!=null){p.pause();p.clearVideoSurface();}finish();
        }
        super.onPause();
    }
    protected void onStop(){
        Updates.video=false;Updates.activityChanged(this);
        generation++;updates.removeCallbacksAndMessages(null);h.removeCallbacksAndMessages(null);
        if(p!=null){wanted=p.getPlayWhenReady();keep();if(p.getPlaybackState()==Player.STATE_ENDED)position=0;
            if(it.k==2&&it.u.startsWith("https:"))getSharedPreferences("sona",0).edit().putLong("time:"+it.id(),position).apply();
            screen.setPlayer(null);p.removeListener(this);tone.close();p.release();p=null;}
        super.onStop();
    }
    public boolean dispatchKeyEvent(KeyEvent e){
        if(p==null)return super.dispatchKeyEvent(e);
        if(e.getAction()==0&&e.getKeyCode()==KeyEvent.KEYCODE_MENU){options();return true;}
        if(e.getAction()==0&&e.getKeyCode()==KeyEvent.KEYCODE_DPAD_UP&&bar.getVisibility()==View.VISIBLE&&!bar.hasFocus()){bar.getChildAt(2).requestFocus();return true;}
        if(e.getAction()==0&&e.getKeyCode()==KeyEvent.KEYCODE_DPAD_DOWN&&bar.hasFocus()){screen.requestFocus();return true;}
        if(!bar.hasFocus()&&screen.dispatchKeyEvent(e))return true;
        return super.dispatchKeyEvent(e);
    }
}
