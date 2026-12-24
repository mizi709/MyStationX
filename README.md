# MyStationX 0.7.6 • Mizi

[Download MyStationX-0.7.6.apk](https://raw.githubusercontent.com/mizi709/MyStationX/updates/MyStationX-0.7.6.apk) • Android phone, TV, Mi Box and Android Auto media. Release ID my.sonar.raya.direct.test, code 17. The current signing certificate starts at 0.6.2. Keep existing data when installing over a matching signed build. Do not uninstall the older 0.6.0 Beta without protecting its data.

## 0.7.6 • Qibla feedback

Prayer → Qibla compass gives a 90 ms pulse on supported phones by default. A switch saves the preference locally. A green ring marks stable alignment. Both raw and filtered readings must remain within ±3° for 300 ms. The next pulse requires moving at least 7° away for 300 ms, then realigning. This tolerance describes the UI and does not guarantee sensor accuracy. Keep the phone flat and away from magnetic interference.

Three identical runs of 76 JVM checks include simulated sensor traces. Hardware vibration, compass accuracy and physical installation remain untested.
## 0.7.5 • Pinned radio player

The Radio banner stays above the scrolling tools, filters and station list. The layout switches to compact controls on short displays. Below 460 dp in height, the duplicate mini player is hidden on this tab. Tap the station name for playback options or long-press to toggle favourites in this mode. Other tabs and Android Auto media templates keep their existing controls.

Three runs of 73 JVM checks include 11 screen size calculations and static layout checks. These do not exercise rendering, remote focus, installation or playback on physical devices.

## 0.7.4 • Artwork and update checks

Online artwork is enabled by default. When embedded artwork is missing, matching sends the artist and song title to Apple. Choose Radio → Album art → Offline only to disable online matching. Saved preferences remain in effect. Matches depend on station metadata and catalogue availability.

Manual checks start with the GitHub contents API and cross-check raw GitHub if no upgrade is returned. Automatic checks use a rotating five-minute raw URL and fall back to the API on failure. A newer pending release takes precedence over stale results. The update button still requires confirmation. JVM tests ran three times (71 checks per run). Hardware installation and playback require device testing.
## Updates

Checks start automatically. The app checks GitHub on first launch and approximately every five minutes while open or playing, with an overdue check on return. Android JobScheduler provides a 15-minute background fallback subject to network, power limits and OS scheduling. No exact alarm or keepalive service is used for app updates. Force-stopping suspends checks. GitHub caches can delay visibility.

Android 13+ may request notification permission. If disabled, open the app for the in-app offer. Updates are optional. Later defers that release for 24 hours. A newer release can still be offered. Settings → App updates checks manually. Playback should be stopped before installation. Android Auto uses the phone installation.

Only the manifest is fetched automatically. Update authorizes a specific release. If necessary, Android opens the install permission screen for MyStationX. This permission is separate from notification permission. Return within ten minutes to continue. The app checks the APK size, SHA-256, application ID, version, and signing certificate before requesting Android confirmation. It never requests unattended installation. Older builds follow their own update rules until upgraded.

## Build and validation

The ongoing source branch is release/0.7.0. Publish signed releases and latest.json atomically on updates following AGENTS.md. No secrets in Git. Keep main untouched. Use JDK 21, SDK 35 and Gradle release variant. APK built with SDK 35 AAPT2, ECJ, D8, zipalign and apksigner. Run bash QA/test.sh with ANDROID_HOME set. QA/UpdateTest.java accepts paths to latest.json and the public APK for an additional digest and size check. See QA/README-0.7.0.md for existing media features and native/ for native sources.

The three host JVM runs test update policy and payload validation. No physical installer, OEM permission dialog, background timing or head unit test. Device QA should check first launch, denied notifications, Later, opening from a notification, busy playback, declined and approved installation permission, Android confirmation and preservation of favourites.

## 0.7.3 • Radio artwork and shortcuts

Version 0.7.3 introduced Album art, Sleep timer and Smart audio below the banner. Album art → Enable online sends the artist and title to Apple for matching. Offline only keeps embedded images and local track cards. The station logo remains available without track data. A track card is a locally drawn fallback, not an album match.

Accept the numbered HTTPS Apple artwork hosts with and without the -ssl suffix. Retry delayed requests after rapid changes and ignore stale results. The parser matched Elly Mazlein • Bungaku Bakawali in the Malaysia search response. Three identical runs of 68 JVM checks, two with a 32 MB heap. The audio service and HDMI recovery implementation are unchanged. Mi Box rendering and playback still require device testing.
