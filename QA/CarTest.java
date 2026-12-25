package my.sonar.raya;
import java.util.*;
import java.nio.file.*;
import org.json.*;
import static my.sonar.raya.Library.*;
public class CarTest {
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
  targets.put("ERA","logo0");targets.put("SINAR","logo3");targets.put("HITZ","logo4");targets.put("GEGAR","logo5");
  for(Item x:all){
   String k=CarRadio.iconName(seed,x);
   assert CarRadio.iconKey(k)&&!CarRadio.folder(k)&&x.img.equals("local:"+k):x.t;
   if(targets.containsKey(x.t))assert targets.remove(x.t).equals(k);
  }
  assert targets.isEmpty();
  System.out.println("PASS bundled icon routes for all 60 stations including ERA SINAR HITZ GEGAR");
  for(String s:new String[]{"","logo0.png","../logo0","logo0/other","cover","star","http://example","logo1%2F","logo100",null})assert !CarRadio.iconKey(s);
  for(String s:new String[]{"quick","radio","recent","fav"})assert CarRadio.iconKey(s);
  assert CarRadio.iconName(Collections.emptyList(),all.get(0)).equals("radio");
  System.out.println("PASS public icon keys reject paths, private covers and malformed input");
  for(int i=1;i<=500;i++){
   int px=CarRadio.thumbSize(i);
   assert i*px*px*4<=512*1024;
   if(i<=60)assert px>=44;
  }
  System.out.println("PASS aggregate ARGB budget below 512 KiB for 1 to 500 items");
  Path src=dir.resolve("java/my/sonar/raya");
  String audio=Files.readString(src.resolve("Audio.java"));
  String provider=Files.readString(src.resolve("CarArtwork.java"));
  assert audio.contains("setIconUri(CarArtwork.uri")&&audio.contains("setIconBitmap(")&&!audio.contains("android.resource://");
  assert provider.contains("!\"r\".equals(mode)")&&provider.contains("MODE_READ_ONLY")&&provider.contains("uri(getContext(),k).equals(u)");
  assert Files.readString(dir.resolve("AndroidManifest.xml")).contains("${applicationId}.stations");
  System.out.println("PASS source wiring for browse thumbnails, local icon URI and read-only provider");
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
