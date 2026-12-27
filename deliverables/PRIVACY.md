# Privacy and security review

## Draft notice

Presentavio stores rehearsal text, recordings, notes, bookmarks, selections, objectives, outlines, practice questions, answers and measurements in this app's storage on your device. Ask everyone involved for permission before recording. The recorder requires an explicit action. Putting the app in the background stops capture. A screen rotation can keep it running. If the app closes unexpectedly, it can recover audio from an unfinished WAV file on the next launch. Check the recording library and delete copies you no longer need. Offline transcription and following process audio locally. Transcripts and word timings are stored with a take. Optional speech pack links open a browser, which contacts the model host. Imported models remain in private storage until removed. A voice command opens your system recognizer, which may send speech to its own service. You can use the on-screen controls instead. Spoken prompts request an installed voice that does not require a network connection. Amazon handles store interactions when configured and the app stores a local account identifier, marketplace, receipt and fulfilment identifiers and entitlement state. No advertising or product telemetry is sent by this implementation.

Deleting a simulation can leave a separately saved recording in the library. Review that copy separately. PDF, CSV and text exports are readable by their recipients. Private text fields are optional. Even default reports may identify a rehearsal by date and metrics.

Delete a recording, answer or script using its Delete action. Deleting a library script does not remove copies embedded in recordings or backups. Remove those separately. Clearing application storage removes remaining local data and settings. You control exported files and should delete them from any shared or cloud location you choose. For backup, choose a strong unique password of at least 12 characters. Losing the password can prevent recovery.

## Technical review

- The merged manifest has no INTERNET permission. Check Android permission and manifest logs under android. The external system recognizer and Amazon software run under separate identities. Network capture and SDK privacy assessment remain outstanding.
- Release windows request FLAG_SECURE. The debug variant enables screenshots. App-private Room and WAV files rely on OS isolation and device protection. No separate Keystore lock, biometric lock, SQLCipher protection or per-record encryption is implemented. Android automatic backup is disabled. Verify manufacturer-specific transfer behaviour. File deletion does not guarantee forensic erasure.
- Backup version PV1 derives an AES-256 key from a password with PBKDF2-HMAC-SHA256, a fresh 16-byte salt and 600,000 iterations. Each GCM record uses a fresh per-backup eight-byte prefix plus an ordered four-byte counter. Restore requires a terminal authenticated record before importing new copies. It does not include app preferences or billing state. Test corrupt input, low disk and interrupted restore. Orphaned temporary files and crash windows around final file moves require further review.
- Text import accepts UTF-8 plain text and Markdown, bounded at 240,000 bytes and 60,000 characters, with invalid control characters rejected. No PDF, DOCX or rich-text parsing. Imported content is never executed. Explicit file pickers are used for export. Text, WAV, PDF and CSV exports are unencrypted. PDF transcript inclusion is opt-in.
- The notification is generic and secret on the lock screen. Alarms are approximate and need rescheduling after reboot. Check notification denial and OEM power restrictions.
- There is no diagnosis, voiceprint, ability score, accent score, honesty assessment or personality inference. No private user recording was used to train or evaluate software.

## Before release

Supply the controller identity, contact information, retention and deletion terms, territory-specific disclosures and an approved privacy policy. Complete a dependency and SDK review, consent and data transfer checks, storage exhaustion and recovery tests, accessibility review and physical OS tests. Confirm any age-related store disclosures. This draft is not legal clearance.
