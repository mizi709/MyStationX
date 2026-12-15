# MyStationX 0.6.0 • Mizi

Beta for Android phones, tablets, TV and Android Auto audio. The standalone beta package my.sonar.raya.direct.test (versionCode 6) uses the same package and signing certificate as Beta 0.5.0. Install over 0.5.0 to retain settings. SONA Direct 0.3.0 is a separate installation. Project minimum API 21 and target 35. ARMv7 requires NEON. Model compatibility and Android Auto certification are unverified.

## Navigation

- Radio, Live TV, Prayer, Settings and Library. English by default. Select Settings → Language / Bahasa to switch to Malay. Long press a station to save it. Select the wordmark to open About and radio diagnostics. On TV, press MENU for Pause or Stop, or use the pinned controls. Use the player menu for software AVC or RGB if hardware video renders incorrectly.
- Live TV has four RTM channels, Astro AWANI and 13 linear movie, action, thriller or anime channels. The previous foreign news, Media Prima TV, on-demand films and music catalogue are removed. Media Prima radio remains. Streaming stays in Media3. A top resolution of 2160p is a player limit. The actual tracks depend on the source, device, output and network. Use CC to select an available language or load a matching external subtitle. Programme metadata is available only where supplied. Regional feeds can use a different language or schedule.
- Settings → Import M3U accepts clear HTTPS HLS or DASH streams in a trusted extended playlist (max 4 MB, 400 accepted entries). The title filter recognises RTM, AWANI, film, action and anime names, including HBO and AXN. No subscription, keys or private streams are supplied. Local imports override exact title matches. Favourites and history can retain links, so avoid secret URLs. The system schedules a persisted job every 24 hours when connected. Android can defer or skip runs under power, force-stop or network restrictions. Opening the app checks for expired data. The job downloads Radio Browser and three IPTV-org lists (movies, animation and Malaysia). The last usable data survives fetch errors. The status panel shows the cache date and number of TV feeds refreshed. Disabling daily updates stops scheduled and automatic network refresh, with existing links and manual refresh still available. Select Settings → Auto-tune now to refresh manually.
- Android Auto uses MediaBrowserService and MediaSession. Browse Radio, Favourites and Recent. The main list contains the 60 bundled stations. Saved and recently played radio links can also appear. The service handles voice queries such as “Play Perlis FM” if sent by the car host. TV and the visual prayer schedule stay on the normal app screens. Install the beta on the paired phone. Sideload visibility depends on Android Auto settings and distribution. See https://developer.android.com/training/cars/testing .

## Remote and Settings

The white outline with dark fill marks D-pad focus. The tinted fill marks the active category or tab. On Android TV press MENU for audio controls when radio is active. Settings follows Prayer. Appearance offers Sunset, Ocean, Jade, Orchid and OLED Gold. Audio equalization is off by default. Choose Flat, Bass, Speech, Cinema, Treble or Custom. Custom offers ±10 dB at five reference frequencies mapped to the device EQ bands. Hardware limits and passthrough outputs may prevent effects. Audio effects use the current player session. Video quality, subtitles and decoder preferences apply on the next load.

On failure the player tries alternate links for the same channel. Radio uses normalized station names and supported providers. TV uses channel identifiers, tagged variants and approved hosts. Revma, StreamTheWorld and RTM include alternative format candidates. A matching link is a candidate and can fail. Automatic recovery can re-fetch a directory on failure, with a cooldown per media type. The app remembers the working candidate only while it remains eligible. Active playback is not interrupted by daily directory refresh. Imported M3U entries are managed locally.

## Prayer times and privacy

The Prayer tab requests foreground location only. Coordinates are matched on device to the bundled district map. Only the zone code is sent to e-Solat for the timetable. The last zone and its schedule are stored locally. When location is unavailable, the last zone is marked and Zone permits manual selection from 60 entries. Verify the zone near boundaries, on islands and in special areas such as highlands. The map is an estimate and does not cover every special region separately.

While this tab is active, location is checked about every five minutes in Auto mode and the display updates every minute using Malaysia time. A valid monthly table is cached, with a refresh after six hours or when today's date is missing. The weekly table is the fallback. Missing or out-of-date rows are never substituted for today. No background GPS, azan or alarm service. The next prayer excludes sunrise.

- Official timetable https://www.e-solat.gov.my/index.php?r=esolatApi/takwimsolat&period=month&zone=PLS01
- Zone names https://api.waktusolat.app/zones
- District geometry adapted from https://github.com/mptwaktusolat/malaysia.geojson (malaysia.district-jakim.geojson). See QA/zone-notes.md for limitations. Geometry stored in microdegrees as a binary polygon list.
- Radio Browser, IPTV-org, EPG.pw and broadcaster URLs receive relevant network requests. Artwork provenance is in artwork.tsv. Directory inclusion and sample playback do not grant redistribution rights. Verify rights before public release. Broadcaster names and marks are owned by their respective holders.
- AndroidX Media3 1.5.1, Apache 2.0. FFmpeg 8.1.4 and native adapter under LGPL 2.1 or later. Source archive, license and rebuild script in native/. Replace .so files by rebuilding and signing your own APK.

## Build and verify

Use JDK 21, Android SDK 35, Build Tools 35.0.0 and the included Gradle wrapper. Run ./gradlew :app:assembleDebug on a network with Google Maven and Maven Central access. For native build set ANDROID_NDK_HOME to NDK r28c and run bash native/build.sh from the root on Linux. No signing key is included. Run bash QA/test.sh with ANDROID_HOME set. See QA/RESULTS.md for the testing scope and the manual SDK build used for this beta.
