#!/usr/bin/env bash
# 一次性完成：启动模拟器 -> 安装 APK -> 启动 -> 抓取界面文本与截图 -> 关闭
set -uo pipefail

SDK=/home/frontop/android/sdk
ADB="$SDK/platform-tools/adb"
EMU="$SDK/emulator/emulator"
PROJ=/home/frontop/WorkBuddy/2026-12-14-09-45-25/wage-mobile
SHOTS="$PROJ/shots"
APK="$PROJ/build/wage-mobile.apk"
mkdir -p "$SHOTS"

export ANDROID_SDK_ROOT="$SDK"
export ANDROID_HOME="$SDK"
export ANDROID_AVD_HOME=/home/frontop/.android/avd

"$ADB" kill-server >/dev/null 2>&1
"$ADB" start-server >/dev/null 2>&1

"$EMU" -avd wage -no-window -no-audio -no-boot-anim -no-snapshot \
  -gpu swiftshader_indirect -memory 2048 -timezone Asia/Shanghai \
  > /home/frontop/tmp/emu_run2.log 2>&1 &
EMUPID=$!
echo "emulator pid=$EMUPID"

"$ADB" wait-for-device
for i in $(seq 1 90); do
  BOOT=$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$BOOT" = "1" ] && break
  sleep 2
done
echo "boot_completed=$BOOT"
"$ADB" shell date
"$ADB" shell wm size

echo "== install"
"$ADB" install -r "$APK" 2>&1 | tail -2

echo "== launch"
"$ADB" shell am start -W -n com.frontop.wage/.MainActivity 2>&1 | tail -4
sleep 3

echo "== dump main"
"$ADB" shell uiautomator dump /sdcard/ui_main.xml >/dev/null 2>&1
"$ADB" pull /sdcard/ui_main.xml "$SHOTS/ui_main.xml" >/dev/null 2>&1
"$ADB" exec-out screencap -p > "$SHOTS/01-main.png"
ls -l "$SHOTS/01-main.png"

echo "== crash check"
"$ADB" logcat -d -t 400 2>/dev/null | grep -E "AndroidRuntime|FATAL|com.frontop.wage" | head -20

echo "== settings page"
"$ADB" shell am start -W -n com.frontop.wage/.SettingsActivity >/dev/null 2>&1
sleep 2
"$ADB" shell uiautomator dump /sdcard/ui_set.xml >/dev/null 2>&1
"$ADB" pull /sdcard/ui_set.xml "$SHOTS/ui_settings.xml" >/dev/null 2>&1
"$ADB" exec-out screencap -p > "$SHOTS/02-settings.png"
ls -l "$SHOTS/02-settings.png"

echo "== done, killing emulator"
"$ADB" emu kill >/dev/null 2>&1 || kill $EMUPID 2>/dev/null
sleep 2
echo "END"
