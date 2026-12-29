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

| Scenario | Expected observation | Device status |
|---|---|---|
| Unknown SKU or failed lookup | No enabled purchase with guessed price | NOT TESTED |
| Localized product | Button matches store price exactly | PASS in simulated USD marketplace |
| Cancel or failure | No new grant, existing data retained | PASS for cancellation only |
| Pending | Access waits for approved receipt | NOT TESTED |
| Approved | Premium available after persistence, fulfilment follows | PASS for access and FULFILLED status |
| Duplicate / already owned | Same access, no duplicate grant | NOT TESTED |
| Interrupted checkout | Restore reconciles on resume | NOT TESTED |
| Reinstall and restore | Active receipt restores access | PASS automatic and manual |
| Multi-page restore | No change until final successful page | NOT TESTED |
| Offline with previous entitlement | Cached access survives temporary outage | NOT TESTED |
| Account / marketplace switch | Old grants cleared after identity refresh | PASS for account switch in US, marketplace change untested |
| Refund / revocation | Free tier retained, no records erased | PASS for sandbox entitlement loss and cold restore, retention untested |
| Restore without purchases | No grant, explanatory message | PASS |
| Fulfilment interruption | Retry on later reconciliation | NOT TESTED |

A local receipt cache cannot detect a changed account before a successful user response. The store session requires separate review of receipt verification, tampering resistance and offline policy before commercial rollout.

