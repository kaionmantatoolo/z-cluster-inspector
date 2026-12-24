#!/usr/bin/env bash
# Alternative local build when Gradle dependencies cannot resolve.
# Usage: ANDROID_JAR=... BUILD_TOOLS=... GRADLE_HOME=... ZXING_JAR=... ./tools/build_standalone.sh
# Requires Gradle 8.10.2 distribution (embedded Kotlin compiler) and SDK Build Tools 35.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_JAR:?Set path to Android 35 android.jar}"
: "${BUILD_TOOLS:?Set path to Android Build Tools 35.0.0 folder}"
: "${GRADLE_HOME:?Set path to Gradle 8.10.2 root}"
: "${ZXING_JAR:?Set path to ZXing core 3.5.3 JAR}"
ZXING_JAR="$(realpath "$ZXING_JAR")"
test -f "$ZXING_JAR"
OUT="$(pwd)/standalone-build"
rm -rf "$OUT"
mkdir -p "$OUT/classes"
STD=$(find "$GRADLE_HOME/lib" -maxdepth 1 -name 'kotlin-stdlib-[0-9]*.jar' | head -1)
test -f "$STD"
python3 - "$OUT/AndroidManifest.xml" <<'PY'
from pathlib import Path
import xml.etree.ElementTree as E
import sys
t=E.parse('app/src/main/AndroidManifest.xml')
t.getroot().set('package','io.zcluster.inspector')
E.register_namespace('android','http://schemas.android.com/apk/res/android')
t.write(sys.argv[1],encoding='utf-8',xml_declaration=True)
PY
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$OUT/resources.zip"
"$BUILD_TOOLS/aapt2" link -o "$OUT/base.apk" -I "$ANDROID_JAR" --manifest "$OUT/AndroidManifest.xml" \
  --min-sdk-version 28 --target-sdk-version 35 --version-code 4 --version-name 0.2.2 "$OUT/resources.zip"
java -cp "$GRADLE_HOME/lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -jvm-target 17 -classpath "$ANDROID_JAR:$STD:$ZXING_JAR" \
  -d "$OUT/classes" app/src/main/java/io/zcluster/inspector/*.kt
(cd "$OUT/classes" && zip -qr "$OUT/app-classes.jar" .)
mkdir -p "$OUT/dex"
"$BUILD_TOOLS/d8" --release --min-api 28 --lib "$ANDROID_JAR" --output "$OUT/dex" "$OUT/app-classes.jar" "$STD" "$ZXING_JAR"
cp "$OUT/base.apk" "$OUT/unaligned.apk"
(cd "$OUT/dex" && zip -q "$OUT/unaligned.apk" classes*.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"
# Local test key only; never publish this key. Use stable private key for upgrades.
KEY="${ZCLUSTER_KEYSTORE:-$HOME/.android/zcluster-local-test.jks}"
if [[ ! -f "$KEY" ]]; then
  mkdir -p "$(dirname "$KEY")"
  keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias zcluster \
    -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=Z-Cluster Local Test'
fi
"$BUILD_TOOLS/apksigner" sign --ks "$KEY" --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias zcluster --v2-signing-enabled true --v3-signing-enabled true --out "$OUT/Z-Cluster-Inspector-v0.2.2-HK-RHD.apk" "$OUT/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$OUT/Z-Cluster-Inspector-v0.2.2-HK-RHD.apk"
"$BUILD_TOOLS/aapt2" dump badging "$OUT/Z-Cluster-Inspector-v0.2.2-HK-RHD.apk"
