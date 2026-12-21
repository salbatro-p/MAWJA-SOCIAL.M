#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash third_party/fetch.sh webrtc
mkdir -p build/lab/scripts
rm -rf build/lab/app
cp -r app third_party build/lab/
cp scripts/build.sh build/lab/scripts/
cp tests/DeviceLab.java build/lab/app/src/main/java/org/mawja/offline/
cd build/lab
sed -i 's/package="org.mawja.offline"/package="org.mawja.lab"/;s/\.MainActivity"/org.mawja.offline.DeviceLab"/;s/android:label="موجة"/android:label="Mawja QA"/' app/src/main/AndroidManifest.xml
sed -i 's/R.drawable.mark/org.mawja.lab.R.drawable.mark/g' app/src/main/java/org/mawja/offline/{MainActivity,RadioActivity}.java
bash scripts/build.sh
