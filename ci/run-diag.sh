#!/bin/bash
set -x
mkdir -p diag-out
APK=diag-gradle/app/build/outputs/apk/debug/app-debug.apk
ls -l "$APK"

adb wait-for-device
for i in $(seq 1 60); do
  b=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$b" = "1" ] && break
  sleep 5
done
adb shell getprop ro.build.version.sdk > diag-out/device.txt 2>&1
adb shell getprop ro.product.cpu.abi >> diag-out/device.txt 2>&1
adb shell cat /proc/meminfo | head -3 >> diag-out/device.txt 2>&1
adb shell df /data >> diag-out/device.txt 2>&1
adb shell service check package >> diag-out/device.txt 2>&1
# Let the freshly booted system settle before a 100+ MB install.
sleep 45
adb logcat -c || true

# Push then pm install: a streamed install of this APK is what broke system_server last time.
adb push "$APK" /data/local/tmp/diag.apk > diag-out/install.txt 2>&1
OK=0
for i in 1 2 3; do
  if adb shell pm install -r -t /data/local/tmp/diag.apk >> diag-out/install.txt 2>&1; then OK=1; break; fi
  echo "install attempt $i failed" >> diag-out/install.txt
  adb shell service check package >> diag-out/install.txt 2>&1
  sleep 45
done
cat diag-out/install.txt
echo "install_ok=$OK" >> diag-out/install.txt
adb shell am start -n com.goldenfalcon.goldenfox.diag/.DiagActivity >> diag-out/install.txt 2>&1

sleep 240
adb shell run-as com.goldenfalcon.goldenfox.diag cat files/diag.txt > diag-out/trace-240s.txt 2>&1 || true
adb exec-out screencap -p > diag-out/screen-240s.png 2>&1 || true
sleep 180
adb shell run-as com.goldenfalcon.goldenfox.diag cat files/diag.txt > diag-out/trace-420s.txt 2>&1 || true
adb exec-out screencap -p > diag-out/screen-420s.png 2>&1 || true
adb shell ps -A > diag-out/ps.txt 2>&1 || true
adb shell dumpsys activity processes > diag-out/procs.txt 2>&1 || true
adb logcat -d -v threadtime > diag-out/logcat.txt 2>&1 || true
grep -iE "goldenfox|geckoview|org.mozilla|libc |DEBUG|FATAL|tombstone|SIGSEGV|SIGILL|NoClassDefFound|system_server|Watchdog|lowmemory|avc:" diag-out/logcat.txt | tail -900 > diag-out/logcat-filtered.txt 2>&1 || true
echo "=== trace at 240s ==="; cat diag-out/trace-240s.txt
echo "=== trace at 420s ==="; cat diag-out/trace-420s.txt
