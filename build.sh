#!/usr/bin/env bash
# 薪资挂件手机版 · 无 Gradle 构建脚本（aapt2 + javac + d8 + zipalign + apksigner）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK=/home/frontop/android/sdk
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
JAVA_HOME=/home/frontop/android/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"

APPDIR="$ROOT/app"
OUT="$ROOT/build"
KS="$ROOT/debug.keystore"

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/gen" "$OUT/dex" "$OUT/res"

echo "== 1/6 aapt2 compile"
"$BT/aapt2" compile --dir "$APPDIR/res" -o "$OUT/res.zip"

echo "== 2/6 aapt2 link"
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$PLATFORM" \
  --manifest "$APPDIR/AndroidManifest.xml" \
  -R "$OUT/res.zip" \
  -A "$APPDIR/assets" \
  --java "$OUT/gen" \
  --min-sdk-version 21 \
  --target-sdk-version 34 \
  --version-code 2 \
  --version-name 1.0.1 \
  --auto-add-overlay

echo "== 3/6 javac"
find "$APPDIR/src" "$OUT/gen" -name "*.java" > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$PLATFORM" -classpath "$PLATFORM" \
  -d "$OUT/classes" @"$OUT/sources.txt" -nowarn

echo "== 4/6 d8"
find "$OUT/classes" -name "*.class" > "$OUT/classes.txt"
"$BT/d8" --release --min-api 21 --lib "$PLATFORM" --output "$OUT/dex" @"$OUT/classes.txt"

echo "== 5/6 package + align"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
( cd "$OUT/dex" && zip -q -X "$OUT/unsigned.apk" classes.dex )
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "== 6/6 sign"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias wage -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass android -keypass android \
    -dname "CN=Wage Mobile, OU=Dev, O=Frontop, L=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/wage-mobile.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/wage-mobile.apk" | head -5

ls -lh "$OUT/wage-mobile.apk"
echo "OK -> $OUT/wage-mobile.apk"
