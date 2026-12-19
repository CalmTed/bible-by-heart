package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.suggestions.SuggestedPassage
import com.calmted.biblebyheart.suggestions.SuggestionOrder
import com.calmted.biblebyheart.suggestions.SuggestionTheme
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.translations.ShippedTranslation

/**
 * The suggested passages the onboarding picker offers in [translation], and which of them the
 * person has chosen. They are laid out three ways: [shown], the recommendations, likeliest next
 * choice first; [topics]; and [inBibleOrder]. A passage can be chosen in any of them.
 *
 * The recommendations in sight never move under the finger: a choice changes only the order of
 * those not yet shown, which [showMore] brings in. Topics and Bible order never change with the
 * choices.
 *
 * A topic shows its [TOPIC_PASSAGES] most learned passages until it is opened, then all of them.
 *
 * The passages the person has saved already, [held], are left out wherever the picker's translation
 * is theirs, as saving them again would add nothing; the recommendations follow them, saved in any
 * translation, as they follow the choices. A suggestion that shares verses with a saved or chosen
 * passage is left out too, so the same verses are never offered twice.
 *
 * [shownIds], [chosenIds] and [openedCodes] restore a picker as it was left; ids the translation
 * does not offer, and codes no topic has, are dropped.
 */
class PassagePicker(
    private val suggestions: Suggestions,
    translation: ShippedTranslation,
    shownIds: List<String> = emptyList(),
    chosenIds: Collection<String> = emptyList(),
    openedCodes: Collection<String> = emptyList(),
    private val held: List<Held> = emptyList(),
) {
    var translation: ShippedTranslation = translation
        private set

    private var order = SuggestionOrder(suggestions, translation.language, translation.id)

    /** The suggestions the person has saved in some translation; they lift the recommendations. */
    private val lifting: List<SuggestedPassage> = held.mapNotNullTo(LinkedHashSet()) { it.translationId }.flatMap { id ->
        val saved = savedIn(id)
        suggestions.passages.filter { it.addressIn(id) in saved }
    }.distinctBy { it.id }

    /** Every passage the translation is offered before the choices, by id. */
    private var base: Map<String, SuggestedPassage> = offeredIn(translation)

    /** Every passage the translation is offered now, by id: [base] without those sharing verses with a choice. */
    private var offered: Map<String, SuggestedPassage> = base

    /** The recommendations in sight, top to bottom. */
    var shown: List<SuggestedPassage> = shownIds.distinct().mapNotNull(offered::get)
        private set

    /** The chosen passages, in the order they were chosen. */
    var chosen: List<SuggestedPassage> = chosenIds.distinct().mapNotNull(offered::get)
        private set

    /** Each topic the translation has passages of, in the topics' own order, with them most learned first. */
    var topics: List<Topic> = topicsOf(offered.values)
        private set

    /** Every passage the translation is offered, in the order of its addresses in the Bible. */
    var inBibleOrder: List<SuggestedPassage> = inBibleOrderOf(offered.values)
        private set

    /** The topics opened to all their passages; they stay open in every translation. */
    var opened: Set<SuggestionTheme> = suggestions.themes.filterTo(LinkedHashSet()) { it.code in openedCodes }
        private set

    init {
        applyChoices()
        topUp(BATCH)
    }

    /** The passages of [topic] in sight: its most learned ones, or all of them once it is opened. */
    fun inSight(topic: Topic): List<SuggestedPassage> =
        if (topic.theme in opened) topic.passages else topic.passages.take(TOPIC_PASSAGES)

    /** Whether opening [topic] would bring more of its passages into sight. */
    fun canOpen(topic: Topic): Boolean = topic.theme !in opened && topic.passages.size > TOPIC_PASSAGES

    /** Opens [topic] to all its passages, and returns those that came into sight, in their order. */
    fun open(topic: Topic): List<SuggestedPassage> {
        if (!canOpen(topic)) return emptyList()
        opened = opened + topic.theme
        return topic.passages.drop(TOPIC_PASSAGES)
    }

    /**
     * Whether [showMore] has recommendations left to bring; a passage chosen elsewhere is not
     * one, nor one saved in another translation, which the recommendations follow instead.
     */
    val hasMore: Boolean get() = shown.size + chosen.count { it !in shown } + lifting.count { it.id in offered && it !in shown && it !in chosen } < offered.size

    fun isChosen(passage: SuggestedPassage): Boolean = passage in chosen

    /**
     * Chooses [passage], or lets it go when it is chosen. Returns whether it is chosen now; a
     * passage the translation is not offered is left as it is.
     */
    fun toggle(passage: SuggestedPassage): Boolean {
        if (offered[passage.id] != passage) return false
        chosen = if (passage in chosen) chosen - passage else chosen + passage
        applyChoices()
        return passage in chosen
    }

    /** Brings a few more recommendations into sight, the likeliest next choices first, and returns them. */
    fun showMore(): List<SuggestedPassage> {
        val before = shown.size
        topUp(before + BATCH)
        return shown.drop(before)
    }

    /**
     * Switches to the translation [next]. Every passage reads differently there, so the whole list
     * is laid out again: the chosen passages the translation has stay chosen, at the top, and
     * the likeliest next choices follow, as many as were in sight.
     */
    fun switchTo(next: ShippedTranslation) {
        if (next == translation) return
        val count = shown.size
        translation = next
        order = SuggestionOrder(suggestions, next.language, next.id)
        base = offeredIn(next)
        chosen = chosen.mapNotNull { base[it.id] }
        shown = chosen
        applyChoices()
        topUp(maxOf(count, BATCH))
    }

    /**
     * Lays [offered] out again from [base]: a passage that shares verses with a chosen one is not
     * offered, so it leaves the topics, the Bible order and the recommendations; a chosen passage
     * stays. Unchoosing brings it back, but never into the recommendations in sight.
     */
    private fun applyChoices() {
        val id = translation.id
        val chosenAddresses = chosen.mapNotNull { it.addressIn(id) }
        offered = base.filterValues { passage ->
            passage in chosen || passage.addressIn(id)?.let { address -> chosenAddresses.none { it.sharesVerseWith(address) } } ?: true
        }
        topics = topicsOf(offered.values)
        inBibleOrder = inBibleOrderOf(offered.values)
        shown = shown.filter { it.id in offered }
    }

    /**
     * Fills the recommendations in sight up to [count] passages with the likeliest next choices.
     * A passage chosen elsewhere is not brought in: it is already chosen.
     */
    private fun topUp(count: Int) {
        if (shown.size >= count) return
        val inSight = shown.mapTo(HashSet()) { it.id }
        shown = shown + order.after(chosen + lifting).filter { it.id in offered && it.id !in inSight }.take(count - shown.size)
    }

    /**
     * The passages [translation] is offered, by id, without those that share verses with a passage
     * the person has saved in it: saving one of them already covers it.
     */
    private fun offeredIn(translation: ShippedTranslation): Map<String, SuggestedPassage> {
        val saved = savedIn(translation.id)
        return order.after(emptyList())
            .filter { passage -> passage.addressIn(translation.id)?.let { address -> saved.none { it.sharesVerseWith(address) } } ?: false }
            .associateBy { it.id }
    }

    /** The addresses of the passages the person has saved in the translation [translationId]. */
    private fun savedIn(translationId: String): Set<Address> =
        held.filter { it.translationId == translationId }.mapTo(HashSet()) { it.address }

    /** [passages], in the order of popularity [offered] keeps, grouped by topic. */
    private fun topicsOf(passages: Collection<SuggestedPassage>): List<Topic> {
        val byTheme = passages.groupBy { it.theme }
        return suggestions.themes.mapNotNull { theme -> byTheme[theme]?.let { Topic(theme, it) } }
    }

    private fun inBibleOrderOf(passages: Collection<SuggestedPassage>): List<SuggestedPassage> {
        val id = translation.id
        return passages.sortedBy { it.addressIn(id) }
    }

    /** A passage the person has saved: its translation, null for own text, and its address. */
    data class Held(val translationId: String?, val address: Address)

    /** A topic and its passages, most learned first. */
    data class Topic(val theme: SuggestionTheme, val passages: List<SuggestedPassage>)

    companion object {
        /** How many passages come into sight at a time. */
        const val BATCH = 8

        /** How many passages a topic shows until it is opened. */
        const val TOPIC_PASSAGES = 3
    }
}
