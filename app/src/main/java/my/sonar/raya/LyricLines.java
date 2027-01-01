package my.sonar.raya;

import java.util.*;
import java.util.regex.*;

/** Immutable basic line-synced LRC parser. No audio processing or network. */
final class LyricLines {
    public static final int MAX_CHARS = 131072, MAX_CUES = 4096, MAX_OFFSET = 600000;
    private static final long MAX_TIME = 3600000L;
    private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:\\.(\\d{1,3}))?\\]");
    private static final Pattern OFFSET = Pattern.compile("(?i)^\\[offset:([+-]?\\d{1,7})\\]$");
    /** A broken time such as [00:60] or [1.5], but not a remark such as [2x]. */
    private static final Pattern NUMERIC = Pattern.compile("\\[\\d+[:.,]");
    private static final Pattern INLINE = Pattern.compile("<\\d{1,3}:\\d{2}[^<>]{0,8}>");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]");
    private final long[] times;
    private final String[] lines;
    /** Kept by LyricWords, which works it out once. */
    volatile LyricWords words;
    /** Cues whose words are in doubt: sung, but never shown. */
    private final BitSet doubt;

    private LyricLines(long[] times, String[] lines, BitSet doubt) {
        this.times = times; this.lines = lines; this.doubt = doubt;
    }
    LyricLines doubting(BitSet cues) {LyricLines l = new LyricLines(times, lines, cues); l.length = length; return l;}
    /** The same row with other lines hidden, and everything that is known about it. */
    LyricLines hiding(BitSet cues) {LyricLines l = doubting(cues); l.places = places; l.showing = showing; l.rival = rival; l.guess = guess; l.untimed = untimed; l.album = album; return l;}
    boolean hidden(int i) {return doubt.get(i);}
    /** For rows settled together: when each line comes that all of them have, and whether this row may show it. */
    long[] places; BitSet showing;
    /** Others with the same words are timed clearly otherwise, and nobody knows which is right. */
    boolean rival;
    /** Of such rows, this is the kind that most releases have: good enough to begin with. Not so for another concert. */
    boolean guess;
    /** Nobody has timed these words: they can be read and scrolled, and never follow the song. */
    boolean untimed;
    static LyricLines untimed(String text, long length) {
        if (text == null || text.length() > MAX_CHARS) return null;
        List<String> out = new ArrayList<>();
        for (String row : text.split("\\r\\n|\\n|\\r")) {
            String s = row.replaceAll("\\p{Cntrl}", " ").replaceAll("^\\s*\\[[^\\]]*\\]\\s*", "").trim(); // [Chorus]
            if (WORD.matcher(s).find() && s.length() <= 4096) out.add(s);
        }
        int n = out.size(); if (n == 0 || n > MAX_CUES) return null;
        long[] t = new long[n]; for (int i = 0; i < n; i++) t[i] = Math.max(1, length) * (i + 1) / n;
        LyricLines l = new LyricLines(t, out.toArray(new String[0]), new BitSet()); l.untimed = true; return l;
    }
    /** The release that this row was taken from, as the catalogue names it. */
    String album = "";
    /** How long that recording is, ms; 0 when not known. */
    long length;
    /** As it is, for LyricShelf. Strings are written with their length, as writeUTF takes no long ones. */
    void write(java.io.DataOutput o) throws java.io.IOException {
        o.writeInt(times.length);
        for (int i = 0; i < times.length; i++) {o.writeLong(times[i]); byte[] b = lines[i].getBytes(java.nio.charset.StandardCharsets.UTF_8); o.writeInt(b.length); o.write(b); o.writeBoolean(doubt.get(i));}
        o.writeInt(places == null ? -1 : places.length);
        if (places != null) for (int i = 0; i < places.length; i++) {o.writeLong(places[i]); o.writeBoolean(showing != null && showing.get(i));}
        o.writeBoolean(showing != null); o.writeBoolean(rival); o.writeBoolean(guess); o.writeBoolean(untimed); o.writeLong(length); o.writeUTF(album.length() > 500 ? album.substring(0, 500) : album);
    }
    static LyricLines read(java.io.DataInput in) throws java.io.IOException {
        int n = in.readInt(); if (n < 1 || n > MAX_CUES) throw new java.io.IOException("size");
        long[] t = new long[n]; String[] s = new String[n]; BitSet d = new BitSet(); int all = 0;
        for (int i = 0; i < n; i++) {
            t[i] = in.readLong(); int z = in.readInt(); if (z < 0 || (all += z) > 1048576 || z > 65536 || i > 0 && t[i] < t[i-1]) throw new java.io.IOException("line");
            byte[] b = new byte[z]; in.readFully(b); s[i] = new String(b, java.nio.charset.StandardCharsets.UTF_8); if (in.readBoolean()) d.set(i);
        }
        LyricLines l = new LyricLines(t, s, d); int p = in.readInt(); if (p < -1 || p > MAX_CUES) throw new java.io.IOException("places");
        BitSet show = new BitSet(); if (p >= 0) {l.places = new long[p]; for (int i = 0; i < p; i++) {l.places[i] = in.readLong(); if (in.readBoolean()) show.set(i);}}
        if (in.readBoolean()) l.showing = show; l.rival = in.readBoolean(); l.guess = in.readBoolean(); l.untimed = in.readBoolean(); l.length = in.readLong(); l.album = in.readUTF(); return l;
    }
    /** What may be on screen for this cue. */
    String shown(int i) {return doubt.get(i) ? "" : lines[i];}
    public static LyricLines parse(String lrc) {
        if (lrc == null || lrc.length() > MAX_CHARS) throw new IllegalArgumentException("size");
        String[] rows = lrc.replace("\uFEFF", "").split("\\r\\n|\\n|\\r", -1);
        Integer offset = null;
        List<Long> rawTimes = new ArrayList<>();
        List<String> rawLines = new ArrayList<>();
        long expandedChars = 0;
        for (String row : rows) {
            String line = row.trim();
            Matcher off = OFFSET.matcher(line);
            if (off.matches()) {
                int v = Integer.parseInt(off.group(1));
                if (Math.abs(v) > MAX_OFFSET || (offset != null && offset != v))
                    throw new IllegalArgumentException("ambiguous offset");
                offset = v; continue;
            }
            if (line.toLowerCase(Locale.ROOT).startsWith("[offset:"))
                throw new IllegalArgumentException("bad offset");
            Matcher m = STAMP.matcher(line);
            int end = 0;
            int first = rawTimes.size();
            while (m.find(end) && m.start() == end) {
                String f = m.group(3);
                int ms = f == null ? 0 : Integer.parseInt((f+"000").substring(0,3));
                long at = Long.parseLong(m.group(1))*60000L + Long.parseLong(m.group(2))*1000L + ms;
                if (at > MAX_TIME || rawTimes.size() >= MAX_CUES) throw new IllegalArgumentException("cue bound");
                rawTimes.add(at); end = m.end();
                if (end == line.length()) break;
            }
            if (end == 0) {
                // Unknown metadata is ignored; malformed numeric timestamps fail closed.
                if(NUMERIC.matcher(line).lookingAt())throw new IllegalArgumentException("bad timestamp");
                continue;
            }
            String lyric = line.substring(end).replaceAll("\\p{Cntrl}"," ").trim();
            if (!WORD.matcher(lyric).find()) lyric = ""; // a note or a dash is a pause
            // Only basic line-level LRC; reject inline word timestamps until an explicit adapter supports them.
            if (lyric.length() > 4096) throw new IllegalArgumentException("line bound");
            if (INLINE.matcher(lyric).find() || NUMERIC.matcher(lyric).lookingAt())
                throw new IllegalArgumentException("unsupported timing format");
            expandedChars += (long)(rawTimes.size()-first)*lyric.length();
            if(expandedChars>262144)throw new IllegalArgumentException("expanded text bound");
            for(int i=first;i<rawTimes.size();i++) rawLines.add(lyric);
        }
        if(rawTimes.isEmpty()) throw new IllegalArgumentException("no timed lyrics");
        TreeMap<Long, LinkedHashSet<String>> grouped = new TreeMap<>();
        for(int i=0;i<rawTimes.size();i++) {
            // Conventional LRC offset: positive advances lyric (earlier); negative delays it.
            long at = rawTimes.get(i)-(offset==null?0:offset);
            if(at > MAX_TIME) throw new IllegalArgumentException("offset beyond bound");
            LinkedHashSet<String> same=grouped.get(at); // no computeIfAbsent before Android 7
            if(same==null)grouped.put(at,same=new LinkedHashSet<>());
            same.add(rawLines.get(i));
        }
        // Keep only the most recent cue active at 0, not every advanced lyric.
        Map.Entry<Long,LinkedHashSet<String>> initial=grouped.floorEntry(0L);
        if(initial!=null){LinkedHashSet<String> value=initial.getValue();grouped.headMap(0L,true).clear();grouped.put(0L,value);}
        long[] t=new long[grouped.size()];String[] s=new String[t.length];int n=0;
        for(Map.Entry<Long,LinkedHashSet<String>> e:grouped.entrySet()){
            t[n]=e.getKey();
            StringBuilder b=new StringBuilder();
            for(String v:e.getValue())if(!v.isEmpty()){if(b.length()!=0)b.append('\n');b.append(v);}
            s[n++]=b.toString();
        }
        return new LyricLines(t,s,new BitSet());
    }
    public int size(){return times.length;}
    public long time(int i){return times[i];}
    public String text(int i){return lines[i];}
    /** Position in track milliseconds; -1 before first cue. Explicit empty cues clear the screen. */
    public int indexAt(long positionMs) {
        if(positionMs<0)return -1;
        int i=Arrays.binarySearch(times,positionMs);
        return i>=0?i:-i-2;
    }
    public long nextAfter(long positionMs){
        int i=indexAt(positionMs)+1;return i<times.length?times[i]:Long.MAX_VALUE;
    }
}
