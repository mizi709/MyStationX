# MyStationX 0.7.2 • Mizi

[Download MyStationX-0.7.2.apk](https://raw.githubusercontent.com/mizi709/MyStationX/updates/MyStationX-0.7.2.apk) • Android phone, TV, Mi Box and Android Auto media. Release ID my.sonar.raya.direct.test, code 13. The current signing certificate starts at 0.6.2. Keep existing data when installing over a matching signed build. Do not uninstall the older 0.6.0 Beta without protecting its data.

## Updates

Checks start automatically. The app checks GitHub on first launch and approximately every five minutes while open or playing, with an overdue check on return. Android JobScheduler provides a 15-minute background fallback subject to network, power limits and OS scheduling. No exact alarm or keepalive service is used for app updates. Force-stopping suspends checks. GitHub caches can delay visibility.

Android 13+ may request notification permission. If disabled, open the app for the in-app offer. Updates are optional. Later defers that release for 24 hours. A newer release can still be offered. Settings → App updates checks manually. Playback should be stopped before installation. Android Auto uses the phone installation.

Only the manifest is fetched automatically. Update authorizes a specific release. If necessary, Android opens the install permission screen for MyStationX. This permission is separate from notification permission. Return within ten minutes to continue. The app checks the APK size, SHA-256, application ID, version, and signing certificate before requesting Android confirmation. It never requests unattended installation. Older builds follow their own update rules until upgraded.

## Build and validation

The ongoing source branch is release/0.7.0. Publish signed releases and latest.json atomically on updates following AGENTS.md. No secrets in Git. Keep main untouched. Use JDK 21, SDK 35 and Gradle release variant. APK built with SDK 35 AAPT2, ECJ, D8, zipalign and apksigner. Run bash QA/test.sh with ANDROID_HOME set. QA/UpdateTest.java accepts paths to latest.json and the public APK for an additional digest and size check. See QA/README-0.7.0.md for existing media features and native/ for native sources.

The three host JVM runs test update policy and payload validation. No physical installer, OEM permission dialog, background timing or head unit test. Device QA should check first launch, denied notifications, Later, opening from a notification, busy playback, declined and approved installation permission, Android confirmation and preservation of favourites.
