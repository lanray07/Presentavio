# Speech analysis and voice evidence

## Interpretation

The recorder requests foreground mono PCM16 at 16,000 samples per second. It stores 320 samples per frame and derives one RMS value per 20 ms. Expected payload is 32,000 bytes per second, 1.92 MB per minute, plus 44 bytes for the WAV header. Elapsed recording time counts complete frames written, excluding manual pauses. A hard limit of 360,000 frames bounds a take at two hours. Very short clips, noisy rooms and text that covers only part of a recording can produce misleading rates. No quality score is calculated.

| Measurement | Calculation | Validation boundary |
|---|---|---|
| Waveform | Peak quantized frame RMS in each of up to 200 equal bins, square-root display scaling | Synthetic amplitude and peak fixtures |
| Activity | Sum 20 ms frames for which the stored unsigned RMS byte multiplied by 128 reaches the threshold. Default threshold 400. The stored byte is the integer RMS divided by 128, clamped to 255 | Energy, including music or background sounds, can be misclassified as speech |
| Silence | Saved duration minus estimated activity | Includes quiet edges |
| Pauses | Below-threshold run bounded by active frames, at least the configured gap, initially 500 ms | Leading and trailing quiet excluded. Duration resolution 20 ms. Manual interruptions introduce no extra samples |
| Longest, mean and long pauses | Maximum and arithmetic mean of gaps, plus count at or above the configured seconds, initially 2 | No pause duration is displayed as a measurement when the list is empty |
| Signal messages | No above-threshold frames triggers low level. More than 97% above threshold triggers a noise check | No clipping or signal-to-noise estimate |
| Words | Locale-sensitive lowercase and BreakIterator word boundaries, counting spans containing letters or digits | No detected tokens means unavailable. Segmentation may vary with OS and language |
| WPM | Word count × 60,000 divided by duration in milliseconds | 600 words over 300 seconds gives 120. Zero duration and missing text return unavailable |
| Active WPM | Same numerator over estimated active milliseconds | 600 over 240 seconds gives 150. Silent clips have no active rate |
| Possible fillers | Match complete tokens, longest phrase first without overlap. Rate divides hits by total recorded minutes | 12 hits over four minutes gives 3 per minute. “Like” is absent from the default English list. A phrase may be meaningful. No completeness guarantee |
| Repetition | Count adjacent token pairs occurring more than once | Descriptive, overlapping pairs permitted |
| Vocabulary coverage | Percentage of distinct script tokens also present in the transcript | Ignores order, synonyms and the importance of individual points. Not script alignment |
| Timing | Actual duration in seconds minus target | 155 seconds against 120 gives +35 |
| Progress | Chronological duration bars for up to 12 recent takes. Percentage change is 100 × (new − old) divided by old, requiring a positive baseline | 5.2 to 2.6 gives −50%. Compare checks language, mode, analysis version, dictionary and gap and level settings. Microphone and transcript completeness are not controlled |

Analysis version 1 uses manual or imported text. The imported source is retained separately from edits. There are no invented timestamps. Word-level markers, pace variation, speaker separation and reliable voice following require further work. Settings such as dictionary, activity threshold and minimum pause are captured for new recordings. The long-pause display threshold applies when viewing. Unit and device evidence is in android. Settings and graph tests do not establish accuracy across users.

## Recognition validation

See [the release review](RELEASE_READINESS.md) for the local decoder and its limits. The instrumentation suite uses a known synthetic English SAPI prompt for file transcription and a separate stream replay. No participant recordings are included. The sample PDF uses the scripted playback fixture with transcript text excluded. Human accuracy and Fire performance are NOT TESTED.

For release, first obtain consented evaluation material and a provenance register for every intended ASR language. Stratify by microphone, device memory, speaking variety, room noise and speech rate. Separate development and blind evaluation sets. Use double-reviewed words, hesitation tokens and timed intervals. Measure insertion, deletion and substitution errors over reference units, character error where appropriate, hesitation precision/recall, pause boundary error, timestamp drift and real-time factor. Report sample size and confidence intervals by condition. Proposed engineering gates, not measured results, are a 95th-percentile time error below 250 ms for advertised word seeking, precision and recall each at least 0.85 before advertising filler detection for a particular model, and no wrong jumps on the unrelated-speech test before enabling live following. No claim of fairness follows from these thresholds.

## Audience and local assistance

Sessions combine a profile prompt, a difficulty prompt, mode questions and optional user questions. Follow-up selection uses word frequency and numeric cues to quote part of a typed or transcribed answer and ask for support or a simpler explanation. Numeric text is never generated as evidence. Review suggestions use target duration and user-selected pace. These are local rules, not a generative AI service. Do not advertise an AI simulator or verified audience intelligence. No external inference bill is incurred. No live response understanding, semantic claim verification, or continuous voice interaction is provided.
