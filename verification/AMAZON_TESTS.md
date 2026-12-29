# Amazon purchase verification

**Physical sandbox run, 29 December 2026.** Fire HD tablet KFTRWI, Fire OS 7.3.3.1, Amazon App Tester 3.0.200459.0_3080810 and the 1.2.6 debug APK with SHA-256 `77b48c2760efadc5b2325f82cf0ba4ba654a6762c83ac1fa5e8d174897f9fa97`. The tester supplied US$4.99 for `presentavio_premium_lifetime`. The separate Amazon entitlement draft uses £4.99 as its base price. No real order or live account test was made.

The first restore displayed “No purchase found”. Cancelling the App Tester dialog left access locked. Get Item showed an order confirmation and Premium unlocked. Manual restore showed “Purchase restored”. Low storage initially prevented reinstall. A later full install succeeded without removing personal files. The fresh app showed Premium automatically and manual restore succeeded again. Test checkout and restore used the debug build only. No receipt IDs or user IDs are retained here.

**Account switch and revocation follow-up on the same build.** The original US tester account restored Premium on a fresh install. With the app still running, switching to Amazon User 2 removed Premium automatically. Restore purchases displayed “No purchase found”. Switching back to Amazon User 1 restored Premium. The entry for `com.presentavio.studio` and `presentavio_premium_lifetime` showed FULFILLED. Cancelling just this entry under Manage Transactions changed it to CANCELED. The running app returned to the purchase price on resume. Restore reported no purchase both immediately and after a force-stop and cold start. The simulated receipt remains cancelled on User 1.

This exercises the [App Tester cancellation path](https://developer.amazon.com/docs/in-app-purchasing/iap-app-tester-user-guide) for a refunded entitlement. It does not move money, test settlement, switch a real Amazon account or demonstrate revocation while disconnected. No content was seeded for this test, so retention across revocation still needs a separate check.

Removed the temporary app, reset the tester overlay permission to default, restored the original sandbox property and verified the previous catalog by SHA-256. The simulated purchase can persist in App Tester across reinstalls. Use a fresh tester state for a negative restore test.

See [installation and file format](https://developer.amazon.com/docs/in-app-purchasing/iap-install-and-configure-app-tester) and [App Tester guide](https://developer.amazon.com/docs/in-app-purchasing/iap-app-tester-user-guide).

1. Install App Tester from the Amazon Appstore. Preserve any existing tester catalog before replacing it. Verify that adb targets only the intended device.
2. Run `adb push verification/amazon.sdktester.json /sdcard/amazon.sdktester.json`. Select IAP Items in JSON File and check the lifetime entitlement.
3. Enable sandbox with `adb shell setprop debug.amazon.sandboxmode debug`. Install the debug APK. Check the tester receives the user and product requests. Stop if a real checkout appears.
4. Exercise each case with a fresh tester state as appropriate. Save the build hash, Fire model, Fire OS version and redacted evidence. Never archive raw production receipts.
5. Disable sandbox with `adb shell setprop debug.amazon.sandboxmode none`. Restore the previous catalog. Before Live App Testing, supply the public AppstoreAuthenticationKey.pem from the matching application, register the ENTITLED product, check the intended territories and obtain publisher authorization.

## Failure and recovery checks on 29 December 2026

**Fire OS sandbox.** App Tester on the KFTRWI used the previous debug build with the English model and x86 libraries removed to fit available storage. The executable DEX hashes matched the full debug APK. The following cases used the simulator’s US account and the Presentavio entitlement only.

- Forced product failure hid the price and showed Store unavailable. Forced checkout failure showed Purchase not completed and left the offer available. ALREADY_PURCHASED for a cancelled entitlement initiated reconciliation and displayed No purchase found.
- Force-stopped Presentavio while the sandbox checkout was open, completed the simulated order in App Tester and relaunched. Premium returned automatically. The receipt subsequently showed FULFILLED.
- A failed user lookup preserved cached Premium and reported Store unavailable. A switch to GB combined with a failed purchase update cleared US access. Restoring default responses and the US marketplace restored Premium.
- Saved a temporary script, cancelled only that new test entitlement, reopened the saved title and body, and verified a further restore showed No purchase found. Both simulated purchases in this sequence are now cancelled. The temporary app was removed. API responses, marketplace, sandbox property, tester overlay permission and the original catalog were restored.

**Scripted Android tests.** [StoreDeviceTest](../app/src/androidTest/java/com/presentavio/StoreDeviceTest.kt) passed six tests on a 16 KiB emulator. A test service supplies SDK model objects to the same Store callbacks and Android preferences used by the candidate. It never contacts Amazon. It covers unavailable SKU, failed checkout, pending then approved, already-owned reconciliation, duplicate receipts, multiple pages including failed final pages, revocation, offline restart, changed marketplace and interrupted fulfilment. A failed fulfilment call was retried on the next reconciliation and suppressed after success. This tests a synchronous exception, not a lost acknowledgement after the SDK returns.

To repeat on an isolated Android test device, install the debug and Android test APKs and run:

```sh
adb shell am instrument -w -e class com.presentavio.StoreDeviceTest com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner
```

Amazon’s [App Tester response list](https://developer.amazon.com/docs/in-app-purchasing/iap-app-tester-user-guide) does not provide pending, forced pagination or fulfilment interruption controls. These cases are marked separately. No real purchases or refunds were made. A distributed Amazon build and real service connectivity remain separate checks.

| Scenario | Expected observation | Result and environment |
|---|---|---|
| Unknown SKU or failed lookup | No enabled purchase with guessed price | PASS Fire failed lookup and scripted missing SKU |
| Localized product | Button matches store price exactly | PASS in simulated USD marketplace |
| Cancel or failure | No new grant, existing data retained | PASS Fire cancellation and failure |
| Pending | Access waits for approved receipt | PASS scripted Android callbacks |
| Approved | Premium available after persistence, fulfilment follows | PASS for access and FULFILLED status |
| Duplicate / already owned | Same access, no duplicate grant | PASS Fire revoked ownership check and scripted duplicate grants |
| Interrupted checkout | Restore reconciles on resume | PASS Fire process death during checkout |
| Reinstall and restore | Active receipt restores access | PASS automatic and manual |
| Multi-page restore | No change until final successful page | PASS scripted Android callbacks |
| Offline with previous entitlement | Cached access survives temporary outage | PASS Fire failed lookup and scripted offline restart |
| Account / marketplace switch | Old grants cleared after identity refresh | PASS Fire account and marketplace switches |
| Refund / revocation | Free tier retained, no records erased | PASS Fire revocation, script retention and cold restore |
| Restore without purchases | No grant, explanatory message | PASS |
| Fulfilment interruption | Retry on later reconciliation | PASS scripted Android service exception and retry |

## Candidate 17 local review

All nine scripted Android tests passed twice on a muted 16 KiB emulator. New cases reject a cache missing the user, marketplace, active flag or nonblank receipt ID, reconcile a canceled checkout without granting Premium, and reject checkout and restore responses for the wrong marketplace. The private preference cache preserves previously reconciled lifetime access during a temporary outage. A complete matching refresh replaces it. Account changes and revocations cannot be detected offline before a successful response. Local consistency checks do not establish authenticity against a modified client.

Live App Testing remains pending by publisher choice. Before commercial rollout, exercise purchase, restore and revocation on the Amazon-distributed binary with an approved tester. Review the offline policy and server-side receipt validation. The app has no receipt verification backend. Keep developer credentials outside the APK. See [Amazon's testing overview](https://developer.amazon.com/docs/in-app-purchasing/iap-testing-overview).
