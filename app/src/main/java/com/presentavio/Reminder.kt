package com.presentavio

import android.app.*
import android.content.*
import android.os.Build
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.util.Calendar
import kotlin.math.*
import kotlinx.coroutines.*

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val n = c.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(
            NotificationChannel("practice", "Presentavio", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val pi =
            PendingIntent.getActivity(
                c,
                1,
                Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        n.notify(
            1,
            Notification.Builder(c, "practice")
                .setContentTitle("Presentavio")
                .setContentText(i.getStringExtra("text"))
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setSmallIcon(R.drawable.ic_practice_reminder)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build(),
        )
    }
}

@Composable
fun Reminder(m: Model) {
    val c = LocalContext.current
    val alarm = c.getSystemService(AlarmManager::class.java)
    val pi =
        PendingIntent.getBroadcast(
            c,
            1,
            Intent(c, ReminderReceiver::class.java)
                .putExtra("text", m.t("Ready for another rehearsal?")),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    fun choose() {
        TimePickerDialog(
                c,
                { _, h, min ->
                    val time =
                        Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, h)
                            set(Calendar.MINUTE, min)
                            set(Calendar.SECOND, 0)
                            if (timeInMillis < System.currentTimeMillis()) add(Calendar.DATE, 1)
                        }
                    alarm.setInexactRepeating(
                        AlarmManager.RTC_WAKEUP,
                        time.timeInMillis,
                        AlarmManager.INTERVAL_DAY,
                        pi,
                    )
                    m.put("alarm", String.format(m.locale, "%02d:%02d", h, min))
                },
                9,
                0,
                true,
            )
            .show()
    }
    val r = rememberLauncherForActivityResult(RequestPermission()) { if (it) choose() }
    Actions {
        Act(tr("Daily reminder") + " " + m.get("alarm")) {
            if (Build.VERSION.SDK_INT >= 33)
                r.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else choose()
        }
        if (m.get("alarm").isNotBlank())
            Act("Cancel") {
                alarm.cancel(pi)
                m.put("alarm", "")
            }
    }
}
