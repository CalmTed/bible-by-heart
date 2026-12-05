package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation
import com.calmted.biblebyheart.data.Passage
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
    /** The card shows the whole text, not only its first line. */
    val wholeText: Boolean,
    val level: PassageLevel,
    val maxLevel: PassageLevel,
    val createdAt: Long,
    /** When the passage was last trained; null for never. */
    val trainedAt: Long?,
)

/** The saved passages, and the order the person chose for the list. */
data class SavedPassages(val passages: List<ListedPassage>, val order: PassageOrder)

/** What the passage list shows: the saved passages, their order, and which ones a search finds. */
object PassageList {
    /**
     * The saved passages as the list shows them, in the order of their addresses from the end of
     * the Bible back to its start. A passage's book is named in its translation's language, or in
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
        val namedLanguages = namedTranslations.associate { it.id to it.bookNames }
        return passages.sortedByDescending { it.address }.map { passage ->
            val translationId = passage.translationId
            val language = translationId?.let { ShippedTranslations.of(it)?.language ?: namedLanguages[it] }
                ?: interfaceLanguage
            ListedPassage(
                id = passage.id,
                address = passage.address,
                title = passage.address.format(language),
                interfaceTitle = passage.address.format(interfaceLanguage),
                text = passage.text.ifEmpty { translationId?.let { keptText(it, passage.address) }.orEmpty() },
                tagNames = passage.tagIds.mapNotNull(tagNames::get),
                wholeText = passage.collapsed,
                level = passage.level,
                maxLevel = passage.maxLevel,
                createdAt = passage.createdAt,
                trainedAt = trainedAt(passage.id),
            )
        }
    }

    /**
     * [items] in [order]: by address from the end of the Bible back to its start; by level or
     * highest level, highest first; newest first; or the longest untrained first, those never
     * trained before all others. Passages equal in [order] keep the order of their addresses.
     */
    fun sorted(items: List<ListedPassage>, order: PassageOrder): List<ListedPassage> {
        val byAddress = items.sortedByDescending { it.address }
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
     * Reads the saved passages from [parts] as [items] lists them, with the list order from the
     * settings. Disk work: run it through [Storage].
     */
    fun load(parts: Storage.Parts, interfaceLanguage: BookNameLanguage): SavedPassages {
        val trained = parts.history.lastTrainedAt()
        val passages = items(
            parts.passages.all(), parts.tags.all(), parts.namedTranslations.all(), interfaceLanguage,
            parts.passageTexts::get, trained::get,
        )
        return SavedPassages(passages, parts.settings.read().passageListOrder)
    }

    /** Stores [order] as the list order. Disk work: run it through [Storage]. */
    fun chooseOrder(parts: Storage.Parts, order: PassageOrder) {
        parts.inTransaction { parts.settings.save(parts.settings.read().copy(passageListOrder = order)) }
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
}
