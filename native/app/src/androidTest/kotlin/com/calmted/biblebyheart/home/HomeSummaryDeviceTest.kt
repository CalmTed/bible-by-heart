package com.calmted.biblebyheart.home

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WeeklyMetric
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's summary as it is read from the phone's own sqlite. */
class HomeSummaryDeviceTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    /** Monday 7 December 2026, in the morning. */
    private val now = LocalDateTime.parse("2026-12-07T09:00").atZone(kyiv).toInstant().toEpochMilli()

    private fun open(name: String): Pair<SQLiteDatabase, Storage.Parts> {
        val db = Database.open(newFile(name), AppSchema.schema)
        return db to Storage.Parts(db) { 1_000L }
    }

    private fun passage(id: String, address: Address) = Passage(
        id = id, updatedAt = 0, createdAt = 500, translationId = "kjv", address = address, text = "For God so loved",
    )

    private fun test(passageId: String, finishedAt: Long) = HistoryEntry(
        id = "h$passageId$finishedAt", createdAt = finishedAt, sessionId = "s", passageId = passageId,
        level = TestLevel.L10, tries = listOf(TestTry(finishedAt - 1000, finishedAt)), question = TestQuestion(),
        errorCount = 0,
    )

    @Test
    fun theWeekCountsTheVersesOfDeletedPassagesToo() {
        val (db, parts) = open("home-week")
        db.use {
            parts.passages.save(passage("kept", Address(42, 3, 16, 3, 18)))
            parts.passages.save(passage("gone", Address(19, 23, 1)))
            parts.history.append(test("kept", now - 60_000))
            parts.history.append(test("gone", now - 50_000))
            assertTrue(parts.passages.delete("gone"))
            val week = HomeSummary.load(parts, now, kyiv).week
            assertEquals(WeeklyMetric.VERSES, week?.metric)
            assertEquals(LocalDate.of(2026, 12, 7), week?.today)
            assertEquals(listOf(4, 0, 0, 0, 0, 0, 0), week?.days?.map { it.total })
        }
    }

    @Test
    fun anUnreadablePassageLeavesOutOnlyTheWeek() {
        val (db, parts) = open("home-week-damaged")
        db.use {
            parts.passages.save(passage("p1", Address(42, 3, 16)))
            parts.history.append(test("p1", now - 60_000))
            db.execSQL("UPDATE passages SET level = 9")
            assertTrue("a damaged record can still be deleted", parts.passages.delete("p1"))
            val home = HomeSummary.load(parts, now, kyiv)
            assertNull(home.week)
            assertTrue(home.streak.today)
        }
    }
}
