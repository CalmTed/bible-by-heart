package com.calmted.biblebyheart.data

import java.util.Locale

/**
 * The one rule for the name a tag shows: its stored name, except the built-in «Selected» tag,
 * which shows in the interface's language ([selectedName]) until it is renamed. It is known by
 * the name it was made with, in either interface language. Every place that reads tags for a
 * screen, or matches a typed name to a tag, goes through here.
 */
object TagNames {
    /** The names the built-in tag is made with, in every interface language; never changed, stored tags carry them. */
    private val MADE_NAMES = setOf("Selected", "Обрані")

    /** [tag] as screens show it. */
    fun shown(tag: Tag, selectedName: String): Tag =
        if (tag.name in MADE_NAMES && tag.name != selectedName) tag.copy(name = selectedName) else tag

    /** [tags] as screens show them. */
    fun shown(tags: List<Tag>, selectedName: String): List<Tag> = tags.map { shown(it, selectedName) }

    /** A typed tag [name] as it is matched and saved: the built-in tag's name in any language is its name now. */
    fun typed(name: String, selectedName: String): String =
        if (MADE_NAMES.any { it.equals(name, ignoreCase = true) }) selectedName else name

    /** What two tags of one shown name share, as a typed name is matched: case aside, the built-in tag one name in any language. */
    fun matchKey(name: String): String = typed(name, MADE_NAMES.first()).lowercase(Locale.ROOT)
}
