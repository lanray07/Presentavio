# Presentavio 1.1.0 · release review

**BLOCKED** for submission. This is an engineering build of com.presentavio.studio, version code 2, API 26–36 target 36. No verified Fire tablet configuration, store transaction, approved production signature or human speech benchmark. No backend, ads, remote inference or connected inference fees.

## Speech and storage

[Alpha Cephei](https://alphacephei.com/vosk/models) lists the nine selected models under Apache 2.0. Exact compressed sizes, installed bytes, names and SHA-256 values are in [the manifest](../app/src/main/assets/speech-packs.json). The application packages US English 0.15 (41,205,931 bytes compressed, 70,898,967 extracted) for all three English locales. This does not establish accent parity. The offline engine uses [Vosk Android](https://github.com/alphacep/vosk-api) 0.3.75 and [JNA](https://github.com/java-native-access/jna) 5.18.1. Apache 2.0 text ships in assets. Review native dependencies, notices and rights before distribution.

Spanish, French, German, Italian, Polish, Dutch, Hindi and Japanese are optional. The browser downloads a model on request. Import ZIP opens the system picker. The app bounds byte counts, verifies the exact archive digest, checks paths, stages extraction in private storage and provides removal. No background download. Portuguese, Swedish, Arabic, Turkish and Indonesian use typed transcripts. English extracts at first use. Install before rehearsal to reduce cold-start delay.

In review, offline transcription accepts internal mono 16 kHz PCM WAV up to 20 minutes. The recorder independently supports longer rehearsals. Check mistakes and omitted hesitations before relying on estimates. Timed words permit seeking on the original. Edits retain original evidence and hide timing. A Room schema migration adds timing, and the backup includes it. System voice commands are independent of Vosk and may use the system provider's network.

Voice following uses the recording stream. Select a script, enable Follow while recording and press Record. It uses stable partial phrases and confidence-filtered final phrases, rejects ambiguous local matches and limits forward jumps. Manual scroll repositions the matcher. Weak matches, queue overflow or cold model startup may stall following. Timed prompting and manual scroll remain available. Thresholds need evaluation on real readers.

## Store and release gates

The Amazon product is a one-time ENTITLED item named `presentavio_premium_lifetime`. Display price comes from the SDK. No simulated purchase grants access. Refreshes run on resume. Full restore reconciles account, marketplace, paginated grants and cancellations. The app records fulfilled IDs and retries on later reconciliation. The local cache can be stale offline. There is no receipt verification backend. Review the [Amazon instructions](../deliverables/AMAZON.md) and provide the app-specific public key locally. Never put Amazon shared secrets or private signing material in this repository.

Use `sh tools/ci.sh` on a provisioned Linux runner with JDK 17, SDK 36 and Python 3.11+. The Android instrumentation fixture is generated separately on Windows. Test Amazon App Tester and Live App Testing, account switches, refunds, interrupted fulfilment, reinstall and price localization. Test signed builds on Fire hardware, including low memory, long recordings, interruptions, offline start, accessibility, RTL and thermal load. Validate language-by-language speech accuracy and editorial quality. Clear branding, support contact, privacy URL and rights. Obtain signing authorization. Re-run QA on the exact signed artifact. No submission authorized.

