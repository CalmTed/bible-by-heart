package com.calmted.biblebyheart.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.calmted.biblebyheart.MainActivity
import com.calmted.biblebyheart.R
import kotlin.random.Random

/**
 * The reminder notification: a title and a line of text picked together at random from the
 * same position in the two lists. Tapping it brings the app back to where the person left it.
 */
object ReminderNotice {
    private const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 1

    /** Posts the reminder when notifications are allowed for the app; otherwise nothing shows. */
    fun show(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_DEFAULT),
        )
        if (!manager.areNotificationsEnabled()) return
        val resources = context.resources
        val titles = resources.getStringArray(R.array.reminder_titles)
        val bodies = resources.getStringArray(R.array.reminder_bodies)
        val index = Random.nextInt(titles.size)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titles[index])
            .setContentText(bodies[index])
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
