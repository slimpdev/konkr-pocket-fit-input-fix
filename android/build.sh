#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk:?Set ANDROID_HOME}"
bt="$sdk/build-tools/35.0.0"
jar="$sdk/platforms/android-35/android.jar"
mkdir -p build/classes build/dex
javac --release 8 -classpath "$jar" -d build/classes src/dev/slimp/konkrfix/*.java
"$bt/d8" --min-api 26 --lib "$jar" --output build/dex $(find build/classes -name '*.class' -print)
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml -o build/unsigned.apk
(cd build/dex && zip -q -j ../unsigned.apk classes.dex)
"$bt/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
key="${KONKR_KEYSTORE:-$PWD/build/alpha.jks}"
if [[ ! -f "$key" ]]; then
  keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias alpha -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=KONKR Input Fix CI Alpha" -noprompt
fi
"$bt/apksigner" sign --ks "$key" --ks-key-alias alpha --ks-pass pass:android --key-pass pass:android --out build/KONKR-Input-Fix-alpha.apk build/aligned.apk
"$bt/apksigner" verify --verbose build/KONKR-Input-Fix-alpha.apk
(cd build && sha256sum KONKR-Input-Fix-alpha.apk > SHA256SUMS)
