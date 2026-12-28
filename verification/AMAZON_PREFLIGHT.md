# Presentavio 1.2.6 Amazon preflight

**Hold for publisher review.** No console fields were saved and no submission was made. The browser integration was unavailable. The prepared [HTML worksheet](../deliverables/Amazon-submission.html) and [CSV](../deliverables/Amazon-submission.csv) agree with the app ID, version, lifetime SKU and App Tester product type. They contain 226 rows across 19 project locales. Six publisher entries are intentionally blank. Confirm the support email and website, distribution countries, base price, public privacy policy URL and release timing. Review audience, content rating and data transfer answers before saving them.

## Checks on the current build

- Both optimized builds and the debug and instrumentation APKs assembled. 50 JVM tests passed. Release lint went from five errors to zero. Sixteen warnings remain for Compose names and parameters, storage space APIs, Kotlin extensions, offset usage and resource qualifiers. SDK log checks found no Amazon verifier warnings.
- Checked both packaged release manifests, launcher, version, exact permissions, Android 12+ cloud and device-transfer exclusions, older Android backup flags, cleartext flag and Amazon receiver permission. The bundled English model matched its pinned digest. Native libraries and ZIP alignment passed for the default 16 KiB and legacy 4 KiB targets. The production check rejected a missing Amazon key as expected.
- On a muted 16 KiB emulator, 17 core, two review and voice-command, five layout, three large-font, eight speech-pack, two-minute recording and scroll-progress tests passed. The optimized APK with a test signature passed offline speech and Amazon SDK loading. The software renderer exceeded 16.67 ms on all 896 sampled frames. No physical frame timing or two-hour capture was repeated for these APKs. The [Fire clock measurements](READER_PERFORMANCE.md) and [earlier capture](recording-2h.json) identify their own builds.
- Checked populated database migrations from versions 1 and 2, report fixtures, metadata, 694 UI entries per locale and the existing 152 captures and 152 compositions. Image integrity does not establish editorial approval or parity with the latest build. Recapture affected screens on Fire hardware.
- Seven APK validation tests passed. The worksheet check rejected five isolated changes to draft files, version, SKU or product type without overwriting them. The Linux CI script includes these checks. The hosted workflow template remains inactive.

## Build identity

These SHA-256 values identify local engineering artifacts. Neither release APK is signed for publication. The test signature was applied only to a separate smoke-test copy.

| File | SHA-256 |
|---|---|
| Presentavio-debug.apk | `57a4192b260214accb55dfbae526a97c1fef65525785e5f8499af6913764b91d` |
| Presentavio-legacy32-unsigned.apk | `a2e8a4595efe4df002614cad7ab9262c57f335ff50c77d5844da693f740c9138` |
| Presentavio-release-unsigned.apk | `a464ff115000a08d34c7f0c9a96e9fbcae6d5ca05c585a499d96a66ec957104b` |

## Remaining gates

1. Open the existing signed-in Amazon draft and match the available locale tabs. Obtain the app-specific public authentication key and verify the registered product. Keep private signing credentials out of source control.
2. Run the [purchase cases](../deliverables/AMAZON_TESTS.md) against a configured Amazon environment, including cancellation, restore, account changes and revocation. SDK loading alone cannot confirm entitlement behavior.
3. Confirm publisher details, public privacy disclosures, rights, translations, speech quality and current Fire screenshots. Test notification appearance, TalkBack and data transfer behavior on target devices.
4. Build and sign the approved candidate. Run `tools/release-check.ps1` with its APK and publisher certificate SHA-256. Verify the exact candidate on the intended Fire models before a separate submission decision.

Use `python tools/amazon_forms.py --check` to validate the committed drafts without rewriting them. Set ANDROID_HOME and run `python tools/check_apk.py --require-key PATH_TO_APK` for the production manifest, model and key-presence checks. Presence does not confirm the key belongs to the Amazon account.
