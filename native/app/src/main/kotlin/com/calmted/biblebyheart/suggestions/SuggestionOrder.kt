package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * The order a picker offers suggested passages in to a person reading the translation
 * [translationId], whose books are named in [language]. Before any choice it is the passages'
 * popularity among people reading in that language. Each chosen passage then lifts the passages
 * learned with it above any passage that is only more popular, and lifts those of its theme a little,
 * so a theme the person keeps choosing comes forward step by step. Passages the translation lacks
 * are never offered.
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
                TENTHS * (steps - rank) +
                    LINK_TENTHS * steps * (links[passage.id] ?: 0) +
                    THEME_TENTHS * steps * (themes[passage.theme] ?: 0)
            }
            .map { it.value }
    }

    private companion object {
        /** The popularity range counts this many tenths per step, from the least popular up. */
        const val TENTHS = 10

        /** A link to a chosen passage: the whole popularity range, so it outweighs any difference. */
        const val LINK_TENTHS = 10

        /** Each chosen passage of the same theme: three tenths of the popularity range. */
        const val THEME_TENTHS = 3
    }
}
