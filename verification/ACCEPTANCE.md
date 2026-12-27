# Verification scope

See [release results](RELEASE_1.1.md) for the tested build. PASS in this matrix applies only to the named assertion. Natural speech quality, accessibility approval, production entitlements, and physical devices need separate evidence.

| Case | Status | Evidence or remaining check |
|---|---|---|
| 1 Capture | PASS | Muted emulator, duration versus WAV length and frame count |
| 2 Denied microphone | PASS | Earlier emulator denial and manual fallback. Repeat on Fire |
| 3 Interrupted capture | NOT TESTED | Unit repair fixture covers truncated files. Interrupt a real recording |
| 4 Playback | PASS | Android player position, seek and pause on synthetic audio |
| 5 Waveform | PASS | Synthetic signal peaks |
| 6 Overall rate | PASS | Unit pace fixture |
| 7 Active rate | PASS | Unit pace fixture |
| 8 Zero duration | PASS | Unit zero fixture |
| 9 Missing transcript | PASS | Unit missing fixture |
| 10 Filler count | PASS | Labelled text only |
| 11 Boundaries | PASS | Unit tests for tokens and overlaps |
| 12 Context | NOT TESTED | Dictionary candidates require human interpretation |
| 13 Filler rate | PASS | Text fixture |
| 14 Pauses | PASS | Labelled RMS frames, threshold and short gap |
| 15 Manual recording pause | PASS | Muted emulator pause, frozen time and resumed duration |
| 16 Noise | NOT TESTED | Calibrate energy threshold on real rooms |
| 17 Correction | PASS | Original and recomputed estimates in unit test |
| 18 Script creation | PASS | Earlier emulator save, restart, deletion |
| 19 Import | PASS | Plain text parsing, no picker automation |
| 20 Unsupported document | PASS | Invalid import rejection |
| 21 Automatic scroll | PASS | Long script, nonzero saved position |
| 22 Pause | PASS | Reader stops and restores Start action |
| 23 Mirror | NOT TESTED | Action exercised, pixel parity outstanding |
| 24 Rotation | NOT TESTED | Verify live position through recreation |
| 25 Following | PASS | Synthetic replay reached last token |
| 26 Uncertain following | PASS | Repeated, unrelated and low-confidence phrases rejected |
| 27 Shared microphone | NOT TESTED | Verify live response to speech on physical Fire while recording |
| 28 Presentation timing | PASS | Target arithmetic only. Background and process-death tests outstanding |
| 29 Modes | PASS | Ten mode screens and 100 distinct English exercises |
| 30 Audience | NOT TESTED | Mode question rendering covered. Full answer and follow-up journey outstanding |
| 31 Feedback | PASS | Extractive fixture preserves numbers and handles empty input |
| 32 Prohibited inference | NOT TESTED | Review all localized advice with human reviewers |
| 33 Relative change | PASS | Compatible fixture |
| 34 Incompatible comparison | PASS | Mismatched dictionary rejected |
| 35 Segmentation | PASS | Narrow Unicode and French fixtures. No native-language accuracy approval |
| 36 Localization | PASS | 19 effective dictionaries with all keys populated |
| 37 RTL | NOT TESTED | Arabic assets require reading-order and assistive technology review |
| 38 Offline operation | PASS | Airplane-mode rehearsal and ASR on API 36 |
| 39 Cancel purchase | BLOCKED | Amazon App Tester missing |
| 40 Restore | BLOCKED | Ledger tested in isolation. Store restore requires Amazon |
| 41 Privacy | NOT TESTED | Package inspection passed. Independent privacy assessment outstanding |
| 42 Encrypted restore | PASS | Android script, audio, incorrect password and integrity checks |
| 43 Voice commands | BLOCKED | Compatible system speech service needed |
| 44 Model integrity | PASS | Bad hash rejected and pinned archives loaded in emulator |
| 45 Low storage | NOT TESTED | Exercise filesystem exhaustion and recovery |
| 46 Large script | NOT TESTED | Functional scroll checked. Sustained frame and memory profile outstanding |
| 47 Report privacy | PASS | Transcript omitted in synthetic PDF |
| 48 Prompt injection | NOT TESTED | No external LLM. Test malicious imported text against local output paths |

## Product scope still open

Mode-specific structured forms and timers, presentation outline editing, deeper audience answer history, multi-session report templates, continuous replay loops and full paid workflows remain incomplete. Device services determine system dictation, voice command and spoken prompt availability. Manual review is required for all storefront copy, screenshot claims, terminology, regional variants, plurals, RTL, text scaling and notification behavior. Validate the 20-minute recognition cap, long recordings, large Room histories, migration with existing rehearsal data, backup interruptions, screen-reader navigation, hardware interruptions and power use before launch.

### Measurement plan

Keep recording content, transcriptions, account identifiers and file paths out of diagnostics. No analytics uploader is shipped. If the publisher opts into future measurement, collect aggregate counts after consent for onboarding completion, first saved take, replay, second rehearsal, model installation result, upgrade view, validated grant and restoration. Track engagement separately from Amazon financial statements. Review failure rates by app version and device family only where sample sizes protect individuals.

