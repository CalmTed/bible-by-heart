package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.LevelRange
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.time.ZoneOffset
import org.junit.Test

/** The passage list read from and written to the phone's own sqlite. */
class PassageListDeviceTest {
    private val john316 = Address(42, 3, 16)
    private val genesis11 = Address(0, 1, 1)
    private var now = 1_000L

    @Test
    fun theListReadsSavedPassagesWithTheirTagsAndKeptTextAndLeavesDeletedOnesOut() {
        Database.open(newFile("passage-list-load"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.tags.save(Tag("hope", 0, name = "Hope"))
            parts.passages.save(
                Passage(
                    id = "john", updatedAt = 0, createdAt = 0, translationId = TranslationText.ESV,
                    address = john316, text = "", tagIds = listOf("hope"),
                ),
            )
            parts.passages.save(
                Passage(id = "genesis", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = genesis11, text = "In the beginning"),
            )
            parts.passages.save(
                Passage(id = "gone", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = genesis11, text = "x"),
            )
            parts.passages.delete("gone")
            parts.passageTexts.keep(TranslationText.ESV, john316, "For God so loved the world")

            val listed = PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC).passages

            assertEquals(listOf("genesis", "john"), listed.map { it.id })
            assertEquals("For God so loved the world", listed[1].text)
            assertEquals(listOf("Hope"), listed[1].tagNames)
            assertEquals("In the beginning", listed[0].text)
        }
    }

    @Test
    fun theListReadsTheLastTrainingFromTheHistoryAndTheChosenOrderFromTheSettings() {
        Database.open(newFile("passage-list-order"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.passages.save(
                Passage(id = "genesis", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = genesis11, text = "In the beginning"),
            )
            parts.passages.save(
                Passage(id = "john", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = john316, text = "For God"),
            )
            fun trained(id: String, at: Long) =
                parts.history.append(HistoryEntry(id, at, "s", "genesis", TestLevel.L10, listOf(TestTry(at - 1, at)), TestQuestion(), 0))
            trained("h1", 500)
            trained("h2", 900)
            trained("h3", 700)

            val first = PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC)
            assertEquals(PassageOrder.ADDRESS, first.order)
            assertEquals(900L, first.passages.single { it.id == "genesis" }.trained?.at)
            assertNull(first.passages.single { it.id == "john" }.trained)

            PassageList.chooseOrder(parts, PassageOrder.OLDEST_TRAINED)
            assertEquals(PassageOrder.OLDEST_TRAINED, PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC).order)
        }
    }

    @Test
    fun theWholeTextChoiceIsStoredAndAPassageThatIsGoneStaysGone() {
        Database.open(newFile("passage-list-whole"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.passages.save(
                Passage(id = "genesis", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = genesis11, text = "In the beginning"),
            )
            now += 1
            PassageList.showWholeText(parts, "genesis", true)
            val stored = parts.passages.get("genesis")
            assertTrue(stored?.collapsed == true)
            assertEquals(now, stored?.updatedAt)

            PassageList.showWholeText(parts, "genesis", false)
            assertFalse(parts.passages.get("genesis")?.collapsed ?: true)

            parts.passages.delete("genesis")
            PassageList.showWholeText(parts, "genesis", true)
            assertNull(parts.passages.get("genesis"))
        }
    }

    @Test
    fun theListHidesArchivedPassagesUntilAStoredFilterShowsThem() {
        Database.open(newFile("passage-list-filter"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.tags.save(Tag("archive", 0, name = Tag.ARCHIVED_NAME))
            parts.passages.save(
                Passage(id = "old", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = genesis11, text = "x", tagIds = listOf("archive")),
            )
            val first = PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC)
            assertEquals(PassageFilter(), first.filter)
            assertTrue(first.choices.archived)
            assertTrue(PassageList.show(first.passages, first.filter, "").shown.isEmpty())

            val shown = PassageFilter(hideArchived = false, levels = LevelRange(PassageLevel.ONE, PassageLevel.THREE))
            PassageList.chooseFilter(parts, shown)
            val again = PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC)
            assertEquals(shown, again.filter)
            assertEquals(listOf("old"), PassageList.show(again.passages, again.filter, "").shown.map { it.id })
        }
    }

    @Test
    fun aSwipeTagIsPutOnAndTakenOffAndATagThatIsGoneIsNotPutOn() {
        Database.open(newFile("passage-list-tag"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.tags.save(Tag("hope", 0, name = "Hope"))
            parts.passages.save(
                Passage(id = "john", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = john316, text = "For God"),
            )
            PassageList.change(parts, "john", PassageChange.Tagged("hope", on = true))
            assertEquals(listOf("hope"), parts.passages.get("john")?.tagIds)
            PassageList.change(parts, "john", PassageChange.Tagged("hope", on = true))
            assertEquals(listOf("hope"), parts.passages.get("john")?.tagIds)
            PassageList.change(parts, "john", PassageChange.Tagged("hope", on = false))
            assertEquals(emptyList<String>(), parts.passages.get("john")?.tagIds)

            parts.tags.delete("hope")
            PassageList.change(parts, "john", PassageChange.Tagged("hope", on = true))
            assertEquals(emptyList<String>(), parts.passages.get("john")?.tagIds)
        }
    }

    @Test
    fun archivingMakesTheArchiveTagOnceAndUnarchivingTakesOffEveryArchiveTag() {
        Database.open(newFile("passage-list-archive"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.passages.save(
                Passage(id = "john", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = john316, text = "For God"),
            )
            parts.passages.save(
                Passage(id = "genesis", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = genesis11, text = "In the beginning"),
            )
            PassageList.change(parts, "john", PassageChange.Archived(on = true))
            PassageList.change(parts, "genesis", PassageChange.Archived(on = true))
            val archive = parts.tags.all().single()
            assertEquals(Tag.ARCHIVED_NAME, archive.name)
            assertEquals(listOf(archive.id), parts.passages.get("john")?.tagIds)
            assertEquals(listOf(archive.id), parts.passages.get("genesis")?.tagIds)
            assertTrue(PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC).passages.all { it.archived })

            parts.tags.save(Tag("second", 0, name = Tag.ARCHIVED_NAME))
            parts.passages.save(checkNotNull(parts.passages.get("john")).copy(tagIds = listOf(archive.id, "second")))
            PassageList.change(parts, "john", PassageChange.Archived(on = false))
            assertEquals(emptyList<String>(), parts.passages.get("john")?.tagIds)
        }
    }

    @Test
    fun aDeletedPassageLeavesATombstoneAndIsNotListed() {
        Database.open(newFile("passage-list-remove"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.passages.save(
                Passage(id = "john", updatedAt = 0, createdAt = 0, translationId = "eng-kjv", address = john316, text = "For God"),
            )
            PassageList.change(parts, "john", PassageChange.Removed)
            assertNull(parts.passages.get("john"))
            assertTrue(PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC).passages.isEmpty())
            PassageList.change(parts, "john", PassageChange.Archived(on = true))
            assertNull(parts.passages.get("john"))
            assertTrue(parts.tags.all().isEmpty())
        }
    }

    @Test
    fun theListReadsTheChosenSwipeTag() {
        Database.open(newFile("passage-list-swipe-tag"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.tags.save(Tag("hope", 0, name = "Hope"))
            assertNull(PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC).swipeTag)
            parts.settings.save(parts.settings.read().copy(swipeTagId = "hope"))
            assertEquals("Hope", PassageList.load(parts, BookNameLanguage.ENGLISH, "Selected", ZoneOffset.UTC).swipeTag?.name)
        }
    }
}
