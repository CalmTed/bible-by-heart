package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Daily use written into a database, one day at a time: a passage added every few days, and on
 * most days trainings whose tests climb each passage's levels as it is trained more, a fifth of
 * them with a slip. A passage's level, highest level and the time each level was reached follow
 * its tests. The long-use measurement and the emulator's sample data both write through it.
 *
 * [newPassage] gives the address and text of the n-th passage added, from 0; [stamp] sets the
 * time the stores write as `updatedAt` before each write.
 */
class SampleHistory(
    private val parts: Storage.Parts,
    private val profile: Profile,
    private val zone: ZoneId,
    private val random: Random,
    private val translationId: String?,
    private val newPassage: (Int) -> Pair<Address, String>,
    private val stamp: (Long) -> Unit,
) {
    /** How much a person trains. */
    data class Profile(
        val sessionsPerDay: IntRange,
        val testsPerSession: Int,
        val trainChance: Double,
        val newPassageEveryDays: Int,
        val maxPassages: Int,
    )

    private val passages = mutableListOf<Passage>()
    private val trainedCount = HashMap<String, Int>()

    /** History entries written so far. */
    var entries = 0
        private set

    /** The session of the last training written, or null before the first. */
    var lastSession: String? = null
        private set

    val passageCount: Int get() = passages.size

    /**
     * Writes the day [date]: its new passage and its trainings, none ending after [until]
     * (epoch milliseconds), so a day that is today stops at the present.
     */
    fun live(date: LocalDate, dayIndex: Int, until: Long = Long.MAX_VALUE) {
        val dayStart = date.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
        if ((dayIndex % profile.newPassageEveryDays == 0 || passages.size < 3) && passages.size < profile.maxPassages && dayStart <= until) {
            val (address, text) = newPassage(passages.size)
            stamp(dayStart)
            passages += parts.passages.save(
                Passage(
                    id = RecordId.random(), updatedAt = dayStart, createdAt = dayStart, translationId = translationId,
                    address = address, text = text, levelReachedAt = mapOf(PassageLevel.ONE to dayStart),
                ),
            )
        }
        if (passages.isEmpty() || random.nextDouble() >= profile.trainChance) return
        parts.inTransaction {
            var t = dayStart + random.nextLong(0, 3_600_000)
            repeat(random.nextInt(profile.sessionsPerDay.first, profile.sessionsPerDay.last + 1)) {
                val sessionId = RecordId.random()
                repeat(profile.testsPerSession) {
                    val took = random.nextLong(20_000, 120_000)
                    if (t + took > until) return@inTransaction
                    lastSession = sessionId
                    test(sessionId, t, took)
                    t += took + 2_000
                }
                t += random.nextLong(3_600_000, 6 * 3_600_000)
            }
        }
    }

    private fun test(sessionId: String, start: Long, took: Long) {
        val index = random.nextInt(passages.size)
        val p = passages[index]
        val n = (trainedCount[p.id] ?: 0) + 1
        trainedCount[p.id] = n
        val level = when (minOf(n / 10, 6)) {
            0 -> if (n % 2 == 0) TestLevel.L10 else TestLevel.L11
            1 -> TestLevel.L20
            2 -> TestLevel.L21
            3 -> TestLevel.L30
            4 -> TestLevel.L40
            else -> TestLevel.L50
        }
        val words = p.text.split(' ')
        val slipped = random.nextDouble() < 0.2
        val wrong = if (slipped) List(random.nextInt(1, 4)) { WrongWord(random.nextInt(words.size), words.random(random)) } else emptyList()
        val others = generateSequence { random.nextInt(passages.size) }.filter { it != index }.distinct()
            .take(minOf(3, passages.size - 1)).map { passages[it] }.toList()
        val question = when (level) {
            TestLevel.L10 -> TestQuestion(addressOptions = (listOf(p.address) + others.map { it.address }).shuffled(random))
            TestLevel.L11 -> TestQuestion(passageOptionIds = (listOf(p.id) + others.map { it.id }).shuffled(random))
            TestLevel.L20, TestLevel.L21 -> TestQuestion(showsAddress = random.nextBoolean())
            TestLevel.L30, TestLevel.L32 -> TestQuestion(missingWords = List(minOf(8, words.size)) { random.nextInt(words.size) }.distinct().sorted())
            TestLevel.L40 -> TestQuestion(showsAddress = true, sentences = 0..1)
            TestLevel.L50 -> TestQuestion(showsAddress = true)
        }
        val end = start + took
        stamp(end)
        parts.history.append(
            HistoryEntry(
                id = RecordId.random().also { entries++ }, createdAt = end, sessionId = sessionId, passageId = p.id,
                level = level,
                tries = if (slipped) listOf(TestTry(start, start + took / 2), TestTry(start + took / 2, end)) else listOf(TestTry(start, end)),
                question = question, errorCount = wrong.size,
                errorKinds = if (slipped) listOf(TestErrorKind.WRONG_WORD) else emptyList(),
                wrongWords = wrong,
            ),
        )
        val reached = level.passageLevel
        if (reached.number > p.maxLevel.number) {
            passages[index] = parts.passages.save(
                p.copy(updatedAt = end, level = reached, maxLevel = reached, levelReachedAt = p.levelReachedAt + (reached to end)),
            )
        }
    }
}
