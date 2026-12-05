package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.StoredDataException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SuggestionsTest {
    private val shipped: Suggestions by lazy {
        Suggestions.read(File("src/main/assets/${Suggestions.ASSET}").readText())
    }

    private fun shipped(id: String): SuggestedPassage = shipped.passages.first { it.id == id }

    @Test
    fun theShippedDatasetReads() {
        assertTrue(shipped.passages.size >= 100)
    }

    @Test
    fun aPassageNumberedAlikeEverywhereHasOneAddressInEveryTranslation() {
        val john = Address(JOHN, 3, 16)
        listOf("esv", "ukr-turk", "rus-syn", "a translation someone named").forEach {
            assertEquals(it, john, shipped("john-3-16").addressIn(it))
        }
    }

    @Test
    fun aPsalmIsAddressedInTheNumberingOfEachTranslation() {
        val psalm = shipped("psalm-23")
        assertEquals(Address(PS, 23, 1, 23, 6), psalm.addressIn("esv"))
        assertEquals(Address(PS, 22, 1, 22, 6), psalm.addressIn("ukr-turk"))
        assertEquals(Address(PS, 22, 1, 22, 6), psalm.addressIn("rus-syn"))
    }

    @Test
    fun aVerseNumberedDifferentlyInOneTranslationKeepsItsNumberInTheOthers() {
        val proverb = shipped("proverbs-13-20")
        assertEquals(Address(PROV, 13, 20), proverb.addressIn("esv"))
        assertEquals(Address(PROV, 13, 20), proverb.addressIn("ukr-turk"))
        assertEquals(Address(PROV, 13, 21), proverb.addressIn("rus-syn"))
    }

    @Test
    fun aPassageATranslationLacksHasNoAddressThere() {
        val lamentations = shipped("lamentations-3-22-23")
        assertNull(lamentations.addressIn("ukr-turk"))
        assertEquals(Address(LAM, 3, 22, 3, 23), lamentations.addressIn("rus-syn"))
    }

    @Test
    fun aTranslationWithANumberingTheDatasetDoesNotCoverGetsNoAddress() {
        assertNull(shipped("psalm-23").addressIn("ukr-ogi"))
    }

    @Test
    fun everyShippedPassageIsSuggestedInSomeLanguageAndLearnedWithAnother() {
        val suggested = BookNameLanguage.entries.flatMap { shipped.popular(it) }.toSet()
        shipped.passages.forEach {
            assertTrue("${it.id} is suggested nowhere", it in suggested)
            assertTrue("${it.id} is learned with nothing", shipped.learnedWith(it).isNotEmpty())
        }
    }

    @Test
    fun everyThemeHasPassages() {
        assertEquals(SuggestionTheme.entries.toSet(), shipped.passages.map { it.theme }.toSet())
    }

    @Test
    fun everyLanguageHasSuggestions() {
        BookNameLanguage.entries.forEach { assertTrue("$it has none", shipped.popular(it).isNotEmpty()) }
    }

    @Test
    fun popularityFollowsTheLanguage() {
        assertEquals("john-3-16", shipped.popular(BookNameLanguage.ENGLISH).first().id)
        assertEquals("psalm-23", shipped.popular(BookNameLanguage.UKRAINIAN).first().id)
    }

    @Test
    fun aLinkWorksBothWaysAndKeepsItsOrder() {
        val read = Suggestions.read(
            dataset(
                passage("a", with = """["b", "c"]"""),
                passage("b"),
                passage("c", with = """["a"]"""),
            ),
        )
        val (a, b, c) = read.passages
        assertEquals(listOf(b, c), read.learnedWith(a))
        assertEquals(listOf(a), read.learnedWith(b))
        assertEquals(listOf(a), read.learnedWith(c))
    }

    @Test
    fun aNullOverrideLeavesThatNumberingWithoutTheOthersKeepTheDefault() {
        val read = Suggestions.read(dataset(passage("a", extra = """"in": {"ukr-turk": null, "rus-syn": "John 3:17"}""")))
        val a = read.passages.single()
        assertEquals(Address(JOHN, 3, 16), a.addressIn("esv"))
        assertNull(a.addressIn("ukr-turk"))
        assertEquals(Address(JOHN, 3, 17), a.addressIn("rus-syn"))
    }

    @Test
    fun aRangeAcrossChaptersReads() {
        val read = Suggestions.read(dataset(passage("a", address = "John 3:16-4:2")))
        assertEquals(Address(JOHN, 3, 16, 4, 2), read.passages.single().addressIn("esv"))
    }

    @Test
    fun aDefectInTheDatasetIsRefused() {
        listOf(
            dataset(passage("a", theme = "jokes")),
            dataset(passage("a", address = "Jonh 3:16")),
            dataset(passage("a", address = "John 3:99")),
            dataset(passage("a", address = "John 3:16-40")),
            dataset(passage("a", address = "John 3:16-14")),
            dataset(passage("a", address = "Psalm 151:1")),
            dataset(passage("a", extra = """"in": {"ukr-ogi": "John 3:16"}""")),
            dataset(passage("a"), passage("a")),
            dataset(passage("a", with = """["b"]""")),
            dataset(passage("a", with = """["a"]""")),
            dataset(passage("a"), popular = """{"en": ["a", "a"]}"""),
            dataset(passage("a"), popular = """{"en": ["b"]}"""),
            dataset(passage("a"), popular = """{"de": ["a"]}"""),
        ).forEach { text ->
            assertThrows(text, StoredDataException::class.java) { Suggestions.read(text) }
        }
    }

    private fun passage(
        id: String,
        theme: String = "gospel",
        address: String = "John 3:16",
        with: String = "[]",
        extra: String? = null,
    ): String = """{"id": "$id", "theme": "$theme", "address": "$address", "with": $with${extra?.let { ", $it" }.orEmpty()}}"""

    private fun dataset(vararg passages: String, popular: String = """{"en": []}"""): String =
        """{"passages": [${passages.joinToString()}], "popular": $popular}"""

    private companion object {
        const val PS = 18
        const val PROV = 19
        const val LAM = 24
        const val JOHN = 42
    }
}
