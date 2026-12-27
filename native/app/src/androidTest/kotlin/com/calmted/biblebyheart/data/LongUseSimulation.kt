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
 * suite leaves it out; it runs alone (about five minutes) through
 * `scripts/emulator.ps1 devicetest com.calmted.biblebyheart.data.LongUseSimulation`.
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
        val life = SampleHistory(
            parts, SampleHistory.Profile(sessionsPerDay, testsPerSession, trainChance, newPassageEveryDays = 5, maxPassages = 400),
            zone, random, "kjv", { i -> address(i) to words.shuffled(random).joinToString(" ") }, { clock = it },
        )
        say("== $profile: $years years, $sessionsPerDay sessions a day, $testsPerSession tests each, trains on ${(trainChance * 100).toInt()}% of days")
        say("year | passages | tests | db KB | KB/1000 tests | all() ms | home | stats (days, latest) | day | calendar | plan | finish | list | reminder | recount | latest fill")
        db.use {
            for (day in 0 until years * 365) {
                life.live(start.plusDays(day.toLong()), day)
                val year = (day + 1) / 365
                if ((day + 1) % 365 == 0 && (year in setOf(1, 2, 3, 5) || year == years)) {
                    val now = start.plusDays(day.toLong()).atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
                    clock = now
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                    val kb = (file.length() + File(file.path + "-wal").length()) / 1024
                    val allMs = timed { parts.history.all() }
                    val homeMs = timed { HomeSummary.load(parts, now, zone) }
                    val statsMs = timed { StatsSummary.load(parts, BookNameLanguage.ENGLISH, now, zone) }
                    val statsDaysMs = timed { parts.history.days(zone, start.plusDays(day - 370L)) }
                    val statsLatestMs = timed { parts.history.latestSessions(parts.passages.all().map { it.id }) }
                    val dayMs = timed { DaySummary.load(parts, start.plusDays(day.toLong()), BookNameLanguage.ENGLISH, zone, now) }
                    val calendarMs = timed { TrainedTime.of(parts.history.days(zone, testsFrom = null)) }
                    val planMs = timed { TrainingPlan.load(parts, BookNameLanguage.ENGLISH, now, zone, random = Random(1)) }
                    val finishMs = timed { FinishSummary.load(parts, life.lastSession.orEmpty(), BookNameLanguage.ENGLISH, now, zone) }
                    val listMs = timed { PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", zone) }
                    val reminderMs = timed { ReminderPlan.load(parts, parts.settings.read(), Instant.ofEpochMilli(now), zone) }
                    // Counting the day totals anew, as after the migration or a change of time zone.
                    val recountMs = timed {
                        db.execSQL("DELETE FROM device WHERE key = 'history-days-zone'")
                        parts.history.days(zone, testsFrom = null)
                    }
                    // Filling each passage's newest test anew, as the migration does.
                    val latestFillMs = timed {
                        db.inTransaction {
                            db.execSQL("DELETE FROM history_latest")
                            db.execSQL(AppSchema.FILL_HISTORY_LATEST)
                        }
                    }
                    say("$year | ${life.passageCount} | ${life.entries} | $kb | ${kb * 1000 / life.entries.coerceAtLeast(1)} | $allMs | $homeMs | $statsMs ($statsDaysMs, $statsLatestMs) | $dayMs | $calendarMs | $planMs | $finishMs | $listMs | $reminderMs | $recountMs | $latestFillMs")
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
