package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.data.LiveTags
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.passages.PassageList
import com.calmted.biblebyheart.reminders.ReminderPlan
import com.calmted.biblebyheart.reminders.ReminderTimes
import com.calmted.biblebyheart.stats.AnonymousStatistics
import com.calmted.biblebyheart.training.LevelRise
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * What the settings page shows: the stored [settings], the [swipeTags] a swipe on a passage can
 * put, in the order they were made, the signed-in [account], or null when signed out, and the
 * [usualTime] reminders come at while the time is found automatically, and whether anonymous
 * [statistics] are on.
 */
data class SettingsPage(
    val settings: Settings,
    val swipeTags: List<Tag>,
    val account: AccountSummary? = null,
    val usualTime: LocalTime = ReminderTimes.FALLBACK,
    val statistics: Boolean = false,
) {
    /** The time reminders come at now. */
    val reminderTime: LocalTime
        get() = if (settings.smartReminderTime) usualTime else settings.reminderTime

    /** The tag a swipe puts now; null for none, also when the stored one is gone. */
    val swipeTag: Tag?
        get() = PassageList.swipeTag(swipeTags, settings.swipeTagId)

    companion object {
        /** Reads the page, the built-in tag named [selectedName]. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, selectedName: String, now: Instant, zone: ZoneId): SettingsPage =
            of(parts.settings.read(), LiveTags.of(parts, selectedName))
                .copy(usualTime = ReminderPlan.usualTime(parts, now, zone), statistics = AnonymousStatistics.isOn(parts))

        /** The page of [settings], offering of [tags] those a swipe can put. */
        fun of(settings: Settings, tags: List<Tag>): SettingsPage =
            SettingsPage(settings, tags.filter { PassageList.swipeTag(tags, it.id) != null })

        /**
         * Stores [change] made to the stored settings, read again in the same transaction, so a
         * setting changed meanwhile elsewhere is kept; returns the settings stored. Levels that may
         * rise by themselves now, and waited until then, rise with it. Disk work: run it through [Storage].
         */
        fun change(parts: Storage.Parts, change: (Settings) -> Settings): Settings = parts.inTransaction {
            val before = parts.settings.read()
            val next = change(before)
            parts.settings.save(next)
            val rise = LevelRise.of(next)
            if (rise != LevelRise.of(before)) LevelRise.raiseWaiting(parts, rise)
            next
        }
    }
}
