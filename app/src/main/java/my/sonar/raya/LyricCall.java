package my.sonar.raya;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.*;
/**
 * One look-up that can be called off. The secure connection is laid over a plain socket that this class holds, and cancel()
 * closes that socket before it returns. So whatever the other thread is about to do, no more of the request can be written,
 * and HttpURLConnection's own second try gets no socket. Only what had left before cancel() may still be answered.
 * Called off while it is still connecting, the plain connection may yet be made and closed, but nothing is asked over it.
 */
final class LyricCall {
 interface Allowed {boolean yes();}
 private final Allowed allowed;private final List<Socket> sockets=new ArrayList<>();private boolean off;
 volatile HttpURLConnection h;
 volatile String detail="Connecting";
 LyricCall(Allowed a){allowed=a;}
 /** Asks, and gives the status code. The rest of the answer is in h. */
 int get(String url,int read)throws IOException{return get(url,read,false);}
 /** The same for a radio stream that also gives the names of its songs. */
 int icy(String url,int read)throws IOException{return get(url,read,true);}
 private int get(String url,int read,boolean names)throws IOException{
  check();HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();h=c;
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(read);c.setRequestProperty("Connection","close");
  c.setRequestProperty("User-Agent","MyStationX (https://github.com/mizi709/MyStationX)");
  if(names)c.setRequestProperty("Icy-MetaData","1");
  if(c instanceof HttpsURLConnection)((HttpsURLConnection)c).setSSLSocketFactory(new Sockets(((HttpsURLConnection)c).getSSLSocketFactory()));
  try{c.connect();check();return c.getResponseCode();}
  catch(RuntimeException e){throw new IOException(e);} // HttpURLConnection stumbles when it is cut in the middle
 }
 synchronized void check()throws IOException{if(off||!allowed.yes())throw new IOException("called off");}
 /** One request is over, for another may follow. Nothing of it is kept. */
 void done(){
  HttpURLConnection c=h;h=null;if(c!=null)c.disconnect();
  synchronized(this){for(Socket s:sockets)try{s.close();}catch(IOException gone){}sockets.clear();}
 }
 synchronized int kept(){return sockets.size();}
 /**
  * Any thread. Closing a plain socket neither waits nor counts as network use on Android; closing the secure one over it
  * does, so tidying up is left to the thread that asked, or to a short one for a connection without a socket of ours.
  */
 synchronized void cancel(){
  if(off)return;off=true;for(Socket s:sockets)try{s.close();}catch(IOException gone){}
  HttpURLConnection c=h;if(c!=null&&sockets.isEmpty())new Thread(c::disconnect,"lyrics-stop").start();
 }
 private synchronized void keep(Socket s)throws IOException{
  if(off||!allowed.yes()||off){s.close();throw new IOException("called off");}sockets.add(s);
 }
 /** Only over a plain socket: createSocket() without one says so, and HttpsURLConnection then brings its own. */
 private final class Sockets extends SSLSocketFactory {
  private final SSLSocketFactory real;Sockets(SSLSocketFactory f){real=f;}
  @Override public String[] getDefaultCipherSuites(){return real.getDefaultCipherSuites();}
  @Override public String[] getSupportedCipherSuites(){return real.getSupportedCipherSuites();}
  @Override public Socket createSocket(Socket s,String host,int port,boolean close)throws IOException{keep(s);return real.createSocket(s,host,port,true);}
  @Override public Socket createSocket(String host,int port)throws IOException{throw new SocketException("not used");}
  @Override public Socket createSocket(String host,int port,InetAddress from,int local)throws IOException{throw new SocketException("not used");}
  @Override public Socket createSocket(InetAddress host,int port)throws IOException{throw new SocketException("not used");}
  @Override public Socket createSocket(InetAddress host,int port,InetAddress from,int local)throws IOException{throw new SocketException("not used");}
 }
}
