package my.sonar.raya;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import org.json.JSONObject;
public final class UpdateTest {
 static void reject(String s)throws Exception{
  try{new Release(s);throw new AssertionError("expected rejection");}catch(IOException ok){}
 }
 static void invalid(Release r,byte[] bytes)throws Exception{
  try{r.copy(new ByteArrayInputStream(bytes),null);throw new AssertionError("expected digest failure");}catch(IOException ok){}
 }
 public static void main(String[] args)throws Exception{
  if(args.length==2){
   Release actual=new Release(Files.readString(Path.of(args[0])));
   try(InputStream stream=Files.newInputStream(Path.of(args[1]))){actual.copy(stream,null);}
   System.out.println("PASS public GitHub download "+actual.name+" • "+actual.bytes);
   return;
  }
  JSONObject v=new JSONObject().put("versionName","0.7.1").put("versionCode",12).put("applicationId",Release.ID).put("bytes",3)
   .put("sha256","ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
  Release r=new Release(v.toString());
  assert r.url().equals("https://raw.githubusercontent.com/mizi709/MyStationX/updates/MyStationX-0.7.1.apk");
  reject(new JSONObject(v.toString()).put("versionName","../test").toString());
  reject(new JSONObject(v.toString()).put("applicationId","other").toString());
  reject(new JSONObject(v.toString()).put("bytes",Release.LIMIT+1).toString());
  reject(new JSONObject(v.toString()).put("sha256","bad").toString());
  System.out.println("PASS fixed HTTPS origin, invalid path, wrong package, excessive size and digest format");
  ByteArrayOutputStream copy=new ByteArrayOutputStream();
  r.copy(new ByteArrayInputStream("abc".getBytes()),copy);assert copy.toString().equals("abc");
  invalid(r,"abd".getBytes());invalid(r,"ab".getBytes());invalid(r,"abcd".getBytes());
  System.out.println("PASS intact, corrupt, truncated and oversized payload");
  byte[] a={1,2},b={2,3};
  assert Release.accepts(Release.ID,12,"0.7.1",r.name,r.code,11,a,a);
  assert !Release.accepts(Release.ID,12,"0.7.1",r.name,r.code,11,a,b);
  assert !Release.accepts("other",12,"0.7.1",r.name,r.code,11,a,a);
  assert !Release.accepts(Release.ID,12,"0.7.1",r.name,r.code,12,a,a);
  assert !Release.accepts(Release.ID,12,"0.7.1",r.name,r.code,13,a,a);
  assert !Release.accepts(Release.ID,12,"0.7.0",r.name,r.code,11,a,a);
  System.out.println("PASS signer check, package, version consistency, duplicate and downgrade guards");
  long t=1700000000000L;
  String old=v.toString();
  String newer=new JSONObject(old).put("versionCode",15).put("versionName","0.7.4").toString();
  java.util.List<String> calls=new java.util.ArrayList<>();
  Release.Probe ready=Release.probe(url->{calls.add(url);return url.startsWith(Release.API)?newer:old;},t,12,"",false);
  assert ready.confirmed&&ready.upgrade(12)&&ready.body.equals(newer)&&calls.size()==1&&calls.get(0).startsWith(Release.API);
  System.out.println("PASS automatic API-first detects newer release without consulting stale Raw");
  for(String bad:new String[]{"403","429","timeout","bad","wrong","older"}){
   calls.clear();
   Release.Probe backup=Release.probe(url->{
    calls.add(url);
    if(url.startsWith(Release.ROOT))return newer;
    if(bad.equals("bad"))return "{";
    if(bad.equals("older"))return old;
    if(bad.equals("wrong"))return new JSONObject(newer).put("applicationId","other").toString();
    throw new IOException(bad);
   },t,13,"",false);
   assert !backup.confirmed&&backup.upgrade(13)&&calls.size()==2&&calls.get(0).startsWith(Release.API)&&calls.get(1).startsWith(Release.ROOT);
  }
  System.out.println("PASS automatic Raw fallback on API rate limits, timeout, malformed, wrong package or older feed");
  calls.clear();
  Release.Probe same=Release.probe(url->{calls.add(url);return old;},t,12,"",false);
  assert same.confirmed&&!same.upgrade(12)&&calls.size()==1;
  assert Release.probe(url->null,t,12,newer,false).upgrade(12);
  assert !Release.probe(url->null,t,12,"",false).upgrade(12);
  assert Release.probe(url->url.startsWith(Release.API)?old:newer,t,12,"",true).upgrade(12);
  System.out.println("PASS equal version, pending update retention, offline and manual cross-check");
  assert Release.newest(old,newer).equals(newer)&&Release.newest(newer,old).equals(newer);
  assert Release.newest(Release.newest(old,old),newer).equals(newer);
  System.out.println("PASS newer pending or network release wins over stale feed");
  assert Release.newest(null,newer).equals(newer)&&Release.newest(newer,null).equals(newer);
  assert Release.newest(newer,"bad").equals(newer)&&Release.newest(null,"bad")==null;
  try{Release.newest(newer,new JSONObject(newer).put("sha256",r.hash.replace('a','b')).toString());throw new AssertionError();}catch(IOException expected){}
  System.out.println("PASS unavailable primary, malformed cache and conflicting same-code digest");
  assert Release.endpoint(true,t).startsWith(Release.API+"&check=");
  assert !Release.endpoint(true,t).equals(Release.endpoint(true,t+1));
  assert Release.endpoint(false,t).startsWith(Release.ROOT+"latest.json?slot=");
  assert !Release.endpoint(false,t).equals(Release.endpoint(false,t+Release.ACTIVE));
  System.out.println("PASS unique API probes and five-minute backup URL rotation");
  assert Release.due(0,t)&&!Release.due(t,t+299999)&&Release.due(t,t+300000)&&Release.due(t,t-1);
  assert Release.BACKGROUND==900000;
  System.out.println("PASS active 5-minute gate, cold start, clock correction and 15-minute periodic fallback");
  assert !Release.remind(13,13,t,t+300000)&&!Release.remind(13,13,t,t+86399999);
  assert Release.remind(13,13,t,t+86400000)&&Release.remind(14,13,t,t+1);
  System.out.println("PASS Later suppresses the same version for 24h without hiding the next release");
  assert Release.consent(13,"a",13,"a",t,t+2000);
  assert !Release.consent(14,"a",13,"a",t,t+2000)&&!Release.consent(13,"b",13,"a",t,t+2000);
  assert !Release.consent(13,"a",13,"a",t,t+600001)&&!Release.consent(13,"a",13,"a",t,t-1);
  System.out.println("PASS consent bound to selected version, hash and ten-minute permission return window");
 }
}
