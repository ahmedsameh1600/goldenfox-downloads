#!/bin/bash
set -x
mkdir -p smoke-out
APK=product/app/build/outputs/apk/x86/debug/app-x86-debug.apk
ls -l "$APK"

adb wait-for-device
# Boot completion alone is not enough: the package service and the settings provider come up later.
for i in $(seq 1 90); do
  bc=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  pk=$(adb shell service check package 2>/dev/null | tr -d '\r')
  case "$pk" in *found*) ready=1 ;; *) ready=0 ;; esac
  if [ "$bc" = "1" ] && [ "$ready" = "1" ]; then break; fi
  sleep 5
done
for i in $(seq 1 60); do
  if adb shell settings get global device_provisioned >/dev/null 2>&1; then break; fi
  sleep 5
done

adb shell getprop ro.build.version.sdk > smoke-out/device.txt 2>&1
adb shell getprop ro.product.cpu.abi >> smoke-out/device.txt 2>&1
adb shell cat /proc/meminfo | head -3 >> smoke-out/device.txt 2>&1
adb shell service check package >> smoke-out/device.txt 2>&1
adb shell pm path android >> smoke-out/device.txt 2>&1
# Slow TCG emulator: suppress the system's ANR and crash dialogs so screenshots show the app.
adb shell settings put global hide_error_dialogs 1 || true
sleep 45
adb logcat -c || true

adb push "$APK" /data/local/tmp/gf.apk > smoke-out/install.txt 2>&1
OK=0
for i in 1 2 3 4; do
  if adb shell pm install -r -t /data/local/tmp/gf.apk >> smoke-out/install.txt 2>&1; then
    if adb shell pm path com.goldenfalcon.goldenfox >> smoke-out/install.txt 2>&1; then OK=1; break; fi
  fi
  echo "install attempt $i failed" >> smoke-out/install.txt
  adb shell service check package >> smoke-out/install.txt 2>&1
  sleep 60
done
cat smoke-out/install.txt
echo "install_ok=$OK" >> smoke-out/install.txt

adb shell am start -n com.goldenfalcon.goldenfox/.MainActivity >> smoke-out/install.txt 2>&1
sleep 90
adb shell input keyevent 4 >/dev/null 2>&1 || true
adb exec-out screencap -p > smoke-out/browser.png 2>&1 || true

# Force-stop first: a warm launch only delivers onNewIntent, and a cold start is what a user sees.
adb shell am force-stop com.goldenfalcon.goldenfox >> smoke-out/install.txt 2>&1 || true
sleep 5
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
