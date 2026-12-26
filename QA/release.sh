#!/bin/bash
# Build, align and (when a keystore is given) sign and verify a release.
#   ANDROID_HOME=... bash QA/release.sh                       unsigned candidate only
#   KEYSTORE=/path/key.jks ANDROID_HOME=... bash QA/release.sh   apksigner prompts for the password (or reads KS_PASS)
# An unsigned candidate can be signed elsewhere: UNSIGNED=/path/file.apk KEYSTORE=... bash QA/release.sh
# Keep the keystore and password outside this repository.
set -eu
cd "$(dirname "$0")/.."
tools=$ANDROID_HOME/build-tools/35.0.0
version=$(sed -n 's/.*versionName "\(.*\)"/\1/p' app/build.gradle)
out=build/release; mkdir -p "$out"
if [ -z "${UNSIGNED:-}" ]; then
 ./gradlew --no-daemon ${GRADLE_ARGS:-} :app:assembleRelease
 UNSIGNED=$out/MyStationX-$version-unsigned.apk
 "$tools/zipalign" -f -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk "$UNSIGNED"
fi
"$tools/zipalign" -c -P 16 4 "$UNSIGNED"
"$tools/aapt2" dump badging "$UNSIGNED" | head -1
if [ -z "${KEYSTORE:-}" ]; then echo "UNSIGNED candidate: $UNSIGNED"; exit 0; fi
test -s QA/signer.sha256 || { echo 'QA/signer.sha256 is missing: the release key is not set up yet' >&2; exit 1; }
# Accept keytool style (upper case, colons) as well as apksigner style.
want=$(tr -d '[:space:]:' < QA/signer.sha256 | tr '[:upper:]' '[:lower:]')
[[ $want =~ ^[0-9a-f]{64}$ ]] || { echo 'QA/signer.sha256 must hold one SHA-256 fingerprint' >&2; exit 1; }
apk=$out/MyStationX-$version.apk
pass=(); if [ -n "${KS_PASS:-}" ]; then pass=(--ks-pass env:KS_PASS); fi
"$tools/apksigner" sign --ks "$KEYSTORE" ${pass[@]+"${pass[@]}"} --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out "$apk" "$UNSIGNED"
got=$("$tools/apksigner" verify --print-certs "$apk" | sed -n 's/.*certificate SHA-256 digest: //p')
if [ -z "$want" ] || [ "$got" != "$want" ]; then rm -f "$apk"; echo "WRONG KEY: this APK could not update the installed app" >&2; exit 1; fi
sha256sum "$apk"; echo "Signed with the expected MyStationX certificate: $apk"
