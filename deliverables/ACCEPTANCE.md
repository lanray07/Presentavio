# Verification scope

See [release results](RELEASE_READINESS.md) for the tested build. PASS in this matrix applies only to the named assertion. Natural speech quality, accessibility approval, production entitlements, and physical devices need separate evidence.

| Case | Status | Evidence or remaining check |
|---|---|---|
| 1 Capture | FAIL | Two interrupted physical Fire attempts. A permission prompt timed out before the third run. The earlier two-hour muted emulator run is separate. |
| 2 Denied microphone | PASS | Earlier emulator denial and manual fallback. Repeat on Fire |
| 3 Interrupted capture | PASS | Stale WAV and truncated frame recovered across launches. Real audio focus loss NOT TESTED |
| 4 Playback | PASS | Android player position, seek and pause on synthetic audio |
| 5 Waveform | PASS | Synthetic signal peaks |
| 6 Overall rate | PASS | Unit pace fixture |
| 7 Active rate | PASS | Unit pace fixture |
| 8 Zero duration | PASS | Unit zero fixture |
| 9 Missing transcript | PASS | Unit missing fixture |
| 10 Filler count | PASS | Labelled text only |
| 11 Boundaries | PASS | Unit tests for tokens and overlaps |
| 12 Context | PASS | Default English dictionary excluded “I like running” in both unit and device fixtures. Custom dictionary matches still require review. |
| 13 Filler rate | PASS | Text fixture |
| 14 Pauses | PASS | Labelled RMS frames, threshold and short gap |
| 15 Manual recording pause | PASS | Muted emulator pause, frozen time and resumed duration |
| 16 Noise | PASS | Synthetic noise WAV produced a noise warning and an estimate caveat. Real room calibration outstanding. |
| 17 Correction | PASS | Original and recomputed estimates in unit test |
| 18 Script creation | PASS | Earlier emulator save, restart, deletion |
| 19 Import | PASS | Plain text parsing, no picker automation |
| 20 Unsupported document | PASS | Invalid import rejection |
| 21 Automatic scroll | PASS | Long script, nonzero saved position |
| 22 Pause | PASS | Reader stops and restores Start action |
| 23 Mirror | PASS | Verified reflected text pixels and mirror switch. |
| 24 Rotation | PASS | Android emulator rotated with a scrolled script and mirrored display. Physical rotation outstanding. |
| 25 Following | PASS | Synthetic replay reached last token |
| 26 Uncertain following | PASS | Repeated, unrelated and low-confidence phrases rejected |
| 27 Shared microphone | PASS | On a muted AVD the recording advanced with alignment active. Synthetic recognition and position following tested separately. Physical live speech remains untested. |
| 28 Presentation timing | PASS | Target arithmetic and section scheduling. Background and process-death tests outstanding |
| 29 Modes | PASS | Ten structures, 100 exercises and interview planner edits |
| 30 Audience | PASS | Three typed turns, extractive follow-up, summary, history and muted recording with manual transcript |
| 31 Feedback | PASS | Extractive fixture preserves numbers and handles empty input |
| 32 Prohibited inference | PASS | Honesty and intelligence request appeared only in editable transcript. The English review displayed rehearsal advice. Localized human review pending. |
| 33 Relative change | PASS | Compatible fixture |
| 34 Incompatible comparison | PASS | Mismatched dictionary rejected |
| 35 Segmentation | PASS | Narrow Unicode and French fixtures. No native-language accuracy approval |
| 36 Localization | PASS | 19 effective dictionaries with all keys populated |
| 37 RTL | PASS | Arabic action order and right-aligned text pixels checked. Human review remains open. |
| 38 Offline operation | PASS | Airplane-mode rehearsal and ASR on API 36 |
| 39 Cancel purchase | BLOCKED | Requires configured Amazon test account, product and key |
| 40 Restore | BLOCKED | Ledger tested in isolation. Store restore requires Amazon |
| 41 Privacy | PASS | Android UID counters stayed zero across offline recording and analysis on the emulator. No monitoring of personal tablet network traffic. Independent assessment outstanding. |
| 42 Encrypted restore | PASS | Android script, audio, session and answer links, templates and incorrect password |
| 43 Voice commands | PASS | Controlled speech-service results opened Scripts for a recognized command and rejected an unknown command. Real service compatibility outstanding. |
| 44 Model integrity | PASS | Bad hash rejected and pinned archives loaded in emulator |
| 45 Low storage | PASS | Synthetic available-space boundaries for start and ongoing recording. Actual disk exhaustion NOT TESTED |
| 46 Large script | PASS | Large edit plus automatic scroll, pause, rotation and 200% controls. Continuous typing latency NOT TESTED. |
| 47 Report privacy | PASS | Private markers absent from 30 generated examples |
| 48 Prompt injection | PASS | Imported hostile instructions as ordinary script text. No change to recording, entitlements or stored entries. |

## Product scope still open

Physical interruption recovery, all ten complete rehearsal journeys and full paid workflows require further testing. Device services determine system dictation, voice command and spoken prompt availability. Manual review is required for all storefront copy, screenshot claims, terminology, regional variants, plurals, RTL, text scaling and notification behavior. Validate the 20-minute recognition cap, long recordings, large Room histories, migration with existing rehearsal data, backup interruptions, screen-reader navigation, hardware interruptions and power use before launch.

### Measurement plan

Keep recording content, transcriptions, account identifiers and file paths out of diagnostics. No analytics uploader is shipped. If the publisher opts into future measurement, collect aggregate counts after consent for onboarding completion, first saved take, replay, second rehearsal, model installation result, upgrade view, validated grant and restoration. Track engagement separately from Amazon financial statements. Review failure rates by app version and device family only where sample sizes protect individuals.

