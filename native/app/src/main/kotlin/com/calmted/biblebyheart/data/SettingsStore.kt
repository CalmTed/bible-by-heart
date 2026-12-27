package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalTime
import java.time.format.DateTimeParseException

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
    private val writes: LocalWrites = LocalWrites(),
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
            writes.add()
        }
    }

    /** Each stored setting by its code: its value as JSON text and its `updatedAt`, a newer app's too. */
    fun rows(): Map<String, Row> = storedRows()

    /** Stores the setting [code] as it came from the account, with its own `updatedAt`. */
    fun putSynced(code: String, value: String, updatedAt: Long) {
        val values = ContentValues().apply {
            put("key", code)
            put("value", value)
            put("updated_at", updatedAt)
        }
        db.insertWithOnConflict("settings", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    class Row(val value: String, val updatedAt: Long)

    private fun storedRows(): Map<String, Row> =
        db.rawQuery("SELECT key, value, updated_at FROM settings", null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), Row(cursor.getString(1), cursor.getLong(2))) }
        }

    private fun encode(key: Settings.Key, settings: Settings): JsonValue = when (key) {
        Settings.Key.LANGUAGE -> settings.language?.code.toJson()
        Settings.Key.APPEARANCE -> JsonString(settings.appearance.code)
        Settings.Key.HAPTICS -> JsonBoolean(settings.haptics)
        Settings.Key.SCRIPTURE_SIZE -> JsonString(settings.scriptureSize.code)
        Settings.Key.AUTO_LEVEL_UP -> JsonBoolean(settings.autoLevelUp)
        Settings.Key.LEVEL_TARGET -> settings.levelTarget?.code.toJson()
        Settings.Key.SWIPE_TAG_ID -> settings.swipeTagId.toJson()
        Settings.Key.DEFAULT_TRANSLATION_ID -> settings.defaultTranslationId.toJson()
        Settings.Key.REMINDERS -> JsonBoolean(settings.reminders)
        Settings.Key.SMART_REMINDER_TIME -> JsonBoolean(settings.smartReminderTime)
        Settings.Key.REMINDER_TIME -> JsonString(settings.reminderTime.toString())
        Settings.Key.WEEKLY_METRIC -> JsonString(settings.weeklyMetric.code)
        Settings.Key.ACTIVE_TRAIN_MODE_ID -> settings.activeTrainModeId.toJson()
        Settings.Key.DEVELOPER_MODE -> JsonBoolean(settings.developerMode)
        Settings.Key.PASSAGE_LIST_ORDER -> JsonString(settings.passageListOrder.code)
        Settings.Key.PASSAGE_LIST_FILTER -> encodeFilter(settings.passageListFilter)
    }

    companion object {
        /**
         * Whether this app reads [value] for the setting [code]. A value only a newer app knows, such
         * as a new appearance, is not; a setting this app does not know is kept and skipped, so it is.
         */
        fun readable(code: String, value: JsonValue): Boolean {
            val key = Settings.Key.of(code) ?: return true
            return try {
                decode(key, Settings(), value)
                true
            } catch (e: IllegalStateException) {
                false
            } catch (e: IllegalArgumentException) {
                false
            }
        }

        private fun decode(key: Settings.Key, settings: Settings, value: JsonValue): Settings = when (key) {
            Settings.Key.LANGUAGE -> settings.copy(
                language = value.asStringOrNull()?.let { stored(AppLanguage.of(it), "language $it") },
            )
            Settings.Key.APPEARANCE -> settings.copy(
                appearance = stored(Theme.Appearance.of(value.asString()), "appearance $value"),
            )
            Settings.Key.HAPTICS -> settings.copy(haptics = value.asBoolean())
            Settings.Key.SCRIPTURE_SIZE -> settings.copy(
                scriptureSize = stored(ScriptureSize.of(value.asString()), "scripture size $value"),
            )
            Settings.Key.AUTO_LEVEL_UP -> settings.copy(autoLevelUp = value.asBoolean())
            Settings.Key.LEVEL_TARGET -> settings.copy(
                levelTarget = value.asStringOrNull()?.let { stored(LevelTarget.of(it), "level target $it") },
            )
            Settings.Key.SWIPE_TAG_ID -> settings.copy(swipeTagId = value.asStringOrNull())
            Settings.Key.DEFAULT_TRANSLATION_ID -> settings.copy(defaultTranslationId = value.asStringOrNull())
            Settings.Key.REMINDERS -> settings.copy(reminders = value.asBoolean())
            Settings.Key.SMART_REMINDER_TIME -> settings.copy(smartReminderTime = value.asBoolean())
            Settings.Key.REMINDER_TIME -> settings.copy(
                reminderTime = stored(parseTime(value.asString()), "reminder time $value"),
            )
            Settings.Key.WEEKLY_METRIC -> settings.copy(
                weeklyMetric = stored(WeeklyMetric.of(value.asString()), "weekly metric $value"),
            )
            Settings.Key.ACTIVE_TRAIN_MODE_ID -> settings.copy(activeTrainModeId = value.asStringOrNull())
            Settings.Key.DEVELOPER_MODE -> settings.copy(developerMode = value.asBoolean())
            Settings.Key.PASSAGE_LIST_ORDER -> settings.copy(
                passageListOrder = stored(PassageOrder.of(value.asString()), "passage list order $value"),
            )
            Settings.Key.PASSAGE_LIST_FILTER -> settings.copy(passageListFilter = decodeFilter(value.asObject()))
        }

        private fun parseTime(text: String): LocalTime? = try {
            LocalTime.parse(text)
        } catch (e: DateTimeParseException) {
            null
        }

        /** Sorted, so an unchanged filter encodes to the same text and is not written again. */
        private fun encodeFilter(filter: PassageFilter): JsonValue = JsonObject(
            mapOf(
                LEVEL_RANGE to range(filter.levels),
                TAGS to JsonArray(filter.hiddenTagIds.sorted().map(::JsonString)),
                ARCHIVED to JsonBoolean(filter.hideArchived),
                UNTAGGED to JsonBoolean(filter.hideUntagged),
                TRANSLATIONS to JsonArray(filter.hiddenTranslationIds.sorted().map(::JsonString)),
            ),
        )

        private fun range(range: LevelRange): JsonValue =
            JsonArray(listOf(range.from, range.to).map { JsonInteger(it.number.toLong()) })

        private fun decodeFilter(value: JsonObject): PassageFilter = PassageFilter(
            levels = rangeOf(value),
            hiddenTagIds = value.required(TAGS).asArray().mapTo(HashSet()) { it.asString() },
            hideArchived = value.required(ARCHIVED).asBoolean(),
            hideUntagged = value.required(UNTAGGED).asBoolean(),
            hiddenTranslationIds = value.required(TRANSLATIONS).asArray().mapTo(HashSet()) { it.asString() },
        )

        /**
         * The level range stored in [filter]; for a filter that keeps levels hidden one by one instead,
         * the range around the levels it shows.
         */
        private fun rangeOf(filter: JsonObject): LevelRange {
            val range = filter[LEVEL_RANGE] ?: return LevelRange.around(levelsOf(filter.required(HIDDEN_LEVELS)).toSet())
            val ends = levelsOf(range)
            if (ends.size != 2 || ends[0] > ends[1]) throw StoredDataException("level range $range")
            return LevelRange(ends[0], ends[1])
        }

        private fun levelsOf(value: JsonValue): List<PassageLevel> =
            value.asArray().map { stored(PassageLevel.of(it.asInt()), "level $it") }

        /** The member names of the stored filter. Never renamed: stored records and syncs use them. */
        private const val LEVEL_RANGE = "level-range"
        /**
         * Levels hidden one by one: a filter stored in this shape is still read, never written. Its
         * highest levels hidden one by one, under "max-levels", are left out: the list does not
         * filter by highest level.
         */
        private const val HIDDEN_LEVELS = "levels"
        private const val TAGS = "tags"
        private const val ARCHIVED = "archived"
        private const val UNTAGGED = "untagged"
        private const val TRANSLATIONS = "translations"
    }
}
