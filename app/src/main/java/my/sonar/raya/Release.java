package my.sonar.raya;

import org.json.JSONObject;
import java.io.*;
import java.security.*;

final class Release {
 static final String ID="my.mystationx.app";
 // stable.json serves this package. latest.json stays as is for the retired my.sonar.raya.direct.test app.
 static final String ROOT="https://raw.githubusercontent.com/mizi709/MyStationX/updates/";
 static final int LIMIT=48*1024*1024;
 static final String API="https://api.github.com/repos/mizi709/MyStationX/contents/stable.json?ref=updates";
 static String endpoint(boolean api,long now){
  return api?API+"&check="+now:ROOT+"stable.json?slot="+(now/ACTIVE);
 }
 interface Source { String read(String url)throws Exception; }
 static String valid(Source source,String url){
  try{
   String body=source.read(url);
   if(body==null||body.length()>8192)return null;
   new Release(body);
   return body;
  }catch(Exception unavailable){return null;}
 }
 static final class Probe{
  final String body;
  final boolean confirmed;
  Probe(String body,boolean confirmed){this.body=body;this.confirmed=confirmed;}
  boolean upgrade(int local)throws Exception{return body!=null&&new Release(body).code>local;}
 }
 static Probe probe(Source source,long now,int local,String pending,boolean manual)throws Exception{
  String api=valid(source,endpoint(true,now));
  int code=api==null?-1:new Release(api).code;
  boolean fallback=code<local||(manual&&code==local);
  String raw=fallback?valid(source,endpoint(false,now)):null;
  return new Probe(newest(newest(api,raw),pending),code>=local);
 }
 static String newest(String first,String second)throws Exception{
  if(second==null||second.isEmpty())return first;
  Release b;
  try{b=new Release(second);}catch(Exception invalid){return first;}
  if(first==null)return second;
  Release a=new Release(first);
  if(a.code==b.code&&!a.hash.equals(b.hash))throw new IOException("Release conflict");
  return a.code>=b.code?first:second;
 }
 final String name,hash;
 final int code;
 final long bytes;
 Release(String json)throws Exception{
  JSONObject m=new JSONObject(json);
  name=m.getString("versionName");hash=m.getString("sha256");
  code=m.getInt("versionCode");bytes=m.getLong("bytes");
  if(!ID.equals(m.getString("applicationId"))||code<1||bytes<1||bytes>LIMIT||
     !name.matches("[0-9]{1,4}([.][0-9]{1,4}){2}")||!hash.matches("[0-9a-f]{64}"))throw new IOException("Invalid release");
 }
 String url(){return ROOT+"MyStationX-"+name+".apk";}
 static boolean accepts(String pkg,long version,String label,String expectedLabel,int expectedCode,long installed,byte[] signer,byte[] local){
  return ID.equals(pkg)&&version==expectedCode&&version>installed&&expectedLabel.equals(label)&&
      signer!=null&&local!=null&&local.length>0&&MessageDigest.isEqual(signer,local);
 }
 void copy(InputStream in,OutputStream out)throws Exception{
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  byte[] buf=new byte[32768];long count=0;
  for(int n;(n=in.read(buf))!=-1;){
   if(Thread.currentThread().isInterrupted()||(count+=n)>bytes)throw new IOException("Size or cancellation");
   md.update(buf,0,n);if(out!=null)out.write(buf,0,n);
  }
  if(count!=bytes)throw new IOException("Incomplete");
  StringBuilder h=new StringBuilder();
  for(byte b:md.digest())h.append(Integer.toHexString((b&255)|256).substring(1));
  if(!hash.contentEquals(h))throw new IOException("Digest");
 }
 static final long ACTIVE=3600000L, BACKGROUND=ACTIVE, LATER=86400000L;
 static boolean due(long last,long now){return last<=0||now<last||now-last>=ACTIVE;}
 static boolean remind(int latest,int seen,long when,long now){
  return latest>0&&(latest!=seen||now<when||now-when>=LATER);
 }
 static boolean consent(int code,String hash,int selected,String approved,long start,long now){
  return code>0&&code==selected&&hash.equals(approved)&&start>0&&now>=start&&now-start<=600000L;
 }
}
