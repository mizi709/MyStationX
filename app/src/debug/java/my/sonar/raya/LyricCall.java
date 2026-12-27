package my.sonar.raya;
import java.io.IOException;
import java.net.*;
/** One look-up that can be called off. After that it starts no request, and one under way is cut. */
final class LyricCall {
 interface Allowed {boolean yes();}
 private final Allowed allowed;private boolean off;private HttpURLConnection h;
 LyricCall(Allowed a){allowed=a;}
 synchronized HttpURLConnection get(String url,int read)throws IOException{
  check();h=(HttpURLConnection)new URL(url).openConnection();
  h.setInstanceFollowRedirects(false);h.setConnectTimeout(8000);h.setReadTimeout(read);
  h.setRequestProperty("User-Agent","MyStationX (https://github.com/mizi709/MyStationX)");return h;
 }
 synchronized void check()throws IOException{if(off||!allowed.yes())throw new IOException("called off");}
 synchronized void done(){if(h!=null)h.disconnect();h=null;}
 /** Any thread. Closing a socket counts as network use, which Android forbids on the main thread. */
 synchronized void cancel(){off=true;HttpURLConnection x=h;if(x!=null)new Thread(x::disconnect,"lyrics-stop").start();}
}
