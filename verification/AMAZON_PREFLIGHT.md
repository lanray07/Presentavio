# Presentavio 1.2.6 Amazon preflight

## Build 18, 30 December 2026

Amazon validated and saved the publisher-signed APK from [source dc79199](https://github.com/lanray07/Presentavio/commit/dc79199a059285fe242d684456a4a405f2000ceb) in place of build 17. The device counts remained eight Fire tablets, zero Fire TV and zero automotive targets. Release Tracks showed Presentavio-1.2.6-18-production.apk, version code 18, **Not Submitted**. Live App Testing and submission remain pending.

Build 18 packages the [reader clock and accessibility changes](READER_PERFORMANCE.md) in version 1.2.6. The legacy 32-bit variant remains code 14. No two-hour recording was repeated.

| Artifact | SHA-256 |
|---|---|
| Unsigned release input | `19b66b5f6a93218bd6bb438734ec5dde1b291a57eeccc28716666dfe782d20df` |
| Presentavio-1.2.6-18-production.apk | `45eaf8e579bcbcc1f9681ebd7081fdc5af7c8a275b6fb21dd9498774a7fea5e5` |

The 65,030,453-byte signed APK matched the pinned publisher certificate. All 200 input entries matched after signing. The signature, ZIP and native 16 KiB alignment, manifest, backup rules, catalogs, Amazon public key and bundled model passed verification. Both release variants passed lint without warnings or errors, SDK diagnostics and profile checks. All 60 JVM and 24 Python tests passed, along with 19 catalog checks, Room migrations, report fixtures, screenshot checks and the Amazon worksheet check.

On a KFTRWI, the installed APK matched the production SHA-256 and reported version code 18. Three force-stopped launches focused MainActivity with Android TotalTime values of 382, 144 and 122 ms. These times measure initial display. Early automation attempts encountered incomplete UI snapshots and insufficient reinstall space. After storage recovered, the signed APK passed onboarding, synthetic script entry, playback, pause at 00:04, restart to 00:00 and opening Options. No microphone permission was granted. Temporary package removal was verified.

To accommodate limited storage, a separate test-signed package omitted the English model and x86_64 libraries. Its DEX files matched production. The timed reader passed three 60-second windows with 1 / 0 / 0 frames above 16.67 ms out of 3,599 / 3,599 / 3,601. P95 was 11.139 / 11.075 / 11.055 ms. No callbacks were lost and no gaps exceeded 25 ms. This run covers timed scrolling with a synthetic script. It excludes recording and voice following.

### Build 18 follow-up and signed upgrade

The release APK remained unchanged. Its signature and pinned certificate, 16 KiB alignment, manifest, assets, Amazon key and 200 unsigned input entries passed reinspection. Both public policy and support pages returned HTTP 200. Release and legacy lint reports, SDK logs and compiled profiles were rechecked. The 60 JVM and 24 Python tests passed, including offline validation of earlier two-hour measurements. No new two-hour capture took place.

The offline Android 36 emulator used 16 KiB pages and muted audio. All 49 functional cases passed across the following runs.

| Coverage | Passed |
|---|---:|
| Scripted billing and entitlement reconciliation | 9 |
| Audio focus interruptions | 2 |
| Core journeys, storage, recovery and recognition | 17 |
| Review safeguards | 2 |
| Layout and accessibility, including three repeats at double text size | 9 |
| Optional offline speech packs | 8 |
| 120-second recording and private reminder | 2 |

The core suite showed no change in app UID traffic counters. A separate optimized test-signed build loaded the Amazon API and decoded the offline speech fixture. The software-rendered reader advanced 3,847 pixels in 36 seconds. All 1,550 frames exceeded 16.67 ms, with zero missing callbacks. This is a limitation of the emulator result. See the physical benchmark above for Fire hardware.

The [signed upgrade test](../tools/signed-upgrade.ps1) installed the exact publisher APKs offline. It saved a synthetic script in build 17, stopped the app, updated in place to 18 and found the saved text both on Home and in the teleprompter. Start, pause and restart succeeded. The test verified both installed file hashes, denied microphone and notification permissions, unchanged traffic counters during each app run and removal of both temporary packages. An initial run was blocked by an Android System UI dialog. The clean rerun passed. The runner also rejected a deliberately incorrect previous APK before installation.

This test covers local Android updates with the publisher key. Amazon distribution, device-to-device migration and real store entitlement reconciliation are separate checks. No Amazon draft change, purchase, tester invitation or submission occurred during this follow-up.

## Earlier Amazon draft and signed Fire test, 29 December 2026

Amazon validated and saved `Presentavio-1.2.6-17-production.apk` as version code 17. It replaced code 16 in the existing release. The console showed eight Fire tablets selected, zero Fire TV and automotive devices, DRM off and export certification checked. The app and entitlement remain unsubmitted. Live App Testing remains pending by publisher choice.

The release came from [source 88ef4cc](https://github.com/lanray07/Presentavio/commit/88ef4cc22492ad8fb005a690c59b56b055e956a3) using the unsigned input listed below. SHA-256 of the publisher-signed APK was `0ff37c4e4d62a955de0115f33dc7f2369b1f591b089b254f881d26a4be011991`. The certificate matched the pinned publisher identity. Signature, ZIP and native 16 KiB alignment, manifest, assets and Amazon public key checks passed. The installed APK on the KFTRWI had the same digest as the file selected for upload.

### Physical Alexa interruption recovery

1. On a fresh installation with temporary microphone permission, start a Speech studio rehearsal. Long-press Home to activate Alexa without a spoken command. Fire OS showed the Amazon speech overlay and an exclusive transient focus request. Presentavio stopped microphone use and returned to Paused at 00:50.
2. Tap Resume. Microphone use resumed. Activate Alexa again after about seven seconds. On return, Presentavio remained paused at 00:57 with Resume and Finish and save available.
3. Choose Finish and save while paused. Review displayed one 57-second waveform. Save, force-stop and relaunch. Home showed 00:57 total and the take reopened. Delete the test take and verify No recordings yet and 00:00 total. Microphone permission was revoked, the package was removed and no Presentavio package remained.

No audio was exported from Presentavio. This short test verified pause, explicit resume, saving and persistence on one device. It did not assess acoustic quality, wake-word activation or uninterrupted two-hour capture on build 17.

### Follow-up checks on build 17

The console listed code 17 as **Not Submitted**. The read-only check confirmed a populated support email, the public support website, free download and all regions where Amazon sells apps. The default US listing and images showed Complete. Content rating showed Complete and the privacy questionnaire showed Saved for review with collection set to Yes. Both the [support](../SUPPORT.md) and [privacy](../PRIVACY.md) links returned HTTP 200 without authentication. No purchase, invitation, upload, declaration change or submission took place.

The publisher signature and independent certificate pin passed again. All 200 entries of the reviewed unsigned APK matched the signed package byte for byte after decompression. The three additional entries were signing metadata. The new comparison is part of [publisher signing](../tools/sign-release.ps1) and can also run on existing files via [release-check.ps1](../tools/release-check.ps1). The APK itself is unchanged.

The package checks found only the expected public activity, Amazon billing receiver protected by the Amazon notification permission and AndroidX profile receiver protected by the DUMP permission. The reminder receiver, Room service and startup provider were private. Cloud backup and device transfer each excluded all nine storage domains. The packaged catalogs, license text, notices, model and Amazon key matched the expected inputs. Both engineering releases also passed manifest and asset inspection.

The debug build and instrumentation APK compiled. All 58 JVM tests and 24 Python tests passed. Existing release and legacy lint reports contained zero warnings and errors. Both builds' SDK logs and compiled profiles passed inspection. Populated Room migrations, ten report fixtures, 19 catalogs with 695 entries each, 19 metadata files, 226 worksheet fields, 152 screenshot pairs and 152 Fire captures passed automated checks. Screenshot validation covers the existing images, which predate the audio focus change.

The [physical Fire](recording-2h.json) and [build 16 emulator](recording-16-emulator.json) measurements each passed a new offline continuity check covering elapsed time, PCM frames, checkpoints and final WAV size. Both describe earlier captures of 7,200 seconds. No two-hour recording was repeated or attributed to build 17.

The muted Android 36 emulator with 16 KiB pages passed 49 functional test cases. These covered 17 core cases, nine scripted billing cases, two focus interruptions, two review safeguards, six layout cases, three repeated at double font scale, eight optional speech packs, one 120-second recording and one reminder. App UID byte counters stayed unchanged during the offline core suite. The test-signed optimized build loaded the Amazon API and decoded offline speech. No store transaction was attempted.

The [reminder test](../app/src/androidTest/java/com/presentavio/ReminderDeviceTest.kt) sent an explicit local broadcast with Arabic copy. It verified the posted text, channel, icon, secret lock-screen visibility, auto-cancel flag and an immutable activity intent created by Presentavio. It removed the notification. The [standalone runner](../tools/reminder-test.ps1) also passed and restored notification permission. Both notification and microphone grants were off at shutdown. This does not test alarm scheduling or how a specific Fire OS lock screen renders the reminder.

**Frame timing remains a limitation.** In a separate 36-second software-rendered reader measurement, all 1,601 frames exceeded 16.67 ms. The three window medians were 56.0, 52.4 and 52.4 ms with zero lost callbacks. See [earlier Fire measurements](READER_PERFORMANCE.md) for the physical comparison. No new hardware performance claim follows from the emulator run.

### Earlier release regression pass

Passed 58 JVM tests, 19 Python tests and 48 Android tests on the muted 16 KiB emulator, including nine scripted purchase cases, two focus tests and 120 seconds of recording. Optimized smoke testing used a test signature and passed Amazon API loading and offline speech decoding. The software renderer missed 1,814 of 1,814 frame deadlines. Rechecked both existing lint reports, SDK warning logs, compiled profiles, migrations, report fixtures, 19 catalogs, 226 worksheet fields and 152 Fire captures alongside the store assets. No new store checkout was attempted.

## Earlier local candidate 17 checks

At the time of the local checks, the draft was on code 16. The following evidence is for local candidate 17. No tester invitation, Live App Testing release, purchase, upload or submission took place during this pass.

- Temporary audio-focus loss pauses capture, checkpoints the current WAV and suspends automatic scrolling. Resume stays disabled while focus is unavailable. Returning focus leaves the microphone paused until the speaker explicitly resumes. Finish and save remains available. Permanent loss and backgrounding still end the take. A microphone permission revocation may terminate the process and requires recovery on next launch.
- On a muted Android 36 emulator with 16 KiB pages, two tests requested exclusive transient audio focus through Android. They checked for an unchanged file after focus returned, same-file recording after an explicit Resume, direct saving while paused, one saved take, matching PCM length and WAV header, and no pending metadata. Permanent loss after resuming was simulated through the callback. These tests and the nine [store tests](AMAZON_TESTS.md) passed twice.
- Passed 58 JVM and 19 Python tests. The 48 Android tests include 17 core, six layout, two review, three large-font, eight speech-pack and one 120-second recording test in addition to the 11 above. The software-rendered emulator advanced 3,892 pixels in 36 seconds but missed 1,779 of 1,780 frame deadlines. These initial tests preceded the physical Alexa check above. The build 16 evidence below remains historical.
- Checked 695 keys in each of 19 independent runtime catalogs, 19 metadata files, 152 screenshot pairs, 152 Fire PNGs, 226 worksheet fields, 10 report fixtures and populated migrations. The public GitHub support and privacy links both returned HTTP 200 anonymously. Existing images predate the new audio-focus status. The new translations need editorial and on-device accessibility review.
- Both release variants passed lint, SDK warning, compiled profile, Amazon key, manifest and native alignment checks. All three packaged catalog sets matched the source. A test-signed copy of the optimized main APK passed 16 KiB ZIP alignment, Amazon API loading and offline speech decoding. The hashes below identify local engineering artifacts only.

| Local artifact | SHA-256 |
|---|---|
| Unsigned code 17 | `89af570f43d39956b5b111af660140507bd1715e1eb94337114f1ecdfc2dd4cc` |
| Debug code 17 | `3bdb30f3ec5b995ca96a9c6efec31fa7dc258d1bf4d7c585057a6ac965a71b1c` |
| Unsigned legacy code 14 | `aeabb612ccfd3f369b55223ecf6b479ecd92eb3091f882727ddc16ed0c4dc20a` |

## Earlier Amazon draft for build 16

Amazon saved `Presentavio-1.2.6-16-production.apk` (version code 16) in place of code 15. The release retained eight Fire tablets, zero TV and zero automotive devices, DRM off and the checked export certification. Neither the app nor its entitlement was submitted for review.

| Build 16 artifact | SHA-256 |
|---|---|
| Publisher-signed APK | `dee3274bbbfda2bce8f56fb31a9f3ca4388304920e8ba7c4f9892b514fe7c0bd` |
| Unsigned production input | `0f06543569fa72afb4a8b82e2cefe69fa979fb6d60ff87a4514318bf0673a297` |
| Instrumented test target | `0bb12bd8f705a38e8219c67015b6ee15dcfd1c252294ec14011d31892704f7a7` |

The production signature matched the publisher certificate below. Manifest, Amazon key, model, native library and 16 KiB ZIP checks passed. The complete signed APK installed on a KFTRWI with a matching on-device digest. Three force-stopped launches reached the foreground and remained there for five seconds each. Android reported TotalTime of 168, 124 and 126 ms. These figures measure activity launch only. The signed install was removed before recording tests.

Both release variants passed lint, SDK warning and compiled profile checks. Passed 58 JVM tests, 19 Python tests, migration and report checks, 19 language catalogs, 152 screenshot pairs and 226 Amazon worksheet fields. The muted 16 KiB emulator passed 43 Android tests including 120 seconds of capture. A test-signed optimized build loaded the Amazon API and decoded offline speech. The software renderer missed 1,859 of 1,862 frame deadlines even though scrolling advanced 3,881 pixels. Prior physical benchmarks and Amazon sandbox results predate this build.

### Endurance tests on the instrumented build

The [first emulator run](recording-16-initial.json) passed the Android test with 480 checkpoints and a final 230,400,044-byte WAV. Independent verification failed because two live file sizes at 2,486 and 5,918 seconds fell on 4 KiB boundaries inside PCM frames. Both following samples were aligned. The external monitor now rechecks a partial reading once after 150 ms. The evidence validator and app are unchanged.

The first Fire permission dialog timed out before capture. With temporary access, recording advanced to a 3,196-second sample before Fire OS logged a microphone permission revocation and killed the process. Cleanup removed both temporary packages. The publisher authorized a new attempt.

The second physical recording reached 6,734,600 ms. USB disconnected after the 1,815-second sample. After reconnection, independent size and header checks confirmed that capture continued. At 17:16:48 the Amazon speech assistant requested exclusive audio focus and Presentavio relinquished it. The test reported stalled capture and deleted the take. Both packages were removed. No assistant settings were changed.

The [repeated muted emulator run](recording-16-emulator.json) passed the original validator. The 16 KiB emulator recorded 7,200,000 ms in 7,200,813 ms, with 480 checkpoints, 360,000 PCM frames and 230,400,044 bytes. Four monitor fixtures covered a stable frame, a partial write followed by a complete frame, two partial reads and a missing second read. The temporary file was removed.

## Earlier draft history for build 15

**Saved as drafts on 29 December 2026.** Neither Presentavio nor its entitlement was submitted. Amazon retained Presentavio-1.2.6-production.apk (version code 15) after reload. The track showed Not Submitted with eight Fire tablets, zero TV and zero automotive devices selected. DRM was off.

- The app is free, under Education and aimed at adults aged 18+. The console already had a support email and worldwide availability selected. Check those details before publication. The [support](../SUPPORT.md) and [privacy](../PRIVACY.md) links loaded publicly and persisted after reload.
- All 15 Amazon description slots showed Complete after reloading. The [worksheet](../deliverables/Amazon-submission.html) and [CSV](../deliverables/Amazon-submission.csv) cover 19 project locales. Use en-GB for en-IN and es-419 for es-MX. The other 13 are direct locale matches. The supported language checklist has 11 matching options. Both tablet icons were saved.
- The rating questionnaire showed Complete. Academic, user-generated content and personal information were marked Yes. The app has private scripts and recordings, no public feed and no Presentavio accounts. Deletion is available in the app. There is no account-based deletion service.
- The privacy questionnaire showed Saved for review. The draft identifies Amazon user IDs, purchase history, voice recordings, user-generated content and documents for app functionality. Reopening confirmed Yes for collection, App functionality and No for third-party transfer for each of those five categories.
- The one-time entitlement `presentavio_premium_lifetime` showed Ready to Submit. The draft includes the U.S. title and description, both icons and a £4.99 base price with automatic conversion. Confirm regional prices and availability. A separate console tab confirmed the exact 332-character reviewer instructions and the publisher-confirmed export certification were saved. Release Tracks showed Not Submitted.

### Privacy review

Under [Amazon’s label definitions](https://developer.amazon.com/docs/app-submission/appstore-privacy-labels), this assessment treats the Amazon purchasing service as processing entitlement checks for the app. Store.kt requests the Amazon user and purchases, records entitlement state locally and sends receipt fulfilment to Amazon. The app never handles card details. It can refresh automatically, so the assessment depends on the service-provider exclusion for those calls.

Recordings, transcripts, scripts, imported files and offline recognition stay local by default. Optional system voice commands display an online-processing warning before the user selects Tap to speak. The offline preference is a request. A speech provider may receive audio. The user selects export destinations and opens external model links explicitly. These actions were assessed under Amazon’s user-initiated transfer exclusion. No app analytics or ad SDK was identified. The release manifest omits INTERNET and disables backup. This does not constrain other apps or services. Revisit these answers if providers, SDK behaviour, consent or exports change. This engineering review does not establish legal compliance.


## Earlier Fire tablet evidence for build 15

The earlier [two-hour run](recording-2h.json) on the KFTRWI used the debug APK identified below. The microphone recorded 7,200,000 ms of 16 kHz mono audio in 7,201,298 ms of wall time. All 480 checkpoints passed. The WAV had 230,400,044 bytes and 360,000 frames of 20 ms each. The tablet deleted the test take locally. Both temporary apps were removed. The 120 size samples contain no audio. This verifies duration and file integrity on USB power. Sound quality, battery life and publisher-signed performance remain unmeasured. The [previous run](recording-2h-a004618b.json) used a different APK.

A fresh install of the same APK produced [152 app-window PNGs](../deliverables/store-assets/fire) from synthetic fixtures, eight per locale. Both temporary apps were removed again. Check the [file hashes](fire-screenshots.sha256) or run `python tools/check_fire_captures.py deliverables/store-assets/fire`. To reproduce on an authorized, awake KFTRWI with no Presentavio installation, build the debug and instrumentation APKs and run `./tools/fire-store-captures.ps1 -Serial DEVICE_SERIAL` in PowerShell 7.4 or later.

All 11 Amazon tablet galleries were verified after reload with both icons and six screenshots each. The uploaded set uses 01, 05, 04, 06, 03 and 07. The direct galleries are en-US, en-GB, en-AU, es-ES, de-DE, fr-FR, it-IT, ja-JP and pt-BR. English for India uses en-GB and Spanish for Mexico uses es-419. Amazon offered description fields but no separate tablet galleries for nl-NL, pl-PL, pt-PT and sv-SE.

## Earlier checks on build 15

- Both optimized builds and the debug and instrumentation APKs assembled. 51 JVM tests passed. Full Android lint reported zero errors and zero warnings on both the default and legacy releases. The Linux CI script now checks both XML reports and rejects warnings. The recorder and import checks keep their original space thresholds and count only immediately available bytes. Purchase persistence checks the result of synchronous commits. SDK log checks found no Amazon verifier warnings.
- Checked both packaged release manifests, launcher, version, exact permissions, Android 12+ cloud and device-transfer exclusions, older Android backup flags, cleartext flag and Amazon receiver permission. The bundled English model matched its pinned digest. Native libraries and ZIP alignment passed for the default 16 KiB and legacy 4 KiB targets. The public key in both unsigned release APKs matched the fingerprint of the Presentavio console download. The debug build remains keyless.
- On a muted 16 KiB emulator, 17 core, two review and voice-command, five layout, three large-font, eight speech-pack, two-minute recording and scroll-progress tests passed. The optimized APK with a test signature passed offline speech and Amazon SDK loading. On the latest 16 KiB software-rendered emulator run, the reader advanced 3,893 pixels in 36.02 seconds. All 1,652 frames exceeded 16.67 ms during concurrent lint analysis. The progress test does not establish smooth rendering. See the [physical Fire measurements](READER_PERFORMANCE.md) for sustained scrolling. See the [physical endurance evidence](recording-2h.json) for the exact test build.
- The first emulator core suite timed out on process startup during a concurrent build. System UI and other processes also timed out during emulator startup. A separate run passed all 17 core tests. App-window capture passed with a synthetic fixture after replacing the focus check with a visible, attached window check.
- Checked populated database migrations from versions 1 and 2, report fixtures, metadata, 694 UI entries per locale and the older 152 emulator captures and 152 compositions. Use the current Fire captures for the store. Final language and editorial review remain outstanding.
- Eight APK validation tests passed. The worksheet check rejected five isolated changes to draft files, version, SKU or product type without overwriting them. The Linux CI script includes these checks. The hosted workflow template remains inactive.

## Earlier build 15 identity

These SHA-256 values identify local engineering artifacts. Neither release APK is signed for publication. The test signature was applied only to a separate smoke-test copy.

| File | SHA-256 |
|---|---|
| Presentavio-debug.apk | `77b48c2760efadc5b2325f82cf0ba4ba654a6762c83ac1fa5e8d174897f9fa97` |
| Presentavio-legacy32-unsigned.apk | `d4ffda364408000e419fd1bebb74a8c9fa315a8608547308a5abcefbc3f0b5a7` |
| Presentavio-release-unsigned.apk | `693888fc79c4a87e3904e90729910a0e3e960a23b6b1463478338e5dda2f5950` |

## Publisher build

The original signing record below covers build 15. Use the reviewed input hash for the specific build being signed.

The original production APK SHA-256 is `432dd7f5e635e6549a2e57cbd80c470916f2c34478afc6621bf4355fbe83c343`. The signing certificate SHA-256 is `fc482a71ead643721c9029be0c08a4c8ae9092e70c175cbb8b12c6d70c51d30a`. The signature, manifest, Amazon public key, model, native libraries and ZIP alignment passed release-check.ps1. The exact signed APK installed, launched into MainActivity and was removed on the KFTRWI. The sandbox and endurance runs used the debug APK.

On the configured Windows publisher profile, load env.ps1 and run `./tools/sign-release.ps1 -UnsignedApk PATH -ExpectedSHA256 REVIEWED_INPUT_HASH -OutputApk NEW_PATH` from the repository root. The script reads the PKCS12 and Windows-protected password from the private Presentavio directory under .android/signing. Retain the same key for updates. A copy of the protected password still depends on the Windows profile. Arrange separate secure portable recovery before retiring that profile.

## Local motion candidate

The [reader candidate](READER_PERFORMANCE.md) retains version 1.2.6 and code 15. The draft at that time used the original signed APK above. Do not confuse the two builds. The separately signed candidate passed the certificate, manifest, model, ZIP and native library checks. Its SHA-256 is `0d9a55f06c28bd61a1c80fd74caffe442db045b0ea4641b49e2a82b2932331f2`. The production-signed candidate was checked locally. Physical measurements used test signatures.

All 55 JVM tests and 19 Python tests passed. Both release variants passed lint without warnings, SDK diagnostics, profile and target-specific native checks. Catalog, report, migration, screenshot and submission draft checks passed. The 16 KiB emulator passed 17 core, two review, five layout, three large-font, eight speech-pack, scroll progress and 120-second muted recording checks. The optimized test build loaded the Amazon API and decoded speech. The physical sandbox scenarios used the uploaded revision’s debug APK before the motion change. The two-hour recording evidence also predates the motion change.

## Fire pacing and purchase checks on 29 December 2026

This comparison preceded the build 16 upload. The [Fire comparison](READER_PERFORMANCE.md) uses optimized, test-signed packages. The [purchase report](AMAZON_TESTS.md) distinguishes App Tester scenarios on the physical tablet from scripted callbacks on the new Android build. No real transactions took place.

- Both release builds passed lint without warnings, SDK warning checks, compiled profile checks, manifest and Amazon key checks and native library checks. The main APK passed 16 KiB ZIP alignment. The separate 32-bit package targets 4 KiB devices.
- Passed 58 JVM and 19 Python tests, populated database migrations, 10 report checks, 19 language catalogs with 694 entries each, 19 metadata files, 152 raw screenshots and compositions, and 226 draft fields. Asset checks cover the existing files. Visual review of the new reader remains open.
- The 16 KiB emulator passed six store, 17 core, two review, six layout, eight pack, three large-font and one 120-second muted recording test. The optimized build loaded the Amazon API and decoded offline speech. Scrolling advanced 3,132 pixels in 36 seconds, but all 749 frames exceeded the deadline on the software renderer. The prior physical two-hour recording predates this revision.

## Remaining gates

1. Live App Testing and submission remain pending by publisher choice. Verify checkout and restore through Amazon distribution before rollout. The [sandbox and scripted cases](../deliverables/AMAZON_TESTS.md) cover local flows. Decide whether offline cached access and the lack of server receipt verification are acceptable.
2. Publisher and editorial review remains open for declarations, rights, translations, screenshots and real speakers across supported languages. Retain the publisher’s export assessment. Console field status does not establish legal compliance.
3. One physical Fire model has signed Alexa recovery evidence. The other selected models, notification appearance, screen reader navigation, device migration and thermal behavior still need hands-on coverage. The automated checks cover notification metadata, accessibility semantics and packaged backup rules.

Use `python tools/amazon_forms.py --check` to validate the committed drafts without rewriting them. Set ANDROID_HOME and run `python tools/check_apk.py --require-key PATH_TO_APK` for the production manifest, model and public key fingerprint checks.
