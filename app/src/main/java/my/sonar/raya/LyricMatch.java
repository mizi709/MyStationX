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
    private static final Set<String> TITLES=new HashSet<>(Arrays.asList("dato","datuk","datin","allahyarham","allahyarhamah","arwah")),JOIN=new HashSet<>(Arrays.asList("and","dan","n"));
    /** The name without what one writes and another leaves out: "Dato' Sri Siti Nurhaliza", "Wali Band", "The Script", "Kumpulan Damasutra". Never without anything left. */
    static String bareArtist(String s){
        List<String> w=new ArrayList<>(Arrays.asList(artistKey(s).split(" ")));
        if(w.size()>2&&(w.get(0).equals("tan")||w.get(0).equals("puan"))&&(w.get(1).equals("sri")||w.get(1).equals("seri"))){w.remove(0);w.remove(0);}
        while(w.size()>1&&TITLES.contains(w.get(0))){w.remove(0);if(w.size()>1&&(w.get(0).equals("sri")||w.get(0).equals("seri")||w.get(0).equals("dr")))w.remove(0);}
        if(w.size()>1&&(w.get(0).equals("the")||w.get(0).equals("kumpulan")))w.remove(0);
        if(w.size()>1&&w.get(w.size()-1).equals("band"))w.remove(w.size()-1);
        return String.join(" ",w);
    }
    /** For comparing only: where words end differs ("X-Ray", "XRay", "Can't", "Cant"), "&" may be written out, and Malay titles have "buat" for "untuk" and "ks" for "x". */
    static String tight(String key){
        StringBuilder b=new StringBuilder();for(String w:key.split(" "))if(!JOIN.contains(w))b.append(w.equals("buat")?"untuk":w.replace("x","ks"));
        return b.length()==0?key.replace(" ",""):b.toString();
    }
    /** One letter wrong, missing or too many in a name of ten or more, two from twenty on. Never a figure: "Part 2" is another song. */
    static boolean typo(String a,String b){
        int n=Math.min(a.length(),b.length()),most=n<10?0:n<20?1:2;
        if(a.equals(b))return true;if(Math.abs(a.length()-b.length())>most||!a.replaceAll("\\P{Nd}","").equals(b.replaceAll("\\P{Nd}","")))return false;
        int[] d=new int[b.length()+1];for(int k=0;k<d.length;k++)d[k]=k;
        for(int i=1;i<=a.length();i++){int old=d[0];d[0]=i;for(int k=1;k<d.length;k++){int x=Math.min(Math.min(d[k],d[k-1])+1,old+(a.charAt(i-1)==b.charAt(k-1)?0:1));old=d[k];d[k]=x;}}
        return d[b.length()]<=most;
    }
    private static final Set<String> VERSIONS=new HashSet<>(Arrays.asList("live","concert","konsert","unplugged","acoustic","akustik",
        "remix","cover","reprise","karaoke","instrumental","demo","nightcore","slowed","sped"));
    /** What kind of version the title and album name together. Rows often say "live" in the album only. */
    private static Set<String> version(String title,String album){
        Set<String> out=new HashSet<>(Arrays.asList((normalize(title)+" "+normalize(album)).split(" ")));out.retainAll(VERSIONS);return out;
    }
    static boolean version(String words){return !version(words,"").isEmpty();}
    /** The same artist and title, and the same kind of version. */
    static boolean same(String artist,String title,Summary x){return same(artist,title,x,EXACT);}
    /** How a name may differ: only as artistKey and titleKey say; in where words end and what else bare() and tight() pass over; in a letter or two of one of the two names. */
    static final int EXACT=0,LOOSE=1,TYPO=2;
    static boolean same(String artist,String title,Summary x,int how){
        String t=normalize(title);
        if(x.id<=0||x.instrumental||!x.synced||x.durationMs<30000||x.durationMs>MAX)return false;
        return !t.isEmpty()&&!normalize(artist).isEmpty()&&(how==EXACT?titleKey(title).equals(titleKey(x.title))&&artistKey(artist).equals(artistKey(x.artist)):names(tight(bareArtist(artist)),tight(bareArtist(x.artist)),tight(titleKey(title)),tight(titleKey(x.title)),how==TYPO)
            ||tight(bareArtist(artist)).equals(tight(bareArtist(x.artist)))&&tight(titleKey(title)).equals(tight(titleKey(inside(x.title)))))&&version(title,"").equals(version(x.title,x.album));
    }
    /** "S.O.T (Semua Orang Tahu)" is also called what stands in the brackets. */
    private static String inside(String title){int a=title.indexOf('('),b=title.lastIndexOf(')');if(a<0){a=title.indexOf('[');b=title.lastIndexOf(']');}String in=a>0&&b>a?title.substring(a+1,b):"";return version(in)?"":in;}
    private static boolean names(String a,String b,String t,String u,boolean close){return a.equals(b)&&(t.equals(u)||close&&typo(t,u))||close&&t.equals(u)&&typo(a,b);}
}
