package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.translations.ShippedTranslations

/** A saved passage as the passage list shows it and searches it. */
data class ListedPassage(
    val id: String,
    val address: Address,
    /** The address with the book named in the language of the passage's translation. */
    val title: String,
    /** The address with the book named in the interface language, which a search also finds. */
    val interfaceTitle: String,
    /** The passage's text; empty while none is on the device. */
    val text: String,
    val tagNames: List<String>,
    /** The ids of the tags the passage carries, the archive tag left out. */
    val tagIds: List<String>,
    /** The passage carries the archive tag. */
    val archived: Boolean,
    val translationId: String?,
    /** The card shows the whole text, not only its first line. */
    val wholeText: Boolean,
    val level: PassageLevel,
    val maxLevel: PassageLevel,
    val createdAt: Long,
    /** When the passage was last trained; null for never. */
    val trainedAt: Long?,
)

/**
 * The saved passages, the order and the filter the person chose for the list, what the filter
 * offers, and the tag a swipe puts on a passage or takes off it; null for the archive.
 */
data class SavedPassages(
    val passages: List<ListedPassage>,
    val order: PassageOrder,
    val filter: PassageFilter,
    val choices: FilterChoices,
    val swipeTag: Tag? = null,
)

/** A change a swipe makes to a saved passage. */
sealed interface PassageChange {
    /** Puts the tag [tagId] on the passage, or takes it off when not [on]. */
    data class Tagged(val tagId: String, val on: Boolean) : PassageChange

    /** Archives the passage, or takes it out of the archive when not [on]. */
    data class Archived(val on: Boolean) : PassageChange

    /** Deletes the passage; its history stays. */
    data object Removed : PassageChange
}

/** A tag or translation the filter offers to hide, by [id], with its [name]. */
data class FilterChoice(val id: String, val name: String)

/** What the filter offers to hide besides the levels. */
data class FilterChoices(
    /** Some passage is archived. */
    val archived: Boolean,
    val tags: List<FilterChoice>,
    /** Some passages carry tags and some carry none, so hiding the untagged ones separates something. */
    val untagged: Boolean,
    val translations: List<FilterChoice>,
)

/** Why passages are not in the list, in the order the list names them. */
enum class HideReason { SEARCH, ARCHIVED, UNTAGGED, TAGS, LEVEL, TRANSLATION }

/** The passages the list shows, how many it hides and every reason that hides one. */
data class ShownPassages(val shown: List<ListedPassage>, val hidden: Int, val reasons: List<HideReason>)

/** What the passage list shows: the saved passages, their order, and which ones a search finds. */
object PassageList {
    /**
     * The saved passages as the list shows them, in the order of their addresses from the start of
     * the Bible to its end. A passage's book is named in its translation's language, or in
     * [interfaceLanguage] when it has no translation; a passage that keeps no text of its own
     * shows the text [keptText] has for its address. Tags that are not among [tags] are left out.
     * [trainedAt] tells when a passage was last trained, by its id.
     */
    fun items(
        passages: List<Passage>,
        tags: List<Tag>,
        namedTranslations: List<NamedTranslation>,
        interfaceLanguage: BookNameLanguage,
        keptText: (translationId: String, address: Address) -> String?,
        trainedAt: (id: String) -> Long? = { null },
    ): List<ListedPassage> {
        val tagNames = tags.associate { it.id to it.name }
        val archiveTagIds = tags.filter { it.name == Tag.ARCHIVED_NAME }.mapTo(HashSet()) { it.id }
        val namedLanguages = namedTranslations.associate { it.id to it.bookNames }
        return passages.sortedBy { it.address }.map { passage ->
            val translationId = passage.translationId
            val language = languageOf(translationId, namedLanguages, interfaceLanguage)
            ListedPassage(
                id = passage.id,
                address = passage.address,
                title = passage.address.format(language),
                interfaceTitle = passage.address.format(interfaceLanguage),
                text = passage.text.ifEmpty { translationId?.let { keptText(it, passage.address) }.orEmpty() },
                tagNames = passage.tagIds.mapNotNull(tagNames::get),
                tagIds = passage.tagIds.filter { it in tagNames && it !in archiveTagIds },
                archived = passage.tagIds.any { it in archiveTagIds },
                translationId = translationId,
                wholeText = passage.collapsed,
                level = passage.level,
                maxLevel = passage.maxLevel,
                createdAt = passage.createdAt,
                trainedAt = trainedAt(passage.id),
            )
        }
    }

    /**
     * The language a passage in the translation [translationId] names its books in: a shipped
     * translation's, a named translation's from [namedLanguages], or [interfaceLanguage] for own
     * text or a translation neither knows.
     */
    fun languageOf(
        translationId: String?,
        namedLanguages: Map<String, BookNameLanguage>,
        interfaceLanguage: BookNameLanguage,
    ): BookNameLanguage = translationId?.let { ShippedTranslations.of(it)?.language ?: namedLanguages[it] } ?: interfaceLanguage

    /**
     * [items] in [order]: by address from the start of the Bible to its end; by level or
     * highest level, highest first; newest first; or the longest untrained first, those never
     * trained before all others. Passages equal in [order] keep the order of their addresses.
     */
    fun sorted(items: List<ListedPassage>, order: PassageOrder): List<ListedPassage> {
        val byAddress = items.sortedBy { it.address }
        return when (order) {
            PassageOrder.ADDRESS -> byAddress
            PassageOrder.LEVEL -> byAddress.sortedByDescending { it.level.number }
            PassageOrder.MAX_LEVEL -> byAddress.sortedByDescending { it.maxLevel.number }
            PassageOrder.RECENTLY_CREATED -> byAddress.sortedByDescending { it.createdAt }
            PassageOrder.OLDEST_TRAINED -> byAddress.sortedWith(compareBy(nullsFirst()) { it.trainedAt })
        }
    }

    /**
     * The passages of [items] whose address, text or a tag holds [query], in any case, in the
     * order of [items]; all of them while the query is empty.
     */
    fun search(items: List<ListedPassage>, query: String): List<ListedPassage> {
        if (query.isEmpty()) return items
        return items.filter { item ->
            item.title.contains(query, ignoreCase = true) ||
                item.interfaceTitle.contains(query, ignoreCase = true) ||
                item.text.contains(query, ignoreCase = true) ||
                item.tagNames.any { it.contains(query, ignoreCase = true) }
        }
    }

    /**
     * The passages of [items] that [query] finds (see [search]) and [filter] does not hide, in the
     * order of [items], with how many are left out and every reason that leaves one out.
     */
    fun show(items: List<ListedPassage>, filter: PassageFilter, query: String): ShownPassages {
        val found = search(items, query).mapTo(HashSet()) { it.id }
        val reasons = sortedSetOf<HideReason>()
        val shown = items.filter { item ->
            val hiddenBy = reasons(item, filter)
            val isFound = item.id in found
            if (!isFound) reasons += HideReason.SEARCH
            reasons += hiddenBy
            isFound && hiddenBy.isEmpty()
        }
        return ShownPassages(shown, items.size - shown.size, reasons.toList())
    }

    /** Every reason [filter] hides [item] for; none when it is shown. */
    fun reasons(item: ListedPassage, filter: PassageFilter): Set<HideReason> = buildSet {
        if (filter.hideArchived && item.archived) add(HideReason.ARCHIVED)
        if (filter.hideUntagged && !item.archived && item.tagIds.isEmpty()) add(HideReason.UNTAGGED)
        if (item.tagIds.any { it in filter.hiddenTagIds }) add(HideReason.TAGS)
        if (item.level !in filter.levels) add(HideReason.LEVEL)
        if (item.translationId != null && item.translationId in filter.hiddenTranslationIds) add(HideReason.TRANSLATION)
    }

    /**
     * What [filter] offers to hide among [items]: the archive, when a passage is archived; the
     * [tags] some passage carries or [filter] hides, by name; the untagged passages, when some
     * carry tags and some do not, or [filter] hides them; and the translations some passage is in or [filter] hides, in
     * the order of [ShippedTranslations.ALL] with the [namedTranslations] before the Russian
     * one, which is always last.
     */
    fun choices(
        items: List<ListedPassage>,
        filter: PassageFilter,
        tags: List<Tag>,
        namedTranslations: List<NamedTranslation>,
    ): FilterChoices {
        val carried = items.flatMapTo(HashSet()) { it.tagIds } + filter.hiddenTagIds
        val tagChoices = tags.filter { !it.deleted && it.name != Tag.ARCHIVED_NAME && it.id in carried }
            .map { FilterChoice(it.id, it.name) }
            .sortedBy { it.name.lowercase() }
        val used = items.mapNotNullTo(HashSet()) { it.translationId } + filter.hiddenTranslationIds
        val shipped = ShippedTranslations.ALL.filter { it.id in used }.map { FilterChoice(it.id, it.name) }
        val named = namedTranslations.filter { !it.deleted && it.id in used }.map { FilterChoice(it.id, it.name) }
        val (russian, others) = shipped.partition { ShippedTranslations.of(it.id)?.language == BookNameLanguage.RUSSIAN }
        return FilterChoices(
            archived = items.any { it.archived },
            tags = tagChoices,
            untagged = filter.hideUntagged ||
                items.any { !it.archived && it.tagIds.isEmpty() } && items.any { it.archived || it.tagIds.isNotEmpty() },
            translations = others + named + russian,
        )
    }

    /**
     * The tag a swipe puts on a passage: the live tag [swipeTagId] names among [tags], unless it is
     * an archive tag; null, for the archive, when there is none.
     */
    fun swipeTag(tags: List<Tag>, swipeTagId: String?): Tag? =
        tags.firstOrNull { it.id == swipeTagId && !it.deleted && it.name != Tag.ARCHIVED_NAME }

    /**
     * [item] as the list shows it after [change]: with the tag [tag] on or off, archived or not.
     * A removed passage is not shown at all, so [PassageChange.Removed] leaves [item] as it is.
     */
    fun changed(item: ListedPassage, change: PassageChange, tag: Tag?): ListedPassage = when (change) {
        is PassageChange.Archived -> item.copy(
            archived = change.on,
            tagNames = when {
                !change.on -> item.tagNames - Tag.ARCHIVED_NAME
                Tag.ARCHIVED_NAME in item.tagNames -> item.tagNames
                else -> item.tagNames + Tag.ARCHIVED_NAME
            },
        )
        is PassageChange.Tagged -> {
            val name = tag?.takeIf { it.id == change.tagId }?.name
            if (change.on) {
                item.copy(
                    tagIds = if (change.tagId in item.tagIds) item.tagIds else item.tagIds + change.tagId,
                    tagNames = if (name == null || name in item.tagNames) item.tagNames else item.tagNames + name,
                )
            } else {
                item.copy(tagIds = item.tagIds - change.tagId, tagNames = if (name == null) item.tagNames else item.tagNames - name)
            }
        }
        PassageChange.Removed -> item
    }

    /**
     * The passages the list shows after a fresh read [fresh], as stored: the [pending] changes
     * not stored yet are made again on top, in order, and a whole-text choice still being stored
     * (in [storingWholeText]) keeps the one [shown] now.
     */
    fun refreshed(
        fresh: List<ListedPassage>,
        shown: List<ListedPassage>,
        pending: List<Pair<String, PassageChange>>,
        storingWholeText: Set<String>,
        tag: Tag?,
    ): List<ListedPassage> {
        val wholeNow = shown.associate { it.id to it.wholeText }
        val stored = fresh.map { item ->
            if (item.id in storingWholeText) item.copy(wholeText = wholeNow[item.id] ?: item.wholeText) else item
        }
        return pending.fold(stored) { passages, (id, change) ->
            if (change == PassageChange.Removed) {
                passages.filter { it.id != id }
            } else {
                passages.map { if (it.id == id) changed(it, change, tag) else it }
            }
        }
    }

    /**
     * Reads the saved passages from [parts] as [items] lists them, with the list order from the
     * settings. Disk work: run it through [Storage].
     */
    fun load(parts: Storage.Parts, interfaceLanguage: BookNameLanguage): SavedPassages {
        val trained = parts.history.lastTrainedAt()
        val tags = parts.tags.all()
        val namedTranslations = parts.namedTranslations.all()
        val passages = items(
            parts.passages.all(), tags, namedTranslations, interfaceLanguage, parts.passageTexts::get, trained::get,
        )
        val settings = parts.settings.read()
        val filter = settings.passageListFilter
        return SavedPassages(
            passages, settings.passageListOrder, filter, choices(passages, filter, tags, namedTranslations),
            swipeTag(tags, settings.swipeTagId),
        )
    }

    /** Stores [order] as the list order. Disk work: run it through [Storage]. */
    fun chooseOrder(parts: Storage.Parts, order: PassageOrder) {
        parts.inTransaction { parts.settings.save(parts.settings.read().copy(passageListOrder = order)) }
    }

    /** Stores [filter] as what the list hides. Disk work: run it through [Storage]. */
    fun chooseFilter(parts: Storage.Parts, filter: PassageFilter) {
        parts.inTransaction { parts.settings.save(parts.settings.read().copy(passageListFilter = filter)) }
    }

    /**
     * Stores whether the card of the passage [id] shows its whole text; a passage that is gone is
     * left gone. Disk work: run it through [Storage].
     */
    fun showWholeText(parts: Storage.Parts, id: String, whole: Boolean) {
        parts.inTransaction {
            val passage = parts.passages.get(id)
            if (passage != null && passage.collapsed != whole) parts.passages.save(passage.copy(collapsed = whole))
        }
    }

    /**
     * Makes [change] to the passage [id], archiving as [TagChoice.archived] does. A tag that is
     * gone is not put on, and a passage that is gone is left gone. Disk work: run it through [Storage].
     */
    fun change(parts: Storage.Parts, id: String, change: PassageChange) {
        parts.inTransaction {
            val passage = parts.passages.get(id) ?: return@inTransaction
            val tagIds = when (change) {
                PassageChange.Removed -> {
                    parts.passages.delete(id)
                    return@inTransaction
                }
                is PassageChange.Tagged -> when {
                    !change.on -> passage.tagIds - change.tagId
                    change.tagId in passage.tagIds || parts.tags.get(change.tagId) == null -> passage.tagIds
                    else -> passage.tagIds + change.tagId
                }
                is PassageChange.Archived -> TagChoice.archived(parts, passage.tagIds, change.on)
            }
            if (tagIds != passage.tagIds) parts.passages.save(passage.copy(tagIds = tagIds))
        }
    }
}
