package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.TestOutcome
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.Milestone
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.stats.LATE_TRAINING_MS
import com.calmted.biblebyheart.stats.TestDays
import com.calmted.biblebyheart.stats.dateOf
import com.calmted.biblebyheart.stats.finishedAt
import com.calmted.biblebyheart.stats.timeMs
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.translations.TranslationNames
import java.time.LocalDate
import java.time.ZoneId

/**
 * Whether the passage [passageId] has a test of a session other than [sessionId] from [from] to
 * [until], both included.
 */
typealias TestedElsewhere = (passageId: String, sessionId: String, from: Long, until: Long) -> Boolean

/**
 * What the finish screen shows of one training session: how long its tests took, the days
 * trained in a row as of the session's day, and each passage trained in it, in the order first trained. A slip only marks
 * its passage worth repeating; how many there were is never part of it. [milestone] is what the
 * session reached on its day, null for none or when it could not be read; [haptics] when the person
 * lets the app vibrate.
 */
data class FinishSummary(
    val timeMs: Long,
    val streak: Streak,
    val passages: List<FinishedPassage>,
    val milestone: Milestone? = null,
    val haptics: Boolean = true,
    /** Whether the screen asks to allow notifications: reminders are on and the person was not asked yet. */
    val askNotifications: Boolean = false,
    /** Whether the screen asks how far levels rise by themselves: a level rose and the person was not asked yet. */
    val askLevelTarget: Boolean = false,
) {
    /** The passages that earned a level in the session and have it offered, not yet taken. */
    val offered: List<FinishedPassage>
        get() = passages.filter { it.newLevel == NewLevel.OFFERED }

    /** The passages that earned a level in the session and are trained at it now. */
    val risen: List<FinishedPassage>
        get() = passages.filter { it.newLevel == NewLevel.TAKEN }

    /** The passages worth repeating, in the order trained. */
    val toRepeat: List<FinishedPassage>
        get() = passages.filter { it.worthRepeating }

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
            val session = parts.history.session(sessionId)
            // The tests from the session's first on, which its milestone is told apart by.
            val later = session.firstOrNull()?.let { parts.history.since(it.createdAt) }.orEmpty()
            val days = parts.history.days(zone, testsFrom = later.minOfOrNull(TestDays(zone, parts.history::session)::of))
            val copiedAt = parts.device.oldAppCopiedAt()
            val movedAt = parts.device.oldAppMovedAt()
            val streakOn = { tested: HistoryDays, day: LocalDate -> HomeSummary.streak(tested, copiedAt, movedAt, day, zone) }
            val outcomes = parts.history.outcomes(session.map { it.passageId }, zone)
            val start = session.minOfOrNull { it.createdAt } ?: 0L
            val end = session.maxOfOrNull { it.createdAt } ?: 0L
            val settings = parts.settings.read()
            val summary = of(
                session, parts.passages.all().map(LevelRise.of(settings)::shown), streakOn(days, shownDay(session, now, zone)), parts.history::testedInOtherSession,
                textOf = textsToLearn(parts),
                nameOf = nameOf(interfaceLanguage),
                restGrewTo = { passage -> restGrewTo(passage, outcomes[passage.id].orEmpty(), start, end) },
            )
            // Deleted passages count toward milestones too; when a stored passage cannot be read,
            // the milestone is left out rather than the summary.
            val passages = try {
                parts.passages.allWithDeleted()
            } catch (_: StoredDataException) {
                null
            }
            val askLevelTarget = asksLevelTarget(settings, summary.passages, sessionId, parts.device.levelTargetAskedIn())
            if (askLevelTarget) parts.device.setLevelTargetAskedIn(sessionId)
            return summary.copy(
                milestone = passages?.let { milestoneOf(days, session, later, parts.history::session, it, streakOn, now, zone) },
                haptics = settings.haptics,
                askNotifications = settings.reminders && parts.device.notificationsAskedAt() == null,
                askLevelTarget = askLevelTarget,
            )
        }

        /**
         * Whether the finish screen of the session [sessionId], which trained [trained], asks how far
         * levels rise by themselves: they do, the person has not chosen, a passage trained is past
         * the first level, and no other session, [askedIn], asked before.
         */
        internal fun asksLevelTarget(settings: Settings, trained: List<FinishedPassage>, sessionId: String, askedIn: String?): Boolean =
            settings.autoLevelUp && settings.levelTarget == null &&
                (askedIn == null || askedIn == sessionId) &&
                trained.any { it.maxLevel > PassageLevel.ONE.number }

        /**
         * The day the finish screen of the tests [session] shows at [now] in [zone]: the day the last
         * of them counts for while the training has just ended, though midnight came since; else today.
         */
        internal fun shownDay(session: List<HistoryEntry>, now: Long, zone: ZoneId): LocalDate {
            val last = session.maxByOrNull { it.createdAt }
            if (last == null || now - last.finishedAt() >= LATE_TRAINING_MS) return dateOf(now, zone)
            return TestDays(zone) { session }.of(last)
        }

        /**
         * The milestone the tests [session] reached, as of [now] in [zone]: the first of those of its
         * [shownDay], in [Milestone.allOf]'s order, that was not reached yet before its first test.
         * Tests after its last one are left out, so a later session's milestone is not this one's.
         * [days] are the days of every test, [later] holds every test from the session's first on
         * and [sessionOf] gives a session's tests; [streakOn] gives the days in a row of some days
         * as of a day. Null when the session reached none.
         */
        internal fun milestoneOf(
            days: HistoryDays,
            session: List<HistoryEntry>,
            later: List<HistoryEntry>,
            sessionOf: (String) -> List<HistoryEntry>,
            passages: List<Passage>,
            streakOn: (HistoryDays, LocalDate) -> Streak,
            now: Long,
            zone: ZoneId,
        ): Milestone? {
            val start = session.minOfOrNull { it.createdAt } ?: return null
            val end = session.maxOf { it.createdAt }
            val earlier = days.without(later.filter { it.createdAt >= start }, zone, sessionOf)
            val until = days.without(later.filter { it.createdAt > end }, zone, sessionOf)
            val day = shownDay(session, now, zone)
            val before = Milestone.allOf(earlier, passages, streakOn(earlier, day), start - 1, zone, day)
            return Milestone.allOf(until, passages, streakOn(until, day), now, zone, day).firstOrNull { it !in before }
        }

        /**
         * The rest in days [passage] lengthened to in the session from [start] to [end], by its
         * tests [outcomes]; null when it did not, or when the person set its own days.
         */
        internal fun restGrewTo(passage: Passage, outcomes: List<TestOutcome>, start: Long, end: Long): Int? =
            if (RepeatEvery.days(passage) != null) null else SpacedGap.grewTo(outcomes, start, end)

        /** A passage's address as shown, named as [interfaceLanguage] says for own text. */
        internal fun nameOf(interfaceLanguage: BookNameLanguage): (Passage) -> String =
            { passage -> TranslationNames.title(passage.address, passage.translationId, interfaceLanguage) }

        /**
         * The summary of the tests of one [session], its passages among [passages], with [streak];
         * [testedElsewhere] tells a passage's tests in other sessions, [textOf] gives a passage's
         * text for the words that slipped, [nameOf] its address as shown, [restGrewTo] the rest it
         * lengthened to in the session, null for none. A passage no longer there
         * is left out, its time with it.
         */
        fun of(
            session: List<HistoryEntry>,
            passages: List<Passage>,
            streak: Streak,
            testedElsewhere: TestedElsewhere,
            textOf: (Passage) -> String,
            nameOf: (Passage) -> String,
            restGrewTo: (Passage) -> Int? = { null },
        ): FinishSummary {
            val byId = passages.associateBy { it.id }
            val trained = session.sortedBy { it.createdAt }.groupBy { it.passageId }
            val finished = trained.mapNotNull { (id, tests) ->
                val passage = byId[id] ?: return@mapNotNull null
                val words = PassageText.words(textOf(passage))
                FinishedPassage(
                    id = passage.id,
                    address = nameOf(passage),
                    level = passage.level.number,
                    maxLevel = passage.maxLevel.number,
                    newLevel = newLevel(passage, tests.first(), testedElsewhere),
                    timeMs = tests.sumOf { it.timeMs() },
                    worthRepeating = tests.any { it.errorCount > 0 },
                    slippedWords = slippedWords(tests, words),
                    againInDays = restGrewTo(passage),
                )
            }
            return FinishSummary(finished.sumOf { it.timeMs }, streak, finished)
        }

        /**
         * Whether [passage] earned its highest level in the session of [firstTest], its first test
         * there, and whether it took it, as [reachedIn] tells. Null when the session earned no level.
         */
        private fun newLevel(passage: Passage, firstTest: HistoryEntry, testedElsewhere: TestedElsewhere): NewLevel? {
            if (passage.maxLevel == PassageLevel.entries.first()) return null
            if (!reachedIn(passage, passage.maxLevel, firstTest, testedElsewhere)) return null
            return when {
                passage.level == passage.maxLevel -> NewLevel.TAKEN
                passage.levelUpAvailable -> NewLevel.OFFERED
                else -> null
            }
        }

        /**
         * Whether [passage] reached [level] in the session of [firstTest], its first test there:
         * after that test, with no test of it in another session, as [testedElsewhere] tells, in
         * between.
         */
        internal fun reachedIn(passage: Passage, level: PassageLevel, firstTest: HistoryEntry, testedElsewhere: TestedElsewhere): Boolean {
            val reachedAt = passage.levelReachedAt[level] ?: return false
            val from = firstTest.createdAt
            return reachedAt >= from && !testedElsewhere(passage.id, firstTest.sessionId, from, reachedAt)
        }

        /**
         * The words of a passage, [words], that slipped in [tests], in the passage's order, each
         * once and bare of the marks around it; at most [SLIPPED_WORDS_SHOWN].
         */
        internal fun slippedWords(tests: List<HistoryEntry>, words: List<String>): List<String> =
            slippedIndexes(tests)
                .mapNotNull { words.getOrNull(it)?.let(::bare)?.takeIf(String::isNotEmpty) }
                .distinct()
                .take(SLIPPED_WORDS_SHOWN)

        /** The positions, in the passage's order, of the words that slipped in [tests], each once. */
        internal fun slippedIndexes(tests: List<HistoryEntry>): List<Int> =
            tests.flatMap { it.wrongWords }.map { it.index }.distinct().sorted()

        /**
         * Trains each of the passages [ids] at the level it has earned and not yet taken; a passage
         * that is gone is left gone. Disk work: run it through [Storage].
         */
        fun takeLevels(parts: Storage.Parts, ids: List<String>) {
            parts.inTransaction {
                for (id in ids) {
                    val saved = parts.passages.get(id) ?: continue
                    val taken = SessionLevels.take(saved)
                    if (taken != saved) parts.passages.save(taken)
                }
            }
        }

        private val EDGE_MARKS = Regex("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$")

        /** [word] without the marks around it, as it is read in a list. */
        private fun bare(word: String): String = word.replace(EDGE_MARKS, "")
    }
}

/** A level a passage earned in a session: offered to take, or taken, by itself or by the person. */
enum class NewLevel { OFFERED, TAKEN }

/**
 * One passage trained in a session: its [address] as shown, its [level] and the highest one
 * earned, [maxLevel], after the session, the level it earned in the session as [newLevel], null
 * for none, and how long its tests took. [worthRepeating] when any
 * test of it slipped; [slippedWords] the passage's words that slipped, in the passage's order.
 * [againInDays] when the session lengthened its rest: the days until it comes again.
 */
data class FinishedPassage(
    val id: String,
    val address: String,
    val level: Int,
    val maxLevel: Int,
    val newLevel: NewLevel?,
    val timeMs: Long,
    val worthRepeating: Boolean,
    val slippedWords: List<String>,
    val againInDays: Int? = null,
)
