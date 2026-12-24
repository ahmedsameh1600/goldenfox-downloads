#!/bin/bash
set -x
mkdir -p diag-out
APK=diag-gradle/app/build/outputs/apk/debug/app-debug.apk
ls -l "$APK"
adb shell getprop ro.build.version.sdk > diag-out/device.txt 2>&1
adb shell getprop ro.product.cpu.abi >> diag-out/device.txt 2>&1
adb shell cat /proc/meminfo | head -3 >> diag-out/device.txt 2>&1
adb shell df /data >> diag-out/device.txt 2>&1
adb logcat -c || true
adb install -r "$APK" > diag-out/install.txt 2>&1
cat diag-out/install.txt
adb shell am start -n com.goldenfalcon.goldenfox.diag/.DiagActivity >> diag-out/install.txt 2>&1
sleep 180
adb shell run-as com.goldenfalcon.goldenfox.diag cat files/diag.txt > diag-out/trace-180s.txt 2>&1 || true
adb exec-out screencap -p > diag-out/screen-180s.png 2>&1 || true
sleep 180
adb shell run-as com.goldenfalcon.goldenfox.diag cat files/diag.txt > diag-out/trace-360s.txt 2>&1 || true
adb exec-out screencap -p > diag-out/screen-360s.png 2>&1 || true
adb shell ps -A > diag-out/ps.txt 2>&1 || true
adb shell dumpsys activity processes > diag-out/procs.txt 2>&1 || true
adb logcat -d -v threadtime > diag-out/logcat.txt 2>&1 || true
grep -iE "goldenfox|geckoview|org.mozilla|libc |DEBUG|FATAL|tombstone|SIGSEGV|SIGILL|NoClassDefFound|avc:" diag-out/logcat.txt | tail -800 > diag-out/logcat-filtered.txt 2>&1 || true
echo "=== trace at 180s ==="; cat diag-out/trace-180s.txt
echo "=== trace at 360s ==="; cat diag-out/trace-360s.txt
