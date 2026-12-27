package my.sonar.raya;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.util.*;
/** Prints which rows of a saved search answer the app would use. stdin: id, artist, title, out prefix, json file... */
public class Rows {
 public static void main(String[] a)throws Exception{
  BufferedReader in=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));PrintStream o=new PrintStream(System.out,true,"UTF-8");
  for(String l;(l=in.readLine())!=null;){
   String[] j=l.split("\t");List<LyricLines> r=LyricSource.read(new String(Files.readAllBytes(Paths.get(j[4])),StandardCharsets.UTF_8),LyricSource.first(j[1]),LyricSource.plain(j[2]));
   for(int i=0;i<r.size();i++){
    StringBuilder b=new StringBuilder();LyricLines x=r.get(i);
    for(int k=0;k<x.size();k++)b.append(String.format(Locale.ROOT,"[%02d:%02d.%03d]%s\n",x.time(k)/60000,x.time(k)/1000%60,x.time(k)%1000,x.text(k).replace("\n"," / ")));
    Files.write(Paths.get(j[3]+"_"+i+".lrc"),b.toString().getBytes(StandardCharsets.UTF_8));o.println(j[0]+"\t"+j[3]+"_"+i+".lrc");
   }
  }
 }
}
