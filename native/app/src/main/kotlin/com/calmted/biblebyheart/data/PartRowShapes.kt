package com.calmted.biblebyheart.data

import android.content.ContentValues
import com.calmted.biblebyheart.address.Address

/** The rows of passages, tags and train modes, column by column as [AppSchema] makes them. */
internal object PartRowShapes {
    val passages = PartRows<Passage>(
        id = { it.id },
        live = { passage, updatedAt -> passage.copy(updatedAt = updatedAt, deleted = false, joinedInto = null) },
        write = { passage ->
            ContentValues().apply {
                putRecord(passage.id, passage.updatedAt, passage.deleted, passage.joinedInto)
                put("created_at", passage.createdAt)
                put("translation_id", passage.translationId)
                put("book", passage.address.book)
                put("start_chapter", passage.address.startChapter)
                put("start_verse", passage.address.startVerse)
                put("end_chapter", passage.address.endChapter)
                put("end_verse", passage.address.endVerse)
                put("text", passage.text)
                put("tag_ids", IdList.join(passage.tagIds))
                put("level", passage.level.number)
                put("max_level", passage.maxLevel.number)
                put("level_up_available", passage.levelUpAvailable)
                PassageLevel.entries.forEach { put(reachedAtColumn(it), passage.levelReachedAt[it]) }
                put("repeat_every_days", passage.repeatEveryDays)
                put("repeat_reminder_on", passage.repeatReminderOn)
                put("collapsed", passage.collapsed)
                put("own_text", passage.ownText)
            }
        },
        read = { row ->
            val id = row.string("id")
            Passage(
                id = id,
                updatedAt = row.long("updated_at"),
                deleted = row.boolean("deleted"),
                joinedInto = row.stringOrNull("joined_into"),
                createdAt = row.long("created_at"),
                translationId = row.stringOrNull("translation_id"),
                address = try {
                    Address(
                        book = row.int("book"),
                        startChapter = row.int("start_chapter"),
                        startVerse = row.int("start_verse"),
                        endChapter = row.intOrNull("end_chapter"),
                        endVerse = row.intOrNull("end_verse"),
                    )
                } catch (e: IllegalArgumentException) {
                    throw StoredDataException("passage $id has no valid address: ${e.message}")
                },
                text = row.string("text"),
                tagIds = IdList.split(row.string("tag_ids")),
                level = level(row.int("level"), "level of passage $id"),
                maxLevel = level(row.int("max_level"), "highest level of passage $id"),
                levelUpAvailable = row.boolean("level_up_available"),
                levelReachedAt = PassageLevel.entries
                    .mapNotNull { level -> row.longOrNull(reachedAtColumn(level))?.let { level to it } }
                    .toMap(),
                repeatEveryDays = row.intOrNull("repeat_every_days"),
                repeatReminderOn = row.boolean("repeat_reminder_on"),
                collapsed = row.boolean("collapsed"),
                ownText = row.boolean("own_text"),
            )
        },
    )

    val tags = PartRows<Tag>(
        id = { it.id },
        live = { tag, updatedAt -> tag.copy(updatedAt = updatedAt, deleted = false, joinedInto = null) },
        write = { tag ->
            ContentValues().apply {
                putRecord(tag.id, tag.updatedAt, tag.deleted, tag.joinedInto)
                put("name", tag.name)
            }
        },
        read = { row ->
            Tag(
                id = row.string("id"),
                updatedAt = row.long("updated_at"),
                deleted = row.boolean("deleted"),
                joinedInto = row.stringOrNull("joined_into"),
                name = row.string("name"),
            )
        },
    )

    val trainModes = PartRows<TrainMode>(
        id = { it.id },
        live = { mode, updatedAt -> mode.copy(updatedAt = updatedAt, deleted = false, joinedInto = null) },
        write = { mode ->
            ContentValues().apply {
                putRecord(mode.id, mode.updatedAt, mode.deleted, mode.joinedInto)
                put("name", mode.name)
                put("built_in", mode.builtIn)
                put("enabled", mode.enabled)
                put("session_length", mode.sessionLength)
                put("translation_id", mode.translationId)
                put("include_tag_ids", IdList.join(mode.includeTagIds))
                put("exclude_tag_ids", IdList.join(mode.excludeTagIds))
                put("test_as_level", mode.testAsLevel?.number)
                put("passage_order", mode.order.code)
            }
        },
        read = { row ->
            val id = row.string("id")
            TrainMode(
                id = id,
                updatedAt = row.long("updated_at"),
                deleted = row.boolean("deleted"),
                joinedInto = row.stringOrNull("joined_into"),
                name = row.string("name"),
                builtIn = row.boolean("built_in"),
                enabled = row.boolean("enabled"),
                sessionLength = row.intOrNull("session_length"),
                translationId = row.stringOrNull("translation_id"),
                includeTagIds = IdList.split(row.string("include_tag_ids")),
                excludeTagIds = IdList.split(row.string("exclude_tag_ids")),
                testAsLevel = row.intOrNull("test_as_level")?.let { level(it, "test level of train mode $id") },
                order = stored(PassageOrder.of(row.string("passage_order")), "order of train mode $id"),
            )
        },
    )

    private fun reachedAtColumn(level: PassageLevel) = "level_${level.number}_reached_at"

    private fun level(number: Int, what: String) = stored(PassageLevel.of(number), what)

    private fun ContentValues.putRecord(id: String, updatedAt: Long, deleted: Boolean, joinedInto: String?) {
        put("id", id)
        put("updated_at", updatedAt)
        put("deleted", deleted)
        put("joined_into", joinedInto)
    }
}
