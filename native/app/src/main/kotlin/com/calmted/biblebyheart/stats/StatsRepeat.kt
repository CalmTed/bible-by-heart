package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.FinishSummary

/**
 * A passage worth repeating soon: its [id], its [address] as shown and the [slippedWords] of its
 * last session. [last] is when that session's tests were taken.
 */
data class RepeatPassage(val id: String, val address: String, val slippedWords: List<String>, val last: Long)

/** The passages worth repeating soon, for the stats screen. */
object StatsRepeat {
    /** The most passages listed, and so the most the repeat button trains at once. */
    const val SHOWN = 10

    /**
     * The weakest passages not deleted in which any test of their last session slipped: the
     * largest share of their words slipped first, the latest first among equal shares, at most
     * [SHOWN]. [textOf] gives a passage's text for the words that slipped, [nameOf] its address as shown.
     */
    fun of(
        history: List<HistoryEntry>,
        passages: List<Passage>,
        textOf: (Passage) -> String,
        nameOf: (Passage) -> String,
    ): List<RepeatPassage> {
        val byPassage = history.groupBy { it.passageId }
        return passages
            .filter { !it.deleted }
            .mapNotNull { passage ->
                val tests = byPassage[passage.id].orEmpty()
                val newest = tests.maxByOrNull { it.createdAt } ?: return@mapNotNull null
                val session = tests.filter { it.sessionId == newest.sessionId }
                if (session.none { it.errorCount > 0 }) return@mapNotNull null
                val words = PassageText.words(textOf(passage))
                Weakness(
                    passage = RepeatPassage(
                        id = passage.id,
                        address = nameOf(passage),
                        slippedWords = FinishSummary.slippedWords(session, words),
                        last = newest.createdAt,
                    ),
                    share = FinishSummary.slippedIndexes(session).size.toDouble() / maxOf(1, words.size),
                )
            }
            .sortedWith(compareByDescending<Weakness> { it.share }.thenByDescending { it.passage.last })
            .take(SHOWN)
            .map { it.passage }
    }

    /** A passage with the share of its words that slipped in its last session. */
    private class Weakness(val passage: RepeatPassage, val share: Double)
}
