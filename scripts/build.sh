#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
bt=${BUILD_TOOLS:-"$ANDROID_HOME/build-tools/35.0.0"}
jar=${ANDROID_JAR:-"$ANDROID_HOME/platforms/android-35/android.jar"}
main=app/src/main
mkdir -p build/{gen,classes,dex}
aar=third_party/webrtc-150.7871.10.aar
bash third_party/fetch.sh webrtc
unzip -p "$aar" classes.jar >build/rtc.jar
find build/classes -type f -name '*.class' -delete
"$bt/aapt2" compile --dir "$main/res" -o build/res.zip
"$bt/aapt2" link -I "$jar" -A "$main/assets" --manifest "$main/AndroidManifest.xml" --java build/gen -o build/base.apk build/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$bt/core-lambda-stubs.jar" -classpath build/rtc.jar -d build/classes $(find build/gen "$main/java" -name '*.java')
"$bt/d8" --lib "$jar" --min-api 26 --output build/dex build/rtc.jar $(find build/classes -name '*.class')
python3 - <<'PY'
from zipfile import ZipFile, ZIP_DEFLATED
with ZipFile("build/base.apk","a",compression=ZIP_DEFLATED) as z, ZipFile("third_party/webrtc-150.7871.10.aar") as lib:
    z.write("build/dex/classes.dex","classes.dex")
    for n in lib.namelist():
        if n.startswith("jni/") and n.endswith(".so"): z.writestr("lib/"+n[4:],lib.read(n))
PY
"$bt/zipalign" -f -p 4 build/base.apk build/aligned.apk
if [ ! -f build/local.p12 ]; then
  keytool -genkeypair -keystore build/local.p12 -alias local -keyalg RSA -keysize 3072 -validity 3600 -storepass android -dname 'CN=Mawja Local Test'
fi
"$bt/apksigner" sign --ks build/local.p12 --ks-pass pass:android --out build/Mawja.apk build/aligned.apk
"$bt/apksigner" verify --verbose build/Mawja.apk
