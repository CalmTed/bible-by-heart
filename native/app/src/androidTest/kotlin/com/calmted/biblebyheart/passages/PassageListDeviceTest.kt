package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

            val listed = PassageList.load(parts, BookNameLanguage.ENGLISH)

            assertEquals(listOf("john", "genesis"), listed.map { it.id })
            assertEquals("For God so loved the world", listed[0].text)
            assertEquals(listOf("Hope"), listed[0].tagNames)
            assertEquals("In the beginning", listed[1].text)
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
}
