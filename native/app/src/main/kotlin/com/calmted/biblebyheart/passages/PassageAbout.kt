package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.stats.PassageTotals

/**
 * What the passage editor tells about a saved passage: when it was [addedAt] and [lastTrainedAt]
 * (null for never), in how many [sessions] it was trained and for how long in all ([timeMs]), when
 * each level was first reached, lowest first, the words that slip most by their index ([slipping])
 * and the address it is often mixed up with. The errors guide only: no count of them is here.
 */
data class PassageAbout(
    val addedAt: Long,
    val lastTrainedAt: Long?,
    val sessions: Int,
    val timeMs: Long,
    val levelsReached: List<Pair<PassageLevel, Long>>,
    val slipping: Set<Int>,
    val oftenMixedUpWith: Address?,
) {
    companion object {
        /** [passage] as its history [history] tells; [passages] name the passages picked in its place, deleted ones too. */
        fun of(passage: Passage, history: List<HistoryEntry>, passages: List<Passage>): PassageAbout {
            val totals = PassageTotals.of(passage, history, passages)
            val own = history.filter { it.passageId == passage.id }
            return PassageAbout(
                addedAt = passage.createdAt,
                lastTrainedAt = own.maxOfOrNull { it.createdAt },
                sessions = own.mapTo(HashSet()) { it.sessionId }.size,
                timeMs = totals.timeMs,
                levelsReached = passage.levelReachedAt.entries.sortedBy { it.key }.map { it.key to it.value },
                slipping = totals.slipping(),
                oftenMixedUpWith = totals.oftenMixedUpWith,
            )
        }

        /** The saved passage [id] as [of] tells it; null when it is not there. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, id: String): PassageAbout? {
            val passage = parts.passages.get(id) ?: return null
            val history = parts.history.ofPassage(id)
            val pickedIds = history.flatMapTo(HashSet()) { it.wrongPassageIds }
            val picked = if (pickedIds.isEmpty()) emptyList() else parts.passages.allWithDeleted().filter { it.id in pickedIds }
            return of(passage, history, picked)
        }
    }
}
