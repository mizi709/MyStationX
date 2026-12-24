package my.sonar.raya;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.util.*;
import org.json.JSONArray;
import static my.sonar.raya.Library.*;

/** Only advertised to the parked app launcher. The host controls availability. */
public final class CarTV extends Activity {
    final List<Item> channels=new ArrayList<>();
    LinearLayout tabs;
    GridView grid;
    String filter="All";
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable tile(int a,int b,boolean focus){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
        g.setCornerRadius(dp(16));if(focus)g.setStroke(dp(3),0xffffffff);
        return g;
    }
    TextView text(String name,int size,int color){
        TextView t=new TextView(this);t.setText(name);t.setTextSize(size);t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setTextColor(color);t.setGravity(17);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    protected void onCreate(Bundle state){
        super.onCreate(state);initLang(this);
        if(state!=null)filter=state.getString("filter","All");
        LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setFitsSystemWindows(true);
        page.setBackgroundColor(0xff090d19);
        LinearLayout top=new LinearLayout(this);top.setGravity(16);top.setPadding(dp(12),0,dp(16),0);
        TextView back=text("‹",32,-1);back.setContentDescription(ms?"Kembali":"Back");back.setFocusable(true);
        back.setOnFocusChangeListener((v,f)->v.setBackgroundColor(f?0xff374a74:0));back.setOnClickListener(v->finish());
        top.addView(back,dp(56),dp(56));
        TextView brand=text("MyStationX   /   TV",20,-1);brand.setGravity(16);
        top.addView(brand,new LinearLayout.LayoutParams(0,-1,1));
        top.addView(text(ms?"●   DIPARKIR":"●   PARKED MODE",12,0xff79efd4));
        page.addView(top,-1,dp(56));
        HorizontalScrollView rail=new HorizontalScrollView(this);rail.setHorizontalScrollBarEnabled(false);
        tabs=new LinearLayout(this);tabs.setPadding(dp(16),0,dp(10),0);rail.addView(tabs);
        page.addView(rail,-1,dp(54));
        grid=new GridView(this);grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(dp(166));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setPadding(dp(16),dp(10),dp(16),dp(16));
        grid.setHorizontalSpacing(dp(12));grid.setVerticalSpacing(dp(12));
        grid.setSelector(tile(0xffffffff,0xffffffff,true));grid.setDrawSelectorOnTop(false);
        page.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(page);
        String[] names=ms?new String[]{"Semua","Malaysia","Filem","Aksi","Anime"}:new String[]{"All","Malaysia","Movies","Action","Anime"};
        String[] ids={"All","MY","Movies","Action","Anime"};
        for(int i=0;i<ids.length;i++){
            String id=ids[i];TextView tab=text(names[i],15,-1);tab.setTag(id);tab.setPadding(dp(23),0,dp(23),0);tab.setFocusable(true);
            tab.setOnClickListener(v->{filter=id;show();});tab.setOnFocusChangeListener((v,f)->style());
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(50));lp.rightMargin=dp(8);tabs.addView(tab,lp);
        }
        grid.setOnItemClickListener((parent,view,index,id)->{
            Item item=(Item)parent.getItemAtPosition(index);
            startActivity(new Intent(this,Watch.class).putExtra("parked",true).putExtra("data",item.json().toString()));
        });
        style();
        io.execute(()->{
            try{
                List<Item> imported=Collections.emptyList();
                try{imported=unpack(new JSONArray(getSharedPreferences("sona",0).getString("imported","[]")));}catch(Exception ignored){}
                List<Item> data=TVSources.merge(seed(this),imported);
                runOnUiThread(()->{if(!isDestroyed()){channels.addAll(data);show();}});
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,ms?"Tiada saluran":"Channels unavailable",1).show();});}
        });
    }
    void style(){
        for(int n=0;n<tabs.getChildCount();n++){
            TextView v=(TextView)tabs.getChildAt(n);boolean on=filter.equals(v.getTag());
            v.setTextColor(on?0xff101527:-1);v.setBackground(on?tile(0xff8cf7db,0xff64d9ee,v.isFocused()):tile(0xff1b2946,0xff151c33,v.isFocused()));
        }
    }
    protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("filter",filter);}
    void show(){
        style();final List<Item> items=CarRadio.channels(channels,filter);
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return items.size();}
            public Item getItem(int i){return items.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                Item x=getItem(i);
                FrameLayout frame=(FrameLayout)recycled;
                if(frame==null){
                    frame=new FrameLayout(CarTV.this);frame.setPadding(dp(3),dp(3),dp(3),dp(3));
                    LinearLayout box=new LinearLayout(CarTV.this);box.setOrientation(1);box.setGravity(17);box.setPadding(dp(8),dp(9),dp(8),dp(9));
                    ImageView logo=new ImageView(CarTV.this);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    logo.setBackground(tile(-1,0xffe7eff9,false));logo.setPadding(dp(5),dp(4),dp(5),dp(4));
                    box.addView(logo,dp(86),dp(54));box.addView(text("",16,-1),-1,dp(32));box.addView(text("",12,0xffabfbe9),-1,dp(19));
                    frame.addView(box,-1,-2);
                }
                LinearLayout box=(LinearLayout)frame.getChildAt(0);
                int shade=x.g.equals("Anime")?0xff6d337c:x.g.equals("Action")?0xff8a394a:x.g.equals("Movies")?0xff463687:0xff12586c;
                box.setBackground(tile(shade,0xff151b35,false));
                ImageView logo=(ImageView)box.getChildAt(0);
                if(x.img.startsWith("local:"))art(logo,x.img);else{logo.setTag(null);logo.setImageResource(R.drawable.sona);}
                ((TextView)box.getChildAt(1)).setText(x.t);((TextView)box.getChildAt(2)).setText("▶   "+tr(x.g));
                return frame;
            }
        });
    }
}
