package com.calmted.biblebyheart.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.calmted.biblebyheart.data.Storage
import java.time.Instant

/**
 * Sets the reminder alarm again after the phone restarts, since alarms do not survive a reboot,
 * after an update of the app, and when the clock or the time zone changes, as the alarm is set for a
 * moment and the reminder is meant for a time of day.
 * It only re-arms; the reminder itself is shown by [ReminderReceiver].
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        Storage.forApp(app).run({ Reminders.arm(app, it, Instant.now()) }) { result ->
            result.onFailure { Log.w(LOG_TAG, "Reminder not re-armed", it) }
            pending.finish()
        }
    }

    private companion object {
        const val LOG_TAG = "BootReceiver"
    }
}
