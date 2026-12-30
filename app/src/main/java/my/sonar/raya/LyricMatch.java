package my.sonar.raya;
import java.text.Normalizer;
import java.util.*;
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
    /** A title in one spelling: stations write "Nite" and "TGIF" where the catalogue has "Night" and "T.G.I.F." Only how a word is spelled, never which words there are. */
    static String titleKey(String s){
        String[] all=normalize(s).split(" ");StringBuilder b=new StringBuilder();
        for(int i=0;i<all.length;){
            int z=i;while(z<all.length&&all[z].length()==1&&all[z].charAt(0)>='a'&&all[z].charAt(0)<='z')z++;
            if(b.length()>0)b.append(' ');
            if(z-i>2)while(i<z)b.append(all[i++]);     // three letters or more, so that "U & I" is not "UI"
            else{String w=all[i++];b.append(w.equals("nite")?"night":w.equals("tonite")?"tonight":w.equals("thru")?"through":w);}
        }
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
