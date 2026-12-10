package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.training.TestedElsewhere
import java.time.LocalDate
import java.time.ZoneId

/**
 * What the calendar shows of one [day]: the [score] as it stood at the day's end, the time its
 * tests took, its sessions and the verses tested (a verse tested twice counts twice), and its
 * tests by session. [dayBefore] and [dayAfter] are the nearest days trained around it. [inARow]
 * is the run of days trained in a row that ends on [day] (0 when it was not trained), and
 * [trainedWeek] the days trained in the Monday-to-Sunday week that holds [day]. [records] are the
 * records that were set on [day] as of now. [toRepeat] are the passages with a slipped test on
 * [day], each once. A test counts for its [day]; a slip only marks its test, how many there were
 * is never part of it.
 */
data class DaySummary(
    val day: LocalDate,
    val score: Int,
    val timeMs: Long,
    val verses: Int,
    val sessions: List<DaySession>,
    val dayBefore: LocalDate?,
    val dayAfter: LocalDate?,
    val inARow: Int,
    val trainedWeek: Set<LocalDate>,
    val records: List<DayRecordKind>,
    val toRepeat: List<DayRepeat>,
) {
    /** Whether a passage rose a level in one of the day's sessions. */
    val rose: Boolean get() = sessions.any { session -> session.tests.any { it.newLevel != null } }

    companion object {
        /**
         * The summary of [day] in [zone] as of [now], addresses named as [interfaceLanguage] says
         * for own text. Disk work: run it through [Storage].
         */
        fun load(
            parts: Storage.Parts,
            day: LocalDate,
            interfaceLanguage: BookNameLanguage,
            zone: ZoneId,
            now: Long,
        ): DaySummary {
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            return of(
                parts.history.days(zone, testsFrom = null), parts.history.between(start, end),
                parts.history::session, parts.history::testedInOtherSession,
                parts.passages.allWithDeleted(), day, zone, now,
                textOf = FinishSummary.textOf(parts),
                nameOf = FinishSummary.nameOf(interfaceLanguage),
            )
        }

        /**
         * The summary of [day] in [zone] from the [days] of every test, [history] holding at least
         * the day's tests, and [passages], deleted ones too: their tests still happened, and the
         * records are as of [now]. [sessionOf] gives a session's tests and [testedElsewhere] tells
         * a passage's tests in other sessions, for the levels risen. [textOf] gives a passage's text
         * for the words that slipped, [nameOf] its address as shown. A test whose passage is not
         * there at all still counts for the time and the sessions, but has no card.
         */
        fun of(
            days: HistoryDays,
            history: List<HistoryEntry>,
            sessionOf: (String) -> List<HistoryEntry>,
            testedElsewhere: TestedElsewhere,
            passages: List<Passage>,
            day: LocalDate,
            zone: ZoneId,
            now: Long,
            textOf: (Passage) -> String,
            nameOf: (Passage) -> String,
        ): DaySummary {
            val trained = TrainedTime.of(days)
            val byId = passages.associateBy { it.id }
            val tests = history.filter { it.day(zone) == day }.sortedBy { it.startedAt() }
            val words = HashMap<String, List<String>>()
            val sessions = tests.groupBy { it.sessionId }.map { (sessionId, sessionTests) ->
                val risen = levelUps(sessionTests, sessionOf(sessionId), testedElsewhere, byId)
                val startedAt = sessionTests.minOf { it.startedAt() }
                DaySession(
                    startedAt = startedAt,
                    finishedAt = sessionTests.maxOf { it.finishedAt() },
                    part = DayPart.of(startedAt, zone),
                    tests = sessionTests.mapNotNull { test ->
                        val passage = byId[test.passageId] ?: return@mapNotNull null
                        DayTest(
                            id = test.id,
                            passageId = passage.id,
                            address = nameOf(passage),
                            level = test.level.passageLevel.number,
                            newLevel = risen[test.id]?.number,
                            slipped = test.errorCount > 0,
                            slippedWords = FinishSummary.slippedWords(
                                listOf(test), words.getOrPut(passage.id) { PassageText.words(textOf(passage)) },
                            ),
                            timeMs = test.timeMs(),
                        )
                    },
                )
            }
            val tested = sessions.flatMap { it.tests }
            val monday = day.minusDays(day.dayOfWeek.value - 1L)
            val endOfDay = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            return DaySummary(
                day = day,
                score = AppTotals.score(passages, endOfDay),
                timeMs = tests.sumOf { it.timeMs() },
                verses = tests.sumOf { test -> byId[test.passageId]?.let(::verses) ?: 0 },
                sessions = sessions,
                dayBefore = trained.dayBefore(day),
                dayAfter = trained.dayAfter(day),
                inARow = inARow(day, trained),
                trainedWeek = (0L..6L).map { monday.plusDays(it) }.filter(trained::trained).toSet(),
                records = buildList {
                    if (StatsRecords.mostOf(days.time)?.day == day) add(DayRecordKind.LONGEST_TRAINING)
                    if (StatsRecords.mostOf(Milestone.levelUpsByDay(passages, now, zone))?.day == day) {
                        add(DayRecordKind.MOST_LEVEL_UPS)
                    }
                },
                toRepeat = tested
                    .filter { it.slipped && byId[it.passageId]?.deleted == false }
                    .distinctBy { it.passageId }
                    .map { DayRepeat(it.passageId, it.address) },
            )
        }

        /** The days trained in a row that end on [day], [day] itself included; 0 when it was not trained. */
        private fun inARow(day: LocalDate, trained: TrainedTime): Int {
            var count = 0
            var run = day
            while (trained.trained(run)) {
                count++
                run = run.minusDays(1)
            }
            return count
        }

        /**
         * The level each passage rose to in a session, by the id of the test that raised it: of
         * [dayTests], the session's tests on the day, the last one at a level whose next level
         * the passage reached in the session. [sessionTests] are all the session's tests.
         */
        private fun levelUps(
            dayTests: List<HistoryEntry>,
            sessionTests: List<HistoryEntry>,
            testedElsewhere: TestedElsewhere,
            byId: Map<String, Passage>,
        ): Map<String, PassageLevel> {
            val risen = HashMap<String, PassageLevel>()
            dayTests.groupBy { it.passageId to it.level.passageLevel }.forEach { (key, atLevel) ->
                val (passageId, level) = key
                val passage = byId[passageId] ?: return@forEach
                val next = PassageLevel.of(level.number + 1) ?: return@forEach
                val first = sessionTests.filter { it.passageId == passageId }.minBy { it.createdAt }
                if (FinishSummary.reachedIn(passage, next, first, testedElsewhere)) risen[atLevel.last().id] = next
            }
            return risen
        }

        private fun verses(passage: Passage): Int = passage.address.verseCount(Numbering.of(passage.translationId))

        private fun HistoryEntry.startedAt(): Long = tries.firstOrNull()?.startedAt ?: createdAt

        private fun HistoryEntry.finishedAt(): Long = tries.lastOrNull()?.finishedAt ?: createdAt
    }
}

/** A record a day holds: the most training time in all, or the most passages risen a level on one day. */
enum class DayRecordKind { LONGEST_TRAINING, MOST_LEVEL_UPS }

/** One training session on a day: from its first try's start to its last try's finish, the [part] of the day it started in, and its tests in the order taken. */
data class DaySession(val startedAt: Long, val finishedAt: Long, val part: DayPart, val tests: List<DayTest>)

/**
 * One test of a day: its passage's [passageId] and [address] as shown, the passage [level] it was
 * taken at, and [newLevel], the level the passage reached in the session, on the session's last
 * test at [level]; null for none. [slipped] when anything in it slipped, [slippedWords] the
 * passage's words that slipped in it, [timeMs] the time the test took.
 */
data class DayTest(
    val id: String,
    val passageId: String,
    val address: String,
    val level: Int,
    val newLevel: Int?,
    val slipped: Boolean,
    val slippedWords: List<String>,
    val timeMs: Long,
)

/** A passage that slipped on the day, to repeat: its [passageId] and [address] as shown. */
data class DayRepeat(val passageId: String, val address: String)
