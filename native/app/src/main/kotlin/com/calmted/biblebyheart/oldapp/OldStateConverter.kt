package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestErrorKind
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The old app's records, turned into the app's own: every record gets a fresh random id, and
 * every reference between them (a passage's tags, a test's passage and session, a train mode's
 * translation) points to the new ids.
 *
 * [namedTranslations] are the old translations with no text source: ones the person named, and
 * the old built-in name that had none. Passages and train modes refer to them by their new id.
 * A translation with a text source is referred to by that source's id (`esv`, `ukr-turk`, …).
 */
data class OldAppData(
    val passages: List<Passage>,
    val tags: List<Tag>,
    val trainModes: List<TrainMode>,
    val settings: Settings,
    val history: List<HistoryEntry>,
    val namedTranslations: List<NamedTranslation>,
)

/** A translation the old app listed without a text source. [addressLanguage] is the old code: `en`, `ua` or `ru`. */
data class NamedTranslation(val id: String, val name: String, val addressLanguage: String)

/** An old state that cannot be converted; [message] names the record and what is wrong, for a report. */
class OldStateException(message: String) : IllegalStateException(message)

/**
 * Converts an old state of shape `0.1.1` (the `rawData` of the old app's `data` row). Pure: it
 * reads only [state] and makes ids with [newId], so it runs anywhere and twice gives the same
 * records but for the ids. Any record it cannot read stops it with an [OldStateException]:
 * a record is never dropped or guessed at.
 *
 * Not carried over: the unfinished training session (`testsActive`), the passage-list filters
 * and sort, the stats range, reminder times, and fields the old app never read.
 */
object OldStateConverter {
    const val VERSION = "0.1.1"

    /** [now] stamps the records that hold no time of their own (tags, train modes, settings). */
    fun convert(state: JsonObject, now: Long, newId: () -> String = RecordId::random): OldAppData {
        val version = state["version"]
        if (version != JsonString(VERSION)) throw OldStateException("state version $version, expected $VERSION")
        return Conversion(state, now, newId).run()
    }

    private class Conversion(private val state: JsonObject, private val now: Long, private val newId: () -> String) {
        private val settingsJson = state.obj("settings", "state")
        private val tagIds = LinkedHashMap<String, String>()
        private val passageIds = HashMap<Long, String>()
        private val sessionIds = HashMap<Long, String>()
        private val translationIds = HashMap<Long, String>()
        private val namedTranslations = mutableListOf<NamedTranslation>()

        fun run(): OldAppData {
            readTranslations()
            val passagesJson = state.list("passages", "state")
            passagesJson.forEachIndexed { i, p ->
                val id = p.obj("passages[$i]").long("id", "passages[$i]")
                if (passageIds.put(id, newId()) != null) throw OldStateException("passages[$i]: passage id $id appears twice")
            }
            val passages = passagesJson.mapIndexed { i, p -> passage(p.obj("passages[$i]"), "passages[$i]") }
            val modes = settingsJson.list("trainModesList", "settings").mapIndexed { i, m ->
                val mode = m.obj("trainModesList[$i]")
                mode.long("id", "trainModesList[$i]") to trainMode(mode, "trainModesList[$i]")
            }
            modes.groupBy { it.first }.filterValues { it.size > 1 }.keys.firstOrNull()?.let {
                throw OldStateException("trainModesList: train mode id $it appears twice")
            }
            val trainModes = modes.map { it.second }
            val settings = settings(modes.associate { (oldId, mode) -> oldId to mode.id })
            val history = state.list("testsHistory", "state").mapIndexed { i, t ->
                historyEntry(t.obj("testsHistory[$i]"), "testsHistory[$i]")
            }
            val tags = tagIds.map { (name, id) -> Tag(id = id, updatedAt = now, name = name) }
            return OldAppData(passages, tags, trainModes, settings, history, namedTranslations.toList())
        }

        private fun readTranslations() {
            settingsJson.list("translations", "settings").forEachIndexed { i, t ->
                val at = "translations[$i]"
                val translation = t.obj(at)
                val oldId = translation.long("id", at)
                val sourceId = translation.stringOrNull("sourceId", at)
                val id = sourceId ?: newId().also {
                    namedTranslations += NamedTranslation(
                        id = it,
                        name = translation.string("name", at),
                        addressLanguage = translation.string("addressLanguage", at),
                    )
                }
                if (translationIds.put(oldId, id) != null) throw OldStateException("$at: translation id $oldId appears twice")
            }
        }

        /** The new id of an old translation id; null for none, and for one no longer listed, which the old app shows as none. */
        private fun translationId(old: Long?): String? = old?.let { translationIds[it] }

        private fun tagId(name: String): String = tagIds.getOrPut(name) { newId() }

        private fun tagIds(names: List<JsonValue>, at: String): List<String> =
            names.mapIndexed { i, n -> n.string("$at[$i]") }.filter { it.isNotEmpty() }.distinct().map(::tagId)

        /** A passage deleted since keeps its history: its tests point to one id made for it. */
        private fun passageId(old: Long): String = passageIds.getOrPut(old) { newId() }

        private fun passage(p: JsonObject, at: String): Passage {
            val createdAt = p.longOrNull("dateCreated", at) ?: 0
            val upgradeDates = p.objOrNull("upgradeDates", at)
            return Passage(
                id = passageId(p.long("id", at)),
                updatedAt = maxOf(createdAt, p.longOrNull("dateEdited", at) ?: 0),
                createdAt = createdAt,
                translationId = translationId(p.longOrNull("verseTranslation", at)),
                address = address(p.obj("address", at), "$at.address"),
                text = p.string("verseText", at),
                tagIds = tagIds(p.listOrNull("tags", at).orEmpty(), "$at.tags"),
                level = level(p.longOrNull("selectedLevel", at), "$at.selectedLevel") ?: PassageLevel.ONE,
                maxLevel = level(p.longOrNull("maxLevel", at), "$at.maxLevel") ?: PassageLevel.ONE,
                levelUpAvailable = p.booleanOrNull("isNewLevelAwalible", at) ?: false,
                levelReachedAt = PassageLevel.entries.mapNotNull { level ->
                    upgradeDates?.longOrNull(level.number.toString(), "$at.upgradeDates")?.takeIf { it > 0 }?.let { level to it }
                }.toMap(),
                repeatEveryDays = p.longOrNull("minIntervalDaysNum", at)?.let { int(it, "$at.minIntervalDaysNum") },
                repeatReminderOn = p.booleanOrNull("isReminderOn", at) ?: false,
                collapsed = p.booleanOrNull("isCollapsed", at) ?: false,
            )
        }

        private fun trainMode(m: JsonObject, at: String): TrainMode = TrainMode(
            id = newId(),
            updatedAt = now,
            name = m.string("name", at),
            builtIn = !(m.booleanOrNull("editable", at) ?: true),
            enabled = m.booleanOrNull("enabled", at) ?: true,
            sessionLength = sessionLength(m["length"], "$at.length"),
            translationId = m.longOrNull("translation", at)?.takeIf { it != 0L }.let(::translationId),
            includeTagIds = tagIds(m.listOrNull("includeTags", at).orEmpty(), "$at.includeTags"),
            excludeTagIds = tagIds(m.listOrNull("excludeTags", at).orEmpty(), "$at.excludeTags"),
            testAsLevel = level(m.longOrNull("testAsLevel", at), "$at.testAsLevel"),
            order = m.stringOrNull("sort", at)?.let { order(it, "$at.sort") } ?: PassageOrder.OLDEST_TRAINED,
        )

        /**
         * The old length: a number until the person edits it, then a string (`"5"` … `"19"`, or
         * `"Infinity"`). `Infinity` and any falsy value mean every passage the mode takes.
         */
        private fun sessionLength(value: JsonValue?, at: String): Int? = when (value) {
            null, JsonNull, JsonString(""), JsonString("Infinity") -> null
            is JsonInteger -> int(value.value, at).takeIf { it > 0 }
            is JsonString -> value.value.toIntOrNull()?.takeIf { it > 0 }
                ?: throw OldStateException("$at: not a length: ${value.value}")
            else -> throw OldStateException("$at: not a length: $value")
        }

        private fun order(code: String, at: String): PassageOrder = when (code) {
            "address" -> PassageOrder.ADDRESS
            "resentlyCreated" -> PassageOrder.RECENTLY_CREATED
            "oldestToTrain" -> PassageOrder.OLDEST_TRAINED
            "selectedLevel" -> PassageOrder.LEVEL
            "maxLevel" -> PassageOrder.MAX_LEVEL
            else -> throw OldStateException("$at: unknown order $code")
        }

        private fun settings(trainModeIds: Map<Long, String>): Settings {
            val s = settingsJson
            val at = "settings"
            val defaults = Settings()
            return Settings(
                language = when (s.stringOrNull("langCode", at)) {
                    "en" -> AppLanguage.ENGLISH
                    "ua" -> AppLanguage.UKRAINIAN
                    else -> null
                },
                appearance = when (s.stringOrNull("theme", at)) {
                    "dark" -> Theme.Appearance.DARK
                    "light" -> Theme.Appearance.LIGHT
                    else -> Theme.Appearance.SYSTEM
                },
                haptics = s.booleanOrNull("hapticsEnabled", at) ?: defaults.haptics,
                autoLevelUp = s.booleanOrNull("autoIncreaseLevel", at) ?: defaults.autoLevelUp,
                swipeTagId = s.stringOrNull("leftSwipeTag", at)?.takeIf { it.isNotEmpty() }?.let(::tagId),
                reminders = s.booleanOrNull("remindersEnabled", at) ?: defaults.reminders,
                smartReminderTime = s.booleanOrNull("remindersSmartTime", at) ?: defaults.smartReminderTime,
                weeklyMetric = s.stringOrNull("homeScreenWeeklyMetric", at)?.let(WeeklyMetric::of) ?: defaults.weeklyMetric,
                activeTrainModeId = s.longOrNull("activeTrainModeId", at)?.let { trainModeIds[it] },
                developerMode = s.booleanOrNull("devModeEnabled", at) ?: defaults.developerMode,
            )
        }

        private fun historyEntry(t: JsonObject, at: String): HistoryEntry {
            val tries = t.list("td", at).mapIndexed { i, pair ->
                val times = pair.list("$at.td[$i]")
                if (times.size != 2) throw OldStateException("$at.td[$i]: a try is a start and a finish")
                TestTry(times[0].long("$at.td[$i]"), times[1].long("$at.td[$i]"))
            }
            if (tries.isEmpty()) throw OldStateException("$at: a test with no tries")
            val levelCode = t.long("l", at)
            return HistoryEntry(
                id = newId(),
                createdAt = tries.last().finishedAt,
                sessionId = sessionIds.getOrPut(t.long("si", at)) { newId() },
                passageId = passageId(t.long("pi", at)),
                level = TestLevel.entries.firstOrNull { it.code.toLong() == levelCode }
                    ?: throw OldStateException("$at: unknown test level $levelCode"),
                tries = tries,
                question = question(t.objOrNull("d", at) ?: JsonObject(emptyMap()), "$at.d"),
                errorCount = t.longOrNull("en", at)?.let { int(it, "$at.en") } ?: 0,
                errorKinds = t.listOrNull("et", at).orEmpty().mapIndexed { i, kind -> errorKind(kind.string("$at.et[$i]"), "$at.et[$i]") },
                wrongAddresses = t.listOrNull("wa", at).orEmpty().mapIndexed { i, a -> address(a.obj("$at.wa[$i]"), "$at.wa[$i]") },
                wrongPassageIds = t.listOrNull("wp", at).orEmpty().mapIndexed { i, p -> passageId(p.long("$at.wp[$i]")) },
                wrongWords = t.listOrNull("ww", at).orEmpty().mapIndexed { i, w ->
                    val pair = w.list("$at.ww[$i]")
                    if (pair.size != 2) throw OldStateException("$at.ww[$i]: a wrong word is an index and a text")
                    WrongWord(int(pair[0].long("$at.ww[$i]"), "$at.ww[$i]"), pair[1].string("$at.ww[$i]"))
                },
            )
        }

        private fun question(d: JsonObject, at: String): TestQuestion {
            val range = d.listOrNull("sentenceRange", at)
            return TestQuestion(
                addressOptions = d.listOrNull("addressOptions", at).orEmpty().mapIndexed { i, a ->
                    address(a.obj("$at.addressOptions[$i]"), "$at.addressOptions[$i]")
                },
                passageOptionIds = d.listOrNull("passagesOptions", at).orEmpty().mapIndexed { i, p ->
                    passageId(p.obj("$at.passagesOptions[$i]").long("id", "$at.passagesOptions[$i]"))
                },
                missingWords = d.listOrNull("missingWords", at).orEmpty().mapIndexed { i, w -> int(w.long("$at.missingWords[$i]"), "$at.missingWords[$i]") },
                showsAddress = d.booleanOrNull("showAddressOrFirstWords", at),
                // The old range is [from, to) over the sentences, and an empty list means the whole passage.
                sentences = when (range?.size) {
                    null, 0 -> null
                    2 -> int(range[0].long(at), at) until int(range[1].long(at), at)
                    else -> throw OldStateException("$at.sentenceRange: not a range")
                },
            )
        }

        private fun errorKind(code: String, at: String): TestErrorKind = when (code) {
            "wrongAddressToVerse" -> TestErrorKind.WRONG_ADDRESS_FOR_TEXT
            "wrongVerseToAddress" -> TestErrorKind.WRONG_TEXT_FOR_ADDRESS
            "wrongWord" -> TestErrorKind.WRONG_WORD
            "wrongFirstWord" -> TestErrorKind.WRONG_FIRST_WORD
            "moreThenOneCharacter" -> TestErrorKind.MORE_THAN_ONE_CHARACTER
            "downgrading" -> TestErrorKind.LEVEL_DOWN
            "other" -> TestErrorKind.OTHER
            else -> throw OldStateException("$at: unknown error type $code")
        }
    }

    /**
     * An old address: 0-based chapters and verses. A missing end means one verse, and so does an
     * end equal to the start, which older passages store.
     */
    internal fun address(a: JsonObject, at: String): Address {
        val book = int(a.long("bookIndex", at), at)
        val startChapter = int(a.long("startChapterNum", at), at) + 1
        val startVerse = int(a.long("startVerseNum", at), at) + 1
        val endChapter = a.longOrNull("endChapterNum", at)?.let { int(it, at) + 1 }
        val endVerse = a.longOrNull("endVerseNum", at)?.let { int(it, at) + 1 }
        val single = endChapter == startChapter && endVerse == startVerse
        return try {
            if (single) Address(book, startChapter, startVerse) else Address(book, startChapter, startVerse, endChapter, endVerse)
        } catch (e: IllegalArgumentException) {
            throw OldStateException("$at: ${e.message}")
        }
    }

    private fun level(number: Long?, at: String): PassageLevel? =
        number?.let { n -> PassageLevel.entries.firstOrNull { it.number.toLong() == n } ?: throw OldStateException("$at: no level $n") }

    private fun int(value: Long, at: String): Int =
        if (value in Int.MIN_VALUE..Int.MAX_VALUE) value.toInt() else throw OldStateException("$at: too large: $value")

    // Reading the old JSON, each kind checked; `at` names the place for the report.

    private fun JsonValue.obj(at: String): JsonObject = this as? JsonObject ?: throw OldStateException("$at: not an object")

    private fun JsonValue.list(at: String): List<JsonValue> = (this as? JsonArray)?.items ?: throw OldStateException("$at: not a list")

    private fun JsonValue.long(at: String): Long = (this as? JsonInteger)?.value ?: throw OldStateException("$at: not a whole number: $this")

    private fun JsonValue.string(at: String): String = (this as? JsonString)?.value ?: throw OldStateException("$at: not a text: $this")

    private fun JsonObject.present(key: String): JsonValue? = this[key]?.takeIf { it != JsonNull }

    private fun JsonObject.need(key: String, at: String): JsonValue = present(key) ?: throw OldStateException("$at: no $key")

    private fun JsonObject.obj(key: String, at: String): JsonObject = need(key, at).obj("$at.$key")

    private fun JsonObject.objOrNull(key: String, at: String): JsonObject? = present(key)?.obj("$at.$key")

    private fun JsonObject.list(key: String, at: String): List<JsonValue> = need(key, at).list("$at.$key")

    private fun JsonObject.listOrNull(key: String, at: String): List<JsonValue>? = present(key)?.list("$at.$key")

    private fun JsonObject.long(key: String, at: String): Long = need(key, at).long("$at.$key")

    private fun JsonObject.longOrNull(key: String, at: String): Long? = present(key)?.long("$at.$key")

    private fun JsonObject.string(key: String, at: String): String = need(key, at).string("$at.$key")

    private fun JsonObject.stringOrNull(key: String, at: String): String? = present(key)?.string("$at.$key")

    private fun JsonObject.booleanOrNull(key: String, at: String): Boolean? =
        present(key)?.let { (it as? JsonBoolean)?.value ?: throw OldStateException("$at.$key: not true or false: $it") }
}
