# MyStationX • Mizi

Malaysian radio, prayer times and TV for Android phones, TV, Mi Box and Android Auto media.

**Package:** my.sonar.raya.direct.test, signed with the original key used since 0.6.2. 0.9.7 updates 0.9.6 in place. Signed releases are on the [updates branch](https://github.com/mizi709/MyStationX/tree/updates).

**Supported devices:** any brand of phone, tablet, Android TV or box with Android 5.0 or later (ARM or x86, 32 or 64 bit). Tests open every tab as a small phone, a tablet and a TV on simulated Android 6, 7, 9, 12 and 14. Simulation does not cover playback, remote controls or a maker's battery limits. Home screen widgets need a launcher that supports them, which most TVs do not have.

**On a TV** the app hides what cannot work there: Qibla, prayer notifications, the widget and the car equalizer. Location stays on boxes and TVs that have a location source, such as Wi-Fi; elsewhere the zone is chosen by hand. Imsak is always listed, and Smart Prayer Pause stays. Phones and tablets without compass sensors get the Qibla bearing from true north instead of the live compass.

**Contributing:** humans and AI agents follow [AGENTS.md](AGENTS.md). Auditors use [AUDIT.md](AUDIT.md).

## 0.9.7 • The widget on time

- **Fixed: the widget counted below zero** after a prayer time came. The launcher counts by itself, and Android called the app late to go on to the next time: since Android 14 a new app is not allowed exact alarms until the user says so, and without them a call may come up to an hour late. On Android 13 and later the app now has them from the start (`USE_EXACT_ALARM`, a new permission that Google Play gives only to clocks and calendars). On Android 12 it stays as it was. The same alarm is used for all six times and for the prayer alerts.
- **Widget diagnostics** say whether exact alarms are allowed and how late Android was with the last change. A phone that holds apps back to save power can still be late.
- Not tested on a device.

## 0.9.6 • Lyrics on time on mobile data too

- **Mobile data is treated like Wi-Fi:** the second stream is listened to all the time while lyrics are looked at, some 29 MB an hour more. Only with Android's Data Saver on does the app listen less, as 0.9.5 was meant to on all mobile data. Where the connection drops, it no longer gives up after four tries.
- **Fixed: a lost connection took the lyrics away until the next song.** The sound starts anew then, and the app no longer knew when the song had begun. It now remembers that, for this play of the song, and goes on at the right line. The stations' servers are of two groups that cut and number the same sound differently, from one second apart to forty; the app keeps the place for both, also when changing stations.
- **Fixed: one lost connection moved a station to its plain stream for good.** That stream was kept as the first choice also for the next time, and there the app knows nothing of the pieces that 0.9.5 works with. ERA, SINAR, GEGAR, MIX, HITZ, LITE, Hot FM, Fly FM and Kool 101 now begin with the pieces. A link that has just played is tried again after a failure, at most twice; when that try stays silent, the next one is the plain stream. With lyrics off all this is as in 0.9.5.
- **Fixed: lyrics minutes off after changing stations.** A station's list that nobody asked for about a minute comes without names. The app took the return of the name for the beginning of the song.
- **Fixed: after an hour or more** the app could take a song to have begun in the wrong piece, because the player counts ten seconds for what lasts 9.984.
- **Fixed: on mobile data 0.9.5 never found out exactly when a song began.** It stopped listening to the second stream the moment a new name came, before the sound that it needed, and a station's jingle made it stop for a minute. So in the car nothing was better than in 0.9.4. Run on the nine live stations in that sparing way: 0 of 15 songs before, 14 of 18 now. The others began too soon after tuning in, after a long break, or earlier than expected. On Kool 101 the same afternoon the titles of 13 songs came 2.1 to 9.9 s late in the pieces; the app reckoned with 2.
- **Duets on Kool 101,** written "NAJWA LATIF [+] SLEEQ", are found.
- **Lyrics without times:** the car now says so for 20 seconds in place of an empty screen. LRCLIB has only the words of some songs, more often of older Malay ones.
- **Song history says what became of the lyrics** each time that a song was played, kept by the ID of that play. Apart from each other: LRCLIB could not be asked, and why; no match; no times; start not known, estimated or exact; how many lines went to the car and to Ambient; Wi-Fi or mobile data; metered or not. A line that was sent is not proof that the car showed it. On the device only. The first version matched by name within 20 minutes and could tell of another station's play, found by another AI (Dot) in review.
- **A look-up that fails is tried again** every 20 seconds for about five minutes, not three times only.
- **Still open:** those songs, and what 0.9.5 and 0.9.4 list. Not tested on a device. Dot audited the whole at commit 80e83f8 and found five faults, all fixed since: clearing the history could end the app, the second stream could stay silent for good after a pause, a song played twice within minutes could get the first one's place, a station's list was ignored when other servers sent it, and the record of a song was lost when Ambient was opened again. A second audit, of 446acaf, closed three and found two cases still open, fixed since: coming back to a station where the same song is played again, and an answer that arrives after what it is about was thrown away. What came after 446acaf has not been audited.

## 0.9.5 • Lyrics on time

- **When a song began, more exactly.** The app plays the stations in pieces of ten seconds, and a piece names its song only at its start. So on ERA, SINAR, GEGAR, MIX, HITZ, LITE, Hot FM, Fly FM and Kool 101 the title came up to ten seconds late, and the lyrics with it: of 47 titles measured, 36% were more than three seconds off for that alone. The plain stream of the same station says it sooner. The app now listens to that too and finds the place in the sound.
- **Tuning in halfway:** the last 80 to 90 seconds of the six Astro stations and 30 to 40 of the others can still be fetched. When the song began in them, its lyrics follow at once.
- **Changing stations:** while the radio plays and lyrics are looked at, the other eight or nine stations are asked every 25 seconds what they play. Change to one of them in the middle of a song, and its lyrics follow from where the song is, if it began since.
- **Lyrics are kept** on the device for a month, 400 songs at most, and work without a connection to LRCLIB.
- **More data:** the second stream doubles what the radio uses on Wi-Fi. On mobile data it is listened to only from about two thirds into a song, and for up to three minutes when no song is known. Asking the other stations adds some 7 MB an hour, estimated. For the station the app may count as two listeners, and asking other stations may count there.
- **Still open:** the first song after turning the radio on, when it began longer ago than that. And songs that a station cuts, see 0.9.4.
- **Not tested on a device.** The parts were run against the nine live stations on a computer, see [QA/lyrics](QA/lyrics/README.md). No other AI has audited it.

## 0.9.4 • Lyrics that follow, and more of them

- **Suria FM, Fly FM and Kool 101:** lyrics follow the song by themselves, in Ambient and on Android Auto. Until now they stood still there. The time is approximate. On Suria FM this also works after tuning in halfway; on the other stations from the next song on.
- **More songs:** of 289 titles that the ten stations sent, 262 now have lyrics; it was 226. Names written otherwise are found, such as "WALI BAND" for Wali, and so are songs for which LRCLIB's answer was too long to be read, such as "Good Life" by G-Eazy and Kehlani.
- **No missing lines:** 128 of those 262 songs had gaps, and 40 began with the second line, such as "The Reason" by Hoobastank. Now 3 have a gap.
- **Words without times** are shown too. They say so, can be scrolled and do not move.
- **Songs that LRCLIB has at different times,** such as "It's My Life" by Bon Jovi: of the 289 titles 30 stood still, and on Android Auto nothing was shown. 20 of them now follow by the time that most releases have, marked "≈". That is not always the right one: of 8 such songs measured, 4 were right, one was 4 seconds off, 2 were 9 to 10 seconds off and one drifted away, a shortened version. Tap the line being sung and it is right. The other 10 still wait for a tap; 8 of those are concerts.
- **Android Auto shows one line, and all of it:** only the line being sung, no longer those to come, which cost long lines their end. A line too long for two rows comes in parts, one after the other.
- **Concerts** may show the words of another concert or of the studio recording, and do not follow by themselves.
- **What is sent:** as before, artist and title to lrclib.net. For a song that is hard to find it is asked up to seven times, until now twice.
- **Songs that a station cuts:** many are played without their intro, and then the lyrics came too late all through, up to 50 seconds. Of 67 songs measured on eight stations this, or another version, had 18 more than three seconds off. Three things help now:
  - **One tap is remembered.** Tap the line being sung, or press OK on it. The next time that station plays the song, the lyrics are right from the first line, on Android Auto as well. For this the song must have been on from its beginning. It is kept on the device only and goes when lyrics are turned off.
  - **The app moves the lyrics by itself** when the singing says the same several times, and remembers that too when it is nearly sure. That takes one to three minutes and works for about a third of these songs.
  - **The single, not the album version,** when LRCLIB has both, such as "Money For Nothing" by Dire Straits.
- **Still open:** the first time a cut song comes, a tap is needed for most of them, and where a station leaves out something in the middle the lyrics are off from there on.
- **Not tested on a device.** Times were measured on recorded broadcasts, see [QA/lyrics](QA/lyrics/README.md). No other AI has audited this release; the owner asked for it without.

## 0.9.3 • Lyrics on Android Auto

- **What:** on the ten stations with lyrics, the playback screen shows the song with its lyrics below: the line being sung and up to three to come, each on a row of its own. Android Auto decides how many rows fit; a Honda Civic was seen to give two, and a long line takes both. The station's name comes back when there are none. "≈" says that the time is estimated and can be off by some lines; "♪" that nothing is sung at the moment.
- **Tuning in to the middle of a song:** nobody knows yet which line is on, so the song stands there as usual. Its lyrics come if the singing gives the time away, otherwise those of the next song.
- **On or off:** on from the start, also after an update; who turns it off keeps it off. Settings and, from Android 9, the lyrics button on the playback screen switch it; before that the app cannot tell who pressed it, so it is Settings only. Lyrics run only while Android Auto says that a car is connected and the radio plays. While connected, the line is also on the phone's lock screen and notification, because the media session is one for all.
- **Knowing the car:** in the fourth test the lyrics were in Ambient on the phone, while the car had no line and no lyrics button: the app had not learnt that a car was there. It asked Android Auto once and then waited for word. Now it asks again five times within half a minute after it hears of a change, when the car reads the station list and when Ambient opens, and once with every song. One question at a time, a second apart at least, and every answer counts, so many requests cannot crowd it out. No answer, or one with nothing in it, is not taken for a no unless it stays so for half a minute. A question without an answer is given up after five seconds, and what comes later counts for nothing. Nor does an answer to a question from before the last word of a change. From Android 9, a station or a button pressed on the car's screen counts as a car by itself while the radio plays, for two hours from the last press or until Android Auto has said that the car is gone. A pause for a prayer does not end it, unless Android Auto had something to say meanwhile. A broadcast alone does not end that. Dev builds show in Ambient what was answered ("car 2 says 2 5/5": what the app goes by, then what Android Auto last answered).
- **Told once:** where the phone has Android Auto, the app says on opening what is shown and what is sent to lrclib.net (and np.tritondigital.com for Suria FM), with a button to turn it off. Lyrics do not wait for that.
- **For passengers.** The app cannot tell whether the car moves. The driver must not read lyrics, and Google's rules for media apps in cars (ST-1) do not allow text that scrolls by itself. Android Auto decides what it shows.
- **Songs:** the line is taken away before the name of the next song or station goes out, and comes only while the lyrics are of the very title that the station gave last, artist and title both.
- **Lyrics of more songs:** of 163 titles that LRCLIB was asked for, lyrics now come up for 141; it was 79. Of 58 songs broadcast later, for 50. LRCLIB has 146 and 50 of them. One row that spells or times a song in its own way used to take the whole song away. Now each line is put to the vote. A text has a vote for every album it is listed under; copies without an album of their own have one together. "Last Friday Nite (TGIF)" is found as "Last Friday Night (T.G.I.F.)".
- **New name:** the button Ambient mode on the Radio page is now Lyrics & Ambient (Lirik & Ambien). What it opens is unchanged.
- **Ambient and the car together:** the phone's Ambient mode keeps its lyrics while a car is connected. A line tapped there is right in the car too.
- **Tuned in halfway:** nobody says where in the song we are, so the car shows only its name until the next song. The singing gave it away in 16 of 337 tries with songs not heard before (5%). On Fly FM, Kool 101 and Suria FM that holds for every song. A passenger can tap the line being sung in Ambient on the phone.
- **From the start of a song** the time comes from the title and is approximate ("≈"): in 13 new broadcasts 9 titles came within 2 s of the song, the others 5 to 9 s off, and delivery adds up to 4.5 s. When LRCLIB has the song with clearly different timings and none that most have, the car shows the name only, until the singing or a tap on the phone decides.
- **Programme guide:** EPG.pw writes Malaysian time as if it were UTC, so radio and TV named the programme of eight hours before. The app now tells from live programmes with a fixed hour (six on weekday mornings on six stations, the news at eight on TV1 and TV3) which it is: three stations, TV and radio among them, must say so on two days each. When they contradict each other or are too few, no programme is named. A guide in another time zone, such as +0800, is read as it says.
- **Advertisements:** Hot FM, Kool 101 and Fly FM name themselves as the artist during breaks ("HOT-FM • Masih Nombor 1"). That is no song: nothing is sent to LRCLIB and the app no longer says that it has no lyrics for it.
- **Dev builds** say in Ambient, in small letters, why there is a line or none.
- **Prayer:** the names stand in the middle above their times. While Fajr lasts, Ambient and the Prayer page say when it ends, at sunrise (Syuruk), as the widget does. They named Dhuhr.
- **Screen:** on phones and tablets the app no longer keeps the screen on during radio, in Ambient neither. It turns off as set on the device, and the radio plays on. TVs stay on, and so does video.
- **Tested:** five short tests of Dev builds in a parked Honda Civic. In the first lyrics came up, and it showed that Android Auto there has room for a title and an artist only. In the second none did: some songs were turned down for one odd row, others had been joined halfway. In the third, with build 12, the line came with the next song on MIX and changed with it, one at a time. In the fourth, with build 13, no line came at all (see above). In the fifth, with build 14, the song stood on top with the line being sung and the next below it, on the beat of the phone; Android Auto cut the rest off.

## 0.9.2 • Lyrics stay for every song

- **Fixed:** after ten minutes or more, lyrics of the next songs could stay away until Ambient was opened again. The stations' playlists say 10 seconds for pieces of 9.985, so the app came to take the song before for the next one.

## 0.9.1 • Lyrics on by default

- **No setup:** Lyrics in Ambient is on from the start, also after an update. Who turned it off keeps it off.
- **Told once:** the first Ambient says that song titles go to lrclib.net. Settings → Lyrics in Ambient explains the rest and turns it off or on.

## 0.9.0 • Lyrics in Ambient mode

- **Where:** Settings → Lyrics in Ambient. In 0.9.0 it was off until turned on there. While on, the app sends the artist and title to lrclib.net.
- **Four lines at a time:** on ERA, SINAR, GEGAR, MIX, HITZ, LITE and Hot FM a song that begins while you listen moves along by itself. The time is approximate.
- **Tuned in halfway, or on Fly FM, Kool 101 and Suria FM:** all lines are shown. Tap the one being sung, or use up and OK on a remote, and it goes on from there. Tapping also corrects a time that is off.
- **No lyrics:** many songs are not in the database. The app says so and Ambient stays as it was.
- **Privacy:** no microphone, and no sound leaves the device. Notes about songs heard, 4 MB at most, without sound or lyrics, stay on the device and go when you turn this off.
- **Limits:** see [QA/lyrics](QA/lyrics/README.md). Lyrics belong to their owners.

## 0.8.9 • Syuruk in the widget

- **Syuruk (Sunrise):** a sixth time between Fajr and Dhuhr, from the same JAKIM row. It has no alert, because it is not a prayer.
- **Fajr time remaining:** from Fajr to Syuruk the widget counts down to Syuruk, then goes on to Dhuhr. Before Android 7, which has no countdown, it says "Fajr ends at". This adds one widget alarm a day, seven at most.
- **Layout by measured text:** six times in one row where the longest name fits at the phone's text size, two rows of three where it does not and there is height, and only the next time on widgets too small for either. A wider or taller widget never shows fewer times. A strip from 88 dp tall now shows them too.
- **AM and PM:** the single row leaves them out below 360 dp. The next time above it keeps them.
- **Placing a widget:** a request ends two minutes after it began, also if the phone slept. IDs from before Off are doubted for 12 seconds, because Android can take ten to announce the change. If Android kept the old widget, the app says so and adds no second one. Back means Cancel. Each request has its own answer.
- **Tests:** WidgetRenderTest measures 10,000 renders over 20 widths, 37 heights and five text sizes for cut, overlapping or too small text. Text before Android 8 and real launchers are not covered by it.

## 0.8.8 • Widget switch

- **Four states:** Settings → Prayer widget shows Active, Off, Not placed or Adding…. Active means Android has registered a widget. No app can check that the launcher really draws it.
- **Adding:** one request at a time. It waits up to 15 seconds (3.3 before 0.8.9) for Android to register the widget, asks the launcher once, survives leaving the app and coming back, and ends after two minutes at most. Android does not report a refusal by the user, so the app then says "not confirmed", never "failed".
- **By hand:** Add manually is always in the same menu, with steps and what to check if the widget is not listed. Widget diagnostics shows the launcher, Android version, registration and last result, on the phone only.
- **Off:** removes every widget, hides it from the launcher's list and stops the alarms and timetable jobs nothing else needs. Prayer alerts and Smart Prayer Pause keep theirs.
- **Size:** placed as 3 × 2 instead of 4 × 2, so it needs less free space. That size shows the five times without AM or PM. Every larger size is unchanged.
- **Tests:** WidgetSetupTest drives the real Settings screen against a simulated launcher, plus 2,000 random steps against an independent model. No real launcher has been tested yet.

## 0.8.7 • Prayer widget

- **Home screen widget:** next prayer with a live countdown, today's five times, Hijri date and zone. All of it comes from the same validated JAKIM timetable as the Prayer tab. A wrong zone or missing month shows a message, never old times.
- **Sky:** the background follows the day's real prayer times, with the sun or moon travelling along an arc. The moon's shape is a decoration based on the Hijri day.
- **Sizes:** resizable from a small square or thin strip to a large card that adds Imsak, Syuruk, Dhuha and the last radio station. Buttons open Qibla and start or pause radio.
- **Add it:** Settings → Prayer widget, or hold the home screen → Widgets → MyStationX.
- **Alarms:** the countdown is drawn by the launcher. Prayer changes and midnight, at most six a day, use an alarm that also runs in Doze. Prayer alerts share that one alarm, because Android limits such alarms per app. The sun moves with an alarm that never wakes the phone, plus one hourly system refresh. Without the Alarms & reminders permission, or if the phone maker delays alarms, a change can be some minutes late and the countdown then runs below zero.
- **Alerts:** every wake-up first shows an alert that is due and not yet shown, so a redraw, repeat or late alarm cannot lose or double it. If two are due, only the newer is shown. Turning an alert off silences it at once. An alert 15 minutes late or more is skipped, Imsak ends when Fajr begins, and an alert two minutes late or more says so.
- **Sync:** the background timetable job waits for a network, backs off from 15 minutes after a failure and is never restarted by a redraw. Only one download runs per zone, and a job the system stops saves nothing.
- **Tests:** QA/WidgetTest.java compares the widget with the prayer alerts for every minute of December 2026 and January 2027. app/src/test renders the real layouts with Robolectric in 156 sizes and checks that no text is cut, also with the fixed text sizes used before Android 8 (pictures in app/build/widget). Check now runs them. No launcher, phone or battery measurement has been tested yet.

## 0.8.6 • Stability and sharper station logos

- **Prayer zones:** near a zone border the app now names the neighbouring JAKIM zone and asks for confirmation. On 26 December 2026 the parser matched every December day for all 60 zones against e-Solat and the MPT Waktu Solat API.
- **Month end:** in the last seven days of a month the app also saves the official e-Solat timetable for the next month, so the first Fajr has a countdown and alert even if a later sync fails.
- **Logos:** all 60 station logos are now 400 px or larger. The 59 low-resolution originals (100 to 320 px) were upscaled with Real-ESRGAN (anime model) from the same artwork. Android Auto gets 400 px URI images and larger embedded thumbnails. Logos with their own coloured background (Suria, BFM, Cats FM, Rakita) fill the whole tile without a white frame. Tiny taglines inside some logos are reconstructed and may not be exact. The host chooses the number of grid columns, so the app cannot set five or six per row.
- **Calls:** a stream lost while focus is suppressed restarts when focus returns. Reconnects wait during a ringing or active call, because a refused focus request would cancel playback.
- **Weak coverage:** after a station has played steadily for 60 seconds, reconnects continue every 30 seconds for about 14 minutes of waiting. A station that never played still stops after six attempts.
- **Guide data:** the EPG file is cached for 12 hours, waits 30 minutes after a failure and uses its own thread. Radio never downloads it on metered data.
- **Volume levelling:** at most -6 dB, moving gradually. It previously reached -9.9 dB and could follow speech.
- **TV on Android Auto:** off in this release. The launcher entry never appeared on the test car, so blocking while driving could not be verified. TV on phones, Android TV and Mi Box is unchanged.

bash QA/release.sh builds and aligns with Gradle. With KEYSTORE set it signs and rejects any certificate other than QA/signer.sha256. None of these changes has been tested on a phone or head unit.

## 0.8.5 • Android Auto artwork resolution

The 0.8.4 release used the installed package name for dynamic resource lookup, which differs from the resource table namespace in the signed APK. Station artwork now loads directly from the packaged station assets. The fallback and navigation icons use compiled drawable IDs. Navigation artwork has a transparent background so the host can tint the glyph. URI and disk cache keys use v2.

QA/CarIconProbe.java checks 60 station entries plus four navigation IDs against the signed resource table. Run with the compiled app classes, org.json, APK path and aapt dump resources output. The host checks do not verify physical head unit rendering.
## 0.8.4 • Android Auto station artwork

Station lists now use versioned local content URIs and small embedded thumbnails. Thumbnails use a per-list pixel budget and are omitted above 120 items. Built-in radio stations use their bundled logos. Unknown stations fall back to a radio symbol. The read-only station provider only renders packaged car icons and does not expose listening history, private files or song artwork. Playing media retains dynamic cover priority and uses the station URI as fallback.

Validation includes logo mapping, image decoding from the signed package, provider registration, invalid key rejection and thumbnail memory calculations. Android Auto rendering requires a connected head unit test.
## 0.8.3 • Song history, Qibla and hourly updates

Song history merges the same artist and title on the same station within ten minutes, keeping the newest entry. Existing history is cleaned on opening or adding a song. The list refreshes while open and retains up to 50 entries. The oldest recordings of metadata and their cached thumbnails are evicted. Audio is never recorded.

Prayer → Qibla compass → Calibrate guides a figure-eight movement followed by a two-second stability check. Android handles sensor calibration. Stable readings do not establish absolute heading accuracy. Verify with a known local direction. Test vibration requests two pulses on supported hardware. Device haptic settings may affect feedback.

The update interval is one hour while active, with an hourly OS-scheduled background job. Users still running 0.8.2 check at their previous five-minute cadence. Notification visibility depends on playback, focus, system settings and the user's Later selection. Manual checks remain available. Tests cover simulated timestamps and sensor traces. Hardware verification remains necessary.
## 0.8.2 • Automatic update detection

Automatic checks and Settings → App updates both start with the GitHub contents API on the updates branch. Each API request has a fresh URL. Automatic checks fall back to GitHub Raw on HTTP errors (including rate limits), network errors, invalid metadata or a feed older than the installed build. An equal API version does not trigger a second automatic request. Manual checks cross-check Raw on equality. Neither source may replace a newer pending offer with an older version. The APK still downloads only after user approval.

In 0.8.2 the five-minute interval applied while open or playing. In 0.8.3 it is one hour. Background jobs remain OS scheduled. While playback is active the app uses a notification when permitted and can present the pending offer on return to an idle, focused screen. Do not force-stop the app during testing.

QA/AutoProbe.java is an optional live JVM test. Compile with Release.java and org.json, then run with the installed and expected numeric version codes. It uses curl for HTTPS transport and the production due and probe logic for two automatic ticks one interval apart. A release can be published between ticks. This exercise does not test Android JobScheduler, notification rendering or installation.
## 0.8.1 • Auto Ambient

Settings → Auto Ambient offers Off, 1, 3, 5 (default), 10, 15, 30 and 60 minutes. The focused app keeps the screen awake during active radio playback while this option is on. A single delayed callback opens the fullscreen display after inactivity. Touch, remote input and station changes restart the wait. Metadata updates do not. Leaving the app, opening a dialog or pausing cancels the countdown.

Tap or press a remote key delivered to the automatic display to return without stopping the radio. Android may handle system keys directly. Manual Ambient mode keeps its player controls. Android Auto retains its own media interface.

QA includes simulated deadlines and static input wiring checks. No physical device or emulator interaction was tested.
## 0.8.0 • Radio and prayer

- Play a station and choose Radio → Lyrics & Ambient (Lirik & Ambien). The fullscreen view shares the existing audio meter, shows available artwork, a local clock and the next cached JAKIM prayer in Malaysian time. Close returns to browsing without stopping playback. The screen stays awake while the view is open.
- Radio or Library → Song history lists up to 50 identified songs, newest first. Select an entry to copy its text. Station, artist/title and time are saved locally. Small 96 px covers are cached when available and may be evicted. Clear all asks for confirmation. No broadcast audio is stored.
- Prayer or Settings → Smart Prayer Pause defaults to Off. Select 5, 10, 15, 20, 30, 45 or 60 minutes. Check the zone and monthly schedule in Prayer. Five daily prayers are considered independently of notification preferences. No Imsak or sunrise pause. Live radio resumes at the current broadcast position. Manual commands, station changes, zone or duration changes, expired sleep timers and lost private output can cancel automatic resume. TV playback is excluded.
- Scheduling runs within the radio service without new wake locks. Device sleep or service termination may delay or prevent a trigger. Starts 60 seconds late and resumes 120 seconds late are skipped. In-app controls are for phones, tablets and Android TV. Android Auto retains its media interface.

Validation covers 80 JVM checks repeated three times, including two 32 MB test heap runs, plus Android compilation and package verification. These tests do not measure app RAM, playback, rendering or timing on a physical device.
## 0.7.6 • Qibla feedback

Prayer → Qibla compass gives a 90 ms pulse on supported phones by default. A switch saves the preference locally. A green ring marks stable alignment. Both raw and filtered readings must remain within ±3° for 300 ms. The next pulse requires moving at least 7° away for 300 ms, then realigning. This tolerance describes the UI and does not guarantee sensor accuracy. Keep the phone flat and away from magnetic interference.

Three identical runs of 76 JVM checks include simulated sensor traces. Hardware vibration, compass accuracy and physical installation remain untested.
## 0.7.5 • Pinned radio player

The Radio banner stays above the scrolling tools, filters and station list. The layout switches to compact controls on short displays. Below 460 dp in height, the duplicate mini player is hidden on this tab. Tap the station name for playback options or long-press to toggle favourites in this mode. Other tabs and Android Auto media templates keep their existing controls.

Three runs of 73 JVM checks include 11 screen size calculations and static layout checks. These do not exercise rendering, remote focus, installation or playback on physical devices.

## 0.7.4 • Artwork and update checks

Online artwork is enabled by default. When embedded artwork is missing, matching sends the artist and song title to Apple. Choose Radio → Album art → Offline only to disable online matching. Saved preferences remain in effect. Matches depend on station metadata and catalogue availability.

Manual checks start with the GitHub contents API and cross-check raw GitHub if no upgrade is returned. In 0.7.4 through 0.8.1 automatic checks used Raw first. Version 0.8.2 supersedes that policy. A newer pending release takes precedence over stale results. The update button still requires confirmation. JVM tests ran three times (71 checks per run). Hardware installation and playback require device testing.
## Updates

Checks start automatically. The app checks GitHub on first launch and approximately every hour while open or playing, with an overdue check on return. Android JobScheduler provides an hourly background fallback subject to network, power limits and OS scheduling. No exact alarm or keepalive service is used for app updates. Force-stopping suspends checks. GitHub caches can delay visibility.

Android 13+ may request notification permission. If disabled, open the app for the in-app offer. Updates are optional. Later defers that release for 24 hours. A newer release can still be offered. Settings → App updates checks manually. Playback should be stopped before installation. Android Auto uses the phone installation.

Only the manifest is fetched automatically. Update authorizes a specific release. If necessary, Android opens the install permission screen for MyStationX. This permission is separate from notification permission. Return within ten minutes to continue. The app checks the APK size, SHA-256, application ID, version, and signing certificate before requesting Android confirmation. It never requests unattended installation. Older builds follow their own update rules until upgraded.

## Build and validation

The source branch is release/0.7.0. Releases follow AGENTS.md. No secrets in Git. Keep main untouched. Use JDK 21, SDK 35 and Gradle release variant. APK built with SDK 35 AAPT2, ECJ, D8, zipalign and apksigner. Run bash QA/test.sh with ANDROID_HOME set. QA/UpdateTest.java accepts paths to latest.json and the public APK for an additional digest and size check. See QA/README-0.7.0.md for existing media features and native/ for native sources.

The three host JVM runs test update policy and payload validation. No physical installer, OEM permission dialog, background timing or head unit test. Device QA should check first launch, denied notifications, Later, opening from a notification, busy playback, declined and approved installation permission, Android confirmation and preservation of favourites.

## 0.7.3 • Radio artwork and shortcuts

Version 0.7.3 introduced Album art, Sleep timer and Smart audio below the banner. Album art → Enable online sends the artist and title to Apple for matching. Offline only keeps embedded images and local track cards. The station logo remains available without track data. A track card is a locally drawn fallback, not an album match.

Accept the numbered HTTPS Apple artwork hosts with and without the -ssl suffix. Retry delayed requests after rapid changes and ignore stale results. The parser matched Elly Mazlein • Bungaku Bakawali in the Malaysia search response. Three identical runs of 68 JVM checks, two with a 32 MB heap. The audio service and HDMI recovery implementation are unchanged. Mi Box rendering and playback still require device testing.
