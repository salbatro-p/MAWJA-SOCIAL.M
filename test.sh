#!/bin/bash
set -eu
cd "$(dirname "$0")"
src=app/src/main/java/org/mawja/offline
mkdir -p build/test
java -m jdk.compiler/com.sun.tools.javac.Main -d build/test "$src"/{Envelope,Lan,ReedSolomon,Tones,Bridge}.java tests/Proof.java
java -cp build/test org.mawja.offline.Proof
