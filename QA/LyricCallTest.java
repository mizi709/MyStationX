package my.sonar.raya;
import java.io.*;import java.net.*;import java.util.concurrent.atomic.*;
/** LyricCall over a real secure connection to a server of our own, with a certificate made on the spot. Not under Robolectric, which replaces Java's TLS. */
public class LyricCallTest{
 static void yes(boolean b){if(!b)throw new AssertionError();}
 static void same(int a,int b){if(a!=b)throw new AssertionError("expected "+a+" but was "+b);}
 static void fail(){throw new AssertionError("answered");}
 public static void main(String[] args)throws Exception{
  File store=File.createTempFile("lyrics",".p12");yes(store.delete());
  Process p=new ProcessBuilder(System.getProperty("java.home")+"/bin/keytool","-genkeypair","-keyalg","RSA","-alias","a","-dname","CN=127.0.0.1","-ext","san=ip:127.0.0.1","-storetype","PKCS12","-keystore",store.getPath(),"-storepass","for-this-test","-validity","2").redirectErrorStream(true).start();
  while(p.getInputStream().read()>=0);same(0,p.waitFor());
  java.security.KeyStore own=java.security.KeyStore.getInstance("PKCS12"),known=java.security.KeyStore.getInstance("PKCS12");char[] word="for-this-test".toCharArray();
  try(InputStream f=new FileInputStream(store)){own.load(f,word);}yes(store.delete());known.load(null,null);known.setCertificateEntry("a",own.getCertificate("a"));
  javax.net.ssl.KeyManagerFactory keys=javax.net.ssl.KeyManagerFactory.getInstance("SunX509");keys.init(own,word);javax.net.ssl.TrustManagerFactory trust=javax.net.ssl.TrustManagerFactory.getInstance("PKIX","SunJSSE");trust.init(known);
  javax.net.ssl.SSLContext tls=javax.net.ssl.SSLContext.getInstance("TLS","SunJSSE");tls.init(keys.getKeyManagers(),trust.getTrustManagers(),null);
  javax.net.ssl.SSLSocketFactory was=javax.net.ssl.HttpsURLConnection.getDefaultSSLSocketFactory();
  AtomicInteger asked=new AtomicInteger();AtomicBoolean stall=new AtomicBoolean();
  try(ServerSocket server=tls.getServerSocketFactory().createServerSocket(0,50,InetAddress.getByName("127.0.0.1"))){
   javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(tls.getSocketFactory());
   Thread t=new Thread(()->{try{while(true){Socket c=server.accept();new Thread(()->{try(Socket x=c){
    if(x.getInputStream().read(new byte[4096])<=0)return;asked.incrementAndGet();while(stall.get())Thread.sleep(20);
    x.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 1\r\nConnection: close\r\n\r\nx".getBytes());
   }catch(Exception gone){}}).start();}}catch(IOException end){}});t.setDaemon(true);t.start();
   String url="https://127.0.0.1:"+server.getLocalPort()+"/";int[] checks={0};
   LyricCall fine=new LyricCall(()->{checks[0]++;return true;});same(200,fine.get(url,3000));fine.done();same(1,asked.get());same(3,checks[0]);
   // cancel() comes right after each permission has been given, the last one just before the request is written.
   for(int at=1;at<=3;at++)for(int i=0;i<15;i++){
    int[] n={0};int when=at;LyricCall[] c={null};c[0]=new LyricCall(()->{if(++n[0]==when)c[0].cancel();return true;});
    try{c[0].get(url,3000);fail();}catch(IOException expected){}
   }
   Thread.sleep(300);same(1,asked.get());
   // From another thread while the answer is awaited: it ends at once, and trying the same connection again sends nothing.
   stall.set(true);LyricCall c=new LyricCall(()->true);AtomicReference<Exception> end=new AtomicReference<>();Thread w=new Thread(()->{try{c.get(url,20000);}catch(Exception e){end.set(e);}});w.start();
   for(int i=0;i<300&&asked.get()<2;i++)Thread.sleep(10);same(2,asked.get());HttpURLConnection h=c.h;c.cancel();w.join(3000);yes(!w.isAlive());yes(end.get()!=null);
   stall.set(false);try{h.getResponseCode();fail();}catch(IOException expected){}Thread.sleep(200);same(2,asked.get());
  }finally{javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(was);}
  System.out.println("PASS lyric look-up: nothing is written over https once cancel() has returned, 45 times");System.exit(0);
 }
}
