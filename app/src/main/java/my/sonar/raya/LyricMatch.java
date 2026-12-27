package my.sonar.raya;
import java.text.Normalizer;
import java.util.*;
/** Metadata only. A matching summary is not a proof of recording identity or lyric rights. */
final class LyricMatch {
    public static final class Summary {
        public final long id,durationMs; public final String artist,title,album;public final boolean synced,wordSync,instrumental;
        public Summary(long id,String artist,String title,String album,long durationMs,boolean synced,boolean wordSync,boolean instrumental){
            this.id=id;this.artist=artist;this.title=title;this.album=album;this.durationMs=durationMs;
            this.synced=synced;this.wordSync=wordSync;this.instrumental=instrumental;
        }
    }
    private static String normalize(String s){
        if(s==null)return "";
        String all=Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).trim();
        // Marks are letters' vowels in Tamil, Hindi or Thai. Titles made of symbols only keep them.
        String words=all.replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();
        return words.isEmpty()?all:words;
    }
    private static final Set<String> VERSIONS=new HashSet<>(Arrays.asList("live","concert","konsert","unplugged","acoustic","akustik",
        "remix","karaoke","instrumental","demo","nightcore","slowed","sped"));
    /** What kind of version the title and album name together. Rows often say "live" in the album only. */
    private static Set<String> version(String title,String album){
        Set<String> out=new HashSet<>(Arrays.asList((normalize(title)+" "+normalize(album)).split(" ")));out.retainAll(VERSIONS);return out;
    }
    /** The same artist and title, and the same kind of version. */
    static boolean same(String artist,String title,Summary x){
        String t=normalize(title);
        return !t.isEmpty()&&t.equals(normalize(x.title))&&normalize(artist).equals(normalize(x.artist))&&version(title,"").equals(version(x.title,x.album));
    }
    /** Preserve edition qualifiers (live/remix/acoustic). Do not strip them to inflate coverage. */
    public static List<Summary> candidates(String artist,String title,String album,long durationMs,List<Summary> rows){
        String a=normalize(artist),t=normalize(title),b=normalize(album);
        if(a.isEmpty()||t.isEmpty()||durationMs<=0||durationMs>3600000L||rows==null)return Collections.emptyList();
        List<Summary> out=new ArrayList<>();
        for(Summary x:rows){
            if(x==null||x.id<=0||x.instrumental||!x.synced||x.durationMs<=0||x.durationMs>3600000L)continue;
            if(!a.equals(normalize(x.artist))||!t.equals(normalize(x.title))||Math.abs(durationMs-x.durationMs)>2000)continue;
            if(!version(title,album).equals(version(x.title,x.album)))continue;
            out.add(x);
        }
        // Prefer exact album, then duration; word timings are NOT proof of the version.
        Collections.sort(out,(x,y)->{
            int ax=!b.isEmpty()&&b.equals(normalize(x.album))?0:1;
            int ay=!b.isEmpty()&&b.equals(normalize(y.album))?0:1;
            if(ax!=ay)return Integer.compare(ax,ay);
            int c=Long.compare(Math.abs(durationMs-x.durationMs),Math.abs(durationMs-y.durationMs));
            return c!=0?c:Long.compare(x.id,y.id);
        });
        return Collections.unmodifiableList(out);
    }
}
