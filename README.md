# MyStationX 0.7.1 • Mizi

Android phone, TV, Mi Box and Android Auto media. Package `my.sonar.raya.direct.test`, versionCode 12. Release branch `release/0.7.0` contains Android sources. The earlier [0.7.0 checkpoint](https://github.com/mizi709/MyStationX/commit/063a3517b77fe8631ceba6c0cd777fa60ef082f5) precedes the updater. See QA/README-0.7.0.md for audio, prayer and hardware limitations.

## Install and update

[Download the signed APK](https://raw.githubusercontent.com/mizi709/MyStationX/updates/MyStationX-0.7.1.apk). Install once over 0.6.2 through 0.7.0 with the matching certificate. Original Beta 0.6.0 uses a different signer. Do not uninstall without protecting user data. Use Settings → App updates to check now, allow notifications and manage installation permission for MyStationX.

- JobScheduler requests hourly checks with network connectivity. Android decides the exact time. App startup also checks if overdue. Force-stop and power management can delay jobs.
- Default Auto downloads newer versions on unmetered networks. Notify-only and Off are available. Check now may use mobile data. No GitHub login or embedded token.
- The app reads latest.json from the public updates branch. It constructs a fixed HTTPS URL using the version number. It checks file length, SHA-256, package, version, installed signer and downgrade protection. It streams the APK into cache, then rechecks the digest while writing the PackageInstaller session.
- Android 12+ may permit automatic self-update after permission is granted. The app defers silent install during active playback and foreground use. When confirmation is necessary, use the phone or TV notification or Settings → App updates. Do not install from a head unit while driving. Android Auto runs the phone installation.
- The public updates branch is an atomic APK and manifest feed. A source commit alone does not trigger installation. Push the APK first as a verified blob, then publish it and latest.json in the same commit. Keep earlier APK paths intact. Never republish an existing version code. See AGENTS.md for the release checklist.

## Build and verify

JDK 21, Android SDK 35 and Gradle wrapper. Use the release variant and keep signing material outside the repository. The distributed binary was built from these sources with AAPT2, ECJ, D8, zipalign and apksigner. See native/ for native rebuild instructions. Run bash QA/test.sh with ANDROID_HOME set. Use QA/UpdateTest.java with two arguments, the manifest and downloaded APK, for a payload check.

The JVM tests exercise policy logic and payload validation. Installer confirmation, background scheduling, OEM restrictions, playback continuity and the device upgrade path require real devices. No GitHub Actions publishing.
