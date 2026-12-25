package my.sonar.raya;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Run against the same compiled CarIcons and R classes as the signed APK.
 * Pass the APK path and an aapt dump resources text file. */
public final class CarIconProbe {
 public static void main(String[] args)throws Exception{
  String table=Files.readString(Path.of(args[1]));
  Set<Integer> ids=new HashSet<>();
  try(ZipFile zip=new ZipFile(args[0])){
   JSONArray all=new JSONArray(new String(zip.getInputStream(zip.getEntry("assets/seed.json")).readAllBytes(),"UTF-8"));
   for(int i=0;i<all.length();i++){
    JSONObject row=all.getJSONObject(i);if(row.getInt("k")!=0)continue;
    String key=row.getString("img").substring(6);
    assert zip.getEntry("assets/"+key).getSize()>0;
    check(table,key,ids);
    System.out.printf("%s %s %08x%n",row.getString("t"),key,CarIcons.id(key));
   }
   assert ids.size()==60;
   for(String name:new String[]{"quick","radio","fav","recent"})check(table,name,ids);
   assert ids.size()==64;
   for(String bad:new String[]{null,"","../logo1","logo99","splash","star"})assert CarIcons.id(bad)==0;
   System.out.println("PASS 60 station assets and 64 unique compiled IDs in signed resource table");
  }
 }
 static void check(String table,String key,Set<Integer> ids){
  int id=CarIcons.id(key);
  assert id!=0&&ids.add(id):key;
  String line=String.format(Locale.ROOT,"resource 0x%08x ",id);
  assert table.lines().anyMatch(l->l.contains(line)&&l.contains(":drawable/car_"+key+":")):key;
 }
}
