package my.sonar.raya;
import static my.sonar.raya.Library.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;
public class Check5{
 static Path assets=Path.of("app/src/main/assets");
 static void geo(double y,double x,String expected)throws Exception{
  String got=Times.locate(Files.newInputStream(assets.resolve("areas.bin")),y,x);
  System.out.println("Zone "+y+","+x+" = "+got);assert got.equals(expected);
 }
 public static void main(String[] args)throws Exception{
  List<Item> items=unpack(new JSONArray(Files.readString(assets.resolve("seed.json"))));
  int radio=0,tv=0,live=0;
  for(Item x:items){
   assert x.u.startsWith("https://");
   assert !x.img.startsWith("local:")||Files.size(assets.resolve(x.img.substring(6)))>10;
   if(x.k==0)radio++;
   else {assert TVSources.allowed(x):x.t;tv++;if(x.tag.equals("IPTV-org"))live++;}
  }
  assert radio==60&&tv==18&&live==13;
  System.out.println("PASS "+radio+" radio, "+tv+" TV, "+live+" film/action/anime. Local art OK");
  assert CarRadio.match(items,"Mainkan radio Perlis FM","").t.equals("Perlis FM");
  assert CarRadio.match(items,"Play ERA on MyStationX","").t.equals("ERA");
  assert CarRadio.match(items,"TV1","")==null;
  assert CarRadio.match(items,"",items.get(2).id())==items.get(2);
  System.out.println("PASS radio voice matching, resume, video exclusion");
  String test="#EXTM3U\n#EXTINF:-1,TV3\nhttps://example.org/tv.m3u8\n#EXTINF:-1,TV9\nhttps://example.org/tv9.m3u8\n#EXTINF:-1,Anime\nhttps://example.org/a.mpd\n#EXTINF:-1,MovieSphere\nhttps://example.org/b.m3u8\n#EXTINF:-1,News\nhttps://example.org/c.m3u8";
  List<Item> added=unpack(Playlist.m3u(test));assert added.size()==2;
  List<Item> combined=TVSources.merge(items,added);assert combined.size()==items.size()+1;
  for(Item x:combined)if(x.t.equals("MovieSphere"))assert x.u.equals("https://example.org/b.m3u8")&&!x.alt.isEmpty();
  System.out.println("PASS movie and anime import, backup priority, Media Prima and news excluded");
  geo(6.4414,100.1986,"PLS01");geo(3.139,101.687,"WLY01");geo(6.1194,100.367,"KDH01");
  geo(5.414,100.328,"PNG01");geo(1.493,103.741,"JHR02");geo(51,0,"");
  Calendar c=Times.now();c.set(2026,11,14,1,1);
  for(String z:new String[]{"PLS01","KDH01","WLY01"}){
   String raw=Files.readString(Path.of("QA/fixtures/"+z+".json"));
   for(int n=1;n<=31;n++){c.set(5,n);Times.read(raw,z,c);}
   c.set(5,14);
   String[] day=Times.read(raw,z,c);System.out.println(z+" 14/12/2026 "+Arrays.toString(day));
   if(z.equals("PLS01")){
    assert day[0].equals("06:06")&&day[5].equals("20:22");
    assert Times.next(day,365)==0&&Times.next(day,366)==2&&Times.next(day,1222)==-1;
   }
   try{Times.read(raw,"ZZZ01",c);throw new AssertionError();}catch(java.io.IOException ok){}
   c.add(1,1);try{Times.read(raw,z,c);throw new AssertionError();}catch(java.io.IOException ok){}c.add(1,-1);
  }
  System.out.println("PASS 93 date rows, wrong year and zone rejection, next prayer skips sunrise");
 }
}
