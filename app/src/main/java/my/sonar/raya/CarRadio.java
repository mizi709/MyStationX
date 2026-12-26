package my.sonar.raya;
import java.util.*;
import static my.sonar.raya.Library.*;
final class CarRadio{
 static boolean folder(String k){
  return "quick".equals(k)||"radio".equals(k)||"fav".equals(k)||"recent".equals(k);
 }
 static boolean iconKey(String k){
  return folder(k)||k!=null&&k.matches("logo[0-9]{1,2}|afo[12]|ikim|kenlogo");
 }
 static String iconName(List<Item> seed,Item choice){
  for(Item b:seed)if(b.k==0&&b.id().equals(choice.id())&&b.img.startsWith("local:")){
   String name=b.img.substring(6);
   if(iconKey(name))return name;
  }
  return "radio";
 }
 // Embedded fallback only; the host can load the sharper URI image.
 // The platform sends browse lists in chunks of about 64 KB plus one item, so the limit that matters is per item.
 // Without shared memory (before Android 12) keep each raw image within 128 KiB, even if it is copied into the parcel.
 static int thumbSize(int n,boolean shared){return n<=12?(shared?256:180):n<=64?160:n<=120?96:0;}

 /** True when a logo carries its own coloured background to every corner, so it needs no white matte. */
 static boolean fullBleed(int... corners){
  for(int c:corners)if(c>>>24<250||Math.min(c>>16&255,Math.min(c>>8&255,c&255))>=235)return false;
  return corners.length>0;
 }
 static String normalized(String q){
  return q.toLowerCase(Locale.ROOT).replaceAll("\\b(play|mainkan|radio|station|stesen|on|di|mystationx)\\b","").replaceAll("[^a-z0-9]","").replaceFirst("fm$","");
 }
 static Item match(List<Item> stations,String query,String last){
  String q=normalized(query==null?"":query);Item partial=null;
  for(Item x:stations){
   if(x.k!=0)continue;
   if(q.isEmpty()){if(last.equals(x.id()))return x;if(partial==null)partial=x;continue;}
   String name=normalized(x.t);
   if(name.equals(q))return x;
   if(q.length()>=3&&name.contains(q)&&partial==null)partial=x;
  }return partial;
 }

 static List<Item> quick(List<Item> base,List<Item> fav,List<Item> recent,String last){
  LinkedHashMap<String,Item> pool=new LinkedHashMap<>();
  for(List<Item> source:Arrays.asList(fav,recent,base))for(Item x:source)
   if(x.k==0&&x.u.startsWith("https://")&&!pool.containsKey(x.id()))pool.put(x.id(),x);
  List<Item> out=new ArrayList<>();
  Item resume=pool.remove(last);
  if(resume!=null)out.add(resume);
  for(Item x:pool.values()){if(out.size()==8)break;out.add(x);}
  return out;
 }
 static List<Item> groups(List<Item> base){
  List<Item> list=new ArrayList<>();
  for(Item x:base)if(x.k==0&&x.u.startsWith("https://"))list.add(x);
  Collections.sort(list,(a,b)->a.g.compareTo(b.g));
  return list;
 }
 static List<Item> channels(List<Item> base,String filter){
  List<Item> out=new ArrayList<>();
  for(Item x:base)if(TVSources.allowed(x)&&x.u.startsWith("https://")&&
    (filter.equals("All")||filter.equals(x.g)||(filter.equals("MY")&&(x.g.equals("RTM")||x.t.equals("Astro AWANI")))))out.add(x);
  return out;
 }
}
