# Amazon distribution and purchase review

## Draft forms

Open [the local worksheet](Amazon-submission.html) or use [the CSV](Amazon-submission.csv). Regenerate both with `python tools/amazon_forms.py`. The language selector uses the 19 project locales. Confirm the matching Amazon tab before copying any text. Edits in the worksheet are temporary. Nothing is uploaded or submitted. The CSV is for review, not direct console import.

Check the publisher fields and review [pricing and audience](https://developer.amazon.com/docs/app-submission/add-pricing-and-availability-details) and [policy details](https://developer.amazon.com/docs/app-submission/add-policy-and-compliance-details) in the current console. The draft links to [support](../SUPPORT.md) and [privacy](../PRIVACY.md) on GitHub. Keep these pages public. Confirm support details and review third-party data flows before publication.

## Market and positioning

A [teleprompter vendor’s comparison](https://www.teleprompter.com/blog/apps-that-improve-your-public-speaking-confidence) describes overlapping prompting, simulated scenarios and speaking analytics in this category. Treat it as a competitor source, not independent performance evidence. The proposed positioning is private preparation for job interviews, work presentations and community talks with manual control of transcript evidence. Demand, pricing and conversion remain hypotheses. No ranking or keyword volume was measured. An exact-name web search did not establish trademark availability. Obtain formal brand and package clearance.

The proposed English display title “Presentavio – Speech & Presentation Coach” has 41 characters. The metadata drafts use a shorter practice-oriented title to avoid implying an AI coach. Consider Education or Productivity after confirming the available console categories. The listing JSON contains editorial inputs including search terms and privacy copy. Do not upload it as an Amazon API payload. A working support contact, privacy-policy URL, territorial rights and approved listing text are still required.

[Amazon release notes](https://developer.amazon.com/docs/app-submission/release-notes) remove general Android mobile submissions. Keep Fire tablet availability separate from sideloaded Android testing. Fire OS 8 is based on [API 30](https://developer.amazon.com/docs/fire-tablets/fire-os-8). This app's API 26 minimum targets Fire OS 7 and 8 candidates and excludes API 25 and earlier. Hardware, storage, installed speech engines and OS behaviour still require tests.

| Draft locale | Console mapping to confirm |
|---|---|
| en-US, en-GB, en-AU | US, UK, Australian English |
| es-ES, es-419 | Spanish and a possible Mexican Spanish adaptation after review |
| fr-FR, fr-CA | One French tab is documented. Select one approved draft or adapt it |
| de-DE, it-IT, ja-JP, nl-NL, pl-PL, pt-BR, pt-PT, sv-SE | Corresponding documented localization options |
| ar, hi-IN, tr-TR, id-ID | No separate matching description tab established from the cited guide |

[Amazon international distribution](https://developer.amazon.com/docs/app-submission/distribute-your-app-internationally.html) separates listing tabs, language declarations and target countries. Do not infer territorial availability from these files. The existing draft had all available countries selected. Confirm this distribution scope with the publisher. Confirm marketplace-specific IAP restrictions, including Mexico, in the current console before selecting regions.

[Amazon image and copy rules](https://developer.amazon.com/docs/app-submission/add-store-listing-information.html) permit 3–10 tablet screenshots and include 1280 × 800 and 1920 × 1200. The two icon exports are 114 and 512 pixels. Use raw captures as review references. The framed masters are alternate marketing drafts. The current [Fire galleries](store-assets/fire) use app-window captures from a physical KFTRWI. See the [Amazon preflight](../verification/AMAZON_PREFLIGHT.md) for the uploaded selection. The store summary and long-copy checks use 2,000 bytes and 4,000 characters. Locale and policy review remain outstanding.

## Billing

The saved Premium entitlement draft uses the approved £4.99 lifetime price and automatic marketplace conversions. It has not been submitted. The case-sensitive SKU presentavio_premium_lifetime uses characters permitted in [Amazon's IAP overview](https://developer.amazon.com/docs/in-app-purchasing/iap-overview). The item is an ENTITLED product. The app reads the returned store price and does not charge directly. Free creation is capped at five takes and three scripts, with interview, business and public speaking modes. Existing material remains accessible. Premium gates the remaining modes, reusable templates, comparison and the report studio, including its PDF, CSV and plain text formats. Core accessibility, deletion, text and audio export are available without payment. Backup, most measurement tools and manual prompter controls are also free in this build.

Appstore SDK 3.0.9 is the cached dependency used here. Check current Amazon SDK minimums and 16 KB native library compatibility before release. Release lookup requires the app's public AppstoreAuthenticationKey.pem in the APK assets per [Amazon troubleshooting](https://developer.amazon.com/docs/appstore-sdk/appstore-sdk-troubleshooting). Download the public PEM from Presentavio’s App Setup and place it at `app/src/release/assets/AppstoreAuthenticationKey.pem` on the build host. This ignored file is packaged only in release builds. Verify both variants with `tools/check_apk.py --require-key`, adding `--legacy32` for the legacy APK. If Amazon rotates the key, verify the replacement in the console before updating the pinned digest in `tools/check_apk.py`. Never embed a developer secret. Client callbacks filter account, SKU, product type and cancellation and refresh purchase pages. The entitlement cache is not authoritative proof. There is no server-side receipt verification and retries rely on a later successful restore. Validate the account switch and revocation path before enabling commerce.

Use App Tester on an isolated supported device, then Live App Testing. Test metadata, localized price, success, cancellation, failure, offline startup, duplicate callbacks, reinstallation, restore, interrupted fulfilment, cancellation, revocation and account change. Verify no loss of existing data after access changes. Do not enable a production product until receipts and fulfilment have passed. No connected inference charges are incurred by the current application. Future receipt hosting, store fees, review work and device testing costs have not been estimated.

See [App Tester cases](AMAZON_TESTS.md) and the matching sandbox-only amazon.sdktester.json in this folder.
