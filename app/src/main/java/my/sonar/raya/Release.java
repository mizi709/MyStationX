package my.sonar.raya;

import org.json.JSONObject;
import java.io.*;
import java.security.*;

final class Release {
 static final String ID="my.sonar.raya.direct.test";
 static final String ROOT="https://raw.githubusercontent.com/mizi709/MyStationX/updates/";
 static final int LIMIT=48*1024*1024;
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
 static boolean automatic(int mode,boolean allowed,boolean active,boolean supported,boolean attempted){
  return mode==2&&allowed&&!active&&supported&&!attempted;
 }
}
