# Presentavio 1.2.6 Amazon preflight

**Hold for publisher review.** No console fields were saved and no submission was made. The browser integration was unavailable. The prepared [HTML worksheet](../deliverables/Amazon-submission.html) and [CSV](../deliverables/Amazon-submission.csv) agree with the app ID, version, lifetime SKU and App Tester product type. They contain 226 rows across 19 project locales. Six publisher entries are intentionally blank. Confirm the support email and website, distribution countries, base price, public privacy policy URL and release timing. Review audience, content rating and data transfer answers before saving them.

## Checks on the current build

- Both optimized builds and the debug and instrumentation APKs assembled. 50 JVM tests passed. Full Android lint reported zero errors and zero warnings on both the default and legacy releases. The Linux CI script now checks both XML reports and rejects warnings. The recorder and import checks keep their original space thresholds and count only immediately available bytes. Purchase persistence checks the result of synchronous commits. SDK log checks found no Amazon verifier warnings.
- Checked both packaged release manifests, launcher, version, exact permissions, Android 12+ cloud and device-transfer exclusions, older Android backup flags, cleartext flag and Amazon receiver permission. The bundled English model matched its pinned digest. Native libraries and ZIP alignment passed for the default 16 KiB and legacy 4 KiB targets. The production check rejected a missing Amazon key as expected.
- On a muted 16 KiB emulator, 17 core, two review and voice-command, five layout, three large-font, eight speech-pack, two-minute recording and scroll-progress tests passed. The optimized APK with a test signature passed offline speech and Amazon SDK loading. The software renderer exceeded 16.67 ms on 1,664 of 1,666 sampled frames. No physical frame timing or two-hour capture was repeated for these APKs. The [Fire clock measurements](READER_PERFORMANCE.md) and [earlier capture](recording-2h.json) identify their own builds.
- Checked populated database migrations from versions 1 and 2, report fixtures, metadata, 694 UI entries per locale and the existing 152 captures and 152 compositions. Image integrity does not establish editorial approval or parity with the latest build. Recapture affected screens on Fire hardware.
- Seven APK validation tests passed. The worksheet check rejected five isolated changes to draft files, version, SKU or product type without overwriting them. The Linux CI script includes these checks. The hosted workflow template remains inactive.

## Build identity

These SHA-256 values identify local engineering artifacts. Neither release APK is signed for publication. The test signature was applied only to a separate smoke-test copy.

| File | SHA-256 |
|---|---|
| Presentavio-debug.apk | `a599ce685c2374cca6f0bf043f0ce414e0fb5a7705e7c478d915f46a8a2f88f2` |
| Presentavio-legacy32-unsigned.apk | `87141b445486b810b56960bd4493396c316c0357ed2b9ec734ea8e5c7a8a135b` |
| Presentavio-release-unsigned.apk | `cbc02c655e2c640a6abccb3d434d635a792ad8721d88e589d1ae1cdd8facf811` |

## Remaining gates

1. Open the existing signed-in Amazon draft and match the available locale tabs. Obtain the app-specific public authentication key and verify the registered product. Keep private signing credentials out of source control.
2. Run the [purchase cases](../deliverables/AMAZON_TESTS.md) against a configured Amazon environment, including cancellation, restore, account changes and revocation. SDK loading alone cannot confirm entitlement behavior.
3. Confirm publisher details, public privacy disclosures, rights, translations, speech quality and current Fire screenshots. Test notification appearance, TalkBack and data transfer behavior on target devices.
4. Build and sign the approved candidate. Run `tools/release-check.ps1` with its APK and publisher certificate SHA-256. Verify the exact candidate on the intended Fire models before a separate submission decision.

Use `python tools/amazon_forms.py --check` to validate the committed drafts without rewriting them. Set ANDROID_HOME and run `python tools/check_apk.py --require-key PATH_TO_APK` for the production manifest, model and key-presence checks. Presence does not confirm the key belongs to the Amazon account.
