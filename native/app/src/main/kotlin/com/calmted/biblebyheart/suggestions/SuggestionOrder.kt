package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * The order a picker offers suggested passages in to a person reading the translation
 * [translationId], whose books are named in [language]. Before any choice it is the passages'
 * popularity among people reading in that language. Each chosen passage then lifts the passages
 * learned with it above every passage learned with fewer choices, and lifts those of its theme a
 * little, so a theme the person keeps choosing comes forward a few steps but never past a passage
 * learned with a choice. Passages the translation lacks are never offered.
 */
class SuggestionOrder(
    private val suggestions: Suggestions,
    language: BookNameLanguage,
    translationId: String,
) {
    private val offered: List<SuggestedPassage> =
        suggestions.popular(language).filter { it.addressIn(translationId) != null }

    /** The passages not among [choices], the likeliest next choice first; a choice counts once. */
    fun after(choices: Collection<SuggestedPassage>): List<SuggestedPassage> {
        val chosen = choices.distinctBy { it.id }
        val chosenIds = chosen.mapTo(HashSet()) { it.id }
        val links = HashMap<String, Int>()
        chosen.forEach { passage ->
            suggestions.learnedWith(passage).forEach { links.merge(it.id, 1, Int::plus) }
        }
        val themes = chosen.groupingBy { it.theme }.eachCount()
        // Scored in whole tenths of a popularity step, so equal scores are exactly equal; the sort
        // is stable, so passages scored alike stay in the order of popularity.
        val steps = offered.size
        return offered.withIndex()
            .filter { (_, passage) -> passage.id !in chosenIds }
            .sortedByDescending { (rank, passage) ->
                val themeLift = minOf(THEME_TENTHS * (themes[passage.theme] ?: 0), THEME_CAP_TENTHS)
                TENTHS * (steps - rank) +
                    LINK_TENTHS * steps * (links[passage.id] ?: 0) +
                    themeLift * steps
            }
            .map { it.value }
    }

    private companion object {
        /** The popularity range counts this many tenths per step, from the least popular up. */
        const val TENTHS = 10

        /** Each chosen passage of the same theme: three tenths of the popularity range. */
        const val THEME_TENTHS = 3

        /** A theme lifts a passage by at most six tenths of the popularity range, two choices' worth. */
        const val THEME_CAP_TENTHS = 6

        /**
         * A link to a chosen passage: more than the whole popularity range and the largest theme
         * lift together, so it outweighs both.
         */
        const val LINK_TENTHS = TENTHS + THEME_CAP_TENTHS
    }
}
