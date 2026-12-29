# Fire tablet reader follow-up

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
