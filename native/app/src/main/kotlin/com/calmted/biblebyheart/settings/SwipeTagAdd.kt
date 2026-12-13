package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TagNames
import com.calmted.biblebyheart.passages.TagChoice

/** A tag typed in settings to be the swipe tag: the tag of its name, made unless one is saved already. */
object SwipeTagAdd {
    /** The id the swipe tag becomes, and the tag to save first; [tag] is null when a saved tag of that name is used. */
    data class Made(val id: String, val tag: Tag?)

    /**
     * The swipe tag [typed] makes; null when the name is blank or the archive's. A saved tag of the
     * same name, in any case, is used instead of a second one; names are matched as [TagNames]
     * shows them, the built-in tag named [selectedName].
     */
    fun made(tags: List<Tag>, typed: String, selectedName: String, newId: () -> String = RecordId::random): Made? {
        val name = TagNames.typed(TagChoice.cleanName(typed) ?: return null, selectedName)
        TagNames.shown(tags, selectedName).firstOrNull { !it.deleted && it.name != Tag.ARCHIVED_NAME && it.name.equals(name, ignoreCase = true) }
            ?.let { return Made(it.id, null) }
        val tag = Tag(newId(), 0, name = name)
        return Made(tag.id, tag)
    }

    /**
     * Saves the tag [typed] makes, if any, and sets it as the swipe tag, in one transaction; returns
     * whether it was set. Disk work: run it through [Storage].
     */
    fun add(parts: Storage.Parts, typed: String, selectedName: String, newId: () -> String = RecordId::random): Boolean = parts.inTransaction {
        val made = made(parts.tags.all(), typed, selectedName, newId) ?: return@inTransaction false
        made.tag?.let { parts.tags.save(it) }
        SettingsPage.change(parts) { it.copy(swipeTagId = made.id) }
        true
    }
}
