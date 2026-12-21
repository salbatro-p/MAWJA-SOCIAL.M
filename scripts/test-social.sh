#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
src=app/src/main/java/org/mawja/offline
mkdir -p build/social
bash third_party/fetch.sh json
java -m jdk.compiler/com.sun.tools.javac.Main -classpath build/json.jar -d build/social "$src"/{Envelope,Identity,Relay,Recovery}.java tests/SocialTest.java
java -cp build/social:build/json.jar org.mawja.offline.SocialTest
