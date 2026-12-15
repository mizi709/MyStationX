#!/bin/bash
set -eu
mkdir -p build/radio
javac -d build/radio app/src/main/java/my/sonar/raya/RadioHealth.java QA/RadioHealthTest.java
java -ea -cp build/radio my.sonar.raya.RadioHealthTest
