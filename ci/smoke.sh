#!/bin/bash
set -x
mkdir -p smoke-out
APK=product/app/build/outputs/apk/debug/app-debug.apk
ls -l "$APK"

adb wait-for-device
for i in $(seq 1 60); do
  b=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$b" = "1" ] && break
  sleep 5
done
adb shell getprop ro.build.version.sdk > smoke-out/device.txt 2>&1
adb shell getprop ro.product.cpu.abi >> smoke-out/device.txt 2>&1
adb shell cat /proc/meminfo | head -3 >> smoke-out/device.txt 2>&1
adb shell service check package >> smoke-out/device.txt 2>&1
sleep 45
adb logcat -c || true

adb push "$APK" /data/local/tmp/gf.apk > smoke-out/install.txt 2>&1
OK=0
for i in 1 2 3; do
  if adb shell pm install -r -t /data/local/tmp/gf.apk >> smoke-out/install.txt 2>&1; then OK=1; break; fi
  echo "install attempt $i failed" >> smoke-out/install.txt
  adb shell service check package >> smoke-out/install.txt 2>&1
  sleep 45
done
cat smoke-out/install.txt
echo "install_ok=$OK" >> smoke-out/install.txt

# 1. the browser itself
adb shell am start -n com.goldenfalcon.goldenfox/.MainActivity >> smoke-out/install.txt 2>&1
sleep 90
adb exec-out screencap -p > smoke-out/browser.png 2>&1 || true

# 2. the Firefox engine, in its own process
adb shell am start -n com.goldenfalcon.goldenfox/.MainActivity --ez open_engine true >> smoke-out/install.txt 2>&1
sleep 240
adb exec-out screencap -p > smoke-out/engine-240s.png 2>&1 || true
adb shell run-as com.goldenfalcon.goldenfox cat files/engine.txt > smoke-out/engine-trace.txt 2>&1 || true
adb shell ps -A > smoke-out/ps.txt 2>&1 || true
sleep 120
adb exec-out screencap -p > smoke-out/engine-360s.png 2>&1 || true
adb shell run-as com.goldenfalcon.goldenfox cat files/engine.txt > smoke-out/engine-trace-late.txt 2>&1 || true

adb logcat -d -v threadtime > smoke-out/logcat.txt 2>&1 || true
grep -iE "goldenfox|geckoview|org.mozilla|libc |DEBUG|FATAL|tombstone|SIGSEGV|SIGILL|NoClassDefFound|system_server|Watchdog|lowmemory|avc:" smoke-out/logcat.txt | tail -900 > smoke-out/logcat-filtered.txt 2>&1 || true
echo "=== engine trace ==="; cat smoke-out/engine-trace.txt
echo "=== engine trace (late) ==="; cat smoke-out/engine-trace-late.txt
