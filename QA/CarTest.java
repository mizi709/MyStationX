package my.sonar.raya;
import java.util.*;
import java.nio.file.*;
import org.json.*;
import static my.sonar.raya.Library.*;
public class CarTest {
 /** Longest side of a PNG or lossy WebP file. */
 static int longest(byte[] b){
  java.nio.ByteBuffer d=java.nio.ByteBuffer.wrap(b);
  if(b[1]=='P')return Math.max(d.getInt(16),d.getInt(20));
  assert new String(b,12,4).equals("VP8 "):"Unexpected image format";
  d.order(java.nio.ByteOrder.LITTLE_ENDIAN);
  return Math.max(d.getShort(26)&0x3fff,d.getShort(28)&0x3fff);
 }
 public static void main(String[] args)throws Exception{
  Path dir=Path.of("app/src/main");
  List<Item> seed=unpack(new JSONArray(Files.readString(dir.resolve("assets/seed.json"))));
  List<Item> all=CarRadio.groups(seed);
  assert all.size()==60;
  Set<String> seen=new HashSet<>();
  String last="";
  for(Item x:all){
   assert x.k==0&&x.g.compareTo(last)>=0&&seen.add(x.id());
   last=x.g;
   String name="car_"+x.img.substring(6);
   assert Files.exists(dir.resolve("res/drawable-nodpi/"+name+".webp"))||Files.exists(dir.resolve("res/drawable-nodpi/"+name+".png")):name;
  }
  System.out.println("PASS 60 unique grouped radio stations with bundled Android Auto icons");
  Map<String,String> targets=new HashMap<>();
  targets.put("MIX","logo6");targets.put("ERA","logo0");targets.put("SINAR","logo3");targets.put("HITZ","logo4");targets.put("GEGAR","logo5");
  for(Item x:all){
   String k=CarRadio.iconName(seed,x);
   assert CarRadio.iconKey(k)&&!CarRadio.folder(k)&&x.img.equals("local:"+k):x.t;
   if(targets.containsKey(x.t))assert targets.remove(x.t).equals(k);
  }
  assert targets.isEmpty();
  System.out.println("PASS bundled icon routes for all 60 stations including ERA MIX SINAR HITZ GEGAR");
  for(String s:new String[]{"","logo0.png","../logo0","logo0/other","cover","star","http://example","logo1%2F","logo100",null})assert !CarRadio.iconKey(s);
  for(String s:new String[]{"quick","radio","recent","fav"})assert CarRadio.iconKey(s);
  assert CarRadio.iconName(Collections.emptyList(),all.get(0)).equals("radio");
  System.out.println("PASS public icon keys reject paths, private covers and malformed input");
  int orange=0xfff98f28,black=0xff000000,white=0xfffefefe;
  assert CarRadio.fullBleed(orange,orange,orange,orange)&&CarRadio.fullBleed(black,black,black,black);
  assert CarRadio.fullBleed(0xff005760,0xff001014,0xff480045,0xff8f6c01);
  assert !CarRadio.fullBleed(white,white,white,white)&&!CarRadio.fullBleed(orange,orange,orange,white);
  assert !CarRadio.fullBleed(0,0,0,0)&&!CarRadio.fullBleed(black,black,black,0x80000000)&&!CarRadio.fullBleed();
  System.out.println("PASS coloured logos fill the tile, white and transparent logos keep the matte");
  for(int i=1;i<=500;i++){
   int px=CarRadio.thumbSize(i,false),sharp=CarRadio.thumbSize(i,true);
   assert px*px*4<=128*1024:"inline image too large for "+i;
   assert i*sharp*sharp*4<=6600*1024;
   if(i<=60)assert px>=160&&sharp>=160;
   if(i<=12)assert px==180&&sharp==256;
  }
  System.out.println("PASS each inline image within 128 KiB, list memory below 6.6 MB, 160 px or sharper for the full station list");
  Path src=dir.resolve("java/my/sonar/raya");
  String audio=Files.readString(src.resolve("Audio.java"));
  String provider=Files.readString(src.resolve("CarArtwork.java"));
  assert audio.contains("setIconUri(CarArtwork.uri")&&audio.contains("setIconBitmap(CarArtwork.shared(")&&provider.contains("asShared()")&&!audio.contains("android.resource://");
  assert provider.contains("!\"r\".equals(mode)")&&provider.contains("MODE_READ_ONLY")&&provider.contains("uri(getContext(),k).equals(u)");
  assert Files.readString(dir.resolve("AndroidManifest.xml")).contains("${applicationId}.stations");
  try(java.util.stream.Stream<Path> files=Files.walk(dir.resolve("res"))){
   for(Path f:files.filter(p->p.toString().endsWith(".xml")).toArray(Path[]::new)){
    String x=Files.readString(f);
    assert !x.contains("name=\"enable_car_tv\"")||x.contains("name=\"enable_car_tv\">false<"):f;
   }
  }
  String manifest=Files.readString(dir.resolve("AndroidManifest.xml"));
  assert manifest.contains("android:enabled=\"@bool/enable_car_tv\"")&&!manifest.contains("appCategory");
  System.out.println("PASS TV on Android Auto stays off on every Android version");
  System.out.println("PASS source wiring for browse thumbnails, local icon URI and read-only provider");
  String icons=Files.readString(src.resolve("CarIcons.java"));
  for(Item station:all){
   String key=CarRadio.iconName(seed,station);
   assert Files.isRegularFile(dir.resolve("assets").resolve(key));
   assert longest(Files.readAllBytes(dir.resolve("assets").resolve(key)))>=400:key;
   assert icons.contains("case \""+key+"\": return R.drawable.car_"+key+";"):key;
  }
  assert !provider.contains("getIdentifier(")&&provider.contains("c.getAssets().open(key)")&&provider.contains("CarIcons.id(k)!=0");
  System.out.println("PASS direct assets and compiled ID fallback without package-name lookup");
  for(String key:new String[]{"quick","radio","fav","recent"})assert icons.contains("R.drawable.car_"+key+";");
  assert provider.contains("if(!nav)")&&provider.contains("appendPath(\"v4\")")&&provider.contains("car-v4-");
  System.out.println("PASS transparent navigation path and fresh URI and file cache namespace");
  List<Item> video=CarRadio.channels(seed,"All");
  assert video.size()==18:video.size();
  int count=0;
  for(String section:new String[]{"MY","Movies","Action","Anime"}){
   List<Item> subset=CarRadio.channels(seed,section);
   assert subset.size()>0;
   for(Item x:subset)assert x.k==1&&x.u.startsWith("https://");
   count+=subset.size();
   System.out.println("PASS parked TV "+section+" "+subset.size());
  }
  assert count==video.size();
  assert CarRadio.match(video,"TV1","")==null;
  assert CarRadio.quick(video,video,video,"").isEmpty();
  List<Item> fav=Arrays.asList(video.get(0),all.get(21),all.get(21));
  List<Item> quick=CarRadio.quick(seed,fav,Arrays.asList(all.get(22)),all.get(23).id());
  assert quick.size()==8&&quick.get(0)==all.get(23)&&quick.get(1)==all.get(21)&&quick.get(2)==all.get(22);
  assert new HashSet<>(quick).size()==8;
  for(Item x:quick)assert x.k==0;
  System.out.println("PASS last station, favourite priority, deduplication and TV exclusion");
  assert CarRadio.quick(seed,List.of(),List.of(),"missing").size()==8;
  assert CarRadio.match(seed,"mainkan ERA","").t.equals("ERA");
  System.out.println("PASS first-run fallback and voice lookup");
 }
}
