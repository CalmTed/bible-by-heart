package com.calmted.biblebyheart.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.Instant

/**
 * The one alarm that wakes the phone for the next reminder. It is set inexactly and allowed in
 * doze, so it needs no exact-alarm permission; a reminder may come a few minutes late.
 */
object ReminderAlarm {
    /** Sets the alarm for [moment], or cancels it when [moment] is null. */
    fun set(context: Context, moment: Instant?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context)
        if (moment == null) {
            alarms.cancel(pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, moment.toEpochMilli(), pending)
        }
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
