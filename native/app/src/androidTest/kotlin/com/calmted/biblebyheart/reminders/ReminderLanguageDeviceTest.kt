package com.calmted.biblebyheart.reminders

import android.app.Notification
import android.app.NotificationManager
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.ui.AppLanguage
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.concurrent.Executor

/**
 * The reminder speaks the language chosen in the app, not the phone's: the alarm's receiver is
 * given a context in the phone's language. Run on a phone or emulator whose language is not Ukrainian.
 */
class ReminderLanguageDeviceTest {
    private val context get() = DeviceTestRunner.appContext
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    @Test
    fun theAlarmPostsTheReminderInTheChosenLanguage() {
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue("notifications are off for the app on this device", manager.areNotificationsEnabled())
        manager.cancelAll()
        val storage = Storage(newFile("reminder-language"), inline) { NOW.toEpochMilli() }
        storage.run({ parts ->
            parts.settings.save(parts.settings.read().copy(language = AppLanguage.UKRAINIAN, reminders = true))
            Reminders.fire(context, parts, NOW)
        }) { it.getOrThrow() }
        val title = manager.activeNotifications.single().notification.extras.getString(Notification.EXTRA_TITLE)
        val ukrainian = AppLanguage.wrap(context, AppLanguage.UKRAINIAN).resources.getStringArray(R.array.reminder_titles)
        val english = AppLanguage.wrap(context, AppLanguage.ENGLISH).resources.getStringArray(R.array.reminder_titles)
        manager.cancelAll()
        assertTrue("\"$title\" is not a Ukrainian reminder", title in ukrainian && title !in english)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-10T08:00:00Z")
    }
}
