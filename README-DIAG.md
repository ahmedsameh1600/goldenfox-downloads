# GeckoView diagnosis on Android 11

Purpose: find out why GeckoView (the Firefox engine) closed Golden Fox the moment it opened on
an Android 11 arm64 phone, by running the engine in its own process and recording every step
before it is attempted. A native crash then kills only the engine process and the trace names
the step that died.

- `diag/` — the diagnosis app. `com.goldenfalcon.goldenfox.diag`, two activities:
  `DiagActivity` in the main process (shows the trace, live) and `GeckoActivity` in `:gecko`
  (creates GeckoRuntime, opens a session, loads https://example.com/, writes every step to
  files/diag.txt, plus a 2-second heartbeat).
- `ci/run-diag.sh` — installs, launches, waits, then pulls the trace, the screenshot, the
  process list and logcat.
- The workflow builds the APK for x86_64 and runs it on an API 30 emulator (Android 11, the
  same platform as the phone). arm64 cannot be emulated on x86 runners, so the architecture is
  covered by the static checks instead.

Results land on the `ci-diag` branch: `diag-out/trace-180s.txt`, `trace-360s.txt`,
`screen-180s.png`, `logcat-filtered.txt`, `procs.txt`.
