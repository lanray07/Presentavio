package com.presentavio.releasetest;

import android.app.Activity;
import android.app.UiAutomation;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

/** Instruments the test package itself. Interacts with the signed app only through visible controls. */
public final class UpgradeSmoke extends ReleaseSmoke {
    private static final String MARKER = "Presentavio upgrade rehearsal";
    private String stage;

    @Override public void onCreate(Bundle args) {
        stage = args.getString("stage");
        super.onCreate(args);
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        int result = Activity.RESULT_CANCELED;
        try {
            UiAutomation ui = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
            if ("seed".equals(stage)) {
                click(ui, "Continue");
                click(ui, "New script");
                Bundle text = new Bundle();
                text.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, MARKER);
                if (!waitFor(ui, null).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, text))
                    throw new AssertionError("Cannot enter upgrade fixture");
                click(ui, "Save");
                waitFor(ui, "Build a rehearsal");
                waitFor(ui, MARKER);
            } else if ("verify".equals(stage)) {
                waitFor(ui, MARKER);
                click(ui, "Teleprompter");
                waitFor(ui, MARKER);
                click(ui, "Start");
                waitFor(ui, "Pause");
                SystemClock.sleep(1500);
                click(ui, "Pause");
                waitFor(ui, "Start");
                click(ui, "Restart");
                waitFor(ui, MARKER);
            } else {
                throw new AssertionError("Expected seed or verify");
            }
            report.putString(stage, "PASS");
            result = Activity.RESULT_OK;
        } catch (Throwable error) {
            report.putString("failure", android.util.Log.getStackTraceString(error));
        } finally {
            finish(result, report);
        }
    }
}
