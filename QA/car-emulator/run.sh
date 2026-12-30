#!/bin/bash
# Android Auto's place is taken by a second app, in a process of its own, with a real MediaBrowser and MediaController.
# Real: service, media session, lyric engine, connection query and broadcast. Made up: Android Auto, the player's titles
# and clock, LRCLIB. There is no sound. Never on a phone with Android Auto: the second app takes its name.
# Needs a running emulator, ANDROID_HOME with platform 35 and build-tools 35.0.0, and git. Works in a copy under build/.
set -e
cd "$(dirname "$0")/../..";Q=$PWD/QA/car-emulator;W=$PWD/build/car-emulator;BT=$ANDROID_HOME/build-tools/35.0.0;J=$ANDROID_HOME/platforms/android-35/android.jar;A="$ANDROID_HOME/platform-tools/adb -e"
rm -rf "$W";mkdir -p "$W/cls";git clone -q . "$W/app"
D=$W/app/app/src/debug;mkdir -p "$D/java/my/sonar/raya";cp "$Q/Probe.java" "$D/java/my/sonar/raya/";cp "$Q/probe-manifest.xml" "$D/AndroidManifest.xml"
sed -i 's/ordinary!=null)session.setMetadata(shown());/ordinary!=null)session.setMetadata(Probe.sent(shown()));/' "$W/app/app/src/main/java/my/sonar/raya/Audio.java"
[ "$(git -C "$W/app" diff --numstat|cut -f1,2)" = "$(printf '1\t1')" ] # one line changed, or stop here
(cd "$W/app";./gradlew -q $GRADLE_ARGS assembleDebug)
cd "$W";javac -nowarn -source 8 -target 8 -cp "$J" -d cls "$Q/Host.java" 2>/dev/null;"$BT/d8" --lib "$J" --min-api 21 --output . cls/fake/host/*.class
make(){ # package, file, extra
 echo "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"$1\"><uses-sdk android:minSdkVersion=\"21\" android:targetSdkVersion=\"25\"/><application android:label=\"fake\"><service android:name=\"fake.host.Host\" android:exported=\"true\"/>$3</application></manifest>" >"$2.xml"
 "$BT/aapt2" link -I "$J" --manifest "$2.xml" -o "$2-raw.apk";zip -qj "$2-raw.apk" classes.dex;"$BT/zipalign" -f 4 "$2-raw.apk" "$2.apk";"$BT/apksigner" sign --ks "$Q/../test-only.jks" --ks-pass pass:android --ks-key-alias test "$2.apk"
}
G=com.google.android.projection.gearhead;O=com.google.android.googlequicksearchbox
make $G car '<provider android:name="fake.host.Host$State" android:authorities="androidx.car.app.connection" android:exported="true"/>'
make $O other ''
SDK=$($A shell getprop ro.build.version.sdk|tr -d '\r');LOW=;[ "$SDK" -ge 34 ]&&LOW=--bypass-low-target-sdk-block
$A install -r -g app/app/build/outputs/apk/debug/app-debug.apk;$A install -r $LOW car.apk;$A install -r $LOW other.apk
h(){ $A shell am startservice -n $1/fake.host.Host --es do $2 ${3:+--es v $3} >/dev/null 2>&1;sleep 3;}
p(){ $A shell am broadcast -n my.sonar.raya.direct.test.dev/my.sonar.raya.Probe --es do $1 >/dev/null;sleep ${2:-3};}
$A logcat -G 4M||true;$A logcat -c
p prefs;h $G car 0;h $G connect
for i in $(seq 60);do $A logcat -d -s HOST:I|grep -q ": connected @"&&break;sleep 1;done;$A logcat -d -s HOST:I|grep -q ": connected @" # or stop here
sleep 3;p radio;p status
h $G car 2;p status                # the package name alone is not enough
p trust;h $G car 2;p status
h $G again;p status                # twenty more browsers come and go
p lines 40;p songs 330             # twenty songs, each after 2.5 s with an artist only
p mixed 13               # the title of another song is what the plain stream called this one
p lines 8;h $O connect;h $O lyrics;p status  # another app presses the button: nothing
h $G lyrics;p status;h $G lyrics;p status 5
h $G car 9;p status;h $G car 2;p status 5;h $G car 0;p status;h $G car 2;p status;h $G bye;p status
$A logcat -d -s HOST:I PROBE:I AndroidRuntime:E >log.txt
grep -v 'GOT\|PUT\|SONG' log.txt;python3 "$Q/judge_test.py" "$Q";python3 "$Q/judge.py" log.txt $SDK
