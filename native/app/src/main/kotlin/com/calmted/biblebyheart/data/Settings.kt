package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.reminders.ReminderTimes
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalTime

/**
 * The person's settings. Each one is stored as its own record under its [Key], with its own
 * `updatedAt`, so changing one setting on two phones never overwrites the other settings. A
 * setting never stored has the default given here.
 */
data class Settings(
    /** The interface language; null follows the phone's language. */
    val language: AppLanguage? = null,
    val appearance: Theme.Appearance = Theme.Appearance.SYSTEM,
    val haptics: Boolean = true,
    /** The text size of the whole interface, scripture included. */
    val scriptureSize: ScriptureSize = ScriptureSize.MEDIUM,
    /** A passage moves up a level as soon as it is earned, without asking, up to [levelTarget]. */
    val autoLevelUp: Boolean = true,
    /** How far levels rise by themselves; null until the person chooses, [LevelTarget.UNCHOSEN] meanwhile. */
    val levelTarget: LevelTarget? = null,
    /** The tag a swipe on a passage in the list puts on it; null for none. */
    val swipeTagId: String? = null,
    /** The translation a new passage starts in; null follows the phone's language. */
    val defaultTranslationId: String? = null,
    val reminders: Boolean = true,
    /** Reminders come at the time of day the person usually trains. */
    val smartReminderTime: Boolean = true,
    /** The time of day a reminder comes at when [smartReminderTime] is off. */
    val reminderTime: LocalTime = ReminderTimes.FALLBACK,
    val weeklyMetric: WeeklyMetric = WeeklyMetric.VERSES,
    /** The train mode a session starts with; null for the built-in one. */
    val activeTrainModeId: String? = null,
    val developerMode: Boolean = false,
    /** The order of the passage list. */
    val passageListOrder: PassageOrder = PassageOrder.ADDRESS,
    /** What the passage list hides. */
    val passageListFilter: PassageFilter = PassageFilter(),
) {
    /** The name each setting is stored under. Never renamed: stored records and syncs use it. */
    enum class Key(val code: String) {
        LANGUAGE("language"),
        APPEARANCE("appearance"),
        HAPTICS("haptics"),
        SCRIPTURE_SIZE("scripture-size"),
        AUTO_LEVEL_UP("auto-level-up"),
        LEVEL_TARGET("level-target"),
        SWIPE_TAG_ID("swipe-tag-id"),
        DEFAULT_TRANSLATION_ID("default-translation-id"),
        REMINDERS("reminders"),
        SMART_REMINDER_TIME("smart-reminder-time"),
        REMINDER_TIME("reminder-time"),
        WEEKLY_METRIC("weekly-metric"),
        ACTIVE_TRAIN_MODE_ID("active-train-mode-id"),
        DEVELOPER_MODE("developer-mode"),
        PASSAGE_LIST_ORDER("passage-list-order"),
        PASSAGE_LIST_FILTER("passage-list-filter");

        companion object {
            fun of(code: String): Key? = entries.firstOrNull { it.code == code }
        }
    }
}

/** The text size of the whole interface, scripture included. [code] is what is stored; [sp] is the scripture text size at this setting. */
enum class ScriptureSize(val code: String, val sp: Float) {
    SMALL("small", 16f),
    MEDIUM("medium", 19f),
    LARGE("large", 23f);

    companion object {
        fun of(code: String): ScriptureSize? = entries.firstOrNull { it.code == code }
    }
}

/** What the home screen's week graph counts per day. [code] is what is stored. */
enum class WeeklyMetric(val code: String) {
    MINUTES("minutes"),
    SESSIONS("sessions"),
    VERSES("verses");

    companion object {
        fun of(code: String): WeeklyMetric? = entries.firstOrNull { it.code == code }
    }
}
