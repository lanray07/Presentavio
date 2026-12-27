# Device compatibility and release checks

Presentavio 1.2.3 uses two separate APK builds. Both require Android API 26 or later. Receipt and signing setup are identical. The publisher must verify the actual ABIs and page size on each intended Fire model before assigning a build. A 64-bit processor can run a 32-bit operating system.

| Build | Version code | Android ABIs | Native page alignment target |
|---|---:|---|---|
| Default | 9 | arm64-v8a, x86_64 | 16 KiB |
| Compatibility | 8 | armeabi-v7a, x86 | 4 KiB only |

The default build excludes the two upstream Vosk 32-bit objects with 4096-byte load alignment. They remain unmodified in the compatibility build. Nothing rewrites the ELF header, disables a failed check or assumes that ZIP padding can fix load segments. Use the compatibility build only for older 4 KiB devices supporting a listed 32-bit ABI. On devices supporting both APKs the newer version code belongs to the 64-bit build. Both builds upgrade from version 3 when signed with the same authorized key. Do not use the compatibility APK to downgrade version 9.

## Reproduce

Run the setup in the root README first. From a provisioned checkout, use the wrapper with these arguments. On Windows use gradlew.bat.

```sh
./gradlew :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest :app:testDebugUnitTest
./gradlew -Plegacy32=true :app:assembleRelease
python tools/test_native_check.py
python tools/native_check.py app/build/outputs/apk/release/app-release-unsigned.apk
python tools/native_check.py --legacy32 app/build/legacy32/outputs/apk/release/app-release-unsigned.apk
```

On Windows, run `./tools/package12.ps1` to copy the three APKs and verify ELF headers, APK alignment, the manifest, packaged inputs and the debug signature. The default native checker requires both 64-bit ABIs and rejects unexpected native code. The compatibility flag requires the two 32-bit ABIs instead. Each check verifies the machine type, bounds, power-of-two alignment and congruence of file offsets and virtual addresses for each PT_LOAD segment. Verify ZIP alignment separately with Android Build Tools 36.0.0 using `zipalign -c -P 16 4 candidate.apk` for the default APK and `-P 4` for the compatibility artifact.

## Emulator validation

For a 16 KiB test, use the Android SDK Manager image `system-images;android-36;google_apis_ps16k;x86_64`. Our emulator uses the Google APIs revision 7 system image, API 36, 1280 × 800 at 160 dpi, software graphics and muted audio. The archive checksum from the SDK repository was dd783282e84bf475a02eba6777c79fc5695e1583 (SHA-1). Store SDK images outside source control.

Create a disposable tablet AVD. The Windows scripts expect PowerShell 7 and `env.ps1` points to the local SDK and project AVD directory. Start the emulator without audio or snapshots on port 5592, wait for `sys.boot_completed` to equal 1, and confirm `adb -s emulator-5592 shell getconf PAGE_SIZE` returns 16384. Build the generated speech fixture and APKs per README.

Run `./tools/verify16.ps1 -Serial emulator-5592 -Seconds 120` with the optional speech packs already staged. This suite requires an empty library and changes test device permissions and airplane mode. It checks the page size again using sysconf inside the speech test, verifies reporting and runs real-time muted capture. Use `./tools/translated-arm.ps1` only on a disposable emulator with ARM64 translation. It reinstalls the debug and test APKs for that architecture and restores x86_64 afterwards. Translation cannot establish physical ARM64 support.

## Startup profiles

The release baseline profile includes Presentavio startup classes and methods alongside the libraries’ profiles. After a set of cold starts on a disposable Android 36 emulator, use `adb shell pm dump-profiles --dump-classes-and-methods com.presentavio.studio` and `adb pull /data/misc/profman/com.presentavio.studio-primary.prof.txt .work/profile.txt`. Run `python tools/startup_profile.py .work/profile.txt` to regenerate application rules. Review the diff and rebuild both release APKs. The filter retains startup-marked app, AndroidX and Kotlin methods and declaring classes, excludes the debug BuildConfig initializer, and rejects a dump missing the activity launch. Run `python tools/check_profile.py` after building both variants with the pinned Android Gradle plugin.

For the 1.2.3 comparison, sign only disposable copies of the default release builds using the same debug key as the emulator's debug app. Store the copies in `.work/previous-test.apk` (1.2.1), `.work/current-expanded.apk` (1.2.2) and `.work/new16.apk` (1.2.3). Never use distribution keys. With an idle 4 KiB userdebug AVD and the debug app installed, run `./tools/compare-startup.ps1`. It preserves app data during upgrades and downgrades and restores the debug build on exit. Each group checks ProfileInstaller and Android compilation, warms the version once and collects four cold starts. The second pass reverses the order. The full studio signal requires settings, destination composition and initial library readiness. App version 1.2.1 has no full studio signal. The older pairwise scripts reproduce the archived 1.2.2 experiment only.

Run `./tools/layout-tests.ps1` on an idle 1280 × 800 disposable emulator with both debug APKs installed. This suite rotates the emulator, compares rendered text pixels, measures a large imported edit, and checks Arabic layout. Always run it separately from recording.

## Recording stress checks

After assembling debug with JDK 17, run `./tools/writer-stress.ps1` from the project root on Windows. Keep 250 MB free on the project drive. This starts a small JVM using the compiled app classes. It writes a unique sequence number into each 20 ms frame, waits for disk progress every 100 frames, then verifies the final WAV header, length and all PCM bytes. It removes the temporary audio on exit. This checks the two-hour frame limit at accelerated speed. It excludes AudioRecord, UI, battery and timing behavior.

For real-time testing on a muted disposable emulator with no saved sessions, run `./tools/endurance.ps1 -Serial emulator-5592 -Seconds 7200`. It grants microphone access for the test and restores the previous grant on exit. The test deletes its own take. Use the shorter 120 second run for routine regression checks.

For independent monitoring, run `Get-Date -Format o | Set-Content .work/start7200.txt` just before starting the 7,200-second test. Once recording starts, run `./tools/watch-recording.ps1 -Serial emulator-5590` in a second PowerShell session, replacing the serial if needed. Use an empty test library. Run `python tools/recording_evidence.py --version 1.2.2 --page-bytes 4096 --serial emulator-5590` with the actual installed version, page size and emulator serial. The validator rejects short tests, missing checkpoints, inconsistent WAV lengths and stalled sample counts. The trace stores sizes, timestamps and occasional memory readings. No audio is exported.

## Device validation

1. Record the firmware, memory, model, Android version, `adb shell getprop ro.product.cpu.abilist` and `adb shell getconf PAGE_SIZE`. Confirm a result of 16384 for a genuine 16 KiB run. A 4096 result cannot establish compatibility with 16 KiB runtime behavior.
2. Install the matching authorized artifact. Check cold startup, airplane-mode recording and playback, English transcription, optional model import, voice following, pause and resume, background interruption and restart. Verify no compatibility warning, native load error or unexpected audio loss.
3. Run a real long rehearsal under battery and memory pressure. Observe disk reserve, thermal throttling, gaps and actual microphone quality. Do not expose personal speech in logs.
4. Verify TalkBack traversal, switch and checkbox announcements, sliders, Arabic navigation, text scaling, hardware keyboard and focus in landscape and portrait. Verify the cancel action before recording important material.
5. Repeat Amazon App Tester and Live App Testing on the exact signed distribution configuration. Confirm that store targeting delivers one compatible APK to each device. No production signing keys are included.

See [Android page-size support](https://developer.android.com/guide/practices/page-sizes) for Android's device and package testing procedure.
