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
  // 4 pm in Malaysia is 08:00 UTC. The guide as epg.pw writes it says 06:00 +0000 for the breakfast show; one that is right says 22:00.
  long four=1798617600000L;String head="<channel id=\"9\">\n<display-name>MIX FM</display-name>\n<channel id=\"8\">\n<display-name>TV3</display-name>\n<channel id=\"7\">\n<display-name>ERA FM</display-name>\n";
  for(int off:new int[]{0,8,0}){
   StringBuilder s=new StringBuilder(head);
   for(int d=0;d<3;d++)for(String[] p:new String[][]{{"9","6","10","MIX Breakfast with Aishah"},{"7","6","10","3 Pagi Era"},{"8","20","21","Buletin Utama"},{"9","10","15","MIX Days"},{"9","15","20","MIX Drive"},{"8","16","17","Kartun"},{"8","0","1","Nightline"}}){
    long day=1798588800000L+(d-1)*86400000L-off*hour;
    s.append("<programme channel=\""+p[0]+"\" start=\""+Guide.utc(day+Long.parseLong(p[1])*hour)+"\" stop=\""+Guide.utc(day+Long.parseLong(p[2])*hour)+"\">\n<title>"+p[3]+"</title>\n</programme>\n");
   }
   java.nio.file.Files.write(temp.toPath(),gzip(s+"</tv>\n"));assert Guide.install(temp,cache,four);
   for(Object[] q:new Object[][]{{"mix",0,"MIX Drive"},{"tv3",0,"Kartun"},{"mix",1,"MIX Drive"}})
    assert Guide.at((String)q[0],Guide.utc(four+(Integer)q[1]*hour+Guide.ahead)).equals(q[2]):off+" "+q[0]+" "+q[1]+" "+Guide.at((String)q[0],Guide.utc(four+Guide.ahead));
   assert Guide.ahead==(off==0?Guide.MALAYSIA:0):"offset "+off+" ahead "+Guide.ahead;
  }
  // Dot's case: a right UTC guide with morning repeats in the afternoon must not move the TV by eight hours.
  StringBuilder r=new StringBuilder(head);
  for(String[] p:new String[][]{{"9","20261230220000","20261231020000","MIX Breakfast with Aishah"},{"9","20261230060000","20261230070000","MIX Breakfast with Aishah"},{"7","20261230060000","20261230070000","3 Pagi Era"},{"7","20261230070000","20261230080000","Best of Morning"},{"8","20261230080000","20261230090000","Actual TV"},{"8","20261230160000","20261230170000","Late TV"}})
   r.append("<programme channel=\""+p[0]+"\" start=\""+p[1]+" +0000\" stop=\""+p[2]+" +0000\">\n<title>"+p[3]+"</title>\n</programme>\n");
  java.nio.file.Files.write(temp.toPath(),gzip(r+"</tv>\n"));assert Guide.install(temp,cache,four);
  assert Guide.ahead==0&&Guide.at("tv3",Guide.utc(four+Guide.ahead)).equals("Actual TV"):Guide.ahead;
  assert Guide.says("mix","20261230060000 +0000","MIX Breakfast with Aishah")==1&&Guide.says("mix","20270103220000 +0000","MIX Breakfast with Aishah")==2; // Monday six here
  assert Guide.says("mix","20270102060000 +0000","MIX Breakfast with Aishah")==0&&Guide.says("mix","20261230060000 +0000","Best of MIX Breakfast with Aishah")==0&&Guide.says("tv3","20261230140000 +0000","Buletin Utama")==0&&Guide.says("tv3","20261230120000 +0000","(L) Buletin Utama")==2;
  java.util.Map<String,Integer> say=new java.util.HashMap<>();say.put("mix",1);say.put("era",1);assert Guide.ahead(say)==0;say.put("hitz",3);assert Guide.ahead(say)==0;say.put("lite",1);assert Guide.ahead(say)==Guide.MALAYSIA;say.put("tv1",2);assert Guide.ahead(say)==0;
  System.out.println("PASS Malaysian time that calls itself UTC is read as Malaysian time, and real UTC as UTC");
  temp.delete();cache.delete();dir.delete();
  System.out.println("PASS damaged, truncated, incomplete XML or empty guide downloads keep the last good cache");
 }
}
