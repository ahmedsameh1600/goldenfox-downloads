# GeckoView diagnosis on Android 11 (Gradle build)

The engine runs in its own process and writes every step to files/diag.txt before attempting it,
so a native death kills only that process and the trace names the step that died.

The first, hand-built APK died at GeckoRuntime.create with
`java.lang.NoClassDefFoundError: Failed resolution of: Landroidx/collection/ArrayMap;`
because an aapt2/javac/d8 build does not resolve GeckoView's transitive dependencies. This
project depends on `org.mozilla.geckoview:geckoview-x86_64:162.0.20261218144139` through Gradle,
so the whole set resolves (androidx.collection, androidx.core, lifecycle, media3,
play-services-fido, kotlin-stdlib).

GeckoView 162 declares minCompileSdk 37.2 while AGP 8.7.3 tops out at compileSdk 35, so the
advisory `check*AarMetadata` task is disabled in app/build.gradle. Our own code uses only
GeckoRuntime/GeckoSession/GeckoView, which do not touch API 37; the Java compile passes.

Results land on the `ci-diag` branch: diag-out/trace-180s.txt, trace-360s.txt, screen-180s.png,
logcat-filtered.txt, ps.txt, device.txt.
