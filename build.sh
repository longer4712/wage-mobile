#!/usr/bin/env bash
# 薪资挂件手机版 · 无 Gradle 构建脚本（aapt2 + javac + d8 + zipalign + apksigner）
# 用法：bash build.sh
# 需要：Android SDK（build-tools + platforms/android-34）、JDK（17 推荐）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"

# ---------------------------------------------------------------- 环境探测
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/android/sdk}}"
if [ ! -d "$SDK" ]; then
  echo "× 找不到 Android SDK：$SDK"
  echo "  请先安装 Android SDK，然后设置环境变量："
  echo "    export ANDROID_SDK_ROOT=/path/to/android-sdk"
  exit 1
fi

BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
if [ -z "$BT" ] || [ ! -x "$BT/aapt2" ]; then
  echo "× 在 $SDK/build-tools 下找不到 aapt2"
  echo '  用 sdkmanager 装：sdkmanager "build-tools;34.0.0"'
  exit 1
fi

PLATFORM_DIR="$(ls -d "$SDK"/platforms/android-* 2>/dev/null | sort -V | tail -1 || true)"
if [ -z "$PLATFORM_DIR" ] || [ ! -f "$PLATFORM_DIR/android.jar" ]; then
  echo "× 在 $SDK/platforms 下找不到 android.jar"
  echo '  用 sdkmanager 装：sdkmanager "platforms;android-34"'
  exit 1
fi
PLATFORM="$PLATFORM_DIR/android.jar"

# JDK：优先 JAVA_HOME，其次 PATH 里的 javac，最后在常见目录里找一个
if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/javac" ]; then
  export PATH="${JAVA_HOME}/bin:$PATH"
fi
if ! command -v javac >/dev/null 2>&1; then
  for d in "$HOME/android"/jdk* "$HOME"/jdk* /usr/lib/jvm/*; do
    [ -x "$d/bin/javac" ] || continue
    export JAVA_HOME="$d"
    export PATH="$d/bin:$PATH"
    break
  done
fi
for tool in javac keytool; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "× 找不到 $tool，请安装 JDK（17 推荐）或设置 JAVA_HOME"
    exit 1
  fi
done

MIN_SDK=21
VERSION_CODE=3
VERSION_NAME=1.0.2

APPDIR="$ROOT/app"
OUT="$ROOT/build"
KS="$ROOT/debug.keystore"

echo "SDK      : $SDK"
echo "build-tls: $(basename "$BT")"
echo "platform : $(basename "$PLATFORM_DIR")"
echo "javac    : $(command -v javac)"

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
  --min-sdk-version "$MIN_SDK" \
  --target-sdk-version 34 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  --auto-add-overlay

echo "== 3/6 javac"
find "$APPDIR/src" "$OUT/gen" -name "*.java" > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$PLATFORM" -classpath "$PLATFORM" \
  -d "$OUT/classes" @"$OUT/sources.txt" -nowarn

echo "== 4/6 d8"
find "$OUT/classes" -name "*.class" > "$OUT/classes.txt"
"$BT/d8" --release --min-api "$MIN_SDK" --lib "$PLATFORM" --output "$OUT/dex" @"$OUT/classes.txt"

echo "== 5/6 package + align"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
( cd "$OUT/dex" && zip -q -X "$OUT/unsigned.apk" classes.dex )
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "== 6/6 sign"
if [ ! -f "$KS" ]; then
  echo "· 没有 debug.keystore，现场生成一把（仅用于本地调试安装）"
  keytool -genkeypair -keystore "$KS" -alias wage -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass android -keypass android \
    -dname "CN=Wage Mobile, OU=Dev, O=Frontop, L=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/wage-mobile.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/wage-mobile.apk" | head -5

ls -lh "$OUT/wage-mobile.apk"
echo "OK -> $OUT/wage-mobile.apk"
