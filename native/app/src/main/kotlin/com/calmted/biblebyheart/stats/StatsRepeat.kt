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
    /**
     * The passages not deleted in which any test of their last session slipped, the latest first.
     * [textOf] gives a passage's text for the words that slipped, [nameOf] its address as shown.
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
                RepeatPassage(
                    id = passage.id,
                    address = nameOf(passage),
                    slippedWords = FinishSummary.slippedWords(session, PassageText.words(textOf(passage))),
                    last = newest.createdAt,
                )
            }
            .sortedByDescending { it.last }
    }
}
