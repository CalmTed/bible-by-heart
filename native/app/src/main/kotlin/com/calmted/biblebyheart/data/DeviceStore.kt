package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.sync.SyncChoice
import java.time.LocalDate

/**
 * What this device knows about its own copy of the state, never synced: one row per fact. Disk
 * work: run it on the [TaskExecutor], through [Storage].
 */
class DeviceStore internal constructor(private val db: SQLiteDatabase) {
    /** When the old app's data was moved over, or found absent; null while that is still to do. */
    fun oldAppMovedAt(): Long? = time(OLD_APP_MOVED_AT)

    fun setOldAppMovedAt(at: Long) = setTime(OLD_APP_MOVED_AT, at)

    /**
     * When the old app's daily copy was last changed, if only that copy could be moved; null when
     * its latest data was moved, or nothing was.
     */
    fun oldAppCopiedAt(): Long? = time(OLD_APP_COPIED_AT)

    fun setOldAppCopiedAt(at: Long) = setTime(OLD_APP_COPIED_AT, at)

    /** When the person went on from the note about the old app's daily copy; null while it is unseen. */
    fun copyNoteSeenAt(): Long? = time(COPY_NOTE_SEEN_AT)

    fun setCopyNoteSeenAt(at: Long) = setTime(COPY_NOTE_SEEN_AT, at)

    /** When the person answered the request to allow notifications, after a finished session; null until then. */
    fun notificationsAskedAt(): Long? = time(NOTIFICATIONS_ASKED_AT)

    fun setNotificationsAskedAt(at: Long) = setTime(NOTIFICATIONS_ASKED_AT, at)

    /** The session whose finish screen asked how far levels rise by themselves; null until one did. */
    fun levelTargetAskedIn(): String? = text(LEVEL_TARGET_ASKED_IN)

    fun setLevelTargetAskedIn(sessionId: String) = setText(LEVEL_TARGET_ASKED_IN, sessionId)

    /** When the built-in «Selected» tag was made on this device; null until the first start made it. */
    fun selectedTagMadeAt(): Long? = time(SELECTED_TAG_MADE_AT)

    fun setSelectedTagMadeAt(at: Long) = setTime(SELECTED_TAG_MADE_AT, at)

    /** Forgets when «Selected» was made, so it is made again, as on a new phone. */
    fun forgetSelectedTag() {
        db.delete("device", "key = ?", arrayOf(SELECTED_TAG_MADE_AT))
    }

    /** The time zone the history's day totals are counted in; null until they are first counted. */
    fun historyDaysZone(): String? = text(HISTORY_DAYS_ZONE)

    fun setHistoryDaysZone(zoneId: String) = setText(HISTORY_DAYS_ZONE, zoneId)

    /** Forgets the zone of the day totals, so they are counted anew when next read. */
    fun forgetHistoryDaysZone() {
        db.delete("device", "key = ?", arrayOf(HISTORY_DAYS_ZONE))
    }

    /** The signed-in session as the account's vault sealed it; null when signed out. */
    fun accountSession(): String? = text(ACCOUNT_SESSION)

    /** Stores the sealed session, or removes it when [sealed] is null. */
    fun setAccountSession(sealed: String?) {
        if (sealed == null) {
            db.delete("device", "key = ?", arrayOf(ACCOUNT_SESSION))
        } else {
            setText(ACCOUNT_SESSION, sealed)
        }
    }

    /** The last answer of bbh-api with the messages for home, as it came; null until one came. */
    fun homeMessages(): String? = text(HOME_MESSAGES)

    fun setHomeMessages(json: String) = setText(HOME_MESSAGES, json)

    /** The ids of the messages for home the person closed, as a JSON list; null until one was closed. */
    fun closedMessages(): String? = text(CLOSED_MESSAGES)

    fun setClosedMessages(json: String) = setText(CLOSED_MESSAGES, json)

    /** Whether the person agreed to sync with the signed-in account; null until asked. */
    fun syncChoice(): SyncChoice? = text(SYNC_CHOICE)?.let { code ->
        SyncChoice.entries.firstOrNull { it.code == code } ?: throw StoredDataException("unreadable $SYNC_CHOICE: $code")
    }

    fun setSyncChoice(choice: SyncChoice) = setText(SYNC_CHOICE, choice.code)

    /** When the phone last synced with the signed-in account to the end; null until it did. */
    fun syncedAt(): Long? = time(SYNCED_AT)

    fun setSyncedAt(at: Long) = setTime(SYNCED_AT, at)

    /** Forgets when the phone last synced: what a sync brings has to come again. */
    fun forgetSyncedAt() {
        db.delete("device", "key = ?", arrayOf(SYNCED_AT))
    }

    /** Forgets the choice and time of sync: they belong to the account signed in, asked again after the next sign-in. */
    fun forgetSync() {
        db.delete("device", "key IN (?, ?)", arrayOf(SYNC_CHOICE, SYNCED_AT))
    }

    /** The first UTC day whose anonymous statistics are not sent yet; null while they are off, as at first. */
    fun statisticsFrom(): LocalDate? = time(STATISTICS_FROM)?.let(LocalDate::ofEpochDay)

    fun setStatisticsFrom(day: LocalDate?) {
        if (day == null) {
            db.delete("device", "key = ?", arrayOf(STATISTICS_FROM))
        } else {
            setTime(STATISTICS_FROM, day.toEpochDay())
        }
    }

    private fun time(key: String): Long? {
        val text = text(key) ?: return null
        return text.toLongOrNull() ?: throw StoredDataException("unreadable $key: $text")
    }

    private fun text(key: String): String? =
        db.rawQuery("SELECT value FROM device WHERE key = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun setTime(key: String, at: Long) = setText(key, at.toString())

    private fun setText(key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("device", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private companion object {
        // Never renamed: a device that has moved its old data keeps these rows.
        const val OLD_APP_MOVED_AT = "old-app-moved-at"
        const val OLD_APP_COPIED_AT = "old-app-copied-at"
        const val COPY_NOTE_SEEN_AT = "copy-note-seen-at"
        const val NOTIFICATIONS_ASKED_AT = "notifications-asked-at"
        const val LEVEL_TARGET_ASKED_IN = "level-target-asked-in"
        const val ACCOUNT_SESSION = "account-session"
        const val SELECTED_TAG_MADE_AT = "selected-tag-made-at"
        const val HISTORY_DAYS_ZONE = "history-days-zone"
        const val HOME_MESSAGES = "home-messages"
        const val CLOSED_MESSAGES = "closed-messages"
        const val SYNC_CHOICE = "sync-choice"
        const val SYNCED_AT = "synced-at"
        const val STATISTICS_FROM = "statistics-from"
    }
}
