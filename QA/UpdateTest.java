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
  for(int mode=0;mode<3;mode++)for(int i=0;i<16;i++)
   assert Release.automatic(mode,(i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0)==(mode==2&&i==5);
  System.out.println("PASS 48 update policy combinations including active playback, consent and repeat attempts");
 }
}
