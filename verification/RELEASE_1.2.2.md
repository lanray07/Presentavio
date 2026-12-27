# Presentavio 1.2.2 · release review

**BLOCKED** for submission. This is an engineering build of com.presentavio.studio, version codes 7 (default) and 6 (legacy), minimum API 26 and target 36. No verified Fire tablet configuration, store transaction, approved production signature or human speech benchmark. No backend, ads, remote inference or connected inference fees.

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
| 3 | Debug APK | PASS | Presentavio-debug.apk, 73,898,030 bytes. Debug signature verified |
| 4 | Release APK | PASS | Presentavio-release-unsigned.apk, 70,962,800 bytes. Presentavio-legacy32-unsigned.apk, 69,927,508 bytes. Production signing BLOCKED |
| 5 | Build | PASS | JDK 17, SDK 36, Gradle 8.13. [Build commands and ABI targeting](DEVICE_SUPPORT.md) |
| 6 | Automated tests | PASS | 48 JVM tests, 17 Android tests, 2 repeated checks at 200% font scale, 8 separate offline pack tests, 1 capture suite and native checker regression tests |
| 7 | Physical Fire | BLOCKED | Zero Fire configurations verified. Only a muted 1280 × 800 API 36 x86_64 Android emulator |
| 8 | Recording | PASS | Muted recording with pause, activity recreation, periodic checkpoint and resume. Recovered an interrupted fixture across two launches. Hardware interruptions NOT TESTED |
| 9 | Playback | PASS | Synthetic playback, pause and seek plus a seek to 1:59:55 in a two-hour generated WAV |
| 10 | Recognition | PASS | Airplane-mode transcription, original text, word timings, backup serialization, unsupported-language result |
| 11 | Provenance | PASS | Pinned public Vosk models and Maven runtime inputs in tools/bootstrap.py and speech-packs.json |
| 12 | Licensing | BLOCKED | Upstream model terms checked. Commercial distribution and transitive notices review outstanding |
| 13 | Languages | PASS | English on a synthetic fixture. Eight other models opened and accepted silence. Their transcription accuracy is NOT TESTED |
| 14 | ASR performance | PASS | Decoded 17.027 s of synthetic English in 7.380 s on this emulator |
| 15 | Filler detection | PASS | Manual dictionary fixtures. ASR rendered “Um” as “I'm”. Automated recall on real recordings NOT TESTED |
| 16 | Pause detection | PASS | Labelled frame tests only. Energy is affected by background noise |
| 17 | Pace | PASS | Total and active duration, missing and zero cases. Minute buckets require original timed text |
| 18 | Correction | PASS | Unit preservation and recalculation. Corrected text hides original word links |
| 19 | Teleprompter | PASS | Scroll, pause, activity recreation and mirror state with 1,400 repeated sentences. Physical rotation and mirror optical quality NOT TESTED |
| 20 | Following | PASS | Replay produced 17 offsets ending at word 34. Decoder startup and reader scroll tested separately. Live human following NOT TESTED |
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
| 34 | Performance | FAIL | ASR PSS 129,350 KB before and 235,485 KB after. Default ELF and APK alignment 16 KiB. Compatibility build 4 KiB only. 16 KiB x86_64 speech decode passed. Physical ARM NOT TESTED. Release launch regressed by 169 ms (11.4%). Debug launch also regressed. Startup jank remains open. |
| 35 | Remaining gates | BLOCKED | Physical Fire, signed candidate, Amazon setup and tests, rights, editorial, workflow and accuracy gaps |
| 36 | Submission | BLOCKED | Do not submit this build |

### Interpretation

The single synthetic English prompt had 34 reference tokens and 2 errors (5.88% on this input). This does not establish accuracy for people, rooms or other languages. Each optional model rejected an invalid archive and passed verified import, native decoder startup, silence and removal on the debug build. Repeat on the signed candidate with native speech samples.

UI locales are en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR and id-ID. APKs and composed assets are local build outputs. Git contains the generation tools, source assets and metadata.

## Studio and exports

The [example set](../deliverables/examples/README.md) covers ten report types in Android PDF, CSV and plain text. [File checks](report-checks.json) validate all 30 outputs against synthetic fixtures, including omitted private markers, PDF page numbers and text bounds, table structure and formula prefixes. The app asks for confirmation before writing selected content. The tests call the report writers directly. Premium entitlement, real share targets, system picker cancellation, multilingual printing and large exports require separate checks. CSV formula protection and hostile question input have local fixtures.

Local templates cover job interviews, business, speeches, academic presentations, sales, weddings, content creation, impromptu speaking, podcasts and custom practice. The planner supports up to 24 sections. Audience runs allow 1–10 turns, 12 profiles and three difficulty settings. The response prompts use local word overlap, structure and timing rules. They cannot assess truth, personality or suitability for employment. Coverage checks up to 80 lines. A lexical match can miss a paraphrase or overcount a repetition. Review any suggested match. Save drafts before leaving the app.

## Recording and access

WAV data uses complete 20 ms frames. The recorder combines short reads, updates the length header and syncs every 15 seconds, on pause and at completion. It checks available space before starting and once per recorded second. An interrupted recording can still lose buffered data. Failed database inserts leave the file available for recovery. A pending metadata file preserves the title, script, target, speaking language and session links when available. An unreadable or missing file falls back to a generic recovered take. Backgrounding ends microphone capture. Activity recreation preserves it.

The muted emulator captured 120.50 seconds through AudioRecord. The file contained 3,856,044 bytes and the test observed 8 advancing WAV checkpoints.

An accelerated JVM test passed every frame through the app writer and verified all 360,000 sequence stamps, PCM bytes and the 230,400,044-byte WAV length. It ran with a 96 MB heap and a disk-paced synthetic producer.

The separate generated two-hour test file contained 360,000 frames, primarily silence, and a final nonzero frame. Repair took 2,868 ms on the emulator. Duration, last frame and playback seek were checked. A different fixture with a stale length header and a partial final frame survived two activity launches with one database entry. These tests do not measure two hours of continuous microphone use, thermal load, battery consumption or flash wear.

Settings switches and report checkboxes group labels with the control. Headings, recording state, adjustable reader controls, chart descriptions and playback time expose accessibility semantics. The large-font repeat covers the settings switch and the reader controls on the test tablet. Manual TalkBack traversal, keyboard-only navigation, RTL reading order and clipping across all translations remain outstanding.

## Cold startup

[Six measured cold launches per build](startup.json) on the same 4 KiB AVD with debug APKs gave median first frame times of 4,376 ms for 1.2.1 and 4,830 ms for 1.2.2. The corresponding median estimates for the last completed startup frame were 7,756 and 9,109 ms. The latter is a frame timing estimate, not a measurement of when every control becomes usable. Reported janky frames were 21/22 and 12/12. Keep physical startup and sustained frame pacing open until measured.

The debug build regressed on this sample. Both debug runs used software graphics and include host scheduling noise. The app now preloads settings and mode data off the UI thread, reuses Room and translation data in process, starts ASR on demand and defers store refresh until after the first screen composition.

The initial app-only profile trial regressed from 1,463.5 ms to 1,645 ms. The raw data retains both rounds. For a separate release comparison, the 1.2.2 build adds a baseline profile with 1,452 classes and 4,766 startup methods observed in ART, covering Presentavio, AndroidX and Kotlin. Each release APK was copied, signed with the local debug certificate for this test, installed and compiled with speed-profile. The 1.2.2 trial ran first. Median release launch time was 1,485 ms on 1.2.1 and 1,654 ms on 1.2.2. Estimated last-frame times were 2,594 and 2,768 ms. Android flagged 17/20 and 11/11 frames. The median fully drawn event for the 1.2.2 release was 1,803 ms after launch. It requires both the studio composition and initial library readiness. The previous build lacks this signal. Neither run isolates the independent effect of profiling. No production key was used.

On the 16 KiB image the debug launch sample took 2,360 ms with 76,695 KB PSS. Android flagged 2 of 2 sampled startup frames as janky. These numbers are observations on an emulator. Cold starts and frame pacing on Fire hardware remain outstanding.

Both 32-bit Vosk libraries still have 4096-byte load alignment and are confined to the separate compatibility APK. The default check rejects that APK. No native library bytes were patched. The speech suite passed on the Google APIs API 36 x86_64 image with 16,384-byte pages confirmed by both getconf and sysconf. The ARM64 translated speech test status is PASS. Translation took 38.58 seconds to decode 17.03 seconds of synthetic speech. Replay reached word 34. Translation cannot predict physical ARM timing. The 4 KiB AVD was used for startup comparisons and store captures. See [device requirements](DEVICE_SUPPORT.md) for the build matrix and signed-device tests.

## Test boundaries

The 16 KiB instrumentation used the debug build. The unsigned release candidates were checked for native alignment and profile packaging. The release startup comparison used temporary locally test-signed copies on a 4 KiB emulator. The legacy release was not installed. No physical Fire device was available.
