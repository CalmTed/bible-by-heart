package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.passages.PassageList
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.stats.timeMs
import com.calmted.biblebyheart.text.PassageText
import java.time.ZoneId

/**
 * What the finish screen shows of one training session: how long its tests took, the days
 * trained in a row, and each passage trained in it, in the order first trained. A slip only marks
 * its passage worth repeating; how many there were is never part of it.
 */
data class FinishSummary(val timeMs: Long, val streak: Streak, val passages: List<FinishedPassage>) {
    companion object {
        /** The most slipped words shown for one passage. */
        const val SLIPPED_WORDS_SHOWN = 5

        /**
         * The summary of the session [sessionId] as of [now] in [zone], addresses named as
         * [interfaceLanguage] says for own text. Disk work: run it through [Storage].
         */
        fun load(
            parts: Storage.Parts,
            sessionId: String,
            interfaceLanguage: BookNameLanguage,
            now: Long,
            zone: ZoneId,
        ): FinishSummary {
            val history = parts.history.all()
            val namedLanguages = parts.namedTranslations.all().associate { it.id to it.bookNames }
            val streak = HomeSummary.of(
                history, true, parts.device.oldAppCopiedAt(), parts.device.oldAppMovedAt(), now, zone,
            ).streak
            return of(
                history, sessionId, parts.passages.all(), streak,
                textOf = { passage ->
                    passage.text.ifEmpty { passage.translationId?.let { parts.passageTexts.get(it, passage.address) }.orEmpty() }
                },
                nameOf = { passage ->
                    passage.address.format(PassageList.languageOf(passage.translationId, namedLanguages, interfaceLanguage))
                },
            )
        }

        /**
         * The summary of the session [sessionId] in [history], its passages among [passages], with
         * [streak]; [textOf] gives a passage's text for the words that slipped, [nameOf] its address
         * as shown. A passage no longer there is left out, its time with it.
         */
        fun of(
            history: List<HistoryEntry>,
            sessionId: String,
            passages: List<Passage>,
            streak: Streak,
            textOf: (Passage) -> String,
            nameOf: (Passage) -> String,
        ): FinishSummary {
            val byId = passages.associateBy { it.id }
            val trained = history.filter { it.sessionId == sessionId }.sortedBy { it.createdAt }.groupBy { it.passageId }
            val finished = trained.mapNotNull { (id, tests) ->
                val passage = byId[id] ?: return@mapNotNull null
                val words = PassageText.words(textOf(passage))
                FinishedPassage(
                    id = passage.id,
                    address = nameOf(passage),
                    level = passage.level.number,
                    maxLevel = passage.maxLevel.number,
                    timeMs = tests.sumOf { it.timeMs() },
                    worthRepeating = tests.any { it.errorCount > 0 },
                    slippedWords = tests.flatMap { it.wrongWords }.map { it.index }.distinct().sorted()
                        .mapNotNull { words.getOrNull(it)?.let(::bare)?.takeIf(String::isNotEmpty) }
                        .distinct()
                        .take(SLIPPED_WORDS_SHOWN),
                )
            }
            return FinishSummary(finished.sumOf { it.timeMs }, streak, finished)
        }

        /** Whole minutes of [ms], to the nearest one, and at least one: a session always took some time. */
        fun minutes(ms: Long): Int = maxOf(1L, (ms + MINUTE_MS / 2) / MINUTE_MS).toInt()

        private const val MINUTE_MS = 60_000L

        private val EDGE_MARKS = Regex("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$")

        /** [word] without the marks around it, as it is read in a list. */
        private fun bare(word: String): String = word.replace(EDGE_MARKS, "")
    }
}

/**
 * One passage trained in a session: its [address] as shown, its [level] and the highest one
 * earned, [maxLevel], after the session, and how long its tests took. [worthRepeating] when any
 * test of it slipped; [slippedWords] the passage's words that slipped, in the passage's order.
 */
data class FinishedPassage(
    val id: String,
    val address: String,
    val level: Int,
    val maxLevel: Int,
    val timeMs: Long,
    val worthRepeating: Boolean,
    val slippedWords: List<String>,
)
