#!/bin/bash
set -x
mkdir -p diag-out
APK=diag-gradle/app/build/outputs/apk/debug/app-debug.apk
PKG=com.goldenfalcon.goldenfox.diag
ls -l "$APK"

# adb wait-for-device only waits for adbd. On this software-emulated runner the framework is still
# coming up after that, and an install in that window dies with "Failure calling service package:
# Broken pipe (32)" and "Can't find service: activity" - which is what run 51657644907 hit: the app
# was never installed, every trace said "run-as: unknown package", and the job still went green.
# Wait until the framework actually answers, and fail the run if it never does.
framework_ready() {
  case "$(adb shell wm size 2>/dev/null | tr -d '\r')" in
    *"Physical size"*) : ;;
    *) return 1 ;;
  esac
  adb shell pm path android >/dev/null 2>&1
}

wait_for_framework() {
  local i
  for i in $(seq 1 "${1:-60}"); do
    if framework_ready; then
      echo "framework is answering"
      return 0
    fi
    sleep 5
  done
  return 1
}

adb wait-for-device
wait_for_framework 120 || echo "::warning::the framework never answered before the install"

adb shell getprop ro.build.version.sdk > diag-out/device.txt 2>&1
adb shell getprop ro.product.cpu.abi >> diag-out/device.txt 2>&1
adb shell cat /proc/meminfo | head -3 >> diag-out/device.txt 2>&1
adb shell df /data >> diag-out/device.txt 2>&1
adb logcat -c || true

installed=0
for i in $(seq 1 6); do
  if adb install -r "$APK" > diag-out/install.txt 2>&1 && grep -q "Success" diag-out/install.txt; then
    installed=1
    break
  fi
  cat diag-out/install.txt
  echo "install attempt $i did not succeed yet"
  wait_for_framework 60
  sleep 10
done
cat diag-out/install.txt
if [ "$installed" != "1" ]; then
  echo "::error::the diagnosis APK could not be installed - the emulator's package service never answered"
  exit 1
fi

adb shell am start -n "$PKG/.DiagActivity" >> diag-out/install.txt 2>&1
sleep 180
adb shell run-as "$PKG" cat files/diag.txt > diag-out/trace-180s.txt 2>&1 || true
adb exec-out screencap -p > diag-out/screen-180s.png 2>&1 || true
sleep 180
adb shell run-as "$PKG" cat files/diag.txt > diag-out/trace-360s.txt 2>&1 || true
adb exec-out screencap -p > diag-out/screen-360s.png 2>&1 || true
adb shell ps -A > diag-out/ps.txt 2>&1 || true
adb shell dumpsys activity processes > diag-out/procs.txt 2>&1 || true
adb logcat -d -v threadtime > diag-out/logcat.txt 2>&1 || true
grep -iE "goldenfox|geckoview|org.mozilla|libc |DEBUG|FATAL|tombstone|SIGSEGV|SIGILL|NoClassDefFound|avc:" diag-out/logcat.txt | tail -800 > diag-out/logcat-filtered.txt 2>&1 || true
echo "=== trace at 180s ==="; cat diag-out/trace-180s.txt
echo "=== trace at 360s ==="; cat diag-out/trace-360s.txt

# A trace that says "unknown package" means the app was not there, so the run proves nothing. Say so
# with a red job instead of a green one that produced empty files.
if grep -q "unknown package" diag-out/trace-360s.txt; then
  echo "::error::no trace from the app - run-as could not reach $PKG"
  exit 1
fi
