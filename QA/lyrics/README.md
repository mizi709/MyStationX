# Lyrics in Ambient mode: a test feature

It exists in MyStationX Dev only and is off until switched on in Settings. All of it is in `app/src/debug`; `app/src/release` has a `Trial` that does nothing. `QA/release-clean.sh release.apk` checks that the released app holds neither the code nor the model; without an APK it checks the source only.

**Not cleared for release.** LRCLIB's terms (lrclib.net/terms, section 3) allow use of its API and leave every right to the lyrics to whoever shows them. `voice.bin` holds the weights of a small network trained on recorded broadcasts; whether that needs permission is also open.

## When lyrics are shown

1. The station is one of the ten, and names an artist and a title.
2. LRCLIB has rows for that artist, title and kind of version, and more than half of the rows share at least 80% of their words, each with each. No row that disagrees on a line is left out for want of room.
3. The lyric lines fit the singing heard at all (`LyricTracker.MATCH`), and they fit at one place only (`Lyrics.SHOW`).
4. Two such fits in a row would show the same words at the same time (`LyricGate`). That place is the anchor. A fit that strays from it by more than half a second, or shows other words in even one line, takes the lyrics down.

They go away at once when the title changes, the sound breaks off or is flushed, the player's position is unknown, eight seconds into the last line, or when the downloaded HLS playlist says that the next song may have begun.

A look-up that is called off, for example by switching lyrics off, writes nothing more once `LyricCall.cancel()` has returned: it closes the socket itself. A request that had already left cannot be taken back. `QA/LyricCallTest.java` checks this over real TLS on a PC; it has not been checked on Android.

The sound alone cannot tell apart two texts with the same rhythm. If LRCLIB has both, neither is shown, unless most rows agree on one. If it has only the wrong one, it will be shown.

## How it was measured

`Replay.java` plays a recorded broadcast through the app's own classes and prints when each song would have been said to begin and whether the lyrics would be up. It leaves out titles, breaks in the sound and the HLS playlist. `Rows.java` prints which rows of a saved LRCLIB answer the app would accept. Both need `LyricLines`, `LyricEar`, `LyricVoice`, `LyricTracker`, `LyricMatch`, `LyricSource`, `LyricCall` and `LyricGate` from `app/src/debug`, `android.jar`, `org.json` and a stub of `Library.read`.

    java -cp OUT my.sonar.raya.Replay features FILE.pcm 44100 0 300 OUT.f
    java -cp OUT my.sonar.raya.Replay app/src/debug/assets/voice.bin < jobs.tsv

The true times come from speech recognition matched to the lyrics, not from people. Recordings, lyrics and speech recognition output are copyrighted or bulky and must never be committed.

## Result on songs the model had not heard

Recorded 27 and 28 December 2026 from the ten stations, with the model, the rules and all limits fixed beforehand. 36 songs whose true times are clear; songs also heard in training are left out.

| | Songs with lyrics shown | Share of the checks | Within 1 s | Median wait |
|---|---|---|---|---|
| From the title | 14 of 32 | 23% | all, at most 0.54 s off | 102 s after the song began |
| Tuned in halfway | 8 of 33 | 12% | all, at most 0.43 s off | 100 s after tuning in |
| Lyrics of another song on purpose | 3 of 65 | 0.3% | none | |

The rules were tightened after this (see the audits of c086315 and e62b2a4), so the recordings are no longer unheard. With the present rules, which accept rows for one song more: 14 of 33 from the title (at most 0.54 s off), 9 of 34 halfway (at most 0.56 s off), and 1 of 67 with the lyrics of another song.

Cross-validation on 48 songs from earlier recordings, with models trained on fewer songs:

| | Rules of e62b2a4 | Present rules |
|---|---|---|
| From the title | 25 of 40, 97% within 1 s, worst 4 s off | 21 of 40, worst 0.6 s off |
| Tuned in halfway | 17 of 45, 93% within 1 s, two misplaced by 32 s and 85 s | 13 of 45, all within 1 s, worst 0.8 s off |
| Lyrics of another song on purpose | not noted | 3 of 85 |

The present rules were written knowing about the misplaced songs, so this is no proof that it cannot happen again. Single fits still pointed 32 s off for one of them; only the need for two that agree kept it hidden. A song placed on a repeat of the wrong part remains the likeliest mistake.

What this does not show: none of it ran on a real device; the true times are not checked by people; songs with unclear speech recognition are missing, and those are likely harder. No song on Kool 101, Hot FM, Suria FM, SINAR or GEGAR got lyrics in this set, which had few of theirs.
