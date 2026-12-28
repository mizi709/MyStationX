package my.sonar.raya;
import android.content.Context;
import android.widget.LinearLayout;
import androidx.media3.exoplayer.audio.AudioSink;
/** Features under test live in src/debug only. The app people install has none of them: every hook here does nothing. */
final class Trial {
 static final class Page {void start(){} void stop(){}}
 static AudioSink sink(Context c,AudioSink s){return s;}
 void start(Audio a){}
 static Page page(Ambient a,LinearLayout content,LinearLayout info,boolean landscape,boolean low){return new Page();}
 static void options(Options o){}
}
