package my.sonar.raya;
import static my.sonar.raya.Library.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;
public class Check6 {
 static Item find(List<Item> items,String name){for(Item x:items)if(x.t.equals(name))return x;throw new AssertionError(name);}
 public static void main(String[] args)throws Exception{
  List<Item> seed=unpack(new JSONArray(Files.readString(Path.of("app/src/main/assets/seed.json"))));
  List<Item> empty=Collections.emptyList();
  for(String t:new String[]{"ERA","Suria FM","Perlis FM","TV1","TV2","TV Okey","Berita RTM"}){
    Item x=find(seed,t);List<String> links=Routes.links(x,empty,"");
    assert links.size()>=2;
    assert Routes.links(x,empty,links.get(1)).get(0).equals(links.get(1));
    System.out.println("PASS backup and last working URL "+t+" "+links.get(1));
  }
  List<Item> feed=tv("#EXTINF:-1 tvg-id=\"TV1.my@HD\",TV1\nhttps://new.cloudfront.net/path.m3u8\n#EXTINF:-1 tvg-id=\"TV1.my@SD\",TV1\nhttps://bad.org/path.m3u8\n#EXTINF:-1 tvg-id=\"TV2.my@SD\",TV2\nhttps://cdn.cloudfront.net/no.m3u8");
  List<String> tv=Routes.links(find(seed,"TV1"),feed,"https://bad.org/path.m3u8");
  assert tv.size()==3&&tv.contains("https://new.cloudfront.net/path.m3u8");
  Item original=find(seed,"ERA");Item alt=new Item(original.json());alt.t="ERA FM";alt.u="https://stream.rcs.revma.com/alternate";
  assert Routes.links(original,Arrays.asList(alt,alt),"").size()==3;
  alt.t="ERA Sabah";assert !Routes.matches(original,alt);
  assert Tone.closest(60000)==0&&Tone.closest(1000000)==2&&Tone.closest(16000000)==4;
  System.out.println("PASS station identity, deduplication, host filtering and EQ frequency matching");
  if(args.length==2){
    List<Item> rs=radio(Files.readString(Path.of(args[0]))),ts=tv(Files.readString(Path.of(args[1])));
    int count=0,withRoute=0;
    for(Item x:seed){
      List<Item> list=x.k==0?rs:ts;
      for(Item y:list)if(Routes.matches(x,y)){count++;break;}
      if(Routes.links(x,list,"").size()>1)withRoute++;
    }
    System.out.println("Parsed radio "+rs.size()+" TV "+ts.size()+" matched "+count+" seed entries with at least one backup candidate "+withRoute+" of "+seed.size());
  }
 }
}
