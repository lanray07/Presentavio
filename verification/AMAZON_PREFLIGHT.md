# Presentavio 1.2.6 Amazon preflight

**Saved as drafts on 29 December 2026.** Neither Presentavio nor its entitlement was submitted. No release binary was uploaded.

- The app is free, under Education and aimed at adults aged 18+. The console already had a support email and worldwide availability selected. Check those details before publication. The [support](../SUPPORT.md) and [privacy](../PRIVACY.md) links loaded publicly and persisted after reload.
- All 15 Amazon description slots showed Complete after reloading. The [worksheet](../deliverables/Amazon-submission.html) and [CSV](../deliverables/Amazon-submission.csv) cover 19 project locales. Use en-GB for en-IN and es-419 for es-MX. The other 13 are direct locale matches. The supported language checklist has 11 matching options. Both tablet icons were saved.
- The rating questionnaire showed Complete. Academic, user-generated content and personal information were marked Yes. The app has private scripts and recordings, no public feed and no Presentavio accounts. Deletion is available in the app. There is no account-based deletion service.
- The privacy questionnaire showed Saved for review. The draft identifies Amazon user IDs, purchase history, voice recordings, user-generated content and documents for app functionality. Check the separate transfer answers, Amazon SDK behaviour, optional speech service and user-initiated exports against [Amazon's guidance](https://developer.amazon.com/docs/app-submission/appstore-privacy-labels) before publication. This is an engineering draft.
- The one-time entitlement `presentavio_premium_lifetime` showed Ready to Submit. The draft includes the U.S. title and description, both icons and a £4.99 base price with automatic conversion. Confirm regional prices and availability. There is no production release yet, so reviewer instructions remain in the worksheet.

## Fire tablet evidence

The [two-hour run](recording-2h.json) on the KFTRWI used the debug APK identified below. The microphone recorded 7,200,000 ms of 16 kHz mono audio in 7,201,298 ms of wall time. All 480 checkpoints passed. The WAV had 230,400,044 bytes and 360,000 frames of 20 ms each. The tablet deleted the test take locally. Both temporary apps were removed. The 120 size samples contain no audio. This verifies duration and file integrity on USB power. Sound quality, battery life and publisher-signed performance remain unmeasured. The [previous run](recording-2h-a004618b.json) used a different APK.

A fresh install of the same APK produced [152 app-window PNGs](../deliverables/store-assets/fire) from synthetic fixtures, eight per locale. Both temporary apps were removed again. Check the [file hashes](fire-screenshots.sha256) or run `python tools/check_fire_captures.py deliverables/store-assets/fire`. To reproduce on an authorized, awake KFTRWI with no Presentavio installation, build the debug and instrumentation APKs and run `./tools/fire-store-captures.ps1 -Serial DEVICE_SERIAL` in PowerShell 7.4 or later.

All 11 Amazon tablet galleries were verified after reload with both icons and six screenshots each. The uploaded set uses 01, 05, 04, 06, 03 and 07. The direct galleries are en-US, en-GB, en-AU, es-ES, de-DE, fr-FR, it-IT, ja-JP and pt-BR. English for India uses en-GB and Spanish for Mexico uses es-419. Amazon offered description fields but no separate tablet galleries for nl-NL, pl-PL, pt-PT and sv-SE.

## Checks on the current build

- Both optimized builds and the debug and instrumentation APKs assembled. 51 JVM tests passed. Full Android lint reported zero errors and zero warnings on both the default and legacy releases. The Linux CI script now checks both XML reports and rejects warnings. The recorder and import checks keep their original space thresholds and count only immediately available bytes. Purchase persistence checks the result of synchronous commits. SDK log checks found no Amazon verifier warnings.
- Checked both packaged release manifests, launcher, version, exact permissions, Android 12+ cloud and device-transfer exclusions, older Android backup flags, cleartext flag and Amazon receiver permission. The bundled English model matched its pinned digest. Native libraries and ZIP alignment passed for the default 16 KiB and legacy 4 KiB targets. The public key in both unsigned release APKs matched the fingerprint of the Presentavio console download. The debug build remains keyless.
- On a muted 16 KiB emulator, 17 core, two review and voice-command, five layout, three large-font, eight speech-pack, two-minute recording and scroll-progress tests passed. The optimized APK with a test signature passed offline speech and Amazon SDK loading. The software renderer exceeded 16.67 ms on all 875 sampled frames. See the [physical Fire measurements](READER_PERFORMANCE.md) for sustained scrolling. See the [physical endurance evidence](recording-2h.json) for the exact test build.
- The first emulator core suite timed out on process startup during a concurrent build. System UI and other processes also timed out during emulator startup. A separate run passed all 17 core tests. App-window capture passed with a synthetic fixture after replacing the focus check with a visible, attached window check.
- Checked populated database migrations from versions 1 and 2, report fixtures, metadata, 694 UI entries per locale and the older 152 emulator captures and 152 compositions. Use the current Fire captures for the store. Final language and editorial review remain outstanding.
- Eight APK validation tests passed. The worksheet check rejected five isolated changes to draft files, version, SKU or product type without overwriting them. The Linux CI script includes these checks. The hosted workflow template remains inactive.

## Build identity

These SHA-256 values identify local engineering artifacts. Neither release APK is signed for publication. The test signature was applied only to a separate smoke-test copy.

| File | SHA-256 |
|---|---|
| Presentavio-debug.apk | `77b48c2760efadc5b2325f82cf0ba4ba654a6762c83ac1fa5e8d174897f9fa97` |
| Presentavio-legacy32-unsigned.apk | `d4ffda364408000e419fd1bebb74a8c9fa315a8608547308a5abcefbc3f0b5a7` |
| Presentavio-release-unsigned.apk | `693888fc79c4a87e3904e90729910a0e3e960a23b6b1463478338e5dda2f5950` |

## Remaining gates

1. Review all declarations and confirm the public contact and distribution settings. For a fresh build, install the public PEM as described in [Amazon configuration](../deliverables/AMAZON.md). Keep private signing credentials out of source control.
2. Run the [purchase cases](../deliverables/AMAZON_TESTS.md) against a configured Amazon environment, including cancellation, restore, account changes and revocation. SDK loading alone cannot confirm entitlement behavior.
3. Confirm publisher details, public privacy disclosures, rights, translations, speech quality and current Fire screenshots. Test notification appearance, TalkBack and data transfer behavior on target devices.
4. Build and sign the approved candidate. Run `tools/release-check.ps1` with its APK and publisher certificate SHA-256. Verify the exact candidate on the intended Fire models before a separate submission decision.

Use `python tools/amazon_forms.py --check` to validate the committed drafts without rewriting them. Set ANDROID_HOME and run `python tools/check_apk.py --require-key PATH_TO_APK` for the production manifest, model and public key fingerprint checks.
