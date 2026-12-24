# MyStationX Android • Mizi

Use release/0.7.0 as the ongoing source branch until Mizi requests another branch. Preserve the 0.7.0 checkpoint in its git history. After each approved app change, run the relevant tests, build, verify and push source here. Keep main untouched. Do not run GitHub Actions for APK distribution. Do not push iOS, MyMusicX, local properties, keystores, credentials, recovery files or unsigned APKs.

For each verified release publish only the signed APK and its version manifest on the public updates branch. Never serve an arbitrary commit as an app update. Increment versionCode, retain applicationId my.sonar.raya.direct.test and compare the signer against QA/0.7.0-signature.txt. If the original signing key is unavailable, stop publication. Keep settings, radio controls, Android Auto and parked-only video separate. State what was tested on hardware separately from JVM checks. Return a downloadable APK in chat.
