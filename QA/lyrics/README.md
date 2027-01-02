# Lyrics in Ambient mode

On from the start since 0.9.1, as the owner asked; the first Ambient says once what is sent where, and Settings turns it off. The code is in `app/src/main`, the classes that begin with `Lyric`.

**Rights.** LRCLIB's terms (lrclib.net/terms, section 3) allow use of its API and leave every right to the lyrics to whoever shows them. `voice.bin` holds the weights of a small network trained on recorded broadcasts; whether that needs permission is also open. The owner knew this and chose a public release on 28 December 2026.

## What the listener sees

Lyrics are up as soon as they are found, not only once their time is certain. Four lines are bright: the one that should be sung, one before it and two after it (`LyricSheet`). The time comes from the best of these:

1. a line the listener tapped, or picked with OK on a remote, until the next song;
2. the singing, once steps 4 to 6 below hold; then the line itself stands out;
3. on Suria FM, Triton's log of what was played, also when tuned in halfway. This is marked as approximate, see below;
4. the title, when it came while we listened. This is marked as approximate too;
5. nothing: tuned in halfway on another station than Suria FM, or the rows have clearly different times. Then all lines are shown, to scroll and to tap. Words that nobody has timed can only be scrolled.

Which words may be shown is decided by steps 1 to 3 below in every case. With the time from the title as it was until 0.9.3, counted over 43 recorded songs, the line sung was among the four 88% to 99% of the time on those seven stations (29 songs), 55% on Fly FM and under 20% on Kool 101 and Suria FM (7 songs). That is a calculation from recordings, not a test on a device.

## When the singing confirms the time

1. The station is one of the ten, and names an artist and a title.
2. LRCLIB has rows for that artist, title and kind of version, and more than half of the votes (step 3) are for texts that share at least 80% of their words, each with each. No row is left out for want of room, and their order makes no difference: an answer that names a row twice or has more than 40 rows, more than 20 different timings or 200,000 letters means no lyrics. That is counted before the text is worked on.
3. Rhythm never chooses between texts (`LyricWords.settle`). Only lines that all these rows have, with the same words, in the same order and within 2 s of the same place in the song, may be shown. The others are hidden in every row. If more than a quarter of the lines of any row would be hidden, there are no lyrics. Rows of which the lines are also within 0.7 s of each other are taken together; those with other times stay rivals, and only between those does the singing decide. A hidden line still counts as singing, and while it is sung no line is bright.

   **When that leaves nothing** (since 0.9.3), the texts vote (`LyricSource.vote`). Rows with the same words have one vote for each different album they name, and one when they name none, whatever their number, IDs or times: anyone can send in a text twice, but nineteen albums that agree are not outvoted by one odd row, as they were for a day. Whoever makes up album names gets more votes; that is accepted. The text of which most lines are borne out is taken, and of it only those lines are shown whose words have, one after the other, more than half of the votes, wherever these break their lines. When there are two texts, a line must be the same to its end to count for both. More than a quarter hidden still means no lyrics. Rows with this text but other times, as of a live recording, stay rivals between which only the singing decides (`LyricSource.timed`, for every song). Until then the title places the kind that more than half of the different timings are of, and none when there is no such kind: 17 of the 192 songs with lyrics. This cannot tell two different made-up texts that agree with each other from two honest ones.
4. The lyric lines fit the singing heard at all (`LyricTracker.MATCH`), and they fit at one place only (`LyricGate.SHOW`). Rivals count against each other with the root of the odds the singing gives: 100 to 1 counts as 10 to 1.
5. Two such fits in a row would show the same words at the same time (`LyricGate`). Two rows count as the same only when they have the same lines with the same words, one for one, each within a second (`LyricWords`); only capitals and punctuation are passed over. Cues without words are left out of the comparison and never shown; instead no line stays bright for more than ten seconds, in every row alike. The lines before and after it stay on screen, dim, also in a pause. That place is the anchor. A fit that strays from it by more than half a second, or a second when it is of another row, or shows other words in even one line, takes the lyrics down.

6. For someone who tuned in halfway: while the part heard would have sounded much the same elsewhere in the same lyrics (`LyricGate.TWIN`), as with a second verse in the rhythm of the first, that place is not believed, and it stays disbelieved for that song.

The lyrics go away when the title changes, when the downloaded HLS playlist says that the next song may have begun (only what follows the last segment of this song counts, because the playlist runs ahead of the sound by a second in eleven minutes), and fifteen seconds after their last line. A station may stop sending titles; then they go when the song must be over by the clock, ten minutes at most, in every case. After a break in the sound their place is unknown again. While there are none, one line says why for 20 seconds: looking for lyrics, none for this song, or could not be loaded. Then Ambient looks as it always does.

A look-up that is called off, for example by switching lyrics off, writes nothing more once `LyricCall.cancel()` has returned: it closes the socket itself. If that happens while the connection is still being made, the server may see a connection open and close, without a request. A request that had already left cannot be taken back. `QA/LyricCallTest.java` checks this over real TLS on a PC; it has not been checked on Android.

The sound alone cannot tell apart two texts with the same rhythm. So if LRCLIB has both, the lines on which they differ are not shown, or none at all when they differ in more than a quarter. Rows outside the majority of step 2 have no say in this. If it has only the wrong one, it will be shown.

## Suria FM's log

Measured on the live stream on 1 January 2027, from midnight on, with speech recognition against LRCLIB's rows; the start of a song and its speed were fitted together. A place in the sound was turned into a time as the app does it: what is at the end of the buffer is the present.

| Song | Heard after the log's time | Log knew it after |
|---|---|---|
| Permaisuri | 0.4 s | 9 s |
| Bukan Mengungkit Tapi Membangkit | 3.3 s | 8 s |
| Hanya Kau Yang Mampu | 0.4 s | 22 s |
| Menamakanmu Cinta | 1.2 s | 22 s |
| Terakhir | 2.3 s | 10 s |
| Sudah Ku Tahu | 1.1 s | 15 s |
| Dulu Sayang Kini Benci | 1.7 s | 9 s |

Hence `Lyrics.LOGGED` is 1.5 s, and the log is asked again every 8 s, six times at most, when it does not know the song yet (it was looked at every 5 s here). With 30 s or more in the buffer the player may have stopped loading, so the log is then not used to show a line.

With that, the line sung would have been among the four bright ones 99% of the time over these seven songs. That is a calculation from the recordings, and the 1.5 s was chosen on the same songs.

What it does not show: one night, seven songs, no device. Songs whose words were not recognised well enough are left out. Permaisuri was broadcast about 4% faster than LRCLIB's timings, so its lyrics run about 8 s late towards the end; the listener or the singing has to correct that. Fly FM and Kool 101 have no such log that we know of.

## When titles come on Kool 101, Fly FM and Suria FM

Until 0.9.3 these three were held to send titles at no fixed time, from 7 s before to 24 s after the start of a song. Recorded on the morning of 1 January 2027 they are steady, only not where the app looked. Measured as above, in the plain stream; songs with fewer than 7 recognised lines are left out.

| | Title after the start of the song | Songs | Middle used now | Sung line among the four bright ones, by the old middle and by the new |
|---|---|---|---|---|
| Kool 101 | -6.0 to -1.2 s: it comes before the song | 7 | -4 s | 19% and 99%; on the 3 songs recorded after it was chosen 39% and 100% |
| Fly FM | 3.8 to 9.0 s, and 10 to 18 s for 4 of 18 | 18 | 6.5 s | 90% and 90%; on the 5 later songs 95% and 100% |
| Suria FM | 1.3 to 5.9 s | 12 | 3.5 s, when the log has nothing | 62% and 99% |

The old middle was not used to show a line on these stations, so for the listener the lyrics stood still there. On Fly FM two songs in nine were more than three seconds off. Over HLS, where titles come up to 4.5 s later, nothing was measured here. The 6.5 s of Fly FM was chosen on all 18 songs.

## Songs that LRCLIB has and the app did not find

Every title that ten stations sent between 31 December 2026 and the morning of 1 January 2027, and Suria FM's log: 289 songs, each looked up by the code of 0.9.3 and by the present code over the network.

| | Songs | Lyrics before | Lyrics now |
|---|---|---|---|
| Used to make the rules | 103 | 72 | 91 |
| Titles that came later, in three lots | 186 | 154 | 168 |

After the second and the third lot a few rules were added, for what these had shown (one of them for `S.O.T (Semua Orang Tahu)` and "Tan Sri"), so only the first look at each lot was blind: 31 of 34, 104 of 115 and 33 of 37. Of the 262 songs, 8 have words without times and 30 have rows with different times, which wait for the singing or a tap. The reasons were:

- Names written otherwise: `WALI BAND` and Wali, `DATO' SRI SITI NURHALIZA`, `KU RELAKAN` and Kurelakan, `EXTRAVAGANZA` and Ekstravaganza, `BUAT` and Untuk, `ADIK` and Adek. The names as they are go first; then those of `LyricMatch.bareArtist` and `tight`; then one wrong letter in a name of ten or more, never a figure (`LyricMatch.typo`).
- Remarks in the title: `(From "Dia Bukan Syurga")`, `(OST ...)`, `(Radio Edit)`, see `LyricSource.bare`.
- The search itself, which finds only words written the same. So up to seven questions are asked instead of two, and only until one is answered (`LyricSource.find`).
- Answers that were too long. LRCLIB now sends the time of every word as well, about 39 kB a row, and above 900 kB the app read nothing. So "Good Life" (G-Eazy, Kehlani), "SICKO MODE" and "Rap God" had no lyrics, found after the counts above were made and not in them. Now up to 4 MB and 200,000 letters are read.
- Two texts with the same words but other line breaks, as of "Jodoh Pasti Bertemu": now the text that most releases have is shown as it is (`LyricSource.one`). **This gives up a rule:** in this case the words shown are those of one text and not of a majority of rows, though more than half of the votes are for texts that share four fifths with it.
- Words without times were thrown away. Now they are shown, and say so.
- Concerts: the words of the same song from another concert or from the studio are shown, without a time. What was sung that evening may differ.

Of the 27 still without lyrics, the ones searched for by hand, by artist and by parts of the title, were not in LRCLIB under any name found.

## Lines that were missing

Step 3 above hid a line in every row when one row spelled it otherwise or had it more than two seconds elsewhere. Of the 262 songs with lyrics this took lines from 128, and the first line from 40, such as "The Reason" (Hoobastank), which all twenty rows have. It looked as if the lyrics began late or jumped. `LyricSource.whole` now shows such a line, in the words of the row on screen, when more than half of the votes have something sung there. Before the first certain line, where credits stand, they must have that line or one with half its words. Three of the 262 songs still miss a line or two. **This gives up a rule:** a line may be shown whose words are not those of most rows. What the singing is compared with has not changed.

## Songs that go astray halfway

26 songs on MIX, HITZ, LITE and SINAR, 1 January 2027, each line of the row on screen against speech recognition. Of 20 songs that the title places, 18 stayed within 3 s from the first line to the last. "Resah Kerinduan" was 15 s ahead throughout: the station leaves out the beginning. Of 6 whose rows have different times, which the title does not place, 5 were 4 to 35 s off; "Praise You" went from 28 to 35 s as if a part had been cut.

Finding such a cut from the last 30 to 60 seconds of singing was tried on 30 recorded songs, with 60 cuts made on purpose. With no false alarm it found 9 of them, after 50 s. That is too little, so it was left out. A tap on the right line corrects the rest of the song.

## When the pieces of HLS name a song

Everything above and below was measured on the plain streams. The app plays HLS. There the sound is byte for byte the same, in numbered pieces of 9.984 s with the same numbers on every server, and each piece has the title that was on at its start. Nine stations were recorded both ways on 1 January 2027, 21:33 to 22:05, and every title was found again in the pieces by its coded frames. Of the first 47 titles the piece named them 0.6 s before to 11.5 s after the plain stream did, 4.0 s on average, spread evenly. With the middle that the app used, 64% were within 3 s. So the shares in the other tables are too good for 0.9.4 as it was: they had to be multiplied by about that.

`LyricSide` takes the title and the two seconds of sound after it from the plain stream, and `LyricHls.place` finds them in the pieces. Only frames that occur once count, and eight must agree, because silent frames are all alike: with the first four frames alone songs were put 5 s wrong. Run against the live stations for eight minutes, nine songs could be compared with the recordings. All were within 2.6 s, which is how often the plain stream can name a title, and six within 1 s. Three connections at once put the same title within 2 s of each other.

How far back pieces can be fetched: 8 or 9 on ERA, SINAR, GEGAR, MIX, HITZ and LITE, 3 or 4 on Hot FM, Kool 101 and Fly FM, tried on up to six servers each. No log with start times was found for these stations: Triton has none of 15 names tried, and the Astro websites' own service gives the title without a time.

On mobile data, since 0.9.6 only with Data Saver on, `LyricSide.worth` decides when to listen. 0.9.5 was tried live only as on Wi-Fi, and that hid a fault: on 2 January 2027 the nine stations were followed for eight minutes as on mobile data, and none of 15 songs got its place. With 0.9.6 14 of 18 did, in the same time. It listened for 124 to 232 s of 490 s on each station.

Not measured: how well lyrics as a whole keep time in the app with this.

## Songs that a station cuts

67 songs on MIX, HITZ, LITE, ERA, SINAR, GEGAR, Hot FM and Kool 101, 1 January 2027, afternoon, each against speech recognition. By the title 49 were within 3 s. Most of the other 18 were off by the same time from the first line to the last. Where the title stays on for just the song, the song is then shorter than the record by about as much ("Manifestasi" on Hot FM: 196 s on record, 149 s on air, 34 s off): the station leaves out the intro. So the titles are steady and the songs are not.

| Of the time on air, lyrics within 3 s | |
| --- | --- |
| by the title only | 72.5% |
| with `LyricGate`, as in 0.9.3 | 74.6% |
| with `LyricLean` and the single too | 76.4% |

- `LyricLean`: three fits in a row at the same place, each at least .7 sure, move lyrics that are approximate anyway. Right at the end: 54 songs instead of 53. With .5 it was 77.6%, but see below.
- The single: when the first timing is of a recording of more than five minutes and two releases of another are at least 20 s shorter, that one comes first (`LyricSource.timed`). "No Regrets" was then right and "Money For Nothing" 12 s off instead of 128. Of the 289 titles it changes two more, which were not heard. On "No Regrets" the singing later preferred the other version for two minutes.
- `LyricPlaces`: what the listener taps, and what the singing says with .8 after 90 s, is kept for that station and song. By the singing that would have been 6 songs of the 67, all nearer than their title: five within 1 s, "60'S TV" 5 s off instead of 9. Nobody has yet heard a second play with it.

These rules were chosen on the same 67 songs. 13 songs on Hot FM, GEGAR and SINAR were measured afterwards: 73.8% by the title, 81.7% with the gate. With .5 for `LyricLean` it was 81.2%, and one song that was right went wrong near its end; with .7 it is 83.0% and none did. So .7 was taken, and these 13 are no longer a blind test either. Kept for the next time would have been "Selesa" on Hot FM and "Hijau" on GEGAR, 14 and 27 s off by the title, both within 1 s.

## Songs with different times

Until this was added, rows with other times (`LyricLines.rival`) were never placed without the singing: the text stood still and the car showed nothing. The owner saw it with "It's My Life" (Bon Jovi) on MIX: ten rows begin at 8 s, five follow a video that begins at 34 s. Of the 289 titles 30 were such. Which timings count as settled has not changed, and a copy is still no second witness there. But when nothing is settled, the kind that most releases have, copies included, is a guess (`LyricLines.guess`) and is placed as approximate. It needs three releases and more than any other kind. 20 of the 30 get one; of the other 10, 8 are concerts, where another performance is no guess. None of the other 259 changed.

Eight of them were recorded, each line against speech recognition. Right throughout: "You'll Think Of Me", "Fixing A Broken Heart", "Andainya Aku Pergi Dulu", "Rindu Serindu Rindunya". Off: "The Game Of Love" 4 s late on screen, "One Night in Bangkok" 9 s late, "Pyramid" 10 s early. "Praise You" begins right and is 22 s off at the end, a shortened version. "It's My Life" itself was not recorded. Letting the singing choose the kind at half the usual certainty was tried on the same eight: it mended none, so it was left out.

## Songs heard before

Stations play the same recordings again and again. When a song was heard from its first second to the next title, `LyricMemory` keeps a print of it (`LyricPrint`, after Dot's AnchorMatch: ten times a second, which of 24 bands get louder and which softer) and how likely singing was: 20 kB for four minutes, at most 200 files and 4 MB, on the device only and gone when lyrics are turned off, no sound and no lyrics. The next time two windows of ten seconds must be found at the same place, and what was heard before must agree with it. Then the singing of the whole song counts as heard, also when we tuned in halfway. All rules above still apply; the print never chooses words or says when a line comes. No reference recordings from elsewhere are used.

Twice in a row ten seconds that differ from what is remembered for their place, and the song is not that recording after all. Half a song is never used: its second refrain would be taken for the first. With that allowed, lyrics were in the wrong place in 13 of 185 tries.

## How it was measured

`Replay.java` plays a recorded broadcast through the app's own classes and prints when each song would have been said to begin and whether the lyrics would be up. It leaves out titles, breaks in the sound and the HLS playlist. `Rows.java` prints which rows of a saved LRCLIB answer the app would accept. Both need `LyricLines`, `LyricEar`, `LyricVoice`, `LyricPrint`, `LyricMemory`, `LyricTracker`, `LyricMatch`, `LyricWords`, `LyricSource`, `LyricCall` and `LyricGate` from `app/src/main`, `android.jar`, `org.json` and a stub of `Library.read`.

    java -cp OUT my.sonar.raya.Replay features FILE.pcm 44100 0 300 OUT.f
    java -cp OUT my.sonar.raya.Replay app/src/main/assets/voice.bin < jobs.tsv
    java -cp OUT my.sonar.raya.Replay again app/src/main/assets/voice.bin EMPTY_FOLDER < pairs.tsv

The true times come from speech recognition matched to the lyrics, not from people. Recordings, lyrics and speech recognition output are copyrighted or bulky and must never be committed.

## Since 0.9.3: the vote

30 December 2026. 163 titles, about half from recorded broadcasts and half picked by hand as often played, with LRCLIB's real answers: 146 had rows, lyrics came up for 79 before and for 142 with the vote. These titles were used to make the rules.

**Blind:** ten stations were recorded for about 70 minutes each, and nothing in them was looked at or measured until the rules were fixed. 58 songs were new:

| | |
|---|---|
| Lyrics come up | 45 of 58; LRCLIB has rows for 50 |
| Tuned in at every 15 s of 16 songs | shown in 16 of 337 tries (5%), median 125 s after tuning in, none more than 4 s off |
| Title against the true start, from the start of the song, on stations whose titles say when | 13 songs: 9 within 2 s, the others 5.1, 6.0, 7.8 and 9.4 s off. The delivery of titles over HLS adds up to 4.5 s, not measured here |
| The first row, started where the song really began | 14 of 16 within 1 s; the others 4 and 43 s off ("Suit and Tie", a shorter version on air) |

The truth is from speech recognition against LRCLIB's rows. Only songs where that was certain are in the last three lines, so they are the clearer ones. They were made before copies lost their vote in every step and before rival timings had to wait; after that and with the votes of albums 50 of 58 come up, 4 of them without a time from the title. That is no longer blind. The last three lines were not measured again. Older recordings, which were used to make the rules, gave 164 of 1,101 tries (15%) for tuning in halfway, with 3 tries more than 4 s off, and the first row within 1 s for 73 of 79. Showing a place sooner was tried on those and left out: with half the certainty lyrics were there within 45 s in at most 10% of the tries, and 9% to 12% of the time in the wrong place.

## Result of the rules before the vote

Recorded broadcasts replayed on a PC, 28 December 2026: 47 songs with usable lyrics and clear true times, from two sets that were both used while the rules were made. So these are not blind results.

| | Lyrics shown | More than 1 s off | Median wait |
|---|---|---|---|
| First time, from the title | 24 of 42 songs | 0, worst 0.54 s | 107 and 117 s after the song began |
| First time, tuned in at every 15 s of each song | 127 of 556 tries, 24 songs | 0 | 105 and 115 s after tuning in |
| Heard before, tuned in halfway | 24 of 47 songs | 0, worst 0.52 s | 25 and 35 s after tuning in |
| Heard before on another station | 4 of 4 pairs | 0, worst 0.27 s | 25 s |
| Lyrics of another song on purpose, first time and again | 0 of 135 | | |

"Heard before" is mostly the same broadcast made worse on purpose (other tone, compression, 48 kbit/s AAC), because few songs were recorded twice; only the four pairs are separate broadcasts. Without rule 6, three of the 556 tries were 73 s off, all in one song whose lyrics lack their last minute.

The tables below are of earlier rules.

## Result on songs the model had not heard

Recorded 27 and 28 December 2026 from the ten stations, with the model, the rules and all limits fixed beforehand. 36 songs whose true times are clear; songs also heard in training are left out.

| | Songs with lyrics shown | Share of the checks | Within 1 s | Median wait |
|---|---|---|---|---|
| From the title | 14 of 32 | 23% | all, at most 0.54 s off | 102 s after the song began |
| Tuned in halfway | 8 of 33 | 12% | all, at most 0.43 s off | 100 s after tuning in |
| Lyrics of another song on purpose | 3 of 65 | 0.3% | none | |

The rules were tightened after this (see the audits of c086315, e62b2a4, dddc2c7, 18595a2, 6bd257d and 16e5e07), so the recordings are no longer unheard. With the present rules, which accept rows for fewer of the songs: 6 of the same 33 from the title (at most 0.50 s off), 4 of 34 halfway (at most 0.61 s off), and none of 67 with the lyrics of another song. The rules of 6bd257d showed 7, 5 and 1.

Cross-validation on 48 songs from earlier recordings, with models trained on fewer songs:

| | Rules of e62b2a4 | Present rules |
|---|---|---|
| From the title | 25 of 40, 97% within 1 s, worst 4 s off | 15 of 40, all within 1 s, worst 0.5 s off |
| Tuned in halfway | 17 of 45, 93% within 1 s, two misplaced by 32 s and 85 s | 9 of 45, all within 1 s, worst 0.8 s off |
| Lyrics of another song on purpose | not noted | none of 85 |

The present rules were written knowing about the misplaced songs, so this is no proof that it cannot happen again. A song placed on a repeat of the wrong part remains the likeliest mistake.

What this does not show: none of it ran on a real device; the true times are not checked by people; songs with unclear speech recognition are missing, and those are likely harder. No song on Kool 101, Hot FM, Suria FM, SINAR or GEGAR got lyrics in this set, which had few of theirs.

## The whole app on ten stations, 2 January 2027

A test that is not in this repository ran the real player service in Robolectric on the live stations, with the stations' sound decoded and a car connected, and noted every line that went to the car.

Undisturbed, 0.9.6 before the last four fixes, about 28 minutes on the nine stations with pieces: all 46 songs that began meanwhile and have times at LRCLIB had their lines, 42 of them with an exact start. So the empty screens of the owner's drive do not come from finding songs. The connection was then cut on purpose every 75 s, as the app itself does after a failure. Before the fixes, the app went to the plain stream and had no start for the song; with them, on MIX, ERA and Kool 101, the start stayed within 0.35 s over up to three cuts of the same song. That this is what happened on the road is likely, not proven.

What the stations' lists do: one that was not asked for 80 s came back with `#EXTINF:10,` and no names, 25 s later the names were there again (ERA, Fly FM, Kool 101). Their lists hold three pieces at Fly FM and Kool 101.

The servers of each station are of two groups, `us1` and `us2`. Within a group the pieces are the same; between them the same sound has another number and is cut elsewhere. us2 less us1, by matching frames, on that evening: ERA -7.4 s, SINAR 1.1, GEGAR -40.6, MIX -10.9, HITZ 10.6, LITE 6.1, Hot FM 3.1, Fly FM -2.8, Kool 101 -3.2. A new connection gets either. With the place kept for each group and a cut every 100 s for 26 minutes on ten stations, the start of a song was within 1 s of where it was before in 43 of 43 cases where the same group came again, and apart by the station's own offset, give or take 0.2 s, where the other one came; at GEGAR the other group was not found yet, which is changed since.
