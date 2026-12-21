#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?}"
bt=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.0"}
jar=${ANDROID_JAR:-"$ANDROID_HOME/platforms/android-35/android.jar"}
src=app/src/main/java/org/mawja/offline
mkdir -p build/device
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" -d build/device "$src"/{Envelope,Lan,ReedSolomon,Tones,Bridge}.java tests/AndroidCheck.java
"$bt/d8" --lib "$jar" --min-api 26 --output build/check.jar $(find build/device -name '*.class')
if [ "${1:-}" != "--build-only" ]; then
  adb push build/check.jar /data/local/tmp/mw-check.jar
  adb shell chmod 444 /data/local/tmp/mw-check.jar
  adb shell 'CLASSPATH=/data/local/tmp/mw-check.jar app_process / org.mawja.offline.AndroidCheck'
fi
