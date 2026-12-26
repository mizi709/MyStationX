package my.sonar.raya;
public class GuideTest {
 static byte[] gzip(String s)throws Exception{
  java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();
  try(java.util.zip.GZIPOutputStream z=new java.util.zip.GZIPOutputStream(b)){z.write(s.getBytes("UTF-8"));}
  return b.toByteArray();
 }
 public static void main(String[] args)throws Exception{
  long hour=3600000L;
  assert !Guide.download(false,0,true,true,-1):"Radio must not fetch the guide on mobile data";
  assert Guide.download(false,0,true,false,-1)&&Guide.download(false,0,false,true,-1);
  assert !Guide.download(true,hour,true,false,-1)&&!Guide.download(true,11*hour,false,false,-1);
  assert Guide.download(true,12*hour,true,false,-1)&&Guide.download(true,-1,true,false,-1);
  assert !Guide.download(false,0,false,false,Guide.RETRY-1)&&Guide.download(false,0,false,false,Guide.RETRY);
  int n=0;long age=-1,since=-1;boolean exists=false;
  for(int t=0;t<24*60;t+=5){
   if(Guide.download(exists,age,true,false,since)){n++;exists=true;age=0;since=0;}
   age+=300000;since=since<0?-1:since+300000;
  }
  assert n==2:n;
  System.out.println("PASS guide downloads: none for radio on mobile data, two per 24 h on Wi-Fi, 30 min failure backoff");
  java.io.File dir=java.nio.file.Files.createTempDirectory("epg").toFile(),cache=new java.io.File(dir,"cache"),temp=new java.io.File(dir,"part");
  long now=1798243200000L;String start=Guide.utc(now-hour),stop=Guide.utc(now+hour);
  byte[] good=gzip("<channel id=\"1\">\n<display-name>TV1</display-name>\n<programme channel=\"1\" start=\""+start+"\" stop=\""+stop+"\">\n<title>Berita</title>\n</programme>\n</tv>\n");
  java.nio.file.Files.write(temp.toPath(),good);
  assert Guide.install(temp,cache,now)&&cache.isFile()&&Guide.at("tv1",Guide.utc(now)).equals("Berita");
  for(byte[] bad:new byte[][]{"<html>busy</html>".getBytes(),java.util.Arrays.copyOf(good,good.length-12),gzip("<tv></tv>\n"),{},
    gzip("<channel id=\"2\">\n<display-name>TV2</display-name>\n<programme channel=\"2\" start=\""+start+"\" stop=\""+stop+"\">\n<title>Lain</title>\n"),
    gzip("<channel id=\"2\">\n<display-name>TV2</display-name>\n<programme channel=\"2\" start=\""+start+"\" stop=\""+stop+"\">\n<title>Lain</title>\n</tv>\n")}){
   java.nio.file.Files.write(temp.toPath(),bad);
   assert !Guide.install(temp,cache,now);
   assert java.util.Arrays.equals(java.nio.file.Files.readAllBytes(cache.toPath()),good)&&Guide.at("tv1",Guide.utc(now)).equals("Berita");
  }
  temp.delete();cache.delete();dir.delete();
  System.out.println("PASS damaged, truncated, incomplete XML or empty guide downloads keep the last good cache");
 }
}
