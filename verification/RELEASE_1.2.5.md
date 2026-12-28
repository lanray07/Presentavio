# Presentavio 1.2.5 · release review

**BLOCKED** for submission. This is an engineering build of com.presentavio.studio, version codes 13 (default) and 12 (legacy), minimum API 26 and target 36. Limited testing on one Fire tablet. No verified store transaction, approved production signature or human speech benchmark. No backend, ads, remote inference or connected inference fees.

## Speech and storage

[Alpha Cephei](https://alphacephei.com/vosk/models) lists the nine selected models under Apache 2.0. Exact compressed sizes, installed bytes, names and SHA-256 values are in [the manifest](../app/src/main/assets/speech-packs.json). The application packages US English 0.15 (41,205,931 bytes compressed, 70,898,967 extracted) for all three English locales. This does not establish accent parity. The offline engine uses [Vosk Android](https://github.com/alphacep/vosk-api) 0.3.75 and [JNA](https://github.com/java-native-access/jna) 5.18.1. Apache 2.0 text ships in assets. Review native dependencies, notices and rights before distribution.

Spanish, French, German, Italian, Polish, Dutch, Hindi and Japanese are optional. The browser downloads a model on request. Import ZIP opens the system picker. The app bounds byte counts, verifies the exact archive digest, checks paths, stages extraction in private storage and provides removal. No background download. Portuguese, Swedish, Arabic, Turkish and Indonesian use typed transcripts. English extracts at first use. Install before rehearsal to reduce cold-start delay.

In review, offline transcription accepts internal mono 16 kHz PCM WAV up to 20 minutes. The recorder independently supports longer rehearsals. Check mistakes and omitted hesitations before relying on estimates. Timed words permit seeking on the original. Edits retain original evidence and hide timing. A Room schema migration adds timing, and the backup includes it. System voice commands are independent of Vosk and may use the system provider's network.

Voice following uses the recording stream. Select a script, enable Follow while recording and press Record. It uses stable partial phrases and confidence-filtered final phrases, rejects ambiguous local matches and limits forward jumps. Manual scroll repositions the matcher. The reader waits for a ready decoder before starting capture. Weak matches or queue overflow can stall following. Timed prompting and manual scroll remain available. Thresholds need evaluation on real readers.

## Store and release gates

The Amazon product is a one-time ENTITLED item named `presentavio_premium_lifetime`. Display price comes from the SDK. No simulated purchase grants access. Refreshes run on resume. Full restore reconciles account, marketplace, paginated grants and cancellations. The app records fulfilled IDs and retries on later reconciliation. The local cache can be stale offline. There is no receipt verification backend. Review the [Amazon instructions](../deliverables/AMAZON.md) and provide the app-specific public key locally. Never put Amazon shared secrets or private signing material in this repository.

Use `sh tools/ci.sh` on a provisioned Linux runner with JDK 17, SDK 36 and Python 3.11+. The Android instrumentation fixture is generated separately on Windows. Test Amazon App Tester and Live App Testing, account switches, refunds, interrupted fulfilment, reinstall and price localization. Test signed builds on Fire hardware, including low memory, long recordings, interruptions, offline start, accessibility, RTL and thermal load. Validate language-by-language speech accuracy and editorial quality. Clear branding, support contact, privacy URL and rights. Obtain signing authorization. Re-run QA on the exact signed artifact. No submission authorized.

## Build and verification record

The [machine-readable results](results.json) contain APK hashes, exact unit cases, timing and stream offsets. The [48-case review](ACCEPTANCE.md) separates fixture coverage from outstanding device tests. [Amazon validation](AMAZON_TESTS.md) includes the sandbox catalog and expected outcomes.

| # | Item | Status | Scope and evidence |
|---|---|---|---|
| 1 | Overview | PASS | Native offline rehearsal studio, speech model manager, recording, playback and script reader |
| 2 | Project | PASS | Native Android project in app/src with Room migration schemas in app/schemas |
| 3 | Debug APK | PASS | Presentavio-debug.apk, 74,242,094 bytes. Debug signature verified |
| 4 | Release APK | PASS | Presentavio-release-unsigned.apk, 64,982,608 bytes. Presentavio-legacy32-unsigned.apk, 63,947,320 bytes. Production signing BLOCKED |
| 5 | Build | PASS | JDK 17, SDK 36, Gradle 8.13. [Build commands and ABI targeting](DEVICE_SUPPORT.md) |
| 6 | Automated tests | PASS | 48 JVM tests, 17 Android tests, 2 review and command tests, 4 layout checks, 2 repeats at 200% font scale, 8 offline model imports, 1 capture suite, release speech checks on two emulators and Python regression tests. |
| 7 | Physical Fire | PASS | KFTRWI API 28 ARM64 with 4 KiB pages. Cold startup, scrolling, synthetic English recognition and SDK class checks only. |
| 8 | Recording | PASS | Two continuous hours of AudioRecord on 1.2.5. A second muted emulator passed a short repeat, recreation and recovery checks. Physical audio interruptions NOT TESTED. |
| 9 | Playback | PASS | Synthetic playback, pause and seek plus a seek to 1:59:55 in a two-hour generated WAV |
| 10 | Recognition | PASS | Airplane-mode transcription, original text, word timings, backup serialization, unsupported-language result |
| 11 | Provenance | PASS | Pinned public Vosk models and Maven runtime inputs in tools/bootstrap.py and speech-packs.json |
| 12 | Licensing | BLOCKED | Upstream model terms checked. Commercial distribution and transitive notices review outstanding |
| 13 | Languages | PASS | English on a synthetic fixture. Eight other models opened and accepted silence. Their transcription accuracy is NOT TESTED |
| 14 | ASR performance | PASS | Decoded 17.027 s of synthetic English in 9.723 s on 16 KiB x86_64 debug. |
| 15 | Filler detection | PASS | Manual dictionary fixtures. ASR rendered “Um” as “I'm”. Automated recall on real recordings NOT TESTED |
| 16 | Pause detection | PASS | Labelled frame tests only. Energy is affected by background noise |
| 17 | Pace | PASS | Total and active duration, missing and zero cases. Minute buckets require original timed text |
| 18 | Correction | PASS | Unit preservation and recalculation. Corrected text hides original word links |
| 19 | Teleprompter | PASS | Emulator rotation, mirrored pixel comparison, scroll and pause, a large edit and a 1,400-sentence reader fixture. Optical testing with real glass NOT TESTED. |
| 20 | Following | PASS | Replay produced 17 offsets ending at word 34. Human following NOT TESTED. |
| 21 | Modes | PASS | Ten mode configurations, structural and timing fixtures, interview outline reorder, add section, send to reader, and goal validation. Full rehearsals in every mode NOT TESTED |
| 22 | Exercises | PASS | 100 distinct English prompts selected by the test, no pedagogical validation |
| 23 | Audience | PASS | Three typed turns, response-based follow-up, history, summary and recorded answer with manual text on a muted emulator. Rule-based prompts and suggestions. Human relevance NOT TESTED |
| 24 | Progress | PASS | Compatible and incompatible comparisons, date validation, numeric report samples and practice objectives. Longitudinal real histories NOT TESTED |
| 25 | Backup | PASS | Encrypted round trip including session links and templates, incorrect password and audio. SQLite migrations from 1 and 2 with fixture rows. Large interrupted restore NOT TESTED |
| 26 | System voice | BLOCKED | Manual fallback exercised. No compatible system voice engine verified for a production device |
| 27 | Localization | PASS | 694 effective entries and 100 distinct exercise strings per locale across 19 locales, including fallback. Machine translations need native review |
| 28 | Language analytics | NOT TESTED | Unicode and dictionary fixtures only. Verify segmentation, filler handling and bias by locale before claims |
| 29 | Screenshots | PASS | Eight 1280 × 800 captures and eight 1920 × 1200 compositions per locale. Fire recapture and editorial approval outstanding |
| 30 | Amazon | BLOCKED | Receipt ledger and unavailable-store fallback tested. No live or sandbox transaction or signed SKU setup |
| 31 | AI | PASS | Vosk offline acoustic recognition. Coaching and audience logic use local rules. No generative service |
| 32 | Connected costs | PASS | No remote inference configured, zero per-minute API charge. Distribution and QA costs excluded |
| 33 | Privacy | PASS | No INTERNET permission, no QA audio in APKs, private models, explicit exports. System services can go online. Independent review NOT TESTED |
| 34 | Performance | PASS | Profiled release first display 1260.5 ms and fully drawn 1320 ms. AVD launch comparison PASS. Fire slow frames fell from 32 to 23 of 4,320. Median window p95 rose from 11.39 to 11.71 ms. Speech PSS 132,948 KB before and 239,742 KB after. |
| 35 | Remaining gates | BLOCKED | Physical microphone, long sessions on Fire, signed candidate, Amazon setup and transactions, rights, editorial and accuracy review. |
| 36 | Submission | BLOCKED | Do not submit this build |

### Interpretation

The single synthetic English prompt had 34 reference tokens and 2 errors (5.88% on this input). This does not establish accuracy for people, rooms or other languages. Each optional model rejected an invalid archive and passed verified import, native decoder startup, silence and removal on the debug build. Repeat on the signed candidate with native speech samples.

UI locales are en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR and id-ID. APKs and composed assets are local build outputs. Git contains the generation tools, source assets and metadata.

## Studio and exports

The [example set](../deliverables/examples/README.md) covers ten report types in Android PDF, CSV and plain text. [File checks](report-checks.json) validate all 30 outputs against synthetic fixtures, including omitted private markers, PDF page numbers and text bounds, table structure and formula prefixes. The app asks for confirmation before writing selected content. The tests call the report writers directly. Premium entitlement, real share targets, system picker cancellation, multilingual printing and large exports require separate checks. CSV formula protection and hostile question input have local fixtures.

Local templates cover job interviews, business, speeches, academic presentations, sales, weddings, content creation, impromptu speaking, podcasts and custom practice. The planner supports up to 24 sections. Audience runs allow 1–10 turns, 12 profiles and three difficulty settings. The response prompts use local word overlap, structure and timing rules. They cannot assess truth, personality or suitability for employment. Coverage checks up to 80 lines. A lexical match can miss a paraphrase or overcount a repetition. Review any suggested match. Save drafts before leaving the app.

## Recording and access

WAV data uses complete 20 ms frames. The recorder combines short reads, updates the length header and syncs every 15 seconds, on pause and at completion. It checks available space before starting and once per recorded second. An interrupted recording can still lose buffered data. Failed database inserts leave the file available for recovery. A pending metadata file preserves the title, script, target, speaking language and session links when available. An unreadable or missing file falls back to a generic recovered take. Backgrounding ends microphone capture. Activity recreation preserves it.

The [two-hour run](recording-2h-1.2.5.json) used AudioRecord on a muted Android 36 x86_64 4 KiB emulator. It ran on the 1.2.5 debug build. The APK digest matched before and after capture. The duration reached exactly 7,200 seconds with 7,204.964 seconds elapsed inside the capture test. The independent monitor checked 120 file sizes and observed process memory samples between 105,855 and 108,580 KB. The test verified 480 advancing checkpoints, 360,000 full frames, 230,400,044 WAV bytes and a saved take without a pending sidecar. It then removed its own test entry and audio. This measures real time with muted input. It cannot establish acoustic integrity, device heat or battery use.

The 16 KiB repeat on this build measured 120.54 seconds and 8 advancing checkpoints. A separate two-hour generated WAV recovery took 1,833 ms. The full-duration accelerated writer check remains separate from both.

## Privacy and review checks

Android UID counters showed zero transmitted and received bytes in 22 observations from 784 to 7093 seconds after the start command. The separate 16 KiB offline suite also recorded zero bytes before and after. Counters exclude external system services and cannot establish privacy on all devices. A two-second synthetic noise fixture produced an uncertainty warning. A meaningful use of “like” was excluded from the default English filler count. A request for an honesty and intelligence assessment remained transcript text. The app showed rehearsal advice. Controlled Android recognition results verified command matching and unknown-command rejection. No external voice service was invoked.

## Layout and accessibility

Rotation now preserves a character and line inset across text reflow. The test observed a nonzero position and the mirror switch across an actual emulator rotation. White text pixels matching the reflected image numbered 3,178 of 3,412. Arabic header order and reader alignment were checked. A 57,424-character edit containing adversarial instructions completed in 1,140 ms and did not trigger recording, change premium access or modify the library. These are fixture checks. Human reading order, TalkBack, prolonged editing and optical review remain open.

## Launch and native speech

[All 16 release starts](startup-1.2.5.json) used one 4 KiB Android 36 AVD and preserved app data. The experiment ran four cold starts per build after a warm-up, then reversed the build order. A locally test-signed release copy received its packaged profile with Android speed-profile compilation before each group. All samples are included.

| App | Median initial display | Median fully drawn | Janky frames |
|---|---:|---:|---:|
| 1.2.4 | 1695 ms | 1844.5 ms | 17 of 18 |
| 1.2.5 | 1260.5 ms | 1320.0 ms | 15 of 19 |

First display includes the brand view. Fully drawn requires the destination composition and initial library. The comparison passes only if both medians improve. Software graphics and host load affect the emulator.

## Sustained scrolling

[Window measurements](frames-1.2.5.json) cover two runs per version on a Fire KFTRWI with six 12-second windows per version after warm-up. Frames above 16.67 ms fell from 32 to 23 of 4,320 per version (0.74% to 0.53%). The two baseline sessions had 16 slow frames each. The update had 13 and 10. No callbacks were lost. Median window p50 increased from 9.299 to 9.476 ms and p95 increased from 11.392 to 11.712 ms. Median cold launch rose from 446 to 460 ms. The small sample includes device and run variability. Both test packages were removed. The debug emulator had a median window p95 of 84.74 ms in the earlier 1.2.4 test and 53.25 ms in the new test. These software-rendered runs were taken at different times. All frames in both exceeded the 60 Hz interval. Neither test establishes sustained performance on other hardware.

## Amazon and native libraries

Release builds recompute stack map frames for Amazon SDK classes before R8 optimization. The 3.0.9 dependency is unchanged. The original pre-fix log had 703 verifier warnings. Both optimized builds passed the new warning check with zero. Apache Commons Lang 3.18.0 remains pinned. The test-signed release resolved Amazon API methods, checked FLAG_SECURE and decoded synthetic English on Fire and both emulator page sizes. No store transaction was attempted. The debug suite checked ARM64 translation on the 16 KiB emulator. Both variants passed separate ELF and ZIP checks. The compatibility build is limited to 4 KiB pages and remains untested on physical 32-bit hardware.
