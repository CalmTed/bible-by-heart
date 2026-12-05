package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.suggestions.SuggestedPassage
import com.calmted.biblebyheart.suggestions.SuggestionOrder
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.translations.ShippedTranslation

/**
 * The suggested passages the onboarding picker shows in [translation], and which of them the
 * person has chosen. The passages in sight never move under the finger: a choice changes only
 * the order of those not yet shown, which [showMore] brings in.
 *
 * [shownIds] and [chosenIds] restore a picker as it was left; ids the translation does not offer
 * are dropped, and a chosen passage is always among the shown ones.
 */
class PassagePicker(
    private val suggestions: Suggestions,
    translation: ShippedTranslation,
    shownIds: List<String> = emptyList(),
    chosenIds: Collection<String> = emptyList(),
) {
    var translation: ShippedTranslation = translation
        private set

    private var order = SuggestionOrder(suggestions, translation.language, translation.id)

    /** Every passage the translation is offered, by id. */
    private var offered: Map<String, SuggestedPassage> = order.after(emptyList()).associateBy { it.id }

    /** The passages in sight, top to bottom. */
    var shown: List<SuggestedPassage> = shownIds.distinct().mapNotNull(offered::get)
        private set

    /** The chosen passages, in the order they were chosen. */
    var chosen: List<SuggestedPassage> = chosenIds.distinct().mapNotNull(offered::get).filter { it in shown }
        private set

    init {
        topUp(BATCH)
    }

    /** Whether some passage of the translation is not in sight yet. */
    val hasMore: Boolean get() = shown.size < offered.size

    fun isChosen(passage: SuggestedPassage): Boolean = passage in chosen

    /**
     * Chooses [passage], or lets it go when it is chosen. Returns whether it is chosen now; a
     * passage not in sight is left as it is.
     */
    fun toggle(passage: SuggestedPassage): Boolean {
        if (passage !in shown) return false
        chosen = if (passage in chosen) chosen - passage else chosen + passage
        return passage in chosen
    }

    /** Brings a few more passages into sight, the likeliest next choices first, and returns them. */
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
        offered = order.after(emptyList()).associateBy { it.id }
        chosen = chosen.mapNotNull { offered[it.id] }
        shown = chosen
        topUp(maxOf(count, BATCH))
    }

    /** Fills the list in sight up to [count] passages with the likeliest next choices. */
    private fun topUp(count: Int) {
        if (shown.size >= count) return
        val inSight = shown.mapTo(HashSet()) { it.id }
        shown = shown + order.after(chosen).filter { it.id !in inSight }.take(count - shown.size)
    }

    companion object {
        /** How many passages come into sight at a time. */
        const val BATCH = 8
    }
}
