# MyStationX 0.7.0 • Mizi

Android package my.sonar.raya.direct.test • versionCode 11. Signing certificate checked against 0.6.4. This key line begins at 0.6.2. The original Beta 0.6.0 uses a different key. Do not commit a keystore or passwords. Build the release variant with SDK 35, JDK 21 and Gradle. The delivered package used SDK 35 AAPT2, ECJ, D8, zipalign and apksigner. sign-070.sh checks the exact bundled unsigned candidate and signer. Native sources and notices in native.

## Using the update

- Settings → Smart audio has station balancing, offline retry, local suggestions, artwork, optional Apple cover lookup and TV HDMI continuity. Car EQ is the separate dialog action. Save any toggle changes before opening Car EQ.
- Normalisation reduces loud PCM radio levels. No system volume changes. Car EQ applies to stations selected through MediaSession browsing or voice, subject to hardware equalizer support.
- For you uses local favourites and recents. Recognition uses broadcast metadata. Embedded artwork and station logos work without an external search. Optional Apple lookup sends artist and title only as the search term, checks both fields and requests artwork only. It does not identify untagged audio by fingerprint. Android Auto decides whether to show media actions and artwork.
- Sleep timer is session-only. Tap the station name or open Settings while streaming. Android Auto can request a 30-minute timer via a custom playback action if the host exposes it.
- Prayer → Daily notifications. Select the JAKIM zone first, allow notifications and optionally enable exact alarms for timely reminders. Times follow the last selected or detected Malaysian zone. Automatic location is refreshed while Prayer is open. No background GPS tracking. Iftar is daily when selected. Maghrib and Iftar share an alert. Coincident Imsak and Fajr share one alert. No azan recording. Older or missing data, OS restrictions and force-stop can delay or prevent delivery.

## Verification and remaining checks

QA/0.7.0-tests.txt is one of three identical JVM runs. 59 PASS lines per run. Two with -Xmx32m on the test harness only. These include 93 dates in three JAKIM fixtures, display route decision table, network backoff, timer, radio level control, metadata matching, OTA data filters and watchdog simulations. APK signature v1/v2/v3, ZIP integrity, 16 KB zipalign and update identity checked. Image cache limit reduced from 6 to 3 million bytes, thread pools from seven workers to five, radio maximum buffer duration from 55 to 36 seconds. No measured device RAM or battery claim.

No hardware, emulator, live artwork API, real notification delivery or continuous streaming validation. Test phone, Android Auto and Mi Box with a home theater. Play a station, switch off only the display for 5 minutes and switch back on three times. Confirm uninterrupted audio where HDMI remains available. Repeat after deliberate pause and stop and ensure silence. Check Wi-Fi return during playback. HDMI power control, full device sleep, receiver audio routing and OS audio focus can override the app. If reproducing, record time, route, model, firmware and AndroidRuntime logcat, excluding private streaming URLs.
