#!/usr/bin/env bash
# Manual Android build without Gradle/AndroidX: aapt2 -> javac -> d8 -> zipalign -> apksigner
# Requires JDK 17 on PATH and Android SDK (platform android-34, build-tools 34.0.0).
# Set ANDROID_HOME to your SDK. Signing uses a LOCAL debug.keystore (git-ignored):
# keep it private and reuse the SAME keystore for every release, or updates will
# not install over the previous version. Never commit the keystore.
# libs/*.jar are the Shizuku API 13.1.5 libraries (see libs/README.md).
set -euo pipefail
cd "$(dirname "$0")"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/workspace/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
PLATFORM="${PLATFORM:-android-34}"
BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-34.0.0}"
BT="$ANDROID_HOME/build-tools/$BUILD_TOOLS_VERSION"
ANDROID_JAR="$ANDROID_HOME/platforms/$PLATFORM/android.jar"
OUT_APK="${OUT_APK:-$PWD/BatterySaverShaon.apk}"
KEYSTORE="${KEYSTORE:-$PWD/debug.keystore}"

for f in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$ANDROID_JAR"; do
  [ -e "$f" ] || { echo "Missing: $f" >&2; exit 1; }
done
command -v javac >/dev/null || { echo "javac not found (install JDK 17)" >&2; exit 1; }
command -v keytool >/dev/null || { echo "keytool not found (install JDK 17)" >&2; exit 1; }

rm -rf build
mkdir -p build/compiled build/classes build/gen "$(dirname "$OUT_APK")"

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir res -o build/compiled.zip

echo "== aapt2 link =="
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java build/gen \
  build/compiled.zip

echo "== javac =="
find src build/gen -name '*.java' > build/sources.txt
LIBS_CP=$(ls libs/*.jar 2>/dev/null | tr '\n' ':' | sed 's/:$//')
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  ${LIBS_CP:+-classpath "$LIBS_CP"} \
  -d build/classes @build/sources.txt

echo "== d8 =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build \
  $(find build/classes -name '*.class') libs/*.jar

echo "== add dex =="
cd build
zip -q unsigned.apk classes.dex
cd ..

echo "== zipalign =="
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

if [ ! -f "$KEYSTORE" ]; then
  echo "== generating debug keystore =="
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Battery Saver Debug,O=Muse,C=BD"
fi

echo "== apksigner sign =="
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT_APK" build/aligned.apk

echo "== apksigner verify =="
"$BT/apksigner" verify --verbose "$OUT_APK"
"$BT/aapt2" dump badging "$OUT_APK" | sed -n '1,5p'
ls -l "$OUT_APK"
sha256sum "$OUT_APK"
echo "APK: $OUT_APK"
