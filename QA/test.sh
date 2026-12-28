#!/bin/bash
set -eu
mkdir -p build/qa5
test -s build/qa5/json.jar || curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o build/qa5/json.jar
cp="build/qa5:build/qa5/json.jar:$ANDROID_HOME/platforms/android-35/android.jar"
javac -cp "$cp" -d build/qa5 QA/{Check5,Check6,UpdateTest,SmartTest,SpectrumTest,CarTest,LruCache,PrayerTest,RadioHealthTest,GuideTest,WidgetTest}.java app/src/main/java/my/sonar/raya/{Routes,PrayerFetch,Release,Smart,PrayerPlan,Spectrum,Tone,Library,CarRadio,TVSources,Playlist,Times,PrayerMath,RadioHealth,Guide,WidgetPlan}.java
for t in Check5 Check6 UpdateTest SmartTest SpectrumTest CarTest PrayerTest RadioHealthTest GuideTest WidgetTest;do java -ea -cp "$cp" my.sonar.raya.$t;done
javac -d build/qa5 app/src/debug/java/my/sonar/raya/LyricCall.java QA/LyricCallTest.java
java -ea -cp build/qa5 my.sonar.raya.LyricCallTest
bash QA/release-clean.sh
