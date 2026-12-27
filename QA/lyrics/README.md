# Lyrics in Ambient mode: how it was measured

Test feature. It exists in MyStationX Dev only and is off until switched on in Settings.

`Replay.java` plays a recorded broadcast through the app's own classes (`LyricEar`, `LyricVoice`, `LyricTracker`) and prints when each song would have been said to begin. `Rows.java` prints which rows of a saved LRCLIB answer the app would accept.

    javac -d OUT app/src/main/java/my/sonar/raya/Lyric{Lines,Ear,Voice,Tracker}.java QA/lyrics/Replay.java
    java -cp OUT my.sonar.raya.Replay features FILE.pcm 44100 0 300 OUT.f
    java -cp OUT my.sonar.raya.Replay app/src/main/assets/voice.bin < jobs.tsv

Recordings, lyrics and speech recognition output are copyrighted or bulky and must never be committed. `voice.bin` holds only the network's weights.
