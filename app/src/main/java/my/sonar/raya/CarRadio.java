package my.sonar.raya;
import java.util.*;
import static my.sonar.raya.Library.*;
final class CarRadio{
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
}
