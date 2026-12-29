package com.presentavio

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Run only on the disposable emulator with notification permission granted. */
class ReminderDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun localizedReminderIsPrivateAndOpensOnlyPresentavio() {
        require(Build.MODEL.contains("sdk", true))
        val activity = rule.activity
        val manager = activity.getSystemService(NotificationManager::class.java)
        assertTrue(manager.areNotificationsEnabled())
        require(manager.activeNotifications.none { it.id == 1 })
        val english = "Ready for another rehearsal?"
        val text = activity.m.t(english, Locale.forLanguageTag("ar"))
        assertNotEquals(english, text)
        assertTrue(text.isNotBlank())
        try {
            activity.sendBroadcast(Intent(activity, ReminderReceiver::class.java).putExtra("text", text))
            rule.waitUntil(10000) { manager.activeNotifications.any { it.id == 1 } }
            val note = manager.activeNotifications.single { it.id == 1 }.notification
            assertEquals("practice", note.channelId)
            assertEquals(Notification.VISIBILITY_SECRET, note.visibility)
            assertEquals("Presentavio", note.extras.getString(Notification.EXTRA_TITLE))
            assertEquals(text, note.extras.getString(Notification.EXTRA_TEXT))
            assertNotNull(note.smallIcon)
            assertTrue(note.flags and Notification.FLAG_AUTO_CANCEL != 0)
            assertEquals(activity.packageName, note.contentIntent.creatorPackage)
            if (Build.VERSION.SDK_INT >= 31) {
                assertTrue(note.contentIntent.isImmutable)
                assertTrue(note.contentIntent.isActivity)
            }
        } finally {
            manager.cancel(1)
        }
        rule.waitUntil(10000) { manager.activeNotifications.none { it.id == 1 } }
    }
}
