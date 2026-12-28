package my.sonar.raya;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.*;
/**
 * One look-up that can be called off. HttpURLConnection connects again by itself after disconnect(), so that alone stops
 * nothing. Here every secure socket is made through this class: once called off, the ones there are get closed and no
 * new one is made, so no request can leave any more.
 */
final class LyricCall {
 interface Allowed {boolean yes();}
 private final Allowed allowed;private final List<Socket> sockets=new ArrayList<>();private boolean off;
 volatile HttpURLConnection h;
 LyricCall(Allowed a){allowed=a;}
 /** Asks, and gives the status code. The rest of the answer is in h. */
 int get(String url,int read)throws IOException{
  check();HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();h=c;
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(read);c.setRequestProperty("Connection","close");
  c.setRequestProperty("User-Agent","MyStationX (https://github.com/mizi709/MyStationX)");
  if(c instanceof HttpsURLConnection)((HttpsURLConnection)c).setSSLSocketFactory(new Sockets(((HttpsURLConnection)c).getSSLSocketFactory()));
  c.connect();check();return c.getResponseCode();
 }
 synchronized void check()throws IOException{if(off||!allowed.yes())throw new IOException("called off");}
 void done(){HttpURLConnection c=h;h=null;if(c!=null)c.disconnect();}
 /** Any thread, and it never waits. Closing a socket counts as network use, which Android forbids on the main thread. */
 synchronized void cancel(){
  if(off)return;off=true;HttpURLConnection c=h;List<Socket> all=new ArrayList<>(sockets);
  if(c!=null)new Thread(()->{for(Socket s:all)try{s.close();}catch(IOException gone){}c.disconnect();},"lyrics-stop").start();
 }
 private synchronized Socket keep(Socket s)throws IOException{
  if(off){s.close();throw new IOException("called off");}sockets.add(s);return s;
 }
 private final class Sockets extends SSLSocketFactory {
  private final SSLSocketFactory real;Sockets(SSLSocketFactory f){real=f;}
  @Override public String[] getDefaultCipherSuites(){return real.getDefaultCipherSuites();}
  @Override public String[] getSupportedCipherSuites(){return real.getSupportedCipherSuites();}
  @Override public Socket createSocket()throws IOException{check();return keep(real.createSocket());}
  @Override public Socket createSocket(Socket s,String host,int port,boolean close)throws IOException{check();keep(s);return keep(real.createSocket(s,host,port,close));}
  @Override public Socket createSocket(String host,int port)throws IOException{check();return keep(real.createSocket(host,port));}
  @Override public Socket createSocket(String host,int port,InetAddress from,int local)throws IOException{check();return keep(real.createSocket(host,port,from,local));}
  @Override public Socket createSocket(InetAddress host,int port)throws IOException{check();return keep(real.createSocket(host,port));}
  @Override public Socket createSocket(InetAddress host,int port,InetAddress from,int local)throws IOException{check();return keep(real.createSocket(host,port,from,local));}
 }
}
