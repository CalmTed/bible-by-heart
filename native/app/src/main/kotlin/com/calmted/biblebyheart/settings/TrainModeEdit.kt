package com.calmted.biblebyheart.settings

import android.content.Context
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.Edited
import com.calmted.biblebyheart.data.LiveTags
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TagNames
import com.calmted.biblebyheart.data.TrainMode

/** What the train mode editor stores, and the rules its choices follow. */
object TrainModeEdit {
    /** The longest name a mode keeps. */
    const val NAME_MAX = 20

    private const val MIN_LENGTH = 5
    private const val MAX_LENGTH = 19

    /** The session lengths offered: null for every passage, else a number of tests. */
    val LENGTHS: List<Int?> = listOf<Int?>(null) + (MIN_LENGTH..MAX_LENGTH).toList()

    /** The levels a mode can test at: null for each passage's own level, else one level for all. */
    val LEVELS: List<PassageLevel?> = listOf<PassageLevel?>(null) + PassageLevel.entries

    /** A mode that ships with the app can be changed but not deleted. */
    fun canDelete(mode: TrainMode): Boolean = !mode.builtIn

    /** A session length as the editor shows it. */
    fun lengthLabel(context: Context, length: Int?): String =
        length?.toString() ?: context.getString(R.string.settings_train_mode_length_all)

    /** A tested level as the editor shows it. */
    fun levelLabel(context: Context, level: PassageLevel?): String =
        level?.let { context.getString(R.string.passage_list_level, it.number) }
            ?: context.getString(R.string.settings_train_mode_level_own)

    /**
     * Includes the tag [tagId] in [mode], or leaves it out again when it is included already. A tag
     * is never included and left out at once, so including it takes it off the left-out list.
     */
    fun toggleInclude(mode: TrainMode, tagId: String): TrainMode =
        if (tagId in mode.includeTagIds) {
            mode.copy(includeTagIds = mode.includeTagIds - tagId)
        } else {
            mode.copy(includeTagIds = mode.includeTagIds + tagId, excludeTagIds = mode.excludeTagIds - tagId)
        }

    /** Leaves the tag [tagId] out of [mode], or takes it back off the left-out list; a tag is never both included and left out. */
    fun toggleExclude(mode: TrainMode, tagId: String): TrainMode =
        if (tagId in mode.excludeTagIds) {
            mode.copy(excludeTagIds = mode.excludeTagIds - tagId)
        } else {
            mode.copy(excludeTagIds = mode.excludeTagIds + tagId, includeTagIds = mode.includeTagIds - tagId)
        }

    /**
     * The tags the editor offers for [mode]: the [live] ones ([LiveTags]) and those [mode] already
     * includes or leaves out among [tags], so a tag no passage carries any longer can still be
     * taken off it. Never the archive. Pure, so it is tested without a database.
     */
    fun offered(mode: TrainMode, tags: List<Tag>, live: List<Tag>): List<Tag> {
        val liveIds = live.mapTo(HashSet()) { it.id }
        return tags.filter {
            !it.deleted && it.name != Tag.ARCHIVED_NAME &&
                (it.id in liveIds || it.id in mode.includeTagIds || it.id in mode.excludeTagIds)
        }
    }

    /**
     * The mode [id] as stored, with the tags a person can pick from, the built-in one named
     * [selectedName]; null when there is none. Disk work: run it through [Storage].
     */
    fun load(parts: Storage.Parts, id: String, selectedName: String): Loaded? {
        val mode = parts.trainModes.get(id) ?: return null
        return Loaded(mode, offered(mode, TagNames.shown(parts.tags.all(), selectedName), LiveTags.of(parts, selectedName)))
    }

    /**
     * Stores what the editor changed since it [opened] the mode, as [edited], on the mode as it is
     * stored now ([onto]); a mode deleted meanwhile stays deleted. Disk work: run it through [Storage].
     */
    fun save(parts: Storage.Parts, opened: TrainMode, edited: TrainMode): TrainMode? = parts.inTransaction {
        parts.trainModes.get(edited.id)?.let { parts.trainModes.save(onto(opened, edited, it)) }
    }

    /**
     * [stored] with what the editor changed since it [opened] the mode, as [edited] (see [Edited]). A
     * tag is never included and left out at once: the list the editor changed keeps it.
     */
    fun onto(opened: TrainMode, edited: TrainMode, stored: TrainMode): TrainMode {
        val include = Edited.ids(opened.includeTagIds, edited.includeTagIds, stored.includeTagIds)
        val exclude = Edited.ids(opened.excludeTagIds, edited.excludeTagIds, stored.excludeTagIds)
        val includeChanged = edited.includeTagIds != opened.includeTagIds
        return stored.copy(
            name = Edited.value(opened.name, edited.name, stored.name),
            enabled = Edited.value(opened.enabled, edited.enabled, stored.enabled),
            sessionLength = Edited.value(opened.sessionLength, edited.sessionLength, stored.sessionLength),
            translationId = Edited.value(opened.translationId, edited.translationId, stored.translationId),
            includeTagIds = if (includeChanged) include else include - exclude.toSet(),
            excludeTagIds = if (includeChanged) exclude - include.toSet() else exclude,
            testAsLevel = Edited.value(opened.testAsLevel, edited.testAsLevel, stored.testAsLevel),
            order = Edited.value(opened.order, edited.order, stored.order),
        )
    }

    /** Deletes [mode] unless it ships with the app; returns whether it was deleted. Disk work: run it through [Storage]. */
    fun delete(parts: Storage.Parts, mode: TrainMode): Boolean = canDelete(mode) && parts.trainModes.delete(mode.id)

    /** A stored mode and the tags the editor offers for it. */
    data class Loaded(val mode: TrainMode, val tags: List<Tag>)
}
