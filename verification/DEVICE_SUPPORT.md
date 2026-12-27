# Device compatibility and release checks

Presentavio 1.2.1 uses two separate APK builds. Both require Android API 26 or later. Receipt and signing setup are identical. The publisher must verify the actual ABIs and page size on each intended Fire model before assigning a build. A 64-bit processor can run a 32-bit operating system.

| Build | Version code | Android ABIs | Native page alignment target |
|---|---:|---|---|
| Default | 5 | arm64-v8a, x86_64 | 16 KiB |
| Compatibility | 4 | armeabi-v7a, x86 | 4 KiB only |

The default build excludes the two upstream Vosk 32-bit objects with 4096-byte load alignment. They remain unmodified in the compatibility build. Nothing rewrites the ELF header, disables a failed check or assumes that ZIP padding can fix load segments. Use the compatibility build only for older 4 KiB devices supporting a listed 32-bit ABI. On devices supporting both APKs the newer version code belongs to the 64-bit build. Both builds upgrade from version 3 when signed with the same authorized key. Do not use the compatibility APK to downgrade version 5.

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

## Device validation

1. Record the firmware, memory, model, Android version, `adb shell getprop ro.product.cpu.abilist` and `adb shell getconf PAGE_SIZE`. Confirm a result of 16384 for a genuine 16 KiB run. A 4096 result cannot establish compatibility with 16 KiB runtime behavior.
2. Install the matching authorized artifact. Check cold startup, airplane-mode recording and playback, English transcription, optional model import, voice following, pause and resume, background interruption and restart. Verify no compatibility warning, native load error or unexpected audio loss.
3. Run a real long rehearsal under battery and memory pressure. Observe disk reserve, thermal throttling, gaps and actual microphone quality. Do not expose personal speech in logs.
4. Verify TalkBack traversal, switch and checkbox announcements, sliders, Arabic navigation, text scaling, hardware keyboard and focus in landscape and portrait. Verify the cancel action before recording important material.
5. Repeat Amazon App Tester and Live App Testing on the exact signed distribution configuration. Confirm that store targeting delivers one compatible APK to each device. No production signing keys are included.

See [Android page-size support](https://developer.android.com/guide/practices/page-sizes) for Android's device and package testing procedure.
