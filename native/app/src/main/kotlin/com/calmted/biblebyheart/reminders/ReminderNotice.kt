package com.calmted.biblebyheart.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.calmted.biblebyheart.MainActivity
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.AppLanguage
import java.time.LocalTime

/**
 * The reminder notification: a title and a line of text picked together at random from the
 * same position in the two lists, among the texts that fit the time of day ([ReminderTexts]). Tapping it brings the app back to where the person left it.
 * Its texts are in the person's interface language, whatever context posts it: an alarm's
 * receiver gets one in the phone's language.
 */
object ReminderNotice {
    private const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 1

    /** Posts the reminder in [language] (null: the phone's) when notifications are allowed for the app; otherwise nothing shows. */
    fun show(base: Context, language: AppLanguage?) {
        val context = AppLanguage.wrap(base, language)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_DEFAULT),
        )
        if (!manager.areNotificationsEnabled()) return
        manager.notify(NOTIFICATION_ID, notification(context))
    }

    /** Takes the shown reminder away, if there is one. */
    fun hide(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)

    /** The reminder built from [context]'s strings. */
    private fun notification(context: Context): Notification {
        val resources = context.resources
        val titles = resources.getStringArray(R.array.reminder_titles)
        val bodies = resources.getStringArray(R.array.reminder_bodies)
        val index = ReminderTexts.pick(minOf(titles.size, bodies.size), LocalTime.now())
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titles[index])
            .setContentText(bodies[index])
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
