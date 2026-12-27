# Presentavio 1.1.0 · release review

**BLOCKED** for submission. This is an engineering build of com.presentavio.studio, version code 2, minimum API 26 and target 36. No verified Fire tablet configuration, store transaction, approved production signature or human speech benchmark. No backend, ads, remote inference or connected inference fees.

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
| 2 | Project | PASS | Repository root, app/src and app/schemas. Local project D:/App Projects/Presentavio |
| 3 | Debug APK | PASS | Local deliverables/android/Presentavio-debug.apk, 93,680,313 bytes, debug signature verified |
| 4 | Release APK | PASS | Local deliverables/android/Presentavio-release-unsigned.apk, 90,503,058 bytes. Production signing BLOCKED |
| 5 | Build | PASS | JDK 17, SDK 36, Gradle 8.13. After python tools/bootstrap.py run ./gradlew --offline :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:assembleRelease with primed caches. Final build took 3m 49s |
| 6 | Automated tests | PASS | 31 unit and eight Android tests. Eight separate model import smoke tests on the earlier 1.1 build |
| 7 | Physical Fire | BLOCKED | Zero Fire configurations verified. Only a muted 1280 × 800 API 36 x86_64 Android emulator |
| 8 | Recording | PASS | Permission-granted recording, manual pause and resume, duration and WAV length. Real microphone fidelity NOT TESTED |
| 9 | Playback | PASS | Synthetic WAV position, seeking and pause |
| 10 | Recognition | PASS | Airplane-mode transcription, original text, word timings, backup serialization, unsupported-language result |
| 11 | Provenance | PASS | Pinned public Vosk models and Maven runtime inputs in tools/bootstrap.py and speech-packs.json |
| 12 | Licensing | BLOCKED | Upstream model terms checked. Commercial distribution and transitive notices review outstanding |
| 13 | Languages | PASS | English on a synthetic fixture. Eight other models opened and accepted silence. Their transcription accuracy is NOT TESTED |
| 14 | ASR performance | PASS | Final run decoded 17.027 s of synthetic English in 7.191 s including model load. Earlier extraction took 10.043 s. An isolated measurement under emulator load |
| 15 | Filler detection | PASS | Manual dictionary fixtures. ASR rendered “Um” as “I'm”. Automated recall on real recordings NOT TESTED |
| 16 | Pause detection | PASS | Labelled frame tests only. Energy is affected by background noise |
| 17 | Pace | PASS | Total and active duration, missing and zero cases. Minute buckets require original timed text |
| 18 | Correction | PASS | Unit preservation and recalculation. Corrected text hides original word links |
| 19 | Teleprompter | PASS | Automatic scroll, pause, saved position, options and mirror action. Rotation and pixel-level mirror NOT TESTED |
| 20 | Following | PASS | English replay produced 17 forward offsets ending at word 34. UI scroll checked independently. Muted recording started with decoder active and cancelled. Human live following NOT TESTED |
| 21 | Modes | PASS | Ten configurations render. Full specialized workflows NOT TESTED and incomplete |
| 22 | Exercises | PASS | 100 distinct English prompts selected by the test, no pedagogical validation |
| 23 | Audience | NOT TESTED | Local rule-based prompts and extractive follow-up fixtures exist. Full dialogue workflow incomplete |
| 24 | Progress | PASS | Comparable and incompatible unit fixtures. Full comparison reports incomplete |
| 25 | Backup | PASS | Encrypted test restore, wrong password and integrity checks. Large interrupted restores NOT TESTED |
| 26 | System voice | BLOCKED | Manual fallback exercised. No compatible system voice engine verified for a production device |
| 27 | Localization | PASS | 432 effective non-empty entries per locale in 19 locales. Human and regional approval NOT TESTED |
| 28 | Language analytics | NOT TESTED | Unicode and dictionary fixtures only. Verify segmentation, filler handling and bias by locale before claims |
| 29 | Screenshots | PASS | Eight 1280 × 800 captures and eight 1920 × 1200 compositions per locale. Fire recapture and editorial approval outstanding |
| 30 | Amazon | BLOCKED | Receipt ledger and unavailable-store fallback tested. No live or sandbox transaction or signed SKU setup |
| 31 | AI | PASS | Vosk offline acoustic recognition. Coaching and audience logic use local rules. No generative service |
| 32 | Connected costs | PASS | No remote inference configured, zero per-minute API charge. Distribution and QA costs excluded |
| 33 | Privacy | PASS | No INTERNET permission, no QA audio in APKs, private models, explicit exports. System services can go online. Independent review NOT TESTED |
| 34 | Performance | PASS | ASR process PSS 108,442 KB before and 215,334 KB after, not peak. 64-bit ELF and ZIP alignment checked. Both 32-bit Vosk libraries have 4 KB alignment and FAIL the 16 KB check |
| 35 | Remaining gates | BLOCKED | Physical Fire, signed candidate, Amazon setup and tests, rights, editorial, workflow and accuracy gaps |
| 36 | Submission | BLOCKED | Do not submit this build |

### Interpretation

The single English prompt had 34 reference tokens and two substitutions (5.88% word error on that one input). One changed a hesitation and one changed spelling. It cannot estimate performance on people, accents, difficult rooms or other languages. The optional import tests preceded the recording startup change and the added installed-model file check. Repeat them on the signed candidate.

UI locales are en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR and id-ID. APKs and composed assets are local build outputs. Git contains the generation tools, source assets and metadata.


Cold launch for the debug app was 2,194 ms with a post-launch snapshot of 73,490 KB PSS. Android flagged 3 of 3 sampled startup frames as janky. That sample is too small for a sustained performance claim. The emulator reported a System UI timeout during the test session. Affected frames were identified and recaptured. These timings do not predict Fire performance. The 32-bit Vosk libraries require 4 KB-compatible devices or a newly aligned build for other page sizes.
