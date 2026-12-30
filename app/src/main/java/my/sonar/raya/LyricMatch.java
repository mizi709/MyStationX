package my.sonar.raya;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
/** Names only. That they match proves neither which recording is on air nor any right to its lyrics. */
final class LyricMatch {
    /** Longest song, in milliseconds. */
    static final long MAX=900000;
    public static final class Summary {
        public final long id,durationMs; public final String artist,title,album;public final boolean synced,instrumental;
        public Summary(long id,String artist,String title,String album,long durationMs,boolean synced,boolean instrumental){
            this.id=id;this.artist=artist;this.title=title;this.album=album;this.durationMs=durationMs;
            this.synced=synced;this.instrumental=instrumental;
        }
    }
    static String normalize(String s){
        if(s==null)return "";
        String all=Normalizer.normalize(s,Normalizer.Form.NFKD).toLowerCase(Locale.ROOT).trim();
        // Stations drop accents: Senorita is Señorita. Only on Latin letters.
        all=Normalizer.normalize(all.replaceAll("([a-z])\\p{Mn}+","$1"),Normalizer.Form.NFKC);
        // Marks are letters' vowels in Tamil, Hindi or Thai. Titles made of symbols only keep them.
        String words=all.replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();
        return words.isEmpty()?all:words;
    }
    /** Audited explicit alias; a name match is still not a recording/version match. */
    static String artistKey(String s){String n=normalize(s);return n.equals("uk s")||n.equals("u k s")||n.equals("uks")?"ukays":n;}
    private static final Pattern DOTTED=Pattern.compile("(?<![\\p{L}\\p{N}.])(?:\\p{L}\\.){2,}(?:\\p{L}(?![\\p{L}\\p{N}]))?");
    /** A title in one spelling: stations write "Nite" and "TGIF" where the catalogue has "Night" and "T.G.I.F." Only how a word is spelled, never which words there are: letters are one word only with a full stop after each. */
    static String titleKey(String s){
        if(s==null)return "";
        Matcher m=DOTTED.matcher(s);StringBuffer in=new StringBuffer();while(m.find())m.appendReplacement(in,m.group().replace(".","")+" ");m.appendTail(in);
        StringBuilder b=new StringBuilder();
        for(String w:normalize(in.toString()).split(" ")){if(b.length()>0)b.append(' ');b.append(w.equals("nite")?"night":w.equals("tonite")?"tonight":w.equals("thru")?"through":w);}
        return b.toString();
    }
    private static final Set<String> VERSIONS=new HashSet<>(Arrays.asList("live","concert","konsert","unplugged","acoustic","akustik",
        "remix","cover","reprise","karaoke","instrumental","demo","nightcore","slowed","sped"));
    /** What kind of version the title and album name together. Rows often say "live" in the album only. */
    private static Set<String> version(String title,String album){
        Set<String> out=new HashSet<>(Arrays.asList((normalize(title)+" "+normalize(album)).split(" ")));out.retainAll(VERSIONS);return out;
    }
    /** The same artist and title, and the same kind of version. */
    static boolean same(String artist,String title,Summary x){
        String t=normalize(title);
        if(x.id<=0||x.instrumental||!x.synced||x.durationMs<30000||x.durationMs>MAX)return false;
        return !t.isEmpty()&&!normalize(artist).isEmpty()&&titleKey(title).equals(titleKey(x.title))&&artistKey(artist).equals(artistKey(x.artist))&&version(title,"").equals(version(x.title,x.album));
    }
}
