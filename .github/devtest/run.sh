#!/bin/bash
set -x
OUT=devtest-out; mkdir -p $OUT
PKG=com.riwafex.insite
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
for P in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_PHONE_STATE; do adb shell pm grant $PKG android.permission.$P; done
adb shell cmd location set-location-enabled true || true
adb emu geo fix 39.1925 21.4858 || true
adb logcat -c
adb shell am start -n $PKG/.MainActivity
sleep 12
adb emu geo fix 39.1925 21.4858 || true
PID=$(adb shell pidof $PKG | tr -d '\r')
echo "pid=$PID"
adb shell cat /proc/net/unix | grep -a devtools_remote | tee $OUT/sockets.txt
SOCK=$(adb shell cat /proc/net/unix | grep -a -o "webview_devtools_remote_$PID" | head -1)
adb forward tcp:9222 localabstract:${SOCK:-webview_devtools_remote_$PID}
curl -s http://127.0.0.1:9222/json | tee $OUT/targets.json
python3 .github/devtest/test.py "$OUT" "$PKG" || echo "TEST SCRIPT FAILED" | tee -a $OUT/result.txt
adb exec-out screencap -p > $OUT/99_final_device.png
adb shell "ls -la '/sdcard/Download/Riwafex InSite/'" | tee $OUT/downloads.txt
mkdir -p $OUT/files && adb pull "/sdcard/Download/Riwafex InSite" $OUT/files/ || true
adb logcat -d > $OUT/logcat.txt
echo "===== logcat (app / webview / crashes) ====="
grep -aE "chromium|Console|AndroidRuntime|FATAL|ANR|InSite|riwafex|WebView|ActivityManager: Displayed|ActivityTaskManager: START" $OUT/logcat.txt | tail -150
exit 0
