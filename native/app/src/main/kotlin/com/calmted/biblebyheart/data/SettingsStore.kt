package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The settings, one row per setting: its [Settings.Key] code, its value as JSON text and its own
 * `updatedAt`. Disk work: run it on the [TaskExecutor], through [Storage].
 *
 * A row whose key this app version does not know (a setting from a newer version, synced in) is
 * kept and skipped.
 */
class SettingsStore internal constructor(
    private val db: SQLiteDatabase,
    private val clock: () -> Long,
) {
    /** The stored settings; a setting never stored has its default. */
    fun read(): Settings =
        storedRows().entries.fold(Settings()) { settings, (code, row) ->
            val key = Settings.Key.of(code) ?: return@fold settings
            try {
                decode(key, settings, Json.decode(row.value))
            } catch (e: JsonException) {
                throw StoredDataException("setting $code is not JSON: ${e.message}")
            }
        }

    /**
     * Stores [settings]. Only the settings whose value changed are written, each with a new
     * `updatedAt`, so a change to one setting on another phone is not overwritten by this one.
     */
    fun save(settings: Settings) = db.inTransaction {
        val stored = storedRows()
        val defaults = Settings()
        val now = clock()
        for (key in Settings.Key.entries) {
            val value = Json.encode(encode(key, settings))
            val row = stored[key.code]
            val current = row?.value ?: Json.encode(encode(key, defaults))
            if (value == current) continue
            val values = ContentValues().apply {
                put("key", key.code)
                put("value", value)
                put("updated_at", if (row != null && row.updatedAt >= now) row.updatedAt + 1 else now)
            }
            db.insertWithOnConflict("settings", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private class Row(val value: String, val updatedAt: Long)

    private fun storedRows(): Map<String, Row> =
        db.rawQuery("SELECT key, value, updated_at FROM settings", null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), Row(cursor.getString(1), cursor.getLong(2))) }
        }

    private fun encode(key: Settings.Key, settings: Settings): JsonValue = when (key) {
        Settings.Key.LANGUAGE -> settings.language?.code.toJson()
        Settings.Key.APPEARANCE -> JsonString(settings.appearance.code)
        Settings.Key.HAPTICS -> JsonBoolean(settings.haptics)
        Settings.Key.AUTO_LEVEL_UP -> JsonBoolean(settings.autoLevelUp)
        Settings.Key.SWIPE_TAG_ID -> settings.swipeTagId.toJson()
        Settings.Key.REMINDERS -> JsonBoolean(settings.reminders)
        Settings.Key.SMART_REMINDER_TIME -> JsonBoolean(settings.smartReminderTime)
        Settings.Key.WEEKLY_METRIC -> JsonString(settings.weeklyMetric.code)
        Settings.Key.ACTIVE_TRAIN_MODE_ID -> settings.activeTrainModeId.toJson()
        Settings.Key.DEVELOPER_MODE -> JsonBoolean(settings.developerMode)
        Settings.Key.PASSAGE_LIST_ORDER -> JsonString(settings.passageListOrder.code)
    }

    private fun decode(key: Settings.Key, settings: Settings, value: JsonValue): Settings = when (key) {
        Settings.Key.LANGUAGE -> settings.copy(
            language = value.asStringOrNull()?.let { stored(AppLanguage.of(it), "language $it") },
        )
        Settings.Key.APPEARANCE -> settings.copy(
            appearance = stored(Theme.Appearance.of(value.asString()), "appearance $value"),
        )
        Settings.Key.HAPTICS -> settings.copy(haptics = value.asBoolean())
        Settings.Key.AUTO_LEVEL_UP -> settings.copy(autoLevelUp = value.asBoolean())
        Settings.Key.SWIPE_TAG_ID -> settings.copy(swipeTagId = value.asStringOrNull())
        Settings.Key.REMINDERS -> settings.copy(reminders = value.asBoolean())
        Settings.Key.SMART_REMINDER_TIME -> settings.copy(smartReminderTime = value.asBoolean())
        Settings.Key.WEEKLY_METRIC -> settings.copy(
            weeklyMetric = stored(WeeklyMetric.of(value.asString()), "weekly metric $value"),
        )
        Settings.Key.ACTIVE_TRAIN_MODE_ID -> settings.copy(activeTrainModeId = value.asStringOrNull())
        Settings.Key.DEVELOPER_MODE -> settings.copy(developerMode = value.asBoolean())
        Settings.Key.PASSAGE_LIST_ORDER -> settings.copy(
            passageListOrder = stored(PassageOrder.of(value.asString()), "passage list order $value"),
        )
    }
}
