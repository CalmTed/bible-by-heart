package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryEntry

/** A word the person got wrong in a passage: where it stands, what they gave, and how often. */
data class ErrorWord(val index: Int, val given: String, val times: Int)

/** The words a passage's history shows the person getting wrong, so tests can aim at them. */
object ErrorWords {
    /** Each distinct wrong word of [passageId], most often wrong first; ties keep history order. */
    fun of(history: List<HistoryEntry>, passageId: String): List<ErrorWord> =
        history.asSequence()
            .filter { it.passageId == passageId }
            .flatMap { it.wrongWords }
            .groupingBy { it }
            .eachCount()
            .map { (word, times) -> ErrorWord(word.index, word.given, times) }
            .sortedByDescending { it.times }
}
