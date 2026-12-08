package com.calmted.biblebyheart.reminders

import android.content.Context
import com.calmted.biblebyheart.data.Storage
import java.time.Instant
import java.time.ZoneId

/**
 * Keeps the reminder alarm in step with the settings and the history. Disk work: run it through [Storage].
 */
object Reminders {
    /** Sets the alarm for the next reminder; called on each start and after each finished session. */
    fun arm(context: Context, parts: Storage.Parts, now: Instant) {
        val enabled = parts.settings.read().reminders
        ReminderAlarm.set(context, ReminderPlan.next(enabled, parts.history.all(), now, ZoneId.systemDefault()))
    }

    /** The alarm went off: shows the reminder if reminders are still on, then sets the next alarm. */
    fun fire(context: Context, parts: Storage.Parts, now: Instant) {
        if (parts.settings.read().reminders) ReminderNotice.show(context)
        arm(context, parts, now)
    }
}
