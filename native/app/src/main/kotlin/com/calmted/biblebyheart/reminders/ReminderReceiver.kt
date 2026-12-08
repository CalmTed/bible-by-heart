package com.calmted.biblebyheart.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.calmted.biblebyheart.data.Storage
import java.time.Instant

/** Receives the reminder alarm: shows the notification and sets the next alarm, on a worker. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        Storage.forApp(app).run({ Reminders.fire(app, it, Instant.now()) }) { result ->
            result.onFailure { Log.w(LOG_TAG, "Reminder not fired", it) }
            pending.finish()
        }
    }

    private companion object {
        const val LOG_TAG = "ReminderReceiver"
    }
}
