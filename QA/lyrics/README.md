# Lyrics in Ambient mode: a test feature

It exists in MyStationX Dev only and is off until switched on in Settings. All of it is in `app/src/debug`; `app/src/release` has a `Trial` that does nothing. `QA/release-clean.sh release.apk` checks that the released app holds neither the code nor the model.

**Not cleared for release.** LRCLIB's terms (lrclib.net/terms, section 3) allow use of its API and leave every right to the lyrics to whoever shows them. `voice.bin` holds the weights of a small network trained on recorded broadcasts; whether that needs permission is also open.

## When lyrics are shown

1. The station is one of the eleven, and names an artist and a title.
2. LRCLIB has rows for that artist, title and kind of version, and most rows agree on the words.
3. The lyric lines fit the singing heard at all (`LyricTracker.MATCH`), and they fit at one place only (`Lyrics.SHOW`).
4. Two such fits in a row put the start of the song within half a second of each other.

They go away at once when the title changes, the sound breaks off or is flushed, the player's position is unknown, eight seconds into the last line, or when the downloaded HLS playlist says that the next song may have begun.

The sound alone cannot tell apart two texts with the same rhythm. If LRCLIB has both, neither is shown. If it has only the wrong one, it will be shown.

## How it was measured

`Replay.java` plays a recorded broadcast through the app's own classes and prints when each song would have been said to begin. `Rows.java` prints which rows of a saved LRCLIB answer the app would accept. Both need `LyricLines`, `LyricEar`, `LyricVoice`, `LyricTracker`, `LyricMatch`, `LyricSource` and `LyricCall` from `app/src/debug`, `android.jar`, `org.json` and a stub of `Library.read`.

    java -cp OUT my.sonar.raya.Replay features FILE.pcm 44100 0 300 OUT.f
    java -cp OUT my.sonar.raya.Replay app/src/debug/assets/voice.bin < jobs.tsv

The true times come from speech recognition matched to the lyrics, not from people. Recordings, lyrics and speech recognition output are copyrighted or bulky and must never be committed.
