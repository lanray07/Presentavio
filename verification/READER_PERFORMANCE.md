# Fire tablet reader follow-up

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
