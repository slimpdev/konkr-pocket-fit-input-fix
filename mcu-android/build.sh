#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk:?Set ANDROID_HOME (Android SDK platform 35, build-tools 35.0.0)}"
bt="$sdk/build-tools/35.0.0"; jar="$sdk/platforms/android-35/android.jar"
mkdir -p build/classes build/dex
javac --release 8 -classpath "$jar" -d build/classes src/dev/slimp/konkrmcu/*.java
"$bt/d8" --min-api 26 --lib "$jar" --output build/dex $(find build/classes -name '*.class' -print)
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml -o build/unsigned.apk
(cd build/dex && zip -q -j ../unsigned.apk classes.dex)
"$bt/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
key="$PWD/build/preview.jks"
if [[ ! -f "$key" ]]; then keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias preview -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=KONKR MCU Preview (local testing only)" -noprompt; fi
"$bt/apksigner" sign --ks "$key" --ks-key-alias preview --ks-pass pass:android --key-pass pass:android --out build/KONKR-MCU-Flasher-preview.apk build/aligned.apk
"$bt/apksigner" verify --verbose build/KONKR-MCU-Flasher-preview.apk
(cd build && sha256sum KONKR-MCU-Flasher-preview.apk > SHA256SUMS)
