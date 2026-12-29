# Amazon purchase verification

**BLOCKED** until a supported test device has Amazon App Tester. The Android emulator has no Amazon client. Use a dedicated developer device. The local App Tester catalog contains a single numeric test price. The separate console entitlement draft has a £4.99 base price. It remains unsubmitted. See [installation and file format](https://developer.amazon.com/docs/in-app-purchasing/iap-install-and-configure-app-tester) and [App Tester guide](https://developer.amazon.com/docs/in-app-purchasing/iap-app-tester-user-guide).

1. Install App Tester from the Amazon Appstore. Preserve any existing tester catalog before replacing it. Verify that adb targets only the intended device.
2. Run `adb push verification/amazon.sdktester.json /sdcard/amazon.sdktester.json`. Select IAP Items in JSON File and check the lifetime entitlement.
3. Enable sandbox with `adb shell setprop debug.amazon.sandboxmode debug`. Install the debug APK. Check the tester receives the user and product requests. Stop if a real checkout appears.
4. Exercise each case with a fresh tester state as appropriate. Save the build hash, Fire model, Fire OS version and redacted evidence. Never archive raw production receipts.
5. Disable sandbox with `adb shell setprop debug.amazon.sandboxmode none`. Restore the previous catalog. Before Live App Testing, supply the public AppstoreAuthenticationKey.pem from the matching application, register the ENTITLED product, check the intended territories and obtain publisher authorization.

| Scenario | Expected observation | Device status |
|---|---|---|
| Unknown SKU or failed lookup | No enabled purchase with guessed price | NOT TESTED |
| Localized product | Button matches store price exactly | NOT TESTED |
| Cancel or failure | No new grant, existing data retained | NOT TESTED |
| Pending | Access waits for approved receipt | NOT TESTED |
| Approved | Premium available after persistence, fulfilment follows | NOT TESTED |
| Duplicate / already owned | Same access, no duplicate grant | NOT TESTED |
| Interrupted checkout | Restore reconciles on resume | NOT TESTED |
| Reinstall and restore | Active receipt restores access | NOT TESTED |
| Multi-page restore | No change until final successful page | NOT TESTED |
| Offline with previous entitlement | Cached access survives temporary outage | NOT TESTED |
| Account / marketplace switch | Old grants cleared after identity refresh | NOT TESTED |
| Refund / revocation | Free tier retained, no records erased | NOT TESTED |
| Restore without purchases | No grant, explanatory message | NOT TESTED |
| Fulfilment interruption | Retry on later reconciliation | NOT TESTED |

A local receipt cache cannot detect a changed account before a successful user response. The store session requires separate review of receipt verification, tampering resistance and offline policy before commercial rollout.

