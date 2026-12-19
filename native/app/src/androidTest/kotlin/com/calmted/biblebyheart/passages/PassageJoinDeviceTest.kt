package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import java.time.ZoneOffset
import org.junit.Test

/** Joining two passages in the phone's own sqlite. */
class PassageJoinDeviceTest {
    private val john316 = Address(42, 3, 16)
    private val john317 = Address(42, 3, 17)
    private var now = 1_000L

    private fun saveBoth(parts: Storage.Parts) {
        parts.tags.save(Tag("hope", 0, name = "Hope"))
        parts.tags.save(Tag("love", 0, name = "Love"))
        parts.passages.save(
            Passage(
                id = "first", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = john316, text = "For God so loved",
                tagIds = listOf("hope"), level = PassageLevel.THREE, maxLevel = PassageLevel.THREE,
            ),
        )
        parts.passages.save(
            Passage(
                id = "other", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = john317, text = "For God sent not",
                tagIds = listOf("love", "hope"),
            ),
        )
        parts.history.append(HistoryEntry("h1", 500, "s", "other", TestLevel.L10, listOf(TestTry(499, 500)), TestQuestion(), 0))
    }

    @Test
    fun twoPassagesBecomeANewOneAndBothAreArchivedWithTheirHistory() {
        Database.open(newFile("passage-join"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            saveBoth(parts)

            val joined = checkNotNull(PassageJoin.join(parts, "first", "other", now) { "new" })

            assertEquals(joined, parts.passages.get("new"))
            assertEquals(Address(42, 3, 16, 3, 17), joined.address)
            assertEquals("For God so loved For God sent not", joined.text)
            assertEquals(PassageLevel.ONE, joined.level)
            assertEquals(listOf("hope", "love"), joined.tagIds)
            val first = checkNotNull(parts.passages.get("first"))
            val archive = parts.tags.all().single { it.name == Tag.ARCHIVED_NAME }
            val other = checkNotNull(parts.passages.get("other"))
            assertEquals(listOf("hope", archive.id), first.tagIds)
            assertEquals("For God so loved", first.text)
            assertEquals(PassageLevel.THREE, first.level)
            assertEquals(listOf("love", "hope", archive.id), other.tagIds)
            assertEquals("For God sent not", other.text)
            assertEquals(500L, parts.history.lastTrained(ZoneOffset.UTC)["other"]?.at)
            assertNull(parts.history.lastTrained(ZoneOffset.UTC)["new"])
            // Archived by the join, the two join nothing again.
            assertNull(PassageJoin.join(parts, "first", "other", now))
        }
    }

    @Test
    fun aPassageThatIsGoneOrTheSameOneJoinsNothing() {
        Database.open(newFile("passage-join-gone"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            saveBoth(parts)
            parts.passages.delete("other")

            assertNull(PassageJoin.join(parts, "first", "other", now))
            assertNull(PassageJoin.join(parts, "first", "first", now))
            assertEquals(listOf("hope"), parts.passages.get("first")?.tagIds)
            assertEquals(emptyList<Tag>(), parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME })
        }
    }

    @Test
    fun passagesWhoseVersesDoNotFollowOneAnotherStayApart() {
        Database.open(newFile("passage-join-apart"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            saveBoth(parts)
            val other = checkNotNull(parts.passages.get("other"))
            parts.passages.save(other.copy(address = Address(42, 3, 18)))

            assertNull(PassageJoin.join(parts, "first", "other", now))
            assertEquals(listOf("hope"), parts.passages.get("first")?.tagIds)
            assertEquals(listOf("love", "hope"), parts.passages.get("other")?.tagIds)
        }
    }
}
