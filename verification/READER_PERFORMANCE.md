# Fire tablet reader follow-up

## Shared playback controls and section countdown

During automatic playback the visible toolbar and phase row share a single cached layer. Planned rehearsals now compute section durations and end times once per plan. A separate countdown label observes the clock and formats localized digits. The plain script benchmark exercises the shared layer only. A new emulator test covers section transitions, expiry, restart and Arabic formatting.

The [comparison with 3fbe3ab](emulator-reader-controls.json) used an API 36 SwiftShader emulator with 16 KiB pages and optimized, test-signed APKs. Each install contributed three 12-second windows after warmup. A denotes the baseline and B the candidate. Each row uses nearest-rank P95 pooled across all captured frames with no lost callbacks.

| Order | Baseline P95 | Updated P95 | Baseline above 16.67 ms | Updated above 16.67 ms |
| --- | ---: | ---: | ---: | ---: |
| ABBA BAAB | 82.57 ms | 84.75 ms | 96.81% | 96.72% |
| BAAB ABBA | 87.45 ms | 85.81 ms | 97.91% | 97.28% |
| Combined | 85.43 ms | 85.14 ms | 7,023/7,214 (97.35%) | 6,985/7,201 (97.00%) |

The slow share fell in both batches. P95 moved in opposite directions, so the small pooled decrease may reflect host variability. Median duration rose from 50.43 to 50.55 ms and callbacks per second moved from 25.05 to 25.00. The emulator still missed most frame deadlines. Physical Fire performance remains unverified for these changes.

An [earlier experiment](emulator-reader-pinned.json) disabled edge stretch on the script. The slow share held at 95.57% and P95 rose from 83.94 to 85.51 ms against its paired baseline. The shipped source retains normal overscroll.

The retained candidate passed 68 JVM tests, 27 Python tests and 53 emulator checks, including simulated billing, eight speech packs, enlarged text and a muted two-minute recording. Both builds passed lint, SDK warning, profile and packaging checks. The 153 translation edits in 16 catalogs cover rehearsal sections, goals and Premium features. All 19 catalogs passed automated validation. Native review remains pending. No physical device, two-hour recording, Live App Testing or submission was involved.

## Playback controls during automatic scrolling

Automatic script playback now draws the controls in a separate offscreen layer. The layer covers only the visible width of the toolbar. It is removed on pause and is not used for voice following or the standalone timer. The movement filter and timing thresholds are unchanged.

The [individual-frame comparison](emulator-reader-toolbar.json) used optimized test-signed APKs on a disposable API 36 SwiftShader emulator with 16 KiB pages. The baseline was 834b66d. Each clean install contributed three 12-second windows after warmup on the same synthetic script. The first batch used baseline, candidate, candidate, baseline and then the reverse order. The second batch reversed the starting order. Each row pools all frames in that batch with nearest-rank P95. No callbacks were lost.

| Installs | Baseline P95 | Updated P95 | Baseline above 16.67 ms | Updated above 16.67 ms |
| --- | ---: | ---: | ---: | ---: |
| A–H | 85.58 ms | 82.49 ms | 97.20% | 96.53% |
| I–P | 85.26 ms | 84.70 ms | 97.50% | 96.73% |
| All 16 | 85.45 ms | 83.68 ms | 7,387/7,588 (97.35%) | 7,250/7,503 (96.63%) |

Both batch totals improved modestly, but individual orders varied. Median duration changed from 39.71 to 39.74 ms and measured callbacks from 26.35 to 26.05 per second. Most frames still missed the deadline. The results cannot establish physical Fire performance. Compare each candidate with its paired baseline because host load varies.

An [earlier trial](emulator-reader-relief.json) delayed one extra refresh after consecutive stalls. P95 changed from 73.89 to 73.97 ms and slow share from 95.86% to 96.80%. That approach was discarded.

The retained build passed 68 JVM tests, 27 Python tests and 52 emulator checks, including eight offline packs and 120 seconds of muted recording. Both release variants passed lint, SDK warning, packaging, alignment and baseline profile checks. The translation pass revised 261 entries across 16 catalogs. Review and progress screens were recaptured in all 19 locales, with 16 changed review compositions. All 152 compositions passed asset validation. Native-speaker review remains pending. Physical testing, two-hour recording, Live App Testing and submission were excluded.

## Reader timing and transcript labels

The clock now reuses localized digit pairs. Devices outside the Fire family read total duration without collecting three unused frame metrics. Fire retains its queue checks. The scroll cadence and movement filter are unchanged.

**A consistent P95 improvement remains unconfirmed.** All comparisons used optimized test-signed APKs against a39968d on an API 36 SwiftShader emulator with 16 KiB pages. Each install contributed three 12-second windows after warmup. The driver ran baseline, candidate, candidate, baseline and then the reverse order. No samples were discarded.

| Comparison | Baseline P95 | Candidate P95 | Baseline slow share | Candidate slow share |
| --- | ---: | ---: | ---: | ---: |
| [First eight installs, median window P95](emulator-reader-timing.json) | 71.39 ms | 78.19 ms | 88.82% | 89.07% |
| Repeat eight installs, median window P95 | 81.71 ms | 64.49 ms | 91.89% | 89.67% |
| All sixteen installs, median window P95 | 73.93 ms | 75.34 ms | 90.32% | 89.38% |
| [Separate eight installs, pooled frame P95](emulator-reader-pooled.json) | 194.18 ms | 74.55 ms | 90.77% | 89.73% |

The first sixteen installs measured 25.94 versus 25.82 callbacks per second. The separate pooled run measured 21.97 versus 26.83. Severe stalls affected both versions at different times. In the pooled run one baseline window had only 118 callbacks and a 732.79 ms P95. The pooled slow share rose slightly in reverse order, from 90.49% to 90.68%. Most frames exceeded 16.67 ms. The emulator cannot establish physical Fire performance.

The [direct Android frame callback experiment](emulator-reader-choreographer.json) was discarded. Its median window P95 rose from 71.43 to 73.41 ms and the slow share rose from 84.38% to 86.74%.

### Measuring individual frames

For short reader smoke runs, add `-e exportFrames yes` alongside `-e reader yes`. The test driver serializes sorted nanosecond durations after playback pauses. Save each instrumentation log separately. Run `python tools/reader_percentiles.py runA.log runD.log` with logs from the same APK. The tool checks each window against its reported counts and percentiles, rejects lost callbacks and calculates nearest-rank percentiles across all supplied frames. A median of window percentiles weights each window equally, so it is not interchangeable with a pooled percentile.

The retained build passed 68 JVM tests, 27 Python tests and 52 functional emulator checks, including a two-minute muted capture. Both release variants passed lint, packaging, native alignment, profile and SDK warning checks. All 19 catalogs passed after 104 transcript label edits across 16 catalogs. Native-language review remains pending. No physical device, two-hour recording, Live App Testing or submission was involved.

## Conditional script layer

The reader now attaches an extra graphics layer only when adaptive fractional movement is active. Whole-pixel scrolling uses the layer already provided by the scroll container. Reading speed, timing and overload thresholds are unchanged.

The [optimized comparison](emulator-reader-conditionalLayer.json) used commit 865a461 as the baseline on the same API 36, 16 KiB SwiftShader emulator. Each test-signed install ran three 12-second windows after warmup with the same 45-sentence script. The first order was baseline, candidate, candidate, baseline. The second reversed that order. Each P95 below is the median of window P95 values. Slow shares count all callbacks above 16.67 ms. No metric callbacks were lost.

| Order | Baseline P95 | Updated P95 | Baseline slow | Updated slow |
| --- | ---: | ---: | ---: | ---: |
| First | 64.82 ms | 65.56 ms | 90.77% | 89.49% |
| Reverse | 71.40 ms | 68.26 ms | 92.15% | 90.27% |
| Combined | 69.00 ms | 68.26 ms | 3,562/3,895 (91.45%) | 3,535/3,933 (89.88%) |

Median window P50 fell from 30.87 to 22.10 ms. Callback frequency changed from 27.05 to 27.31 per second. The slow share improved in both orders. The P95 result varied by order and most frames still exceeded the budget. This does not establish physical Fire performance.

An [earlier experiment](emulator-reader-surround.json) painted the background only around the opaque reader page. Against its own paired baseline, P95 rose from 50.95 to 52.75 ms and the slow share rose from 79.59% to 87.84%. That change was discarded. The difference between baseline runs illustrates the effect of varying host load.

The retained candidate passed 66 JVM tests, 25 Python tests and 52 functional emulator checks, including pixel checks after resizing and switching contrast, eight speech packs and a muted 120-second recording. Both release variants passed lint and packaging checks. Earlier experimental runs encountered an Android process startup timeout during the Italian pack test and a low-memory termination during the core suite. Both suites passed on retry and again on the retained candidate.

The 83 translation edits across 16 catalogs cover purchase outcomes, store availability, microphone permission and recording recovery. All 19 catalogs passed validation. Native-language review remains pending. No physical device, two-hour recording, Amazon Live App Testing or submission was involved.

## Avoiding redundant reader callbacks • 30 December 2026

While the overloaded 60 Hz reader is already spacing updates, it can now wait for the refresh it would have skipped before requesting another Compose frame. The wait accounts for time already spent on the current frame. Late frames and speeds above 60 pixels per second skip the wait. Fire queue recovery takes precedence.

Each comparison used optimized test-signed APKs on the same API 36, 16 KiB SwiftShader emulator. The baseline was d3b98af. The release smoke driver ran a 45-sentence script for three 12-second windows per clean install after warmup. The install order was baseline, candidate, candidate, baseline and then the reverse. P95 below is the median of the window P95 values. Slow shares use all measured callbacks above 16.67 ms. No metric callbacks were lost.

| [Retained change](emulator-reader-idle.json) | Baseline P95 | Updated P95 | Baseline slow | Updated slow |
| --- | ---: | ---: | ---: | ---: |
| First order | 66.20 ms | 67.88 ms | 94.13% | 94.60% |
| Reverse order | 70.18 ms | 70.07 ms | 95.24% | 94.28% |
| Combined | 69.04 ms | 68.17 ms | 3,882/4,100 (94.68%) | 3,686/3,903 (94.44%) |

Measured callbacks fell from 28.47 to 27.10 per second. The small aggregate gains did not hold in both orders. Most frames still missed the deadline. Host load varied, so compare with the paired baseline in each experiment. These results establish neither a consistent improvement nor physical Fire performance.

An [earlier experiment](emulator-reader-tail.json) spaced slow reading updates across three refreshes during repeated stalls. Its paired P95 fell from 64.31 to 54.20 ms, but the slow share rose from 89.68% to 91.33% and callbacks fell from 28.80 to 20.83 per second. That approach was discarded.

The retained version passed 66 JVM tests, 25 Python tests and 51 emulator checks including the 120-second muted capture. Both builds passed lint, SDK warning, native alignment, profile and packaging checks. All 19 catalogs passed validation after 122 revisions across 16 catalogs for backups, recovery, deletion and export. Native-language review remains pending. The two-hour test, physical devices, Amazon Live App Testing and submission were excluded.

## Spacing updates during sustained overload • 30 December 2026

At around 60 Hz, the reader now checks how often rendering exceeds the display interval. After 18 or more misses in 24 samples, scrolling up to 60 pixels per second can defer one update to the next refresh. The motion filter still samples every tick and carries the deferred travel forward. An existing gap already counts as the delay. Three or fewer misses in a window restore normal cadence. Faster scrolling, other refresh rates and voice following bypass this spacing.

The [comparison](emulator-reader-spacing.json) used the same 16 KiB API 36 SwiftShader emulator and optimized test-signed APKs. A and D used commit 9e52872. B and C used the updated reader. Each install ran the same synthetic 45-sentence script and three 12-second windows after warmup. No FrameMetrics callbacks were lost.

| Reader | Callbacks/s | Above 16.67 ms | Median window p50 | Median window p95 |
| --- | ---: | ---: | ---: | ---: |
| 9e52872 | 33.99 | 2,235 / 2,447 (91.34%) | 34.40 ms | 69.87 ms |
| Spaced updates | 28.22 | 1,761 / 2,032 (86.66%) | 24.60 ms | 74.45 ms |

The slow share fell by 4.68 percentage points. The reader requested fewer updates under load and p95 increased by 4.59 ms. Most measured frames still exceeded the budget. These timings cannot establish physical Fire smoothness.

Both release variants passed lint and packaging checks. All 65 JVM tests, 25 Python tests and 51 functional emulator checks passed, including a 120-second muted capture. The screenshot test separately captured eight app windows per locale. All 152 updated compositions passed dimension and caption checks. The full contact sheet and selected multilingual headlines were inspected. Native-speaker review remains pending. This run excluded physical devices, the two-hour test, Amazon Live App Testing and submission.

## After build 18 • 30 December 2026

The reader now carries fractional travel into a text layer for timed scrolling when at least 22 of the first 24 measured frames use at most 90% of the refresh interval. More than six misses in a subsequent 24-frame window switch playback back to whole pixels for the rest of that run. Reduced motion and voice following skip interpolation. The separate Fire OS queue recovery remains Amazon-specific.

The [measurements](emulator-reader-adaptive.json) use the release smoke driver on an API 36 emulator with 16 KiB pages and SwiftShader. Each comparison installed the optimized, test-signed build 18 baseline, the variant twice, then the baseline again. Each install supplied three 12-second windows. The last two columns are medians of the six window percentiles per row. No metric callbacks were lost.

| Version | Callbacks/s | Above 16.67 ms | p50 | p95 |
| --- | ---: | ---: | ---: | ---: |
| First baseline | 34.64 | 2030 / 2494 (81.40%) | 17.74 ms | 34.27 ms |
| Always fractional, rejected | 59.50 | 4190 / 4284 (97.81%) | 29.86 ms | 47.38 ms |
| Repeat baseline | 34.25 | 2298 / 2466 (93.19%) | 35.63 ms | 63.67 ms |
| Adaptive reader | 34.18 | 2257 / 2461 (91.71%) | 35.59 ms | 67.69 ms |

Always requesting fractional movement increased missed deadlines, so that variant was discarded. In the repeat comparison the adaptive version reduced the slow share by 1.48 percentage points while median window p95 increased by about 4 ms. The result is mixed. Most frames still exceeded the budget.

FrameMetrics callbacks count measured frames and cannot establish how often the screen displayed a distinct position. Host load varied between comparisons. No physical Fire or VoiceView test was run for this change. Verify on Fire before claiming a device improvement.

### Verification

- 63 JVM tests, 25 Python tests and 51 emulator checks passed. The emulator checks included scripted billing, audio focus, offline speech, 120 seconds of muted capture, seven layout tests and four large-text runs. The two-hour test was excluded.
- English and Arabic script actions started and paused playback. Tests checked the guide percentage and the Arabic 30-second timer extension. Sliders keep their own accessible labels and values without duplicate headings.
- 357 existing values changed and all 19 catalogs gained the timer extension label. All 696 keys were present per locale. Existing screenshots passed asset checks. Native-language review and updated screenshots remain pending.
- Both release variants passed lint, native alignment, manifest, asset, baseline profile and SDK warning checks. The optimized test APK loaded the Amazon API and offline speech. The publisher-signed Amazon draft remains unchanged. Assign a fresh version code before signing an update.

## Build 17 and reader clock comparison

On 29 December 2026 the publisher-signed build 17 on the physical KFTRWI matched the [recorded APK digest](AMAZON_PREFLIGHT.md). Three force-stopped launches returned OK with MainActivity focused and Android TotalTime values of 187, 120 and 121 ms. These measure initial display only. The installed package was then removed. Build 18 subsequently replaced that version in the Amazon draft.

The local reader change keeps precise playback milliseconds for pause and restoration while publishing only start, reset and whole-second changes to Compose. A JVM test observed zero snapshot writes for 19 subsequent ticks within the first second and one at the next second. The updated reader exposes timer phase changes as polite live regions, gives toggles a minimum height of 48 dp and exposes the options and timer panel states to accessibility services.

The [physical comparison](fire-reader-time.json) used the same three 60-second windows per installation as below. Order was baseline, updated, updated, baseline. The test-signed packages omitted the English model and x86_64 libraries to fit available storage. All baseline DEX files matched the signed APK. The first setup attempt missed Continue before timing and was discarded after cleanup.

| Reader | Slow per run | Frames | Above 16.67 ms | Median P50 | Median P95 | Gaps over 25 ms | Lost callbacks |
|---|---:|---:|---:|---:|---:|---:|---:|
| Build 17 | 0 / 3 | 21,598 | 0.0139% | 8.441 ms | 10.337 ms | 0 | 0 |
| Updated clock | 0 / 3 | 21,599 | 0.0139% | 8.486 ms | 10.373 ms | 0 | 0 |

The lower number of state writes did not produce a measurable frame improvement. Both later runs were slower than the first pair, regardless of version. This comparison covers timed scrolling on one tablet. It excludes recording and voice following.

### Accessibility and regression checks

Run `./tools/fire-reader-accessibility.ps1 -Serial $serial` on an authorized, awake Fire tablet after building the debug and Android test APKs. The runner requires a clean device package list for Presentavio and removes its two temporary apps. The first run missed an offscreen toolbar control in portrait. After scrolling each toggle into view, all four checks passed on the KFTRWI. They cover phase semantics and stable page bounds, localized clock and restart, switch states and mirror pixels, and Arabic layout. This verifies the accessibility tree. Listening to a screen reader on Fire remains a manual check.

The same app code passed six layout tests on the Android 36 emulator with 16 KiB pages and four repeated at double font scale before the test scrolling adjustment. Also passed 60 JVM tests, 24 Python tests, catalog and migration checks, both release lint reports, profile and SDK diagnostics and package alignment checks. No new recording, Amazon checkout, Live App Testing or submission was performed.

## Repeat Fire comparison on 29 December 2026

Benchmarked the original Amazon draft revision (1e10381) against four iterations on one KFTRWI running Fire OS 7.3.3.1. Each group ran original, candidate, candidate, original. Adjacent groups share a single boundary baseline run, so the rows must not be pooled as independent trials. The reader ran a 180-sentence synthetic script at manual speed after warmup. Each install measured three 60-second windows with Android FrameMetrics. P50 and P95 are medians of six window percentiles, in milliseconds. Slow means above 16,666,667 ns. The gaps count intended refresh timestamps separated by more than 25 ms. Lost counts missing callbacks.

Storage prevented repeated full installs in the preceding comparison. These tests used identical omissions on both sides. Only the English speech model, x86_64 libraries and obsolete signing metadata were removed before alignment and test signing. DEX hashes were checked against each optimized APK. The baseline retained the original reader code, and all four iterations included the eight-frame motion filter. These timings exclude recording and recognition. Only complete runs were counted. Onboarding automation occasionally missed Continue before measurement. Those attempts were retried after package cleanup.

| Build | Slow per run | Frames | Slow | Rate | P50 | P95 | Gaps | Lost |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| [Original](fire-phase.json) | 9 / 7 | 21,598 | 16 | 0.0741% | 9.476 | 11.508 | 0 | 0 |
| [Premeasured labels](fire-phase.json) | 10,799 / 1 | 21,598 | 10,800 | 50.0046% | 17.707 | 19.341 | 0 | 0 |
| [Original](fire-pacing.json) | 7 / 6 | 21,597 | 13 | 0.0602% | 9.435 | 11.512 | 1 | 0 |
| [Skip displacement](fire-pacing.json) | 10,798 / 57 | 21,597 | 10,855 | 50.2616% | 17.738 | 19.361 | 1 | 0 |
| [Original](fire-recovery.json) | 6 / 3 | 21,597 | 9 | 0.0417% | 9.403 | 11.470 | 1 | 0 |
| [Wait after slow swaps](fire-recovery.json) | 336 / 10,798 | 21,596 | 11,134 | 51.5558% | 17.808 | 27.254 | 2 | 0 |
| [Original](fire-final.json) | 3 / 10 | 21,598 | 13 | 0.0602% | 9.421 | 11.448 | 0 | 0 |
| [Final reader](fire-final.json) | 0 / 4 | 21,598 | 4 | 0.0185% | 8.933 | 10.876 | 0 | 0 |

The final pair recorded nine fewer slow frames across equal samples, a 69% relative reduction in these runs. The small counts and variability across earlier experiments limit confidence in the effect size. The last two installs used an updated setup helper that waits for Continue without scrolling. Timing code and warmup were unchanged.

The warning, target and overtime labels are premeasured for single-section playback, with accessibility text drawn from the same localized layout. The first candidate suffered a sustained wait of about 13 ms per frame in buffer swaps on one run. Skipping a displacement still requested the next frame. Delaying after a slow swap missed waits accumulated in graphics command issue. These trials are retained above.

The final reader starts the status row before continuous movement on Amazon devices. At approximately 60 Hz it watches for eight consecutive frames taking at least 20 ms with at least 10 ms spent issuing graphics commands or swapping buffers. When the remaining work is below one frame interval it waits 34 ms before requesting the next refresh. This trades a possible visible pause for clearing sustained queue delays. The cooldown is 750 ms with up to three interventions per playback session. Timing samples stay in memory. These measurements cannot establish perceived smoothness or generalize to other tablets.

## Motion candidate after the Amazon draft

The reader now averages the last eight frame intervals with a running sum, carrying any fractional nanoseconds forward. A 50 ms interruption after stable 60 Hz scrolling previously fed 25 ms of motion into the first recovery frame. The new peak is 20.83 ms. That halves the excess movement above the normal 16.67 ms step. Normal timing resumes after eight frames. Alternating 14 and 19 ms refresh intervals produce a steady 16.5 ms step after warmup. These are deterministic motion tests, separate from rendering costs.

On a single KFTRWI running Fire OS 7.3.3.1, each full optimized test APK used the same 180-sentence script. The release APKs and their test-signed counterparts matched by file content outside META-INF. Each run measured three 60-second windows after warmup. The table uses the median of window percentiles. The [raw timings](fire-motion.json) include hashes and frame counts. Fire OS rejected the repeat baseline install for insufficient storage. The comparison covers one baseline and two candidate runs.

| Build | Windows | Frames | Over 16.67 ms | Rate | P50 ms | P95 ms | Gaps over 25 ms |
|---|---:|---:|---:|---:|---:|---:|---:|
| Original | 3 | 10,799 | 5 | 0.046% | 9.383 | 11.359 | 0 |
| Motion candidate | 6 | 21,598 | 14 | 0.065% | 9.451 | 11.457 | 0 |

The filter controls the size of catch-up steps. These short samples do not establish a reduction in rendering time or perceived jitter. No frame callbacks were lost. Further testing should cover lower-end tablets and simultaneous recording. The software-rendered emulator advanced 3,890 pixels in 36.03 seconds, with 2,004 of 2,005 frames over budget.

## Sustained reading on the full 1.2.6 APK

The reader now accumulates fractional movement before dispatching whole pixels and removes a nested graphics layer inside the scrolling text. The scroll container still handles gestures and clipping. A JVM test tracks distance to within half a pixel over 7,200 irregular frames at each of three speeds.

On one KFTRWI, two runs per build produced the following results. Each fresh install used a full optimized APK signed for testing, the same 180-sentence script and three 60-second windows after warmup. The order was baseline, candidate, candidate, baseline. One additional baseline attempt could not locate Continue during onboarding and ended before measurement.

| Build | Frames | Over 16.67 ms | Rate | Median frame (ms) | P95 (ms) |
|---|---:|---:|---:|---:|---:|
| f64a112 | 21,597 | 9,386 | 43.46% | 9.486 | 26.735 |
| Updated reader | 21,599 | 14 | 0.065% | 8.909 | 11.046 |

Both baseline runs exceeded the budget throughout the third minute. The candidate recorded zero and one slow frames in the same window. Timings summarize the median of six window percentiles per build. Android FrameMetrics measures work duration. It cannot establish perceived smoothness or screen presentation. No callbacks were lost. The candidate had one intended vsync gap above 25 ms and the baseline had none. See [window counts and APK hashes](fire-reader-frames.json). Both packages were removed after each attempt. These results cover manual-speed playback on one tablet without recording or live recognition.

## Earlier comparisons

## Clock rendering on the Fire tablet

The reader draws its timer in a separate layer and allocates space for the widest localized digit. The controls no longer need a new text layout at each tick. The label used by accessibility services comes from the same localized timestamp as the visible digits. The available width expands for longer times. The audio pipeline, scrolling speed and frame filter are unchanged.

On one KFTRWI, the slow-frame rate fell from **0.403% to 0.060%** in a matched comparison against ceea391. This is an 85% relative reduction. A slow frame took more than 16,666,667 ns in Android FrameMetrics.TOTAL_DURATION.

| Test | Frames | Slow frames | Median (ms) | P95 (ms) |
|---|---:|---:|---:|---:|
| Previous reader, A and D | 21,600 | 87 | 9.076 | 11.266 |
| New reader, B and C | 21,599 | 13 | 9.049 | 11.063 |
| New reader, full APK | 10,800 | 7 | 9.129 | 11.082 |

The four matched sessions ran in A, B, C, D order with 180 sentences and three 60-second windows per session after warmup. Each session started with a new install. Window percentiles are summarized by median. To fit the tablet, both test-signed builds omitted the English speech pack and x86_64 libraries. DEX and ARM64 library bytes matched each corresponding full APK. A separate full APK check followed the comparison. Two onboarding attempts failed to locate Continue before sampling and were excluded. Both temporary packages were removed after each attempt.

No callback losses or intended vsync gaps over 25 ms were observed. The [window data and APK hashes](fire-clock.json) include mean phase times in microseconds for slow frames only. Zeroes in windows without slow frames mean no observations. These measurements cover one device and automatic scrolling. They do not measure displayed latency, live voice following or concurrent recording.

### Verification for the clock change

- The default and legacy builds passed alignment, SDK warning and startup profile checks. All 50 JVM tests passed.
- A muted 16 KiB emulator passed 17 core, two review and command, five layout, three 200% font, eight speech pack, a two-minute recording and a pacing check. All 1,363 software-rendered frames exceeded the physical-device budget. The pacing test checks progress independently of that budget. The full release passed synthetic speech and Amazon API loading.
- The timer test checked start, pause, restart and Arabic semantics at both font scales. Human screen-reader review and purchase cancellation and restoration remain outstanding. The earlier physical two-hour run did not use this build.
- Catalog, migration, release, report, recording-evidence and existing asset checks passed. The 19-locale submission worksheet was regenerated and validated. The console was inaccessible. No data was sent for review.

## Earlier viewport experiment

The script viewport now has square corners, and the mirror transform is applied only when enabled. The timer-only screen keeps its rounded container. The original scrolling, timer and position restoration logic remain in use. The release test can scroll the onboarding page to reach Continue. Two previous attempts missed that control and ended before timing started.

## Physical measurements

One Amazon KFTRWI on API 28, with 4 KiB pages. Each session used 180 sentences and three 60-second windows after a three-second warmup. Times are medians of window percentiles from Android FrameMetrics. A slow frame exceeds 16,666,667 ns.

| Test | Frames | Median (ms) | P95 (ms) | Slow frames |
|---|---:|---:|---:|---:|
| Full original | 10,799 | 9.382 | 11.338 | 38 |
| Full graphics change | 10,799 | 8.868 | 10.997 | 33 |
| Reduced original | 21,599 | 9.423 | 11.515 | 76 |
| Reduced graphics change | 21,598 | 8.973 | 11.198 | 91 |

Typical frame time fell in both comparisons. **The slow-frame target remains open.** Slow frames increased in the repeated comparison. No callbacks were lost and no consecutive intended vsync timestamps were separated by more than 25 ms. FrameMetrics does not measure actual screen presentation or perceived motion.

The full APK sessions ran at the beginning and end of testing. Storage temporarily prevented a full install. For the repeated comparison we removed the bundled English model and x86_64 libraries from both temporary APKs, verified unchanged classes.dex, and ran original, candidate, candidate, original. All temporary packages were removed. No tablet microphone or store access was used. The [window data and hashes](fire-reader-comparison.json) include two discarded trials. Updating the observed timer once per second produced 108 slow frames against 71. Combining that timer with graphics changes produced 86 against 71.

## Other checks

- Debug, instrumentation, optimized 64-bit and legacy 32-bit builds passed. All 50 JVM tests passed. Native alignment, 16 KiB ZIP alignment on the default build, profiles and SDK warning checks passed.
- On the muted 16 KiB emulator, 17 core, two review and voice-command, four layout, two large-font and eight pack tests passed. The 120-second recorder and frame pacing checks passed. Software rendering exceeded the frame budget on 1,504 of 1,505 frames. The full optimized APK passed synthetic speech and Amazon API loading checks.
- Catalog, migration, distribution, reports, release asset checks, recording evidence tests and screenshot checks passed. Existing captures predate the viewport change. Recapture affected images before publication.
- The [two-hour physical recording](recording-2h.json) belongs to the earlier 1.2.6 debug APK. This follow-up retains the version name and has a different binary hash.
- The [Amazon worksheet](../deliverables/Amazon-submission.html) and CSV were regenerated and compared across 226 fields in 19 locales. Live console entries, purchase cancellation, restoration, production signing and publisher review remain outstanding.
