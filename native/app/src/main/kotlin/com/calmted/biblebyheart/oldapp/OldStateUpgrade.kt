package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * Brings an old state of any shape the old app wrote (`0.0.4` … `0.1.0`) up to `0.1.1`, one
 * version at a time, the way the old app did on its own start. Each step changes what its version
 * changed and carries the rest as it is. Only what [OldStateConverter] reads is built: fields a
 * later step drops (account, sync, filters added later) are not.
 *
 * Where the old steps lost what a person had, the person's data wins:
 * - a state from before `0.0.7` gets the translations a `0.0.7` install shipped with (ESV as 1,
 *   the Ukrainian name `UCVNTR` as 2), so its passages keep naming them;
 * - `autoIncreeseLevel`, the spelling up to `0.0.8`, is carried as `autoIncreaseLevel`;
 * - a `0.0.7` test with no tries list gets its start and finish as one try.
 */
object OldStateUpgrade {
    const val CURRENT = "0.1.1"

    /** [now] dates the highest level of a passage with no history that shows when it got there. */
    fun toCurrent(state: JsonObject, now: Long): JsonObject {
        var current = state
        while (true) {
            current = when (val version = current["version"]) {
                JsonString(CURRENT) -> return current
                JsonString("0.0.4"), JsonString("0.0.5"), JsonString("0.0.6") -> to007(current)
                JsonString("0.0.7") -> to008(current)
                JsonString("0.0.8") -> to009(current, now)
                JsonString("0.0.9") -> to010(current)
                JsonString("0.1.0") -> to011(current)
                else -> throw OldStateException("state version $version is not one the old app wrote")
            }
        }
    }

    /** `0.0.7` gathered the settings, kept at the top until then, into one object. */
    private fun to007(s: JsonObject): JsonObject {
        val settings = linkedMapOf<String, JsonValue>()
        s.present("langCode")?.takeIf { it != JsonString("") }?.let { settings["langCode"] = it }
        settings["theme"] = s.present("theme")?.takeIf { it != JsonString("") } ?: JsonString("auto")
        settings["hapticsEnabled"] = JsonBoolean(true)
        settings["autoIncreeseLevel"] = JsonBoolean(false)
        settings["leftSwipeTag"] = JsonString(ARCHIVED)
        settings["remindersEnabled"] = JsonBoolean(true)
        settings["remindersSmartTime"] = JsonBoolean(true)
        settings["remindersList"] = JsonArray(emptyList())
        settings["trainModesList"] = JsonArray(emptyList())
        settings["translations"] = JsonArray(
            listOf(
                translation(id = 1, name = "ESV", language = "en"),
                translation(id = 2, name = "UCVNTR", language = "ua"),
            ),
        )
        settings["homeScreenWeeklyMetric"] = JsonString("verses")
        val history = s.list("testsHistory", "state").mapIndexed { i, t ->
            val at = "testsHistory[$i]"
            val test = t.obj(at)
            test.with(
                "triesDuration" to oneTry(test, at),
                "isFinished" to JsonBoolean(true),
            )
        }
        return s.with(
            "version" to JsonString("0.0.7"),
            "settings" to JsonObject(settings),
            "testsHistory" to JsonArray(history),
            "testsActive" to JsonArray(emptyList()),
            "langCode" to null,
            "theme" to null,
            "devMode" to null,
            "chapterNumbering" to null,
            "reminderTimes" to null,
        )
    }

    /** `0.0.8` kept only finished tests, without their question data, and added train modes. */
    private fun to008(s: JsonObject): JsonObject {
        val history = s.list("testsHistory", "state").mapIndexedNotNull { i, t ->
            val at = "testsHistory[$i]"
            val test = t.obj(at)
            if (test.booleanOrNull("isFinished", at) != true) return@mapIndexedNotNull null
            test.with(
                "testData" to JsonObject(emptyMap()),
                "triesDuration" to (test.present("triesDuration") ?: oneTry(test, at)),
            )
        }
        val settings = s.obj("settings", "state")
        val langCode = settings.stringOrNull("langCode", "settings")
        return s.with(
            "version" to JsonString("0.0.8"),
            "lastBackup" to JsonInteger(0),
            "testsHistory" to JsonArray(history),
            "testsActive" to JsonArray(emptyList()),
            "settings" to settings.with(
                "trainModesList" to JsonArray(listOf(defaultTrainMode(langCode))),
                "activeTrainModeId" to JsonInteger(DEFAULT_TRAIN_MODE_ID),
            ),
        )
    }

    /**
     * `0.0.9` wrote history in short keys, dropped the tests of deleted passages, and dated each
     * level a passage reached: level 1 by its creation, a higher one by the test before the first
     * test at that level (by when its first try finished), the highest one by [now] if no test
     * shows it.
     */
    private fun to009(s: JsonObject, now: Long): JsonObject {
        val history = s.list("testsHistory", "state").mapIndexed { i, t -> t.obj("testsHistory[$i]") }
        val byFirstFinish = history.mapIndexedNotNull { i, test -> firstFinish(test, "testsHistory[$i]")?.let { test to it } }
            .sortedBy { it.second }
        val passages = s.list("passages", "state").mapIndexed { i, p ->
            val at = "passages[$i]"
            val passage = p.obj(at)
            val id = passage.long("id", at)
            val created = passage.longOrNull("dateCreated", at)
            val reached = linkedMapOf(1L to (created ?: 0L), 2L to 0L, 3L to 0L, 4L to 0L, 5L to 0L)
            var previousFinish: Long? = null
            byFirstFinish.filter { (test, _) -> test.present("passageId") == JsonInteger(id) }.forEach { (test, finish) ->
                val level = passageLevel(test.present("level"))
                if (reached[level] == 0L) reached[level] = previousFinish ?: finish
                previousFinish = finish
            }
            passage.longOrNull("maxLevel", at)?.let { max ->
                if (max !in reached) throw OldStateException("$at.maxLevel: no level $max")
                // Level 1 belongs to the creation date; with none, the old app left it undated.
                if (reached[max] == 0L && !(max == 1L && created == null)) reached[max] = now
            }
            passage.with("upgradeDates" to JsonObject(reached.entries.associate { (level, time) -> level.toString() to JsonInteger(time) }))
        }
        val passageIds = passages.map { it["id"] }.toSet()
        val kept = history.filterIndexed { i, test ->
            test.booleanOrNull("isFinished", "testsHistory[$i]") == true && test.present("passageId") in passageIds
        }.map { test ->
            val errorType = test.present("errorType")?.takeIf { it != JsonString("") }
            JsonObject(
                linkedMapOf(
                    "i" to test.orNull("id"),
                    "si" to test.orNull("sessionId"),
                    "pi" to test.orNull("passageId"),
                    "td" to test.orNull("triesDuration"),
                    "l" to test.orNull("level"),
                    "en" to test.orNull("errorNumber"),
                    "et" to JsonArray(listOfNotNull(errorType)),
                    "wa" to test.orNull("wrongAddress"),
                    "wp" to test.orNull("wrongPassagesId"),
                    "ww" to test.orNull("wrongWords"),
                ),
            )
        }
        val from = s.obj("settings", "state")
        val settings = linkedMapOf<String, JsonValue>()
        listOf(
            "langCode", "theme", "hapticsEnabled", "leftSwipeTag", "remindersEnabled", "remindersSmartTime",
            "remindersList", "translations", "homeScreenWeeklyMetric", "trainModesList", "activeTrainModeId",
        ).forEach { key -> from.present(key)?.let { settings[key] = it } }
        settings["devModeEnabled"] = JsonBoolean(false)
        (from.present("autoIncreaseLevel") ?: from.present("autoIncreeseLevel"))?.let { settings["autoIncreaseLevel"] = it }
        return s.with(
            "version" to JsonString("0.0.9"),
            "passages" to JsonArray(passages),
            "testsHistory" to JsonArray(kept),
            "testsActive" to JsonArray(emptyList()),
            "settings" to JsonObject(settings),
            "userId" to null,
        )
    }

    /** `0.1.0` changed only the account data, which is not carried over. */
    private fun to010(s: JsonObject): JsonObject =
        s.with("version" to JsonString("0.1.0"), "testsActive" to JsonArray(emptyList()))

    /** `0.1.1` named each translation's text source: before it, only the built-in ESV, always id 1, had one. */
    private fun to011(s: JsonObject): JsonObject {
        val settings = s.obj("settings", "state")
        val translations = settings.list("translations", "settings").mapIndexed { i, t ->
            val at = "translations[$i]"
            val translation = t.obj(at)
            val esv = translation.present("id") == JsonInteger(1) && translation.booleanOrNull("editable", at) != true
            translation.with("sourceId" to if (esv) JsonString("esv") else JsonNull)
        }
        return s.with(
            "version" to JsonString(CURRENT),
            "settings" to settings.with("translations" to JsonArray(translations)),
        )
    }

    private const val ARCHIVED = "Archived"
    private const val DEFAULT_TRAIN_MODE_ID = 3L

    private fun translation(id: Long, name: String, language: String) = JsonObject(
        linkedMapOf(
            "id" to JsonInteger(id),
            "editable" to JsonBoolean(false),
            "name" to JsonString(name),
            "addressLanguage" to JsonString(language),
        ),
    )

    /** The built-in train mode the old app added in `0.0.8`, named as it named it in the person's language. */
    private fun defaultTrainMode(langCode: String?) = JsonObject(
        linkedMapOf(
            "id" to JsonInteger(DEFAULT_TRAIN_MODE_ID),
            "editable" to JsonBoolean(false),
            "name" to JsonString(if (langCode == "ua") "Звичайний режим" else "Default training mode"),
            "enabled" to JsonBoolean(true),
            "length" to JsonInteger(10),
            "translation" to JsonInteger(0),
            "includeTags" to JsonArray(emptyList()),
            "excludeTags" to JsonArray(listOf(JsonString(ARCHIVED))),
            "testAsLevel" to JsonNull,
            "sort" to JsonString("oldestToTrain"),
        ),
    )

    /** A test from before tries were kept: its start and finish as the one try. */
    private fun oneTry(test: JsonObject, at: String): JsonArray =
        JsonArray(listOf(JsonArray(listOf(JsonInteger(test.long("dateStarted", at)), JsonInteger(test.long("dateFinished", at))))))

    /** When the test's first try finished; null for a test with no tries, which dates no level. */
    private fun firstFinish(test: JsonObject, at: String): Long? {
        val first = test.listOrNull("triesDuration", at)?.firstOrNull() ?: return null
        val times = first.list("$at.triesDuration[0]")
        if (times.size != 2) throw OldStateException("$at.triesDuration[0]: a try is a start and a finish")
        return times[1].long("$at.triesDuration[0]")
    }

    /** The passage level a test level trains; the old app took an unknown one as level 1. */
    private fun passageLevel(testLevel: JsonValue?): Long = when ((testLevel as? JsonInteger)?.value) {
        20L, 21L -> 2
        30L -> 3
        40L -> 4
        50L -> 5
        else -> 1
    }

    private fun JsonObject.orNull(key: String): JsonValue = this[key] ?: JsonNull

    /** A copy with [changes] applied in place; a `null` value removes the member. */
    private fun JsonObject.with(vararg changes: Pair<String, JsonValue?>): JsonObject {
        val members = LinkedHashMap(members)
        changes.forEach { (key, value) -> if (value == null) members.remove(key) else members[key] = value }
        return JsonObject(members)
    }
}
