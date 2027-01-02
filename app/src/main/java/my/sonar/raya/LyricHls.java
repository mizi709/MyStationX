package my.sonar.raya;
import androidx.media3.exoplayer.hls.HlsManifest;
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
/**
 * The nine stations come in numbered pieces of ten seconds, each with the name of the song that was on at its start. The numbers are
 * the same for everybody, the sound is byte for byte that of the plain stream, and the last half minute to minute and a half
 * can still be fetched. So a song that was on already when one tunes in can be followed back to where it began.
 */
final class LyricHls {
 static final int PIECE=9984,BACK=12,HEAD=1024;
 private static final Pattern NUMBER=Pattern.compile("/(\\d{1,15})\\.aac(?=$|\\?)"),ITEM=Pattern.compile("#EXTINF:[^,\\n]*,([^\\r\\n]*)[\\r\\n]+([^#\\s][^\\r\\n]*)");
 private static final Pattern NAMED=Pattern.compile("title=\"(.*?)\"(?:,|$)"),BY=Pattern.compile("artist=\"(.*?)\"(?:,|$)");
 static long number(String url){Matcher m=NUMBER.matcher(url);return m.find()?Long.parseLong(m.group(1)):-1;}
 static String other(String url,long n){return NUMBER.matcher(url).replaceFirst("/"+n+".aac");}
 /** Where the player is: the piece being heard, how far into it, and the newest one that it knows of. */
 static final class Now {final String url,newest;final long into;Now(String u,String n,long i){url=u;newest=n;into=i;}}
 static Now now(Object manifest,long position){
  if(!(manifest instanceof HlsManifest))return null;
  HlsMediaPlaylist p=((HlsManifest)manifest).mediaPlaylist;String url=null,last=null;long into=0;
  for(HlsMediaPlaylist.Segment s:p.segments){
   last=androidx.media3.common.util.UriUtil.resolve(p.baseUri,s.url);long in=position-s.relativeStartTimeUs/1000;
   if(in>=0&&in<s.durationUs/1000){url=last;into=in;}
  }
  if(last==null||number(last)<0)return null;
  if(url==null&&position<0&&position>-600000){ // heard so late that the list has dropped it: Hot FM, Fly FM and Kool 101 list half a minute
   String first=androidx.media3.common.util.UriUtil.resolve(p.baseUri,p.segments.get(0).url);long n=(PIECE-1-position)/PIECE;url=other(first,number(first)-n);into=position+n*PIECE;
  }
  return new Now(url,last,into);
 }
 /**
  * The first piece that the playlist gives to this song, after one of something else; -1 when it does not show that. Better than asking where the
  * player is, which after hours is some pieces off: the playlist says 10 s for what lasts 9.984.
  */
 static long first(Object manifest,LyricTitles.Title t){
  if(!(manifest instanceof HlsManifest))return -1;
  boolean other=false;for(HlsMediaPlaylist.Segment s:((HlsManifest)manifest).mediaPlaylist.segments){
   Matcher m=NAMED.matcher(s.title),b=BY.matcher(s.title);String title=m.find()?m.group(1):null,artist=b.find()?b.group(1):"";if(title==null){other=false;continue;}
   String[] pair=Smart.song(artist,title);if(pair!=null){artist=pair[0];title=pair[1];}
   boolean is=LyricMatch.normalize(title).equals(LyricMatch.normalize(t.title))&&LyricMatch.artistKey(artist).equals(LyricMatch.artistKey(t.artist));
   if(is)return other?number(s.url):-1;other=true;
  }
  return -1;
 }
 /** named: the list says what is on, be it nothing. One that was not asked for a minute or so has no names at first, whatever is on. */
 static final class Item {final String artist,title,url;final boolean named;final long number;Item(String a,String t,String u,boolean n){artist=a;title=t;url=u;named=n;number=number(u);}}
 static List<Item> items(String playlist,String base){
  List<Item> out=new ArrayList<>();Matcher m=ITEM.matcher(playlist);
  while(m.find()){Matcher t=NAMED.matcher(m.group(1)),b=BY.matcher(m.group(1));String u=androidx.media3.common.util.UriUtil.resolve(base,m.group(2).trim());boolean named=t.find();if(number(u)>=0)out.add(new Item(b.find()?b.group(1).trim():"",named?t.group(1).trim():"",u,named));}
  return out;
 }
 /** Artist, title and clock (90 kHz, or -1) as the piece itself has them, from its first bytes; null when they are not there. */
 static final class Head {String artist="",title="";long clock=-1;boolean same(Head h){return artist.equals(h.artist)&&title.equals(h.title);}}
 static Head head(byte[] b){
  Head h=new Head();int i=0;boolean any=false;
  while(i+10<=b.length&&b[i]=='I'&&b[i+1]=='D'&&b[i+2]=='3'){
   int end=i+10+size(b,i+6,7),n=b[i+3]>=4?7:8;int f=i+10;any=true;
   while(f+10<=Math.min(end,b.length)&&b[f]!=0){
    String id=new String(b,f,4,StandardCharsets.ISO_8859_1);int z=size(b,f+4,n),at=f+10;if(z<0||z>65536)return null;
    if(at+z>b.length)return null;
    if(z>1&&(id.equals("TIT2")||id.equals("TPE1"))){String s=text(b,at,z);if(id.equals("TIT2"))h.title=s;else h.artist=s;}
    else if(id.equals("PRIV")&&z>=8&&new String(b,at,z-8,StandardCharsets.ISO_8859_1).startsWith("com.apple.streaming.transportStreamTimestamp")){long c=0;for(int k=at+z-8;k<at+z;k++)c=c<<8|b[k]&255;h.clock=c;}
    f=at+z;
   }
   i=end;
  }
  return any?h:null;
 }
 private static int size(byte[] b,int i,int bits){return (b[i]&255)<<3*bits|(b[i+1]&255)<<2*bits|(b[i+2]&255)<<bits|b[i+3]&255;}
 private static String text(byte[] b,int i,int n){
  java.nio.charset.Charset c=b[i]==0?StandardCharsets.ISO_8859_1:b[i]==1?StandardCharsets.UTF_16:b[i]==2?StandardCharsets.UTF_16BE:StandardCharsets.UTF_8;
  String s=new String(b,i+1,n-1,c);int z=s.indexOf('\0');return (z<0?s:s.substring(0,z)).trim();
 }
 /** How long before the piece at url its song was first named, ms; or, when that is further back than can be fetched, how long it was at least, as a negative number (never 0). */
 static long back(String url,LyricCall c)throws IOException{return back(url,null,c);}
 /** of: the song that it must be, or the place was wrong and nothing is known. */
 static long back(String url,LyricTitles.Title of,LyricCall c)throws IOException{
  long n=number(url);Head first=fetch(url,c);if(first==null||first.title.isEmpty())throw new IOException("no name");
  if(of!=null){String[] p=Smart.song(first.artist,first.title);if(p==null)p=new String[]{first.artist,first.title};if(!LyricMatch.artistKey(p[0]).equals(LyricMatch.artistKey(of.artist))||!LyricMatch.normalize(p[1]).equals(LyricMatch.normalize(of.title)))throw new IOException("another song");}
  long by=0;
  for(int k=1;k<=BACK;k++){
   Head h=fetch(other(url,n-k),c);if(h==null)break;if(!h.same(first))return by;
   long ticks=first.clock-h.clock;by=first.clock>=0&&h.clock>=0&&ticks>0&&Math.abs(ticks/90-k*(long)PIECE)<2000?ticks/90:k*(long)PIECE;
  }
  return -by-1;
 }
 private static Head fetch(String url,LyricCall c)throws IOException{
  try{
   if(c.get(url,8000)!=200)return null;
   byte[] b=new byte[HEAD];int n=0,r;InputStream i=c.h.getInputStream();while(n<HEAD&&(r=i.read(b,n,HEAD-n))>0)n+=r;return head(Arrays.copyOf(b,n));
  }finally{c.done();}
 }
 /** Length of the coded frame that starts here, or 0. */
 static int frame(byte[] b,int i){
  if(i+7>b.length||(b[i]&255)!=255||(b[i+1]&0xF6)!=0xF0)return 0;
  int n=(b[i+3]&3)<<11|(b[i+4]&255)<<3|(b[i+5]&255)>>5;return n<8?0:n;
 }
 /** The whole frames in there, from the first that has others behind it to prove it. */
 static List<String> frames(byte[] b){
  List<String> out=new ArrayList<>();int i=0;
  for(;i<b.length;i++){int at=i,k=0;for(int n;k<3&&(n=frame(b,at))>0&&at+n<=b.length;k++)at+=n;if(k==3)break;}
  for(int n;(n=frame(b,i))>0&&i+n<=b.length;i+=n)out.add(new String(b,i,n,StandardCharsets.ISO_8859_1));
  return out;
 }
 static final int SURE=8;
 /**
  * Where in the piece those frames begin, as a part of it, and below 0 when they began before it; NaN when they are not in it. Between
  * songs there is silence, and all silent frames are alike. So only frames count that are there once, and eight must agree.
  */
 static double place(byte[] piece,List<String> mark){
  List<String> all=frames(piece);Map<String,Integer> at=once(all),of=once(mark);Map<Integer,Integer> votes=new HashMap<>();int best=0,where=0;
  for(Map.Entry<String,Integer> e:of.entrySet()){
   Integer x=at.get(e.getKey());if(e.getValue()<0||x==null||x<0)continue;
   int d=x-e.getValue(),n=votes.containsKey(d)?votes.get(d)+1:1;votes.put(d,n);if(n>best){best=n;where=d;}
  }
  return best<SURE?Double.NaN:where/(double)all.size();
 }
 private static Map<String,Integer> once(List<String> f){Map<String,Integer> m=new HashMap<>();for(int i=0;i<f.size();i++)m.put(f.get(i),m.containsKey(f.get(i))?-1:i);return m;}
}
