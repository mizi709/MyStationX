package my.sonar.raya;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
/** Host integration test. Only reads public release metadata via curl. */
public final class AutoProbe {
 static String fetch(String url)throws Exception{
  System.out.println("GET "+url);
  Process p=new ProcessBuilder("curl","--max-time","25","--max-filesize","8192","-fsS","-H","Cache-Control: no-cache","-H","Accept-Encoding: identity","-H","User-Agent: MyStationX-Android","-H","Accept: application/vnd.github.raw+json",url).redirectError(ProcessBuilder.Redirect.INHERIT).start();
  String body=new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
  if(p.waitFor()!=0)throw new java.io.IOException();
  return body;
 }
 public static void main(String[] args)throws Exception{
  int local=Integer.parseInt(args[0]),expected=Integer.parseInt(args[1]);
  long last=0;
  for(int tick=0;tick<2;tick++){
   long now=System.currentTimeMillis();
   while(!Release.due(last,now)){
    Thread.sleep(Math.max(1,Release.ACTIVE-(now-last)));now=System.currentTimeMillis();
   }
   System.out.println(Instant.ofEpochMilli(now)+" auto tick "+tick+" interval="+(last==0?0:now-last));
   last=now;
   Release.Probe result=Release.probe(AutoProbe::fetch,now,local,"",false);
   Release remote=new Release(result.body);
   System.out.println("local="+local+" remote="+remote.name+" code="+remote.code+" upgrade="+result.upgrade(local)+" apiConfirmed="+result.confirmed);
   if(tick==1&&(!result.upgrade(local)||remote.code!=expected||!result.confirmed))throw new AssertionError();
  }
  System.out.println("PASS scheduled live API upgrade without manual check");
 }
}
