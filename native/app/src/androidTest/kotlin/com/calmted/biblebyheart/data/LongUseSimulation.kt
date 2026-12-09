package com.calmted.biblebyheart.data

import android.util.Log
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.passages.PassageList
import com.calmted.biblebyheart.reminders.ReminderPlan
import com.calmted.biblebyheart.stats.DaySummary
import com.calmted.biblebyheart.stats.StatsSummary
import com.calmted.biblebyheart.stats.TrainedTime
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.training.TrainingPlan
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Test

/**
 * Years of daily use written into a real database, and how long each screen's loading takes
 * at every checkpoint. A measurement, not a check: the numbers go to logcat (tag LongUse) and
 * to the app's cache as long-use-<profile>.txt. Its name does not end in `Test`, so the device
 * suite leaves it out; it runs alone (about five minutes) once the runner takes a class name.
 */
class LongUseSimulation {
    private val zone = ZoneId.of("Europe/Kyiv")
    private val start = LocalDate.of(2027, 1, 1)
    private val out = StringBuilder()

    private fun say(line: String) {
        Log.i("LongUse", line)
        out.appendLine(line)
    }

    private fun timed(runs: Int = 3, work: () -> Unit): Long {
        work()
        return (1..runs).map {
            val t0 = System.nanoTime()
            work()
            (System.nanoTime() - t0) / 1_000_000
        }.sorted()[runs / 2]
    }

    private fun address(i: Int): Address {
        val verse = 1 + (i / 66) % 3
        return if (i % 3 == 0) Address(i % 66, 1, verse, 1, verse + 1) else Address(i % 66, 1, verse)
    }

    private val words = "For God so loved the world that he gave his only Son that whoever believes in him should not perish but have eternal life".split(' ')

    @Test
    fun steadyLearnerOverTenYears() = simulate("steady", years = 10, sessionsPerDay = 1..2, testsPerSession = 12, trainChance = 0.85)

    @Test
    fun heavyLearnerOverFiveYears() = simulate("heavy", years = 5, sessionsPerDay = 2..3, testsPerSession = 30, trainChance = 0.95)

    private fun simulate(profile: String, years: Int, sessionsPerDay: IntRange, testsPerSession: Int, trainChance: Double) {
        val random = Random(7)
        val file = newFile("long-use-$profile")
        val db = Database.open(file, AppSchema.schema)
        var clock = 0L
        val parts = Storage.Parts(db) { clock }
        val passages = mutableListOf<Passage>()
        val trainedCount = HashMap<String, Int>()
        var entries = 0
        var lastSession = ""
        say("== $profile: $years years, $sessionsPerDay sessions a day, $testsPerSession tests each, trains on ${(trainChance * 100).toInt()}% of days")
        say("year | passages | tests | db KB | KB/1000 tests | all() ms | home | stats | day | calendar | plan | finish | list | reminder")
        db.use {
            for (day in 0 until years * 365) {
                val date = start.plusDays(day.toLong())
                val dayStart = date.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
                clock = dayStart
                // A new passage every five days, up to 400.
                if ((day % 5 == 0 || passages.size < 3) && passages.size < 400) {
                    val p = Passage(
                        id = RecordId.random(), updatedAt = dayStart, createdAt = dayStart, translationId = "kjv",
                        address = address(passages.size), text = words.shuffled(random).joinToString(" "),
                    )
                    parts.passages.save(p)
                    passages += p
                }
                if (random.nextDouble() < trainChance) {
                    parts.inTransaction {
                        var t = dayStart + random.nextLong(0, 3_600_000)
                        repeat(random.nextInt(sessionsPerDay.first, sessionsPerDay.last + 1)) {
                            val sessionId = RecordId.random()
                            lastSession = sessionId
                            repeat(testsPerSession) {
                                val p = passages[random.nextInt(passages.size)]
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
                                val took = random.nextLong(20_000, 120_000)
                                val slipped = random.nextDouble() < 0.2
                                val wrong = if (slipped) List(random.nextInt(1, 4)) { WrongWord(random.nextInt(words.size), words.random(random)) } else emptyList()
                                val question = when (level) {
                                    TestLevel.L10 -> TestQuestion(addressOptions = List(4) { address(random.nextInt(400)) })
                                    TestLevel.L11 -> TestQuestion(passageOptionIds = List(4) { passages[random.nextInt(passages.size)].id })
                                    TestLevel.L20, TestLevel.L21 -> TestQuestion(showsAddress = random.nextBoolean())
                                    TestLevel.L30 -> TestQuestion(missingWords = List(8) { random.nextInt(words.size) }.distinct().sorted())
                                    TestLevel.L40 -> TestQuestion(showsAddress = true, sentences = 0..1)
                                    TestLevel.L50 -> TestQuestion(showsAddress = true)
                                }
                                parts.history.append(
                                    HistoryEntry(
                                        id = RecordId.random().also { entries++ }, createdAt = t + took, sessionId = sessionId, passageId = p.id,
                                        level = level,
                                        tries = if (slipped) listOf(TestTry(t, t + took / 2), TestTry(t + took / 2, t + took)) else listOf(TestTry(t, t + took)),
                                        question = question, errorCount = wrong.size,
                                        errorKinds = if (slipped) listOf(TestErrorKind.WRONG_WORD) else emptyList(),
                                        wrongWords = wrong,
                                    ),
                                )
                                t += took + 2_000
                            }
                            t += random.nextLong(3_600_000, 6 * 3_600_000)
                        }
                    }
                }
                val year = (day + 1) / 365
                if ((day + 1) % 365 == 0 && (year in setOf(1, 2, 3, 5) || year == years)) {
                    val now = start.plusDays(day.toLong()).atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
                    clock = now
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                    val kb = (file.length() + File(file.path + "-wal").length()) / 1024
                    val allMs = timed { parts.history.all() }
                    val homeMs = timed { HomeSummary.load(parts, now, zone) }
                    val statsMs = timed { StatsSummary.load(parts, BookNameLanguage.ENGLISH, now, zone) }
                    val dayMs = timed { DaySummary.load(parts, start.plusDays(day.toLong()), BookNameLanguage.ENGLISH, zone, now) }
                    val calendarMs = timed { TrainedTime.of(parts.history.all(), zone) }
                    val planMs = timed { TrainingPlan.load(parts, BookNameLanguage.ENGLISH, now, random = Random(1)) }
                    val finishMs = timed { FinishSummary.load(parts, lastSession, BookNameLanguage.ENGLISH, now, zone) }
                    val listMs = timed { PassageList.load(parts, BookNameLanguage.ENGLISH) }
                    val reminderMs = timed { ReminderPlan.next(parts.settings.read(), parts.history.all(), Instant.ofEpochMilli(now), zone) }
                    say("$year | ${passages.size} | $entries | $kb | ${kb * 1000 / entries.coerceAtLeast(1)} | $allMs | $homeMs | $statsMs | $dayMs | $calendarMs | $planMs | $finishMs | $listMs | $reminderMs")
                }
            }
            db.rawQuery(
                "SELECT AVG(length(tries)), AVG(length(question)), AVG(length(wrong_words)), AVG(length(id) + length(session_id) + length(passage_id)) FROM history",
                null,
            ).use { c ->
                c.moveToFirst()
                say("avg bytes per row: tries ${c.getInt(0)}, question ${c.getInt(1)}, wrong words ${c.getInt(2)}, ids ${c.getInt(3)}")
            }
            val vacuumed = newFile("long-use-$profile-vacuumed")
            db.execSQL("VACUUM INTO '${vacuumed.path}'")
            say("after VACUUM INTO: ${vacuumed.length() / 1024} KB")
            vacuumed.delete()
        }
        File(DeviceTestRunner.appContext.cacheDir, "long-use-$profile.txt").writeText(out.toString())
        file.delete()
    }
}
