#!/usr/bin/env bash
set -euo pipefail

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
    echo "Error: ANDROID_HOME or ANDROID_SDK_ROOT is not set."
    exit 1
fi

BUILD_TOOLS=$(ls -d "$SDK/build-tools/"* | sort -V | tail -n 1)
PLATFORM=$(ls -d "$SDK/platforms/android-"* | sort -V | tail -n 1)
ANDROID_JAR="$PLATFORM/android.jar"

echo "Using build-tools: $BUILD_TOOLS"
echo "Using platform:    $PLATFORM"

rm -rf build
mkdir -p build/classes build/dex

"$BUILD_TOOLS/aapt2" link     -I "$ANDROID_JAR"     --manifest AndroidManifest.xml     -o build/unaligned.apk

javac -source 11 -target 11     -classpath "$ANDROID_JAR"     -d build/classes     src/com/local/solidbridge/TrampolineActivity.java

"$BUILD_TOOLS/d8"     --min-api 26     --lib "$ANDROID_JAR"     --output build/dex     $(find build/classes -name '*.class')

(cd build/dex && zip -u ../unaligned.apk classes.dex)

"$BUILD_TOOLS/zipalign" -f -p 4 build/unaligned.apk build/aligned.apk

if [ ! -f build/release.keystore ]; then
    keytool -genkeypair -noprompt         -keystore build/release.keystore         -storepass android         -keypass android         -alias solidbridge         -keyalg RSA         -keysize 2048         -validity 10000         -dname "CN=SolidFolderBridge, OU=Local, O=Local, L=Local, ST=Local, C=TR"
fi

"$BUILD_TOOLS/apksigner" sign     --ks build/release.keystore     --ks-pass pass:android     --key-pass pass:android     --ks-key-alias solidbridge     --out build/SolidFolderBridge.apk     build/aligned.apk

"$BUILD_TOOLS/apksigner" verify --verbose build/SolidFolderBridge.apk
echo "Build succeeded: build/SolidFolderBridge.apk"
