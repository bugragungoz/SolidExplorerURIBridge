#!/usr/bin/env bash
# Builds Solid Folder Bridge with the bare Android SDK tools (aapt2, javac, d8, zipalign,
# apksigner). No Gradle: a clean build takes a few seconds and the APK has no dependencies.
#
#   ./build.sh          build and sign build/SolidFolderBridge-<version>.apk
#   ./build.sh test     run the unit tests (needs only a JDK)
#   ./build.sh clean    delete build/
#
# Environment:
#   ANDROID_HOME or ANDROID_SDK_ROOT   Android SDK location
#   BUILD_TOOLS_VERSION                build-tools to use      (default: 36.0.0)
#   COMPILE_SDK                        platform to compile with (default: 36)
#   KEYSTORE                           release keystore; without it the APK is signed with the
#                                      local debug key (~/.android/debug.keystore)
#   KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD   for KEYSTORE

set -euo pipefail
cd "$(dirname "$0")"

readonly DEFAULT_BUILD_TOOLS=36.0.0
readonly DEFAULT_COMPILE_SDK=36
readonly APP=SolidFolderBridge
readonly OUT=build

die() { echo "error: $*" >&2; exit 1; }
step() { echo "==> $*"; }

# Runs find(1) into the FILES array: safe with spaces, works with macOS's bash 3.2.
find_files() {
    FILES=()
    while IFS= read -r -d '' f; do FILES+=("$f"); done < <(find "$@" -print0)
}

run_tests() {
    step "Unit tests"
    rm -rf "$OUT/test-classes"
    mkdir -p "$OUT/test-classes"
    find_files test -name '*.java'
    javac -encoding UTF-8 -Xlint:all -d "$OUT/test-classes" \
        src/io/github/bugragungoz/solidbridge/PathResolver.java "${FILES[@]}"
    java -cp "$OUT/test-classes" io.github.bugragungoz.solidbridge.PathResolverTest
}

build_apk() {
    local sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
    [ -n "$sdk" ] || die "set ANDROID_HOME or ANDROID_SDK_ROOT to your Android SDK"

    local tools="$sdk/build-tools/${BUILD_TOOLS_VERSION:-$DEFAULT_BUILD_TOOLS}"
    local android_jar="$sdk/platforms/android-${COMPILE_SDK:-$DEFAULT_COMPILE_SDK}/android.jar"
    [ -x "$tools/aapt2" ] || die "build-tools not found: $tools
  install with: sdkmanager \"build-tools;${BUILD_TOOLS_VERSION:-$DEFAULT_BUILD_TOOLS}\""
    [ -f "$android_jar" ] || die "platform not found: $android_jar
  install with: sdkmanager \"platforms;android-${COMPILE_SDK:-$DEFAULT_COMPILE_SDK}\""

    local version
    version=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
    [ -n "$version" ] || die "versionName missing from AndroidManifest.xml"
    local apk="$OUT/$APP-$version.apk"

    echo "build-tools: $tools"
    echo "platform:    $android_jar"
    echo "version:     $version"

    rm -rf "$OUT/gen" "$OUT/classes" "$OUT/dex" "$OUT"/*.apk "$OUT"/*.zip
    mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

    step "Resources (aapt2)"
    "$tools/aapt2" compile --dir res -o "$OUT/res.zip"
    "$tools/aapt2" link -I "$android_jar" --manifest AndroidManifest.xml \
        --java "$OUT/gen" -o "$OUT/unsigned.apk" "$OUT/res.zip"

    step "Java (javac)"
    # Compile against android.jar itself, so only APIs that exist on Android can be used.
    find_files src "$OUT/gen" -name '*.java'
    javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options \
        -bootclasspath "$android_jar" -d "$OUT/classes" "${FILES[@]}"

    step "Dex (d8 --release)"
    # Resource ids are compile-time constants that javac inlines, so the R classes are never
    # loaded at runtime and are left out of the dex (~20% smaller). If code ever needs them
    # at runtime (e.g. R.styleable arrays), stop here instead of crashing on the device.
    find_files "$OUT/classes" -name '*.class' ! -name 'R.class' ! -name 'R$*.class'
    "$tools/d8" --release --min-api 26 --lib "$android_jar" --output "$OUT/dex" "${FILES[@]}"
    # (Through a file: piping into grep -q under pipefail would mask a match via SIGPIPE.)
    "$tools/dexdump" -d "$OUT/dex/classes.dex" > "$OUT/dex/disassembly.txt"
    if grep -q 'solidbridge/R[;$]' "$OUT/dex/disassembly.txt"; then
        die "the code uses an R class at runtime; remove the R exclusion in build.sh"
    fi
    zip -qj "$OUT/unsigned.apk" "$OUT/dex/classes.dex"

    step "Align and sign"
    "$tools/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

    if [ -n "${KEYSTORE:-}" ]; then
        [ -f "$KEYSTORE" ] || die "KEYSTORE not found: $KEYSTORE"
        [ -n "${KEYSTORE_PASSWORD:-}" ] || die "KEYSTORE_PASSWORD is required with KEYSTORE"
        export KEYSTORE_PASSWORD
        export KEY_PASSWORD="${KEY_PASSWORD:-$KEYSTORE_PASSWORD}"
        KEY_ALIAS="${KEY_ALIAS:-solidbridge}"
        echo "signing with release key '$KEY_ALIAS'"
    else
        # Same debug key as Android Studio. It lives outside build/, so it survives
        # "clean" and later debug builds install as updates over earlier ones.
        KEYSTORE="$HOME/.android/debug.keystore"
        export KEYSTORE_PASSWORD=android KEY_PASSWORD=android
        KEY_ALIAS=androiddebugkey
        if [ ! -f "$KEYSTORE" ]; then
            mkdir -p "$(dirname "$KEYSTORE")"
            keytool -genkeypair -noprompt -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
                -storepass android -keypass android -keyalg RSA -keysize 2048 \
                -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null
        fi
        echo "signing with debug key ($KEYSTORE); set KEYSTORE for a release build"
    fi

    # minSdk 26 only needs the v2/v3 schemes; skipping v1 (JAR) signing keeps the APK smaller.
    "$tools/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
        --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD \
        --v1-signing-enabled false --v4-signing-enabled false \
        --out "$apk" "$OUT/aligned.apk"
    "$tools/apksigner" verify "$apk"
    rm -f "$OUT/unsigned.apk" "$OUT/aligned.apk"

    step "Done"
    echo "$apk ($(wc -c < "$apk" | tr -d ' ') bytes)"
    sha256sum "$apk" 2>/dev/null || shasum -a 256 "$apk"
}

case "${1:-build}" in
    build) build_apk ;;
    test) run_tests ;;
    clean) rm -rf "$OUT" ;;
    *) die "unknown command '$1' (expected: build, test, clean)" ;;
esac
