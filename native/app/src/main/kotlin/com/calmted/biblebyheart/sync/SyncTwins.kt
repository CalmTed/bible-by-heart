package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TagNames
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * Two records that are one thing become one: tags of one shown name, the built-in train modes,
 * and passages of one translation, address and text, unless archived. The one the account had
 * first stays (of two it had, the smaller id), so every phone keeps the same one; the other is
 * deleted with a note of where it went, so its tests count there ([home]). A passage that stays
 * takes the tags of both, the higher level and the earlier dates. Every reference then points where
 * its record went: a passage's tags, a mode's tags, the swipe tag and the chosen mode.
 */
object SyncTwins {
    /** [records] with their twins joined; [synced]: the records the account has. Returns those that changed. */
    fun join(records: Collection<SyncRecord>, synced: Set<SyncKey>, now: Long): List<SyncRecord> {
        val all = LinkedHashMap<SyncKey, SyncRecord>()
        records.forEach { all[it.key] = it }
        unlooped(all)
        twins(all.values).forEach { group ->
            val keeper = group.minWith(compareBy<SyncRecord>({ it.key !in synced }, { it.id }))
            val others = group.filter { it !== keeper }
            all[keeper.key] = if (keeper.part == SyncPart.PASSAGES) passageOfBoth(keeper, others) else keeper
            others.forEach { all[it.key] = it.with(SyncRecord.GONE, goneInto(keeper.id, now)) }
        }
        all.values.toList().forEach { record -> all[record.key] = pointed(record, all) }
        val before = records.associateBy { it.key }
        return all.values.mapNotNull { record ->
            val old = before[record.key]
            when {
                old == null -> null
                old.sameContent(record) -> null
                else -> record.withUpdatedAt(maxOf(now, old.updatedAt + 1))
            }
        }
    }

    /** The id of the record that [key]'s became, following each join; its own id when it stayed. */
    fun home(key: SyncKey, records: Map<SyncKey, SyncRecord>): String = home(key.id) { records[SyncKey(key.part, it)]?.into }

    /**
     * The id of the record that [id]'s became, following each join [into] names; its own id when it
     * stayed. A loop of joins ends where it would come back.
     */
    fun home(id: String, into: (String) -> String?): String {
        var at = id
        val seen = mutableSetOf(at)
        while (true) {
            val next = into(at) ?: return at
            if (!seen.add(next)) return at
            at = next
        }
    }

    /**
     * Records joined into each other in a loop, as when phones apart joined them both ways: the one
     * of the smallest id comes back, so the others' tests count somewhere and the twins are joined anew.
     */
    private fun unlooped(all: MutableMap<SyncKey, SyncRecord>) {
        all.values.toList().forEach { record ->
            val chain = mutableListOf(record.id)
            var into = record.into
            while (into != null && into !in chain) {
                chain += into
                into = all[SyncKey(record.part, into)]?.into
            }
            if (into == null) return@forEach
            val first = chain.drop(chain.indexOf(into)).min()
            val key = SyncKey(record.part, first)
            all[key]?.let { all[key] = it.with(SyncRecord.GONE, JsonNull) }
        }
    }

    /** Live records of one kind and name; an archived passage is the person's past, never a twin. */
    private fun twins(records: Collection<SyncRecord>): List<List<SyncRecord>> {
        val archive = records
            .filter { it.part == SyncPart.TAGS && (it.json["name"] as? JsonString)?.value == Tag.ARCHIVED_NAME }
            .map { it.id }
            .toSet()
        return records.filter { !it.gone && it.ids("tagIds").orEmpty().none(archive::contains) }
            .groupBy { record -> twinKey(record)?.let { record.part to it } }
            .filterKeys { it != null }
            .values
            .filter { it.size > 1 }
    }

    private fun twinKey(record: SyncRecord): String? = when (record.part) {
        SyncPart.TAGS -> (record.json["name"] as? JsonString)?.value?.let(TagNames::matchKey)
        SyncPart.PASSAGES -> (record.json["words"] as? JsonObject)?.let { words ->
            listOf("translationId", "address", "text").joinToString("\n") { Json.encode(sorted(words[it] ?: JsonNull)) }
        }
        SyncPart.TRAIN_MODES -> "built-in".takeIf { record.json["builtIn"] == JsonBoolean(true) }
        SyncPart.SETTINGS, SyncPart.HISTORY -> null
    }

    private fun passageOfBoth(keeper: SyncRecord, others: List<SyncRecord>): SyncRecord {
        val both = listOf(keeper) + others
        val tagIds = both.flatMap { it.ids("tagIds").orEmpty() }.distinct()
        val createdAt = both.mapNotNull { (it.json["createdAt"] as? JsonInteger)?.value }.minOrNull()
        val levels = both.mapNotNull { it.json["levels"] as? JsonObject }
        var joined = keeper.with("tagIds", JsonArray(tagIds.map(::JsonString)))
        if (createdAt != null) joined = joined.with("createdAt", JsonInteger(createdAt))
        if (levels.size == both.size) joined = joined.with("levels", higherLevels(levels))
        return joined
    }

    private fun higherLevels(levels: List<JsonObject>): JsonObject {
        fun number(levels: JsonObject, name: String) = (levels[name] as? JsonInteger)?.value ?: 0
        val level = levels.maxOf { number(it, "level") }
        val maxLevel = levels.maxOf { number(it, "maxLevel") }
        val upAvailable = level < maxLevel && levels.any { it["levelUpAvailable"] == JsonBoolean(true) }
        val reachedAt = sortedMapOf<String, Long>()
        levels.forEach { one ->
            (one["reachedAt"] as? JsonObject)?.members?.forEach { (number, at) ->
                val time = (at as? JsonInteger)?.value ?: return@forEach
                reachedAt[number] = minOf(time, reachedAt[number] ?: time)
            }
        }
        return JsonObject(
            levels.first().members + linkedMapOf(
                "level" to JsonInteger(level),
                "maxLevel" to JsonInteger(maxLevel),
                "levelUpAvailable" to JsonBoolean(upAvailable),
                "reachedAt" to JsonObject(reachedAt.mapValues { JsonInteger(it.value) }),
            ),
        )
    }

    /** [record] with every id it holds pointing where that record went. */
    private fun pointed(record: SyncRecord, all: Map<SyncKey, SyncRecord>): SyncRecord {
        fun ids(member: String, part: SyncPart, record: SyncRecord): SyncRecord {
            val ids = record.ids(member) ?: return record
            val homes = ids.map { home(SyncKey(part, it), all) }.distinct()
            return if (homes == ids) record else record.with(member, JsonArray(homes.map(::JsonString)))
        }
        fun one(part: SyncPart, record: SyncRecord): SyncRecord {
            val id = (record.json["value"] as? JsonString)?.value ?: return record
            val home = home(SyncKey(part, id), all)
            return if (home == id) record else record.with("value", JsonString(home))
        }
        return when (record.part) {
            SyncPart.PASSAGES -> ids("tagIds", SyncPart.TAGS, record)
            SyncPart.TRAIN_MODES -> ids("excludeTagIds", SyncPart.TAGS, ids("includeTagIds", SyncPart.TAGS, record))
            SyncPart.SETTINGS -> when (record.id) {
                SWIPE_TAG_ID -> one(SyncPart.TAGS, record)
                ACTIVE_TRAIN_MODE_ID -> one(SyncPart.TRAIN_MODES, record)
                else -> record
            }
            SyncPart.TAGS, SyncPart.HISTORY -> record
        }
    }

    private fun goneInto(id: String, now: Long): JsonValue =
        JsonObject(linkedMapOf("at" to JsonInteger(now), "into" to JsonString(id)))

    /** A value with its objects' members in name order, so two equal values encode alike. */
    private fun sorted(value: JsonValue): JsonValue = when (value) {
        is JsonObject -> JsonObject(value.members.toSortedMap().mapValues { sorted(it.value) })
        is JsonArray -> JsonArray(value.items.map(::sorted))
        else -> value
    }

    private val SWIPE_TAG_ID = Settings.Key.SWIPE_TAG_ID.code
    private val ACTIVE_TRAIN_MODE_ID = Settings.Key.ACTIVE_TRAIN_MODE_ID.code
}
