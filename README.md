# Presentavio

[Customer support](SUPPORT.md) · [Privacy policy](PRIVACY.md)

See the [Amazon preflight](verification/AMAZON_PREFLIGHT.md) for the current engineering APK hashes, test scope and outstanding release checks.

See the [Fire reader follow-up](verification/READER_PERFORMANCE.md) for the latest scrolling measurements and test scope.

Native Kotlin and Jetpack Compose rehearsal studio for Android API 26 and later. The Amazon draft targets Fire tablets. Publisher-signed build 18 is saved and unsubmitted. Live App Testing is pending.

Source changes since build 18 include adaptive teleprompter scrolling, localized screen reader actions and revised timer, script and audience translations. The [152 localized compositions](deliverables/store-assets/masters) use fresh emulator app-window captures. The [physical Fire captures](deliverables/store-assets/fire) are historical. These changes have emulator coverage only and are outside the Amazon draft.

## Rehearsal reliability and launch time

The [two-hour physical test](verification/recording-2h.json) passed in a single uninterrupted run after on-device approval. In earlier tests, one attempt left the foreground, the next lost microphone permission and a subsequent permission prompt timed out. The tests used the 1.2.6 debug build on a USB-powered Fire KFTRWI with explicit permission to use the physical microphone. The evidence contains file-size measurements, timing and the tested APK digest. Test audio stayed on the tablet and was deleted. The earlier [muted emulator test](verification/recording-2h-1.2.5.json) is separate. See [device checks](verification/DEVICE_SUPPORT.md) for reproduction and scope.

## Frame timing and Amazon builds

[Short Fire measurements](verification/frames-1.2.6.json) distinguish the native launch view from the first fully drawn destination. Median initial display fell from 455.5 to 132.5 ms and median fully drawn time fell from 534 to 521 ms. Frames over 16.67 ms increased from 28 of 4,320 to 34 of 4,319. [Sustained scrolling](verification/sustained-1.2.6.json) found 89 slow frames on 1.2.5 and 101 on 1.2.6 out of 21,600 each. Neither build had an intended vsync gap over 25 ms. The timing filter reduces the effect of stalls on scroll distance in unit tests. A reduction in device slow frames remains open.

The release pipeline uses Android Gradle Plugin instrumentation to regenerate verifier frames for Amazon classes before R8. The pinned Amazon Appstore SDK stays at 3.0.9. Use `python tools/check_sdk_warnings.py BUILD_LOG` with a minified release build log. CI fails on Amazon SDK or stack-map warnings. Device checks resolve purchase API methods without initiating commerce.

## Device compatibility

The default APK is for arm64-v8a and x86_64. Its native libraries must pass 16 KiB ELF and APK alignment checks. Older 32-bit devices have a separate 4 KiB compatibility build. See [Device support](verification/DEVICE_SUPPORT.md) before selecting an APK. Use the same production certificate for upgrades.

## Run locally

1. Use JDK 17, Android SDK 36 and build tools 35.0.0 or a compatible version. Set ANDROID_HOME or provide sdk.dir in an untracked local.properties. On this Windows machine use `. ./env.ps1` after creating .work/temp if necessary. The checked-in wrapper uses Gradle 8.13. No account or remote token is needed.
2. Use Python 3.11+ and run `python tools/bootstrap.py` to fetch and verify the bundled English model, Vosk and JNA. Before device tests on Windows run `./tools/fixture.ps1` with an English SAPI voice. Synthetic audio is excluded from Git. From PowerShell run `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:assembleRelease`. The first build may need access to Google Maven, Maven Central and Gradle. Add --offline only with prepopulated caches.
3. Install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Launch with `adb shell am start -n com.presentavio.studio/com.presentavio.MainActivity`. The debug signature is for tests only.
4. Choose interface and speaking languages. Create a script under Scripts. Save it before opening the reader if you want to keep it. Start rehearsal opens the studio. Select a script for timed reading or a timer without text. Explicitly press Record and allow the microphone. Finish and save opens review. Use Transcribe offline or type a transcript. Check the decoded text for omissions, especially hesitations. To follow a script, enable Follow while recording in the reader before pressing Record. Use the timed reader if recognition stalls. Save again to keep notes, bookmarks and transcript edits.
5. Use More for voice commands, reminder, appearance, backup and thresholds. Backup exports all records. Restoring adds copies and does not replace existing records. There is no password recovery.

## Practice workflows

* Choose a practice mode and build an outline. For an interview, enter the role and sketch the situation, task, action and result. Reorder sections and allocate their time before opening the reader. Save work explicitly. Unsaved edits can be lost when Android ends the process.
* Open Audience, select a profile, difficulty and question count. Add your own question or use the local prompts. Type a response or record a take, review the transcript, then confirm the answer. Check the summary and revisit saved sessions. Follow-ups use words from the response. Treat the feedback as prompts for reflection, never as a hiring prediction.
* Set a practice objective and compare takes with compatible measurements. Loop an excerpt to check delivery. Review the [report examples](deliverables/examples/README.md) before sharing. The premium report screen supports PDF, CSV and text. Check optional fields and the destination every time.

Planner and PracticeEngine define outlines, timing and goals. Simulation stores linked rounds and confirmed responses. Discovery handles local filtering. Reports builds a shared representation for the three formats. Room migration 2 to 3 adds metadata, session links, turn and confirmation fields. Restore generates fresh group identifiers.

For the complete device run, prepare an empty muted API 36 emulator on port 5590, generate the fixture, build the APKs and run `./tools/qa12.ps1` in PowerShell 7 with adb, Pillow and PyMuPDF available. The harness changes emulator permissions and airplane mode. Build the compatibility release with `.\gradlew.bat -Plegacy32=true :app:assembleRelease`, then run `./tools/package12.ps1` for all packages and native checks. The large-font test temporarily sets the emulator to 200% and restores its original scale. For new translation drafts run tools/studio_terms.py and tools/regions.py with the offline model cache, then tools/update_studio.py after the base catalog refresh. Preserve edited translations.

## Recording and startup

SessionStorage batches 20 ms PCM frames and hands them to a bounded writer. The writer updates the WAV header and syncs every 15 seconds, at pause and on close. A private pending file holds the rehearsal context until Room accepts the take. Recovery falls back to generic metadata if the pending record is unreadable. Leave adequate space for the recording and the database. At the two-hour limit the WAV itself is approximately 230 MB.

The app shares one Room database per process and loads preferences, mode assets and locale data off the main thread. The speech engine initializes on demand. The full interface waits for the initial settings, and the activity reports fully drawn after library readiness. See [device checks](verification/DEVICE_SUPPORT.md) for 16 KiB runtime and startup procedures.

## Implementation map

Sources live in app/src/main/java/com/presentavio. MainActivity supplies Material 3, lifecycle handling, system speech, navigation rail and compact navigation. Model holds screen state, Room flows and Preferences DataStore. Data contains the version-three Room schema and pure metrics. Preserve app/schemas and implement explicit migrations before increasing the version. No destructive fallback is configured. Pages holds onboarding, ten mode configurations, scripts, audience and settings. Coach selects text for follow-up questions. Audio captures and repairs WAV. Reader scrolls by frame time or by nearby script matches. SpeechEngine verifies a model ZIP and decodes PCM files or a bounded stream from AudioRecord. Alignment rejects ambiguous or weak matches. SpeechPanel exposes model controls and timestamp navigation. Database migration 1 to 2 adds timing data. Review maps measurements and bookmarks to MediaPlayer. Files contains the text importer, Android PDF/CSV writer, encrypted backup and restore. Store uses the Amazon SDK. Reminder uses an inexact Android alarm. There is no website, hosted database, ad SDK, analytics uploader, network speech API or embedded production credential.

## Reproduce QA and assets

Use a disposable, empty Android tablet emulator with an English system image and 1280 × 800 display. Never run the device harness on a personal device. It changes test preferences, creates synthetic records, enables airplane mode and grants then revokes microphone permission. tools/device.ps1 expects the dedicated, muted emulator on emulator-5590. The default JUnit command uses no hardware. Run the emulator suite with no Amazon client installed. For optional pack smoke tests run python tools/speech_catalog.py followed by ./tools/pack-tests.ps1. The latter stages test archives on the emulator and tests rejection, installation, native loading and removal. No speech accuracy is inferred from silence. For the capture suite, install both debug APKs and run tools/capture.ps1 on a fresh test profile. It requires a clean Room database. It writes actual Android screens to internal storage, copies them with run-as and builds marketing masters using Windows System.Drawing. PowerShell 7.4+ is needed for binary redirection. Use tools/check_shots.py and visual review before any distribution. The synthetic test sample is confined to androidTest. Do not submit or license it as a voice product.

The 19 runtime catalogs in app/src/main/assets ship with source. No translation software runs on the tablet. The optional rebuild uses Python 3.10, requests, ctranslate2, sentencepiece, numpy and subword-nmt. tools/models.py fetches development-only Argos translation packages into .work/models. Check download size and upstream changes first. tools/translate.py --run uses SentencePiece packages. tools/bpe.py handles Polish and Indonesian separately. Then run tools/catalog.py, tools/headlines.py, tools/speech_terms.py, tools/check_catalog.py and tools/update_release.py. The terminology, notices, exercise library and headline files are editable source. Regeneration overwrites drafts, so preserve editorial work in those inputs. Catalog checks cover nonempty values and store text limits. There is no automated certification of translation quality. tools/art.py slices the original contact sheet and renders icon geometry. tools/package.ps1 copies the compiled packages and checks the debug signature. tools/audit.py verifies APK assets, excludes the test fixture and hashes deliverables.

## Release

See [Amazon configuration](deliverables/AMAZON.md), [privacy](deliverables/PRIVACY.md) and [measurement definitions](deliverables/ANALYSIS.md). Do not distribute the unsigned binary. Confirm package ownership, brand, territory and signing policy with the publisher. Keep private keys outside this repository. See the Amazon configuration for the ignored release-only public PEM.

Follow the [publisher signing instructions](verification/AMAZON_PREFLIGHT.md#publisher-build) on the configured Windows profile. The signing script checks the reviewed input digest, refuses to overwrite an existing output and verifies the signed APK against the pinned publisher certificate. Rerun device tests on that exact artifact. Archive the signer fingerprint, hash, SDK versions and rollback build. Do not use the debug key for a production release.


## Release engineering

### Signed upgrade from build 17 to 18

Run `./tools/signed-upgrade.ps1 -Serial $emulatorSerial` on a clean, unlocked, English-language Android 36 emulator with 16 KiB pages and airplane mode enabled. Use a disposable emulator without any existing Presentavio packages. The default paths expect the two publisher APKs named in the [preflight](verification/AMAZON_PREFLIGHT.md) at the repository root. Override them with `-Previous` and `-Current`. Both file hashes must match the reviewed artifacts.

The test uses the Android debug key for a separate UI driver. It saves a synthetic script in build 17, installs 18 over it and checks the script, reader, permissions and network byte counters. It removes its temporary packages on exit. No production signing credentials or Amazon login are required.

### Package and device checks

The Linux entry point is `sh tools/ci.sh`. [The GitHub Actions template](verification/android-ci.yml) is inactive. Installing a workflow requires GitHub workflow permission. No workflow uploads an application or performs a purchase. [The Amazon test plan](verification/AMAZON_TESTS.md) includes sandbox setup.

From the matching source checkout, load `env.ps1` and inspect the publisher APK using the independently recorded certificate fingerprint and the original unsigned input. The command verifies the signature, compares every payload entry and checks the packaged catalogs, notices, model, permissions, backup rules and native alignment.

```powershell
./tools/release-check.ps1 -Apk $signedApk -CertificateSHA256 $publisherFingerprint -UnsignedInput $unsignedApk
```

The dedicated emulator suite in `tools/device.ps1` includes a local reminder check. To run it separately with both debug APKs installed, use `./tools/reminder-test.ps1 -Serial $emulatorSerial`. This checks the posted notification and restores temporary notification permission. Review the visible notification and screen reader behavior on target hardware separately.

For an offline build, seed Gradle and the SDK first. Run `python tools/bootstrap.py` once and cache app/libs and app/speech privately. Re-running the bootstrap verifies existing inputs. The launcher downloads no models without user action. To import a reviewed optional model, select the speaking language, open Offline speech, download in the browser and choose Import ZIP. Validate the file against the pinned catalog. The operating system or browser may retain downloaded copies outside the app.

See the [practice test guide](verification/PRACTICE_QA.md) for manual scenarios, consent checks and multilingual print review. Run the device harness on a fresh test profile. After an interrupted test, use a new disposable profile if automatic recovery has retained an unfinished fixture. The screenshot test refuses to capture a nonempty library.
