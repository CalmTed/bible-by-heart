package com.calmted.biblebyheart.reminders

import android.content.Context
import com.calmted.biblebyheart.data.Storage
import java.time.Instant
import java.time.ZoneId

/**
 * Keeps the reminder alarm in step with the settings and the history. Disk work: run it through [Storage].
 */
object Reminders {
    /**
     * Sets the alarm for the next reminder, and takes a shown one away once today is trained; called
     * on each start and after each finished session.
     */
    fun arm(context: Context, parts: Storage.Parts, now: Instant) {
        val zone = ZoneId.systemDefault()
        if (ReminderPlan.trainedToday(parts, now, zone)) ReminderNotice.hide(context)
        ReminderAlarm.set(context, ReminderPlan.load(parts, parts.settings.read(), now, zone))
    }

    /**
     * The alarm went off: shows the reminder if reminders are still on and today is still not
     * trained (a session left half way has trained it too), then sets the next alarm.
     */
    fun fire(context: Context, parts: Storage.Parts, now: Instant) {
        val settings = parts.settings.read()
        if (settings.reminders && !ReminderPlan.trainedToday(parts, now, ZoneId.systemDefault())) {
            ReminderNotice.show(context, settings.language)
        }
        arm(context, parts, now)
    }
}
