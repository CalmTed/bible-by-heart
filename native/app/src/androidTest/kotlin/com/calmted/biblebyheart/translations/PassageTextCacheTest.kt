package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Kept passage text on the phone's own sqlite, ESV within its limit. */
class PassageTextCacheTest {
    private val matthew1to13 = Address(39, 1, 1, 13, 58)
    private val john3 = Address(42, 3, 1, 3, 36)
    private val luke2to11 = Address(41, 2, 1, 2, 11)
    private var now = 1_000L

    private fun passage(id: String, address: Address, tagIds: List<String> = emptyList()) =
        Passage(id = id, updatedAt = 0, createdAt = 0, translationId = "esv", address = address, text = "text", tagIds = tagIds)

    @Test
    fun esvTextMakesRoomOnlyByDroppingTextNoPassageInUseNeeds() {
        Database.open(newFile("passage-text-cache"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            val cache = PassageTextCache(parts)
            parts.tags.save(Tag("archive", 0, name = Tag.ARCHIVED_NAME))
            parts.tags.save(Tag("hope", 0, name = "Hope"))
            parts.passages.save(passage("luke", luke2to11, listOf("hope", "archive")))
            parts.passages.save(passage("john-archived", john3, listOf("archive")))
            parts.passages.save(passage("john", john3))
            parts.passages.save(passage("matthew", matthew1to13, listOf("hope")))
            listOf(luke2to11, john3, matthew1to13).forEach {
                now += 1
                cache.keep("esv", it, "text of $it")
            }

            cache.keep("esv", Address(44, 8, 28), "And we know")
            cache.keep("esv", Address(44, 8, 1, 8, 39), "There is therefore now no condemnation")

            assertEquals(listOf(john3, matthew1to13, Address(44, 8, 28)), parts.passageTexts.kept("esv"))
            assertNull(cache.get("esv", luke2to11))
            assertEquals("And we know", cache.get("esv", Address(44, 8, 28)))
        }
    }

    @Test
    fun textOfOtherTranslationsIsKeptWithoutALimit() {
        Database.open(newFile("passage-text-cache-other"), AppSchema.schema).use { db ->
            val cache = PassageTextCache(Storage.Parts(db) { now })
            val matthew = Address(39, 1, 1, 28, 20)

            cache.keep("ukr-turk", matthew, "Родовід Ісуса Христа")
            cache.keep("esv", matthew, "The book of the genealogy")

            assertEquals("Родовід Ісуса Христа", cache.get("ukr-turk", matthew))
            assertNull(cache.get("esv", matthew))
        }
    }
}
