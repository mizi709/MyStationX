package my.sonar.raya;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.util.TypedValue;
import java.util.*;
import java.io.File;
import org.json.*;
import static my.sonar.raya.Library.*;

public class Main extends Activity {
    int bg=0xff0b0b11,card=0xff1b1b25,accent=0xffff845b,muted=0xffaaaabf,white=-1;
    final int[] palette={0xffb42b5f,0xffcc472d,0xff7f41bc,0xff116e9f,0xffb07817,0xff1c847c,0xff4943b8,0xff187352,0xffad3450};
    final String[] labels={"Radio","Live TV","Prayer","Settings","Library"};
    final String[] headers=new String[5];
    final Prayer prayer=new Prayer(this);
    List<Item> seed=new ArrayList<>(),remote=new ArrayList<>(),shown=new ArrayList<>();
    Map<Integer,List<Item>> extra=new HashMap<>();
    int tab=0,cols,pad,limit=12,serial=0,waiting=0;
    boolean wide,tv,active;String query="",filter="",field="",message="";
    LinearLayout pinned;int paneHeight;boolean shortRadio;
    LinearLayout root,body,mini,nav,bar,grid;ScrollView scroll;TextView count;
    View hero,selected;SharedPreferences prefs;float density;
    TextView heroName,heroInfo,heroFlag,heroButton,heroStop,miniStatus,miniPause,miniStar;
    ImageView heroImage;
    Bitmap lastCover;
    Item heroSeed,heroItem,miniItem;
    Audio miniAudio;
    boolean hasNext;
    String version="0.8.5";
    Runnable obs=this::mini;
    String pauseText(Audio a){return a.requested()?tr("Jeda"):tr("Main");}
    String stopText(){return ms?"Henti":"Stop";}
    void about(){
        String diagnostics=Audio.live==null?"":Audio.live.diagnostics();
        String intro=ms?"Radio, TV langsung dan Waktu Solat.":"Radio, live TV and prayer times.";
        String tips=ms?"Ketika radio aktif, tekan MENU untuk kawalan pantas. Tekan BACK untuk ke banner.":"With radio active, press MENU for quick controls. Use BACK to return to the banner.";
        new AlertDialog.Builder(this).setTitle(ms?"Tentang MyStationX":"About MyStationX")
          .setMessage("MyStationX  v"+version+"  •  Beta\n"+(ms?"Pembangun":"Developer")+"   Mizi\n\n"+intro+"\n\n"+tips+diagnostics)
          .setPositiveButton("OK",null).setNeutralButton(ms?"Sumber":"Sources",(a,b)->credits()).show();
    }
    int dp(float n){return Math.round(n*density);}
    LinearLayout line(boolean vertical){
        LinearLayout a=new LinearLayout(this);a.setOrientation(vertical?1:0);a.setGravity(vertical?Gravity.START:Gravity.CENTER_VERTICAL);return a;
    }
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    LinearLayout.LayoutParams weight(int h){return new LinearLayout.LayoutParams(0,h,1);}
    void space(LinearLayout v,int n){v.addView(new Space(this),dp(n),dp(n));}
    void flex(LinearLayout v){v.addView(new Space(this),weight(1));}
    TextView txt(String s,float size,int col,boolean bold){
        TextView v=new TextView(this);v.setText(tr(s));v.setTextSize(TypedValue.COMPLEX_UNIT_DIP,size);v.setTextColor(col);
        v.setTypeface(Typeface.create("sans-serif",bold?1:0));v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);
        v.setGravity(16);v.setIncludeFontPadding(false);return v;
    }
    GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    void action(View v,Runnable run,int r){
        v.setFocusable(true);v.setOnClickListener(x->run.run());
        Drawable original=v.getBackground();
        if(v instanceof TextView){
            TextView text=(TextView)v;
            int base=text.getCurrentTextColor();
            GradientDrawable ring=shape(0xff10192a,r);ring.setStroke(dp(3),white);
            int l=v.getPaddingLeft(),t=v.getPaddingTop(),right=v.getPaddingRight(),bottom=v.getPaddingBottom();
            v.setOnFocusChangeListener((x,on)->{
                text.setBackground(on?ring:original);text.setPadding(l,t,right,bottom);text.setTextColor(on?white:base);
                if(on)text.requestRectangleOnScreen(new Rect(0,0,text.getWidth(),text.getHeight()));
            });
            return;
        }
        v.setOnFocusChangeListener((x,on)->{
            if(on){GradientDrawable d=shape(0x15ffffff,r);d.setStroke(dp(3),white);if(Build.VERSION.SDK_INT>=23)x.setForeground(d);else x.setBackground(d);}
            else if(Build.VERSION.SDK_INT>=23)x.setForeground(null);else x.setBackground(original);
        });
    }
    TextView chip(String s,boolean on,Runnable run){
        TextView v=txt(s,13,on?0xff18121a:white,true);v.setGravity(17);v.setPadding(dp(10),0,dp(10),0);v.setBackground(shape(on?accent:card,22));action(v,run,22);return v;
    }
    View icon(int id,String label,Runnable run){
        FrameLayout v=new FrameLayout(this);v.setContentDescription(label);v.addView(new Art(this,id,white),new FrameLayout.LayoutParams(dp(23),dp(23),17));action(v,run,20);return v;
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);WidgetSetup.init(this);initLang(this);labels[1]=ms?"TV Live":"Live TV";labels[2]=ms?"Solat":"Prayer";labels[3]=ms?"Tetapan":"Settings";labels[4]=tr("Koleksi");
        String[] raw={"Radio Malaysia","Siaran TV","Waktu Solat","Tetapan","Koleksi saya"};
        for(int n=0;n<5;n++)headers[n]=tr(raw[n]);prefs=getSharedPreferences("sona",0);colors();options=new Options(this);Daily.schedule(this);
        if(b!=null){options.which=b.getInt("setting");tab=Math.min(4,b.getInt("tab"));query=b.getString("query","");}
        if(b==null&&"my.sonar.OPEN_PRAYER".equals(getIntent().getAction()))tab=2;
        try{seed=seed(this);}catch(Exception e){toast(tr("Katalog tidak dapat dibuka"));}
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){} setup();sync(false);
    }
    protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        if("my.sonar.OPEN_PRAYER".equals(intent.getAction()))switchTab(2);
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("setting",options.which);b.putInt("tab",tab);b.putString("query",query);}
    final Runnable relayout=()->{if(!isDestroyed()&&!isFinishing()&&active)setup();};
    public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);if(ambient!=null)ambient.dismiss();
        if(tv){meterClock.removeCallbacks(relayout);meterClock.postDelayed(relayout,500);}else setup();
    }
    Options options;View chosen;
    void colors(){int[] c=Options.colors[prefs.getInt("theme",0)];bg=c[0];card=c[1];accent=c[2];getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);}
    void setup(){
        density=getResources().getDisplayMetrics().density;
        tv=Device.tv(this);
        int width=getResources().getConfiguration().screenWidthDp;wide=width>=755||tv;pad=tv?34:wide?26:16;
        if(tv)getWindow().getDecorView().setSystemUiVisibility(5894);
        root=line(true);root.setBackgroundColor(bg);root.setFitsSystemWindows(!tv);
        root.setPadding(0,tv?dp(9):0,0,tv?dp(12):0);
        bar=line(false);bar.setPadding(dp(pad),0,dp(pad-5),0);
        bar.addView(new Art(this,9,accent),dp(31),dp(31));space(bar,6);
        TextView word=txt("MyStationX",width<365?16:19,white,true);bar.addView(word,-2,dp(44));
        action(word,this::about,8);space(bar,5);
        bar.addView(txt("v"+version,11,accent,true));
        boolean topNav=width>=880;
        nav=line(false);nav.setPadding(dp(3),dp(3),dp(3),dp(3));
        if(topNav){flex(bar);bar.addView(nav,-2,dp(54));}flex(bar);
        bar.addView(icon(2,tr("Cari"),this::search),dp(45),dp(45));
        root.addView(bar,-1,dp(wide?61:58));
        pinned=line(true);
        pinned.setPadding(dp(pad),dp(4),dp(pad),dp(5));
        root.addView(pinned,-1,-2);
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);scroll.setFocusable(false);
        body=line(true);body.setPadding(dp(pad),dp(5),dp(pad),dp(18));scroll.addView(body,-1,-2);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        mini=line(false);if(tv)root.addView(mini,1,new LinearLayout.LayoutParams(-1,dp(54)));else root.addView(mini,-1,dp(60));
        if(!topNav)root.addView(nav,-1,dp(65));
        setContentView(root);navbar();render();mini();
    }
    void navbar(){
        nav.removeAllViews();
        for(int i=0;i<labels.length;i++){
            final int j=i;LinearLayout v=line(!wide);boolean on=i==tab;int col=on?accent:muted;v.setGravity(17);
            if(wide)v.setPadding(dp(6),0,dp(6),0);
            if(on)v.setBackground(shape(mix(bg,accent,.20f),14));
            v.addView(new Art(this,i+3,col),dp(wide?18:21),dp(wide?18:21));space(v,wide?7:3);
            TextView navLabel=txt(labels[i],wide?14:11,col,true);if(!wide&&getResources().getConfiguration().screenWidthDp<385)navLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP,10);navLabel.setGravity(17);v.addView(navLabel,-2,-2);v.setContentDescription(labels[i]);
            action(v,()->openTab(j),14);nav.addView(v,nav.getParent()==bar?lp(-2,dp(41)):weight(-1));
        }
    }
    void openTab(int n){
        if(tab==n&&query.isEmpty()&&filter.isEmpty()&&hero!=null&&n<2){scroll.scrollTo(0,0);if(heroSeed!=null)heroButton.requestFocus();else hero.requestFocus();return;}
        switchTab(n);
    }
    void switchTab(int n){
        if(n!=3)options.leaveWidget();
        tab=n;serial++;query=field=filter="";limit=12;remote.clear();navbar();render();
    }
    void sync(boolean force){
        if(waiting>0){if(force)toast(tr("Kemas kini sedang berjalan"));return;}
        waiting=2;message="";int[] ok={0};
        for(int i:new int[]{0,1}){
            final int k=i;File f=new File(getFilesDir(),"feed6_"+i);
            io.execute(()->{
                List<Item> data=new ArrayList<>();boolean success=false;
                try{data=Daily.fetch(this,k,force,false);success=true;}catch(Exception e){try{data=cache(f);}catch(Exception ignored){}}
                final List<Item> result=data;final boolean good=success;
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    if(good)ok[0]++;
                    if(!result.isEmpty())extra.put(k,result);
                    if(tab==k&&query.isEmpty()&&filter.isEmpty()&&scroll.getScrollY()==0&&(!tv||getCurrentFocus()==hero||getCurrentFocus()==heroButton||getCurrentFocus()==null))render();
                    if(--waiting==0){message=ok[0]+(ms?" / 2 sumber tersedia":" / 2 feeds available");if(force){toast(message);render();}}
                });
            });
        }
    }
    List<Item> saved(String key){
        try{List<Item> kept=new ArrayList<>();for(Item x:unpack(new JSONArray(prefs.getString(key,"[]"))))if(x.k==0||x.k==1&&TVSources.allowed(x))kept.add(x);return kept;}catch(Exception e){return new ArrayList<>();}
    }
    boolean fav(Item x){for(Item s:saved("fav"))if(s.id().equals(x.id()))return true;return false;}
    void remember(Item x,boolean favorite){
        String key=favorite?"fav":"recent";List<Item> a=saved(key);boolean found=false;
        for(Iterator<Item> it=a.iterator();it.hasNext();)if(it.next().id().equals(x.id())){it.remove();found=true;}
        if(!favorite||!found)a.add(0,x);JSONArray j=new JSONArray();
        for(int i=0;i<Math.min(a.size(),favorite?250:30);i++)j.put(a.get(i).json());
        prefs.edit().putString(key,j.toString()).apply();
        if(Audio.live!=null){Audio.live.notifyChildrenChanged(key);Audio.live.notifyChildrenChanged("quick");if(favorite)Audio.live.changed();}
        if(favorite){toast(found?tr("Dikeluarkan daripada koleksi"):tr("Disimpan dalam koleksi"));if(tab==4)render();else if(Audio.live!=null)mini();}
    }
    List<Item> collect(){
        if(tab==0&&field.equals("ForYou")&&!prefs.getBoolean("recommend",true)){filter=field="";}
        if(tab==0&&field.equals("ForYou"))return Smart.picks(seed,saved("fav"),saved("recent"),prefs.getString("lastRadio",""));
        if(tab==4)return saved(filter.equals("Terkini")?"recent":filter.equals("Playlist")?"list":"fav");
        List<Item> all=new ArrayList<>(remote);
        List<Item> added=extra.get(tab);
        List<Item> imported=tab==1?saved("imported"):Collections.emptyList();
        
        for(Item x:seed)if(x.k==tab)all.add(x);
        if(tab==1&&!imported.isEmpty())all=TVSources.merge(all,imported);
        if(added!=null&&tab==0)all.addAll(added);
        ArrayList<Item> out=new ArrayList<>();Set<String> known=new HashSet<>();
        for(Item x:all){
            String id=x.id();if(tab==0)id=x.t.toLowerCase(Locale.US).replaceAll("malaysia|fm|[^a-z0-9]","");
            if(tab==0 && !x.u.isEmpty() && x.u.contains(".revma.com/")){
                String[] parts=Uri.parse(x.u).getPath().split("/");
                if(parts.length>1&&!known.add("revma:"+parts[1]))continue;
            }
            if(!known.add(id)||(!x.u.isEmpty()&&!known.add("url:"+x.u)))continue;
            if(tab==1&&!x.i.isEmpty()&&!known.add("id:"+x.i))continue;
            out.add(x);
        }
        return out;
    }
    String value(Item x,String f){switch(f){case "Negara":return x.c;case "Bahasa":return x.l;case "Dekad":return x.decade();case "Jenis":return x.u.isEmpty()?"Penyiar":"Dalam app";case "Pilihan":return x.tag;default:return x.g;}}
    void pick(String attr){
        Set<String> vals=new TreeSet<>();for(Item x:collect()){String s=value(x,attr);if(!s.isEmpty())vals.add(s);}
        String[] opts=vals.toArray(new String[0]);
        String[] names=opts.clone();for(int i=0;i<names.length;i++)names[i]=tr(names[i]);new AlertDialog.Builder(this).setTitle(tr(attr)).setItems(names,(a,n)->apply(attr,opts[n])).show();
    }
    void apply(String f,String s){field=f;filter=s;limit=12;render();if(chosen!=null&&(tv||!isInTouchMode()))chosen.requestFocus();}
    void filters(){
        HorizontalScrollView h=new HorizontalScrollView(this);h.setHorizontalScrollBarEnabled(false);h.setFocusable(false);
        LinearLayout b=line(false);h.addView(b);body.addView(h,-1,dp(43));
        String[] list=tab==0?new String[]{"Semua","Astro Radio","RTM","Media Prima","Tempatan","Bahasa","Star Media","Radio Browser"}:
         tab==1?new String[]{"Semua","RTM","Astro","Movies","Action","Anime","Import M3U","Negara"}:new String[]{"Disimpan","Playlist","Terkini"};
        if(tab==0&&prefs.getBoolean("recommend",true)){
            String[] alt=new String[list.length+1];alt[0]=list[0];alt[1]="ForYou";System.arraycopy(list,1,alt,2,list.length-1);list=alt;
        }
        for(int n=0;n<list.length;n++){
            String s=list[n];boolean drop=Arrays.asList("Negara","Bahasa","Kategori","Genre").contains(s);
            boolean on=(n==0&&filter.isEmpty())||filter.equals(s)||(drop&&s.equals(field));
            TextView v=chip(s.equals("ForYou")?(ms?"Untuk anda":"For you"):drop?tr(on?filter:s)+"  ▾":tr(s),on,()->{
                if(s.equals("ForYou"))apply("ForYou",s);else if(s.equals("Import M3U"))playlist();else if(drop)pick(s);
                else if(s.equals("Semua")||s.equals("Disimpan")){query="";remote.clear();serial++;apply("","");}
                else apply("Kumpulan",s);
            });
            if(on)chosen=v;b.addView(v,-2,dp(36));space(b,8);if(on)v.post(()->h.scrollTo(Math.max(0,v.getLeft()-dp(55)),0));
        }
    }
    void render(){
        if(sleepDetail!=null)sleepDetail.removeCallbacks(timerRefresh);
        artDetail=sleepDetail=smartDetail=null;
        lastCover=null;wave=null;heroSeed=heroItem=null;heroImage=null;body.removeAllViews();scroll.scrollTo(0,0);selected=null;hero=null;shown.clear();
        pinned.removeAllViews();pinned.setVisibility(View.GONE);
        Configuration cfg=getResources().getConfiguration();
        paneHeight=Smart.paneHeight(cfg.screenWidthDp,cfg.screenHeightDp,tv);
        shortRadio=false;
        if(mini.getChildCount()>0)mini.setVisibility(View.VISIBLE);
        chosen=null;prayer.stop();if(tab==3){options.draw();return;}if(tab==2){prayer.show();return;}
        int width=getResources().getConfiguration().screenWidthDp;
        cols=wide?Math.min(8,Math.max(4,(width-2*pad)/165)):width>=500?3:2;
        for(Item x:collect()){
            if(!query.isEmpty()&&!(x.key()+" "+tr(x.c)+" "+tr(x.g)+" "+tr(x.l)).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))continue;
            if(tab!=4&&!field.equals("ForYou")&&!filter.isEmpty()&&!value(x,field).equals(filter))continue;
            shown.add(x);
        }
        Audio svc=Audio.live;
        Item current=svc!=null&&svc.item!=null&&svc.item.k==0?svc.item:null;
        if(tab==0&&(!shown.isEmpty()||current!=null)){
            Item seed=shown.isEmpty()?current:shown.get(0);
            shortRadio=cfg.screenHeightDp<460;
            if(shortRadio)mini.setVisibility(View.GONE);
            hero=banner(seed);
            pinned.addView(hero,-1,dp(paneHeight));pinned.setVisibility(View.VISIBLE);
            toolsRow();updateHero();
        }else if(tab==1&&!shown.isEmpty()){
            hero=banner(shown.get(0));body.addView(hero,-1,dp(wide?160:164));space(body,10);updateHero();
        }
        if(tab==4){body.addView(chip(ms?"Sejarah lagu":"Song history",false,()->SongLog.show(this)),-1,dp(46));space(body,8);}
        LinearLayout heading=line(false);
        TextView head=txt(query.isEmpty()?headers[tab]:"“"+query+"”",wide?21:20,white,true);
        heading.addView(head,weight(dp(32)));count=txt(""+shown.size(),13,muted,false);heading.addView(count);
        if(!query.isEmpty()){space(heading,10);heading.addView(chip(tr("Padam"),false,()->switchTab(tab)),-2,dp(34));}
        body.addView(heading,-1,dp(37));space(body,5);filters();space(body,9);
        grid=line(true);body.addView(grid,-1,-2);more();
        if(shown.isEmpty()){
            TextView empty=txt(tab==4?tr("Tekan lama atau pilih Simpan pada siaran kegemaran."):tr("Tiada hasil. Cuba carian atau penapis lain."),15,muted,false);empty.setSingleLine(false);body.addView(empty,-1,dp(80));
        }
        if(tv||!isInTouchMode()){View target=heroSeed!=null?heroButton:hero!=null?hero:selected!=null?selected:nav.getChildAt(tab);if(target!=null&&!mini.hasFocus())target.requestFocus();}
    }
    boolean isInTouchMode(){return root.isInTouchMode();}
    void more(){
        int end=Math.min(((limit+cols-1)/cols)*cols,shown.size());
        for(int i=grid.getChildCount()/2*cols;i<end;i+=cols){
            LinearLayout row=line(false);
            for(int j=0;j<cols;j++){
                if(j>0)space(row,wide?13:11);
                if(i+j>=end){flex(row);continue;}
                Item x=shown.get(i+j);View v=tile(x,i+j);if(selected==null)selected=v;
                row.addView(v,weight(dp(x.k>=2?(wide?151:148):(wide?110:109))));
            }
            grid.addView(row,-1,-2);space(grid,13);
        }
        if(end<shown.size())grid.addView(chip((ms?"Lagi  ·  ":"More  ·  ")+(shown.size()-end),false,()->{
            int y=scroll.getScrollY(),old=end;limit=end+cols*3;grid.removeViewAt(grid.getChildCount()-1);more();
            scroll.post(()->{scroll.scrollTo(0,y);if(tv&&grid!=null){View row=grid.getChildAt(2*(old/cols));if(row instanceof LinearLayout)((LinearLayout)row).getChildAt(0).requestFocus();}});
        }),-1,dp(46));
    }
    TextView artDetail,sleepDetail,smartDetail;
    TextView shortcut(LinearLayout row,String title,int glyph,Runnable click){
        LinearLayout tile=line(false);tile.setGravity(16);tile.setBackground(shape(card,14));
        int pad=dp(wide?14:6);tile.setPadding(pad,0,pad,0);
        if(wide){tile.addView(new Art(this,glyph,accent),dp(23),dp(23));space(tile,10);}
        LinearLayout text=line(true);text.setGravity(16);
        TextView name=txt(title,wide?14:12,white,true),detail=txt("",wide?12:11,accent,false);
        if(!wide){name.setGravity(17);detail.setGravity(17);}
        text.addView(name,-1,dp(19));text.addView(detail,-1,dp(17));tile.addView(text,weight(-2));
        if(wide)tile.addView(txt("›",20,muted,true));
        action(tile,click,14);row.addView(tile,weight(dp(54)));return detail;
    }
    Ambient ambient;
    void toolsRow(){
        LinearLayout row=line(false);
        artDetail=shortcut(row,ms?"Kulit album":"Album art",11,options::artMenu);space(row,6);
        sleepDetail=shortcut(row,ms?"Pemasa tidur":"Sleep timer",12,options::timer);space(row,6);
        smartDetail=shortcut(row,ms?"Audio pintar":"Smart audio",6,options::smart);
        body.addView(row,-1,-2);space(body,8);
        LinearLayout moreTools=line(false);
        moreTools.addView(chip(ms?"Lirik & Ambien":"Lyrics & Ambient",false,()->Ambient.open(this)),weight(dp(44)));space(moreTools,8);
        moreTools.addView(chip(ms?"Sejarah lagu":"Song history",false,()->SongLog.show(this)),weight(dp(44)));
        body.addView(moreTools,-1,-2);space(body,10);
    }
    void refreshTools(){
        if(tab!=0||artDetail==null)return;
        Audio svc=Audio.live;
        boolean show=prefs.getBoolean("showArt",true),online=prefs.getBoolean("onlineArt",true);
        String hint=ms?"Aktifkan online":"Enable online";
        if(!show)hint=ms?"Mati":"Off";
        else if(svc!=null&&svc.song.state==SongInfo.State.EMBEDDED)hint=ms?"Dari stesen":"From station";
        else if(online){
            SongInfo.State state=svc==null?SongInfo.State.STATION:svc.song.state;
            switch(state){
                case ALBUM:hint=ms?"Padanan album":"Album matched";break;
                case WAIT:hint=ms?"Mencari…":"Searching…";break;
                case MISS:hint=ms?"Tiada padanan":"No match";break;
                case ERROR:hint=ms?"Cuba lagi":"Retry lookup";break;
                default:hint=ms?"Tunggu lagu":"Waiting for song";
            }
        }
        artDetail.setText(hint);
        sleepDetail.setText(svc!=null&&svc.item!=null?svc.tools.timer():(ms?"Mati":"Off"));
        smartDetail.setText(prefs.getBoolean("normalize",true)?(ms?"Volum stabil":"Volume balance"):(ms?"Tetapan EQ":"EQ settings"));
        sleepDetail.removeCallbacks(timerRefresh);
        if(active&&svc!=null&&svc.tools.until>0)sleepDetail.postDelayed(timerRefresh,30000);
    }
    final Runnable timerRefresh=this::refreshTools;
    View banner(Item x){
        FrameLayout box=new FrameLayout(this);box.setBackground(shape(card,19));box.setClipToOutline(true);
        box.addView(new Art(this,tab==0?10:0,accent),-1,-1);
        if(tab==0){wave=new RadioWave(this,false,levels);box.addView(wave,-1,-1);}
        if(tab==0&&paneHeight<150)return compactRadio(box,x);
        if(tab<2||!x.img.isEmpty()){
            ImageView art=new ImageView(this);
            if(x.k==2){art.setScaleType(ImageView.ScaleType.CENTER_CROP);box.addView(art,-1,-1);
                View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff130f1c,0xb5130f1c,0x16130f1c}));box.addView(shade,-1,-1);}
            else{art.setBackground(shape(white,21));art.setClipToOutline(true);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(wide?128:78),dp(wide?128:78),21);lp.rightMargin=dp(wide?32:14);box.addView(art,lp);}
            if(tab<2)heroImage=art;else Library.art(art,x.img);
        }
        LinearLayout a=line(true);a.setGravity(16);a.setPadding(dp(wide?27:20),0,dp(12),0);
        String flag=tab==0?"RADIO   /   MALAYSIA":"TV";
        TextView v=txt(flag,11,accent,true);v.setLetterSpacing(.16f);a.addView(v);
        space(a,5);TextView title=txt(x.t,x.t.length()>15?24:x.t.length()>8?29:40,white,true);
        a.addView(title,-1,-2);space(a,3);TextView caption=txt(x.meta(),13,0xffe1dce5,false);a.addView(caption,-1,-2);space(a,13);
        TextView call=txt(x.u.isEmpty()?"  Lihat pilihan   ↗  ":tab==1||tab==2?tr("  ▶   Tonton  "):tr("  ▶   Dengar  "),14,bg,true);
        call.setGravity(17);call.setPadding(dp(9),0,dp(9),0);call.setBackground(shape(white,22));a.addView(call,-2,dp(36));
        box.addView(a,new FrameLayout.LayoutParams(-1,-1));
        if(tab>=2){action(box,()->play(x),19);box.setOnLongClickListener(z->{details(x);return true;});return box;}
        heroSeed=x;heroName=title;heroFlag=v;heroInfo=caption;heroButton=call;
        a.setPadding(dp(wide?27:15),0,dp(wide?170:100),0);
        a.removeView(call);LinearLayout actions=line(false);a.addView(actions,-1,dp(42));
        action(call,()->{
            Audio player=Audio.live;
            if(tab==0&&player!=null&&player.item==heroItem)player.toggle();else if(heroItem!=null)play(heroItem);
        },21);
        call.setTextSize(TypedValue.COMPLEX_UNIT_DIP,13);
        actions.addView(call,-2,dp(40));space(actions,8);
        heroStop=chip(stopText(),false,()->{if(Audio.live!=null)Audio.live.end();});
        actions.addView(heroStop,-2,dp(40));
        call.setOnLongClickListener(z->{if(heroItem!=null)details(heroItem);return true;});
        return box;
    }
    View compactRadio(FrameLayout box,Item x){
        boolean stack=getResources().getConfiguration().screenWidthDp<440;
        int edge=paneHeight==72?8:12;
        LinearLayout row=line(false);row.setPadding(dp(edge),0,dp(edge),0);
        box.addView(row,-1,-1);
        heroSeed=x;heroImage=new ImageView(this);heroImage.setClipToOutline(true);
        int size=dp(stack?62:paneHeight-2*edge);row.addView(heroImage,size,size);space(row,12);
        LinearLayout labels=line(true);labels.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(labels,weight(-1));
        heroFlag=txt("",10,accent,true);heroFlag.setLetterSpacing(.1f);
        if(!stack&&paneHeight>72)labels.addView(heroFlag,-1,dp(17));
        heroName=txt(x.t,19,white,true);labels.addView(heroName,-1,-2);
        heroInfo=txt(x.meta(),13,0xffeeeeff,false);labels.addView(heroInfo,-1,-2);
        if(shortRadio){
            action(labels,()->{Audio a=Audio.live;if(a!=null&&a.item!=null)now(a);else if(heroItem!=null)details(heroItem);},10);
            labels.setOnLongClickListener(z->{if(heroItem!=null)remember(heroItem,true);return true;});
        }
        LinearLayout controls=line(false);
        if(stack){space(labels,4);labels.addView(controls,-1,dp(44));}
        else{space(row,8);row.addView(controls,-2,dp(48));}
        heroButton=chip("",true,()->{
            Audio player=Audio.live;
            if(player!=null&&player.item==heroItem)player.toggle();else if(heroItem!=null)play(heroItem);
        });
        heroButton.setOnLongClickListener(z->{if(heroItem!=null)details(heroItem);return true;});
        controls.addView(heroButton,-2,-1);space(controls,6);
        heroStop=chip(stopText(),false,()->{if(Audio.live!=null)Audio.live.end();});
        controls.addView(heroStop,-2,-1);
        return box;
    }
    int logoBg(Item x){return x.img.matches("local:live(13|23|32|56|6)")?0xff202338:white;}
    void updateHero(){
        if(heroSeed==null||tab>1)return;
        Audio a=Audio.live;
        boolean liveRadio=tab==0&&a!=null&&a.item!=null&&a.item.k==0;
        Item x=liveRadio?a.item:heroSeed;
        String saved=prefs.getString(tab==0?"lastRadio":"lastTV","");
        if(!liveRadio&&!saved.isEmpty()){
            for(Item candidate:shown)if(saved.equals(candidate.id())){x=candidate;break;}
            if(query.isEmpty()&&filter.isEmpty()&&!saved.equals(x.id()))try{
                Item recent=new Item(new JSONObject(prefs.getString(tab==0?"radioCard":"tvCard","{}")));
                if(recent.k==0&&recent.k==tab&&saved.equals(recent.id())&&recent.u.startsWith("https://")&&!recent.tag.equals("M3U"))x=recent;
            }catch(Exception ignored){}
        }
        Bitmap cover=liveRadio?a.song.cover:null;
        if(heroItem!=x||lastCover!=cover){
            lastCover=cover;
            heroItem=x;heroName.setText(x.t);
            heroName.setTextSize(TypedValue.COMPLEX_UNIT_DIP,tab==0&&paneHeight<150?(paneHeight==104?24:19):x.t.length()>14?21:x.t.length()>8?26:34);
            if(heroImage!=null){heroImage.setBackground(shape(logoBg(x),21));heroImage.setVisibility(x.img.isEmpty()?View.GONE:View.VISIBLE);if(cover!=null){heroImage.setTag(null);heroImage.setVisibility(View.VISIBLE);heroImage.setImageBitmap(cover);}else if(!x.img.isEmpty())Library.art(heroImage,x.img);}
        }
        refreshTools();
        boolean last=saved.equals(x.id());
        heroFlag.setText(liveRadio?(a.p.isPlaying()?(ms?"SEDANG DIMAINKAN":"NOW PLAYING"):(a.requested()?(ms?"MENYAMBUNG":"CONNECTING"):tr("Dijeda"))):last?(tab==0?(ms?"RADIO TERAKHIR":"LAST RADIO"):(ms?"TV TERAKHIR":"LAST WATCHED")):tab==0?"RADIO":"TV");
        if(liveRadio&&cover!=null&&wide&&a.p.isPlaying()){
            SongInfo.State state=a.song.state;
            String kind=state==SongInfo.State.ALBUM?(ms?"KULIT ALBUM":"ALBUM ART"):state==SongInfo.State.EMBEDDED?(ms?"DARI STESEN":"STATION ART"):(ms?"KAD LAGU":"TRACK CARD");
            heroFlag.setText(heroFlag.getText()+"  /  "+kind);
        }
        heroInfo.setText(liveRadio?a.status():x.meta());
        heroButton.setText(liveRadio?pauseText(a):tab==1?(ms?"▶  Tonton":"▶  Watch"):(ms?"▶  Dengar":"▶  Listen"));
        if(!liveRadio&&heroStop.hasFocus())heroButton.requestFocus();
        heroStop.setVisibility(liveRadio?View.VISIBLE:View.GONE);
    }
    void quick(Audio a){
        new AlertDialog.Builder(this).setTitle(a.item.t).setItems(new String[]{pauseText(a),stopText(),ms?"Tetapan":"Settings"},(d,n)->{
            if(n==2){menu();return;}if(a!=Audio.live||a.item==null)return;
            if(n==0)a.toggle();else a.end();
        }).show();
    }
    View tile(Item x,int index){
        FrameLayout v=new FrameLayout(this);int color=palette[(index+tab*2)%palette.length];
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{color,mix(color,0xff0c0b19,.51f)});d.setCornerRadius(dp(14));v.setBackground(d);v.setClipToOutline(true);
        v.addView(new Art(this,1,color),-1,-1);
        if(x.k>=2&&!x.img.isEmpty()){ImageView im=new ImageView(this);im.setScaleType(ImageView.ScaleType.CENTER_CROP);v.addView(im,-1,-1);Library.art(im,x.img);}
        View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x10090513,0x0805060c,x.k>=2?0xf0070711:0x72060811}));v.addView(shade,-1,-1);
        LinearLayout a=line(true);a.setPadding(dp(13),dp(10),dp(10),dp(11));
        LinearLayout top=line(false);String type="●  LIVE";
        TextView tag=txt(type,10,white,true);tag.setLetterSpacing(.065f);tag.setPadding(dp(6),0,dp(6),0);tag.setBackground(shape(0x65080710,5));top.addView(tag,-2,dp(19));flex(top);if(x.k<2&&!x.img.isEmpty()){
            ImageView mark=new ImageView(this);mark.setScaleType(ImageView.ScaleType.FIT_CENTER);mark.setBackground(shape(logoBg(x),9));mark.setClipToOutline(true);
            top.addView(mark,dp(39),dp(39));Library.art(mark,x.img);
        }else top.addView(new Art(this,x.k+3,0xddffffff),dp(17),dp(17));a.addView(top,-1,-2);
        a.addView(new Space(this),new LinearLayout.LayoutParams(1,0,1));
        TextView name=txt(x.t,x.k>=2?17:x.t.length()>11?17:x.t.length()>7?20:25,white,true);
        name.setSingleLine(false);name.setMaxLines(2);name.setShadowLayer(4,0,1,0x59000000);a.addView(name,-1,-2);space(a,4);
        a.addView(txt(x.meta(),12,0xffe7e6ef,false),-1,-2);v.addView(a,-1,-1);
        v.setContentDescription(x.t+" • "+x.meta());action(v,()->play(x),14);
        v.setOnLongClickListener(z->{details(x);return true;});return v;
    }
    int mix(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}


    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void search(){
        if(tab==3)switchTab(0);if(tab==2){prayer.pick();return;}
        EditText e=new EditText(this);e.setText(query);e.setSingleLine();e.setHint(tab==0?tr("Contoh: Perlis FM"):tr("Nama saluran atau negara"));
        e.setSelectAllOnFocus(true);e.setImeOptions(3);
        AlertDialog d=new AlertDialog.Builder(this).setTitle((ms?"Cari • ":"Search • ")+labels[tab]).setView(e).setPositiveButton(tr("Cari"),(a,b)->doSearch(e.getText().toString().trim())).setNegativeButton(tr("Tutup"),null).create();
        e.setOnEditorActionListener((v,k,z)->{if(k==3||k==6){d.getButton(-1).performClick();return true;}return false;});d.show();e.requestFocus();
    }
    void doSearch(String q){
        query=q;field=filter="";limit=12;int id=++serial,k=tab;remote.clear();render();
    }
    void list(Item x){
        List<Item> a=saved("list");boolean removed=false;
        for(Iterator<Item> i=a.iterator();i.hasNext();)if(i.next().id().equals(x.id())){i.remove();removed=true;}
        if(!removed)a.add(x);JSONArray j=new JSONArray();for(Item y:a)j.put(y.json());
        prefs.edit().putString("list",j.toString()).apply();
        toast(removed?tr("Dibuang daripada playlist"):tr("Ditambah ke playlist"));if(tab==4)render();
    }
    void play(Item x){
        if(x.u.isEmpty()){details(x);return;}
        serial++;
        if(!x.u.startsWith("content:"))remember(x,false);
        Intent i=new Intent(this,x.video()?Watch.class:Audio.class);
        if(x.video()){
            Item target=x;
            if(x.k==1&&tab==4)for(Item channel:TVSources.merge(seed,saved("imported")))if(channel.k==1&&channel.id().equals(x.id())){target=channel;break;}
            startActivity(i.putExtra("data",target.json().toString()));
        }
        else{
            JSONArray q=new JSONArray();
            for(Item y:shown)if(!y.video()&&y.k==x.k&&!y.u.isEmpty()&&(y.k==0||y.g.equals(x.g)||tab==4)&&q.length()<120)q.put(y.json());
            i.putExtra("auth",Audio.token).putExtra("queue",q.toString()).putExtra("item",x.json().toString());
            if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
        }
    }
    void details(Item x){
        List<String> opts=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        if(!x.u.isEmpty()){opts.add(x.video()?tr("▶   Tonton dalam MyStationX"):tr("▶   Dengar dalam MyStationX"));actions.add(()->play(x));}
        if(!x.video()&&!x.u.startsWith("content:")){
            boolean exists=false;for(Item y:saved("list"))if(x.id().equals(y.id()))exists=true;
            opts.add(exists?tr("Buang daripada playlist"):tr("Tambah ke playlist"));actions.add(()->list(x));
        }
        if(!x.u.startsWith("content:")){
            opts.add(fav(x)?tr("Keluarkan daripada koleksi"):tr("Simpan dalam koleksi"));actions.add(()->remember(x,true));
        }
        if(!x.d.isEmpty()){opts.add(tr("Info / kredit"));actions.add(()->new AlertDialog.Builder(this).setTitle(x.t).setMessage(x.d).setPositiveButton("OK",null).show());}
        new AlertDialog.Builder(this).setTitle(x.t+"\n"+join(x.a,tr(x.g),tr(x.c),tr(x.l),x.y)).setItems(opts.toArray(new String[0]),(d,i)->actions.get(i).run()).setNegativeButton(tr("Tutup"),null).show();
    }
    void credits(){info("MyStationX • Mizi","JAKIM e-Solat • MPT Waktu Solat (zones)\nRadio Browser • IPTV-org • EPG.pw\nAndroidX Media3 • FFmpeg LGPL 2.1+");}
    void menu(){switchTab(3);}
    void option(int i){
            if(i==8)new AlertDialog.Builder(this).setTitle("Language / Bahasa").setItems(new String[]{"English","Bahasa Melayu"},(a,n)->{prefs.edit().putBoolean("ms",n==1).apply();recreate();}).show();
            if(i==0){toast(tr("Sedang mengemas kini…"));sync(true);}
            if(i==1)playlist();
            if(i==2){
                String t=waiting>0?tr("Sedang mengemas kini…"):message;
                for(int z:new int[]{0,1}){File f=new File(getFilesDir(),"feed6_"+z);t+="\n\n"+labels[z]+"   ·   "+(f.exists()?java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(f.lastModified())):tr("Katalog terbina"));}
                info("Auto-tune",t+"\nTV feeds   "+prefs.getInt("tvParts",0)+" / 3"+(ms?"\n\nKemas kini harian bergantung pada rangkaian dan sistem.":"\n\nDaily updates depend on connectivity and Android scheduling."));
            }
            if(i==3)about();
            if(i==6||i==5){
                Item x=new Item(new JSONObject());x.k=2;x.t=tr("Ujian stereo");x.u=i==6?"asset:///stereo.mp4":"asset:///stereo.webm";x.d=i==6?"H.264 • AAC • 48 kHz":"VP8 • Opus • 48 kHz";
                startActivity(new Intent(this,Watch.class).putExtra("data",x.json().toString()));
            }
            if(i==7)options.choose(tr("Paparan video"),options.outputs(),"surface",prefs.getInt("surface",0));
            if(i==4)new AlertDialog.Builder(this).setMessage(tr("Padam sejarah pada peranti ini?")).setPositiveButton(tr("Padam"),(a,n)->{prefs.edit().remove("recent").apply();render();}).setNegativeButton(tr("Batal"),null).show();
    }
    void info(String title,String msg){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK",null).show();}
    void playlist(){
        new AlertDialog.Builder(this).setTitle("M3U • HTTPS").setMessage(ms?"Import HTTPS HLS atau DASH untuk RTM, Astro AWANI, filem, aksi atau anime. Kategori lain dilangkau.":"Import HTTPS HLS or DASH for RTM, Astro AWANI, movie, action or anime channels. Other categories are skipped.")
          .setPositiveButton(tr("Import M3U"),(a,b)->{try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),71);}catch(Exception e){toast(tr("File picker tidak tersedia pada peranti ini"));}})
          .setNeutralButton(ms?"Padam import":"Clear import",(a,b)->{prefs.edit().remove("imported").apply();switchTab(1);})
          .setNegativeButton(tr("Tutup"),null).show();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==71&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            io.execute(()->{try{
                JSONArray items=Playlist.m3u(new String(read(getContentResolver().openInputStream(data.getData()),4000000),"UTF-8"));
                if(items.length()==0)throw new java.io.IOException();
                prefs.edit().putString("imported",items.toString()).apply();
                runOnUiThread(()->{if(!isDestroyed()){switchTab(1);toast(items.length()+" • M3U");}});
            }catch(Exception e){runOnUiThread(()->toast(ms?"Tiada stream HTTPS sesuai":"No compatible HTTPS streams"));}});return;}
    }
    void now(Audio a){
        if(a.item==null)return;
        String[] options={ms?"Sebelumnya":"Previous",ms?"Seterusnya":"Next",ms?"Info dan playlist":"Info and playlist",(ms?"Pemasa tidur":"Sleep timer")+"  ·  "+a.tools.timer()};
        new AlertDialog.Builder(this).setTitle(a.item.t+"\n"+a.status()).setItems(options,(d,n)->{
            if(a!=Audio.live)return;
            if(n<2)a.skip(n==0?-1:1);else if(n==3)Main.this.options.timer();else if(a.item!=null)details(a.item);
        }).show();
    }
    final float[] levels=new float[Spectrum.N],targetLevels=new float[Spectrum.N];
    final Handler meterClock=new Handler(Looper.getMainLooper());
    RadioWave wave,bars;
    float phase;
    boolean moving,holding;
    void stopMeter(){
        meterClock.removeCallbacks(meterFrame);
        if(Audio.live!=null)Audio.live.meter.enabled=false;
        Arrays.fill(levels,0);moving=false;if(wave!=null)wave.invalidate();if(bars!=null)bars.invalidate();
    }
    void removeStrip(){
        holding=false;
        boolean lost=mini.hasFocus();miniItem=null;miniAudio=null;bars=null;mini.removeAllViews();mini.setVisibility(View.GONE);
        if(lost)nav.getChildAt(tab).requestFocus();
    }
    final Runnable meterFrame=new Runnable(){
        public void run(){
            if(!active)return;
            Audio a=Audio.live;
            boolean play=a!=null&&a.item!=null&&a.item.k==0&&a.desired&&!a.recovering&&a.p.isPlaying();
            if(a!=null)a.meter.enabled=play;
            if(!play||!a.meter.read(targetLevels))Arrays.fill(targetLevels,0);
            boolean was=moving;float max=0;
            for(int i=0;i<levels.length;i++){
                levels[i]=Spectrum.ease(levels[i],targetLevels[i]);
                max=Math.max(max,levels[i]);
            }
            moving=max>0;
            if(moving||was){
                if(play)phase=(phase+.035f+.085f*max)%628.31854f;
                if(ambient!=null&&ambient.running)ambient.spectrum.invalidate();
                else if(wave!=null&&wave.visible()){wave.phase=phase;wave.invalidate();}
                if(ambient==null&&bars!=null&&bars.visible())bars.invalidate();
            }
            if(holding&&!moving&&(a==null||a.item==null))removeStrip();
            if(play||moving)meterClock.postDelayed(this,tv?42:33);
        }
    };
    final Smart.Idle idle=new Smart.Idle();
    boolean fingerDown,awake;
    final Runnable idleCheck=()->{
        if(!canIdle()){resetIdle();return;}
        long left=idle.deadline-SystemClock.uptimeMillis();
        if(left>0){rescheduleIdle(left);return;}
        resetIdle();
        Ambient.open(this,true);
    };
    void rescheduleIdle(long delay){meterClock.postDelayed(idleCheck,delay);}
    boolean canIdle(){
        Audio s=Audio.live;
        return prefs!=null&&root!=null&&active&&hasWindowFocus()&&!isFinishing()&&!isDestroyed()
            &&ambient==null&&s!=null&&s.item!=null&&s.item.k==0&&s.requested()&&s.p.isPlaying()
            &&prefs.getInt("ambientMinutes",5)>0;
    }
    void resetIdle(){
        meterClock.removeCallbacks(idleCheck);idle.clear();
        if(awake){getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);awake=false;}
    }
    void syncIdle(boolean input){
        if(!canIdle()){resetIdle();return;}
        if(tv&&!awake){getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);awake=true;}
        if(fingerDown){meterClock.removeCallbacks(idleCheck);idle.clear();return;}
        long now=SystemClock.uptimeMillis();
        if(idle.arm(now,prefs.getInt("ambientMinutes",5),Audio.live.item,input)){
            meterClock.removeCallbacks(idleCheck);meterClock.postAtTime(idleCheck,idle.deadline);
        }
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(!focus){fingerDown=false;resetIdle();}else syncIdle(true);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            fingerDown=action==MotionEvent.ACTION_DOWN;syncIdle(true);
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        syncIdle(true);return super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_SCROLL||e.getActionMasked()==MotionEvent.ACTION_HOVER_MOVE)syncIdle(true);
        return super.dispatchGenericMotionEvent(e);
    }
    void mini(){
        syncIdle(false);
        if(ambient!=null)ambient.update();
        if(mini==null)return;
        Audio a=Audio.live;
        updateHero();
        meterClock.removeCallbacks(meterFrame);
        if(active)meterClock.post(meterFrame);
        if(a==null||a.item==null){
            if(active&&moving&&bars!=null){
                holding=true;miniItem=null;miniAudio=null;
                if(mini.hasFocus())nav.getChildAt(tab).requestFocus();
                for(int n=0;n<mini.getChildCount();n++)mini.getChildAt(n).setEnabled(false);
            }else removeStrip();
            return;
        }
        holding=false;
        if(miniAudio==a&&miniItem==a.item&&miniStatus!=null&&mini.getChildCount()>0&&hasNext==(a.queue.size()>1)){
            miniStatus.setText(a.status());miniPause.setText(wide?pauseText(a):a.requested()?"Ⅱ":"▶");
            miniStar.setText(fav(a.item)?"★":"☆");return;
        }
        miniAudio=a;miniItem=a.item;hasNext=a.queue.size()>1;
        boolean focus=mini.hasFocus();int old=mini.indexOfChild(mini.getFocusedChild());
        mini.setVisibility(shortRadio?View.GONE:View.VISIBLE);mini.removeAllViews();mini.setBackgroundColor(mix(bg,accent,.15f));mini.setPadding(dp(pad),0,dp(pad),0);
        bars=new RadioWave(this,true,levels);int size=dp(wide?26:20);
        mini.addView(bars,size,size);space(mini,wide?8:4);
        LinearLayout name=line(true);name.setGravity(16);Item x=a.item;
        name.addView(txt(x.t,15,white,true));space(name,3);miniStatus=txt(a.status(),12,accent,false);name.addView(miniStatus);name.setOnLongClickListener(v->{details(x);return true;});action(name,()->now(a),6);mini.addView(name,weight(dp(55)));
        if(a.queue.size()>1){TextView next=chip("»",false,()->a.skip(1));next.setContentDescription("Next");mini.addView(next,dp(41),dp(44));space(mini,4);}
        TextView save=chip(fav(x)?"★":"☆",false,()->remember(x,true));miniStar=save;save.setTextSize(19);save.setContentDescription(tr("Simpan"));mini.addView(save,dp(50),dp(44));space(mini,4);
        TextView pb=chip(wide?pauseText(a):a.requested()?"Ⅱ":"▶",true,a::toggle);miniPause=pb;pb.setContentDescription(tr("Main atau jeda"));mini.addView(pb,dp(wide?90:50),dp(44));space(mini,4);
        TextView stop=chip(wide?stopText():"■",false,a::end);stop.setContentDescription(stopText());stop.setTextSize(TypedValue.COMPLEX_UNIT_DIP,wide?14:18);mini.addView(stop,dp(wide?76:47),dp(44));
        if(focus&&old>=0&&old<mini.getChildCount())mini.getChildAt(old).requestFocus();
    }
    public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=10)pics.trimToSize(800000);}
    protected void onResume(){super.onResume();active=true;
        Updates.foreground(this);
        if(Device.alerts(this)!=0||prefs.getInt("pauseMinutes",0)>0)Reminders.update(this);
        if(tv&&Audio.live!=null)Audio.live.tools.routeLater();
        if(!tv)WidgetSetup.resumed(this,options::widgetChanged);
        LyricCar.notice(this);
        if(tab==2)prayer.start();Audio.observer=obs;mini();}
    protected void onDestroy(){options.closeWidget();LyricCar.leave();if(isFinishing())WidgetSetup.cancel();super.onDestroy();}
    protected void onPause(){WidgetSetup.paused();PrayerWidget.update(this);fingerDown=false;resetIdle();if(ambient!=null)ambient.dismiss();if(Audio.observer==obs)Audio.observer=null;active=false;if(sleepDetail!=null)sleepDetail.removeCallbacks(timerRefresh);Updates.activityChanged(this);stopMeter();prayer.stop();super.onPause();}
    public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==84)Updates.pending(this,false);
        if(code==54&&tab==2)prayer.permissionResult();
        if(code==83){Reminders.update(this);if(!Reminders.permitted(this))toast(ms?"Notifikasi tidak dibenarkan":"Notification permission denied");}
    }
    public boolean onKeyDown(int code,KeyEvent e){
        if(code==KeyEvent.KEYCODE_SEARCH){search();return true;}
        if(code==KeyEvent.KEYCODE_MENU){Audio a=Audio.live;if(a!=null&&a.item!=null)quick(a);else menu();return true;}
        Audio a=Audio.live;if(a!=null&&a.item!=null){
            if(code==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){if(e.getRepeatCount()==0)a.toggle();return true;}
            if(code==KeyEvent.KEYCODE_MEDIA_PAUSE){a.pause();return true;}
            if(code==KeyEvent.KEYCODE_MEDIA_PLAY){a.resume();return true;}
            if(code==KeyEvent.KEYCODE_MEDIA_STOP){a.end();return true;}
        }
        return super.onKeyDown(code,e);
    }
    public void onBackPressed(){
        if(!query.isEmpty()||!filter.isEmpty()){switchTab(tab);return;}
        if(scroll.getScrollY()>dp(5)){scroll.smoothScrollTo(0,0);if(heroSeed!=null)heroButton.requestFocus();else if(hero!=null)hero.requestFocus();else nav.getChildAt(tab).requestFocus();return;}
        if(tab!=0){switchTab(0);return;}
        if(tv&&!shortRadio&&Audio.live!=null&&Audio.live.item!=null&&!mini.hasFocus()&&miniPause!=null){
            miniPause.requestFocus();return;
        }
        super.onBackPressed();
    }
}
