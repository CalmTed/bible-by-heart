package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/**
 * The tags the passage editor puts on its passage: the saved tags [chosenIds] and the tags
 * [newNames] typed in the editor, which become tags only once the passage is saved, so a passage
 * left unsaved leaves no tag behind. [archive] is the archive put on (true) or taken off (false)
 * by the person; null leaves it as [chosenIds] hold it.
 */
data class TagChoice(
    val chosenIds: List<String> = emptyList(),
    val newNames: List<String> = emptyList(),
    val archive: Boolean? = null,
) {
    /** Whether the passage is archived as chosen: [archive], else whether [chosenIds] hold an archive tag among [tags]. */
    fun archived(tags: List<Tag>): Boolean =
        archive ?: chosenIds.any { id -> tags.any { it.id == id && it.name == Tag.ARCHIVED_NAME } }

    /** The passage archived, or taken out of the archive when not [on]; no change at all when [chosenIds] already hold it so. */
    fun archivedAs(on: Boolean, tags: List<Tag>): TagChoice =
        copy(archive = null).let { if (it.archived(tags) == on) it else it.copy(archive = on) }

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
        val name = cleanName(typed) ?: return this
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
     * passage. A tag of the same name made meanwhile is taken instead of a second one; the archive
     * is put on or taken off as [archive] says. Disk work: run it through [Storage], inside the
     * passage's transaction.
     */
    fun save(parts: Storage.Parts, newId: () -> String = RecordId::random): List<String> {
        val tags = parts.tags.all()
        val kept = chosenIds.filter { id -> tags.any { it.id == id } }
        val made = newNames.map { name ->
            tags.firstOrNull { it.name.equals(name, ignoreCase = true) && it.name != Tag.ARCHIVED_NAME }?.id
                ?: parts.tags.save(Tag(newId(), 0, name = name)).id
        }
        val archived = archive?.let { archived(parts, kept, it, newId) } ?: kept
        return (archived + made).distinct()
    }

    companion object {
        /** The longest tag name, in characters. */
        const val MAX_NAME = 20

        /**
         * The name a typed tag gets: trimmed and cut to [MAX_NAME]; null when that leaves nothing or
         * the archive's name, as the archive is not a tag the person names.
         */
        fun cleanName(typed: String): String? {
            val trimmed = typed.trim()
            // The cut never splits a character made of two UTF-16 units.
            val end = if (trimmed.length > MAX_NAME && trimmed[MAX_NAME - 1].isHighSurrogate()) MAX_NAME - 1 else MAX_NAME
            val name = trimmed.take(end).trim()
            return name.takeUnless { it.isEmpty() || it.equals(Tag.ARCHIVED_NAME, ignoreCase = true) }
        }

        /**
         * [tagIds] with the archive tag put on, made when there is none, or with every archive tag
         * taken off when not [on], as two phones may each have made one. Disk work: run it through
         * [Storage], inside the passage's transaction.
         */
        fun archived(parts: Storage.Parts, tagIds: List<String>, on: Boolean, newId: () -> String = RecordId::random): List<String> {
            val archives = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.map { it.id }
            return when {
                !on -> tagIds - archives.toSet()
                tagIds.any { it in archives } -> tagIds
                else -> tagIds + (archives.firstOrNull() ?: parts.tags.save(Tag(newId(), 0, name = Tag.ARCHIVED_NAME)).id)
            }
        }

        /**
         * The saved tags the passage editor offers: those at least one of the saved [passages]
         * carries, so a tag no passage carries any longer is not offered again. Such a tag stays
         * saved: typing its name puts it back on, and it may still be the swipe tag.
         */
        fun carried(tags: List<Tag>, passages: List<Passage>): List<Tag> {
            val used = passages.filter { !it.deleted }.flatMapTo(HashSet()) { it.tagIds }
            return tags.filter { it.id in used }
        }

        /** [carried] for what [parts] hold. Disk work: run it through [Storage]. */
        fun carried(parts: Storage.Parts): List<Tag> = carried(parts.tags.all(), parts.passages.all())

        /** The tags a person picks from: every saved one but the archive. */
        private fun offerable(tags: List<Tag>): List<Tag> = tags.filter { !it.deleted && it.name != Tag.ARCHIVED_NAME }
    }
}
