package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/**
 * The tags the passage editor puts on its passage: the saved tags [chosenIds] and the tags
 * [newNames] typed in the editor, which become tags only once the passage is saved, so a passage
 * left unsaved leaves no tag behind.
 */
data class TagChoice(
    val chosenIds: List<String> = emptyList(),
    val newNames: List<String> = emptyList(),
) {
    /** One chip of the editor's tags: a saved tag by [id], or a new one with none yet. */
    data class Offered(val id: String?, val name: String, val chosen: Boolean)

    /** The saved tag [id] put on the passage, or taken off when it was on. */
    fun switched(id: String): TagChoice =
        copy(chosenIds = if (id in chosenIds) chosenIds - id else chosenIds + id)

    /** The new tag [name] taken off again; it was never saved, so it is gone. */
    fun dropped(name: String): TagChoice = copy(newNames = newNames - name)

    /**
     * The tag typed as [typed] put on the passage: trimmed and cut to [MAX_NAME]; a saved tag
     * of that name, in any case, is chosen instead of making a second one. A blank name or the
     * archive's changes nothing: archiving is not a tag the person picks.
     */
    fun typed(typed: String, tags: List<Tag>): TagChoice {
        val trimmed = typed.trim()
        // The cut never splits a character made of two UTF-16 units.
        val end = if (trimmed.length > MAX_NAME && trimmed[MAX_NAME - 1].isHighSurrogate()) MAX_NAME - 1 else MAX_NAME
        val name = trimmed.take(end).trim()
        if (name.isEmpty() || name.equals(Tag.ARCHIVED_NAME, ignoreCase = true)) return this
        val saved = offerable(tags).firstOrNull { it.name.equals(name, ignoreCase = true) }
        return when {
            saved != null -> if (saved.id in chosenIds) this else copy(chosenIds = chosenIds + saved.id)
            newNames.any { it.equals(name, ignoreCase = true) } -> this
            else -> copy(newNames = newNames + name)
        }
    }

    /**
     * The chips for [tags]: every saved tag in the order it was made, then the new ones, so a
     * chip stays where it is when it is tapped. A chosen tag that is no longer saved is left out.
     */
    fun offered(tags: List<Tag>): List<Offered> =
        offerable(tags).map { Offered(it.id, it.name, it.id in chosenIds) } + newNames.map { Offered(null, it, true) }

    /**
     * The ids of the tags to put on the passage, the new ones saved now, as part of saving the
     * passage. A tag of the same name made meanwhile is taken instead of a second one. Disk work:
     * run it through [Storage], inside the passage's transaction.
     */
    fun save(parts: Storage.Parts, newId: () -> String = RecordId::random): List<String> {
        val tags = parts.tags.all()
        val kept = chosenIds.filter { id -> tags.any { it.id == id } }
        val made = newNames.map { name ->
            tags.firstOrNull { it.name.equals(name, ignoreCase = true) && it.name != Tag.ARCHIVED_NAME }?.id
                ?: parts.tags.save(Tag(newId(), 0, name = name)).id
        }
        return (kept + made).distinct()
    }

    companion object {
        /** The longest tag name, in characters. */
        const val MAX_NAME = 20

        /** The tags a person picks from: every saved one but the archive. */
        private fun offerable(tags: List<Tag>): List<Tag> = tags.filter { !it.deleted && it.name != Tag.ARCHIVED_NAME }
    }
}
