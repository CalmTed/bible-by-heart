package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.stats.PassageTotals
import com.calmted.biblebyheart.stats.TestDays
import com.calmted.biblebyheart.stats.dateOf
import java.time.LocalDate
import java.time.ZoneId

/**
 * What the passage editor tells about a saved passage: when it was [addedAt], the day it was last
 * trained on, [lastTrainedDay] (null for never), in how many [sessions] it was trained and for how long in all ([timeMs]), the
 * day each level was first reached, lowest first, the words that slip most by their index ([slipping])
 * and the address it is often mixed up with. The errors guide only: no count of them is here.
 */
data class PassageAbout(
    val addedAt: Long,
    val lastTrainedDay: LocalDate?,
    val sessions: Int,
    val timeMs: Long,
    val levelsReached: List<Pair<PassageLevel, LocalDate>>,
    val slipping: Set<Int>,
    val oftenMixedUpWith: Address?,
) {
    companion object {
        /**
         * [passage] as its history [history] tells, its days in [zone]; [passages] name the passages
         * picked in its place, deleted ones too, and [sessionOf] gives every test of a session. A
         * level earned by a test was reached on the day that test counts for.
         */
        fun of(
            passage: Passage,
            history: List<HistoryEntry>,
            passages: List<Passage>,
            zone: ZoneId,
            sessionOf: (String) -> List<HistoryEntry>,
        ): PassageAbout {
            val totals = PassageTotals.of(passage, history, passages)
            val own = history.filter { it.passageId == passage.id }
            val testDays = TestDays(zone, sessionOf)
            val dayOf = { at: Long -> own.firstOrNull { it.createdAt == at }?.let(testDays::of) ?: dateOf(at, zone) }
            return PassageAbout(
                addedAt = passage.createdAt,
                lastTrainedDay = own.maxByOrNull { it.createdAt }?.let(testDays::of),
                sessions = own.mapTo(HashSet()) { it.sessionId }.size,
                timeMs = totals.timeMs,
                levelsReached = passage.levelReachedAt.entries.sortedBy { it.key }.map { it.key to dayOf(it.value) },
                slipping = totals.slipping(),
                oftenMixedUpWith = totals.oftenMixedUpWith,
            )
        }

        /** The saved passage [id] as [of] tells it, its days in [zone]; null when it is not there. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, id: String, zone: ZoneId): PassageAbout? {
            val passage = parts.passages.get(id) ?: return null
            val history = parts.history.ofPassage(id)
            val pickedIds = history.flatMapTo(HashSet()) { it.wrongPassageIds }
            val picked = if (pickedIds.isEmpty()) emptyList() else parts.passages.allWithDeleted().filter { it.id in pickedIds }
            return of(passage, history, picked, zone, parts.history::session)
        }
    }
}
