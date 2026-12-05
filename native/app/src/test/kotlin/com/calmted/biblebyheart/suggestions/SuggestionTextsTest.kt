package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.text.Typeable
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SuggestionTextsTest {
    private val suggestions: Suggestions by lazy {
        Suggestions.read(File("src/main/assets/${Suggestions.ASSET}").readText())
    }
    private val bundleFile: JsonObject by lazy { json("src/main/assets/${SuggestionTexts.ASSET}") }
    private val shipped: SuggestionTexts by lazy {
        SuggestionTexts.read(
            File("src/main/assets/${SuggestionTexts.ASSET}").readText(),
            File("src/main/assets/${SuggestionTexts.PARTS_ASSET}").readText(),
        )
    }

    private fun json(path: String): JsonObject = Json.decode(File(path).readText()) as JsonObject

    private fun passage(id: String): SuggestedPassage = suggestions.passages.first { it.id == id }

    @Test
    fun everySuggestedPassageHasTextInEveryBundledTranslationThatHasIt() {
        SuggestionTexts.TRANSLATIONS.forEach { translation ->
            suggestions.passages.forEach { passage ->
                val text = shipped.text(translation, passage)
                if (passage.addressIn(translation) == null) {
                    assertNull("$translation has no ${passage.id}, yet text is bundled", text)
                } else {
                    assertTrue("$translation ${passage.id} has no text", !text.isNullOrBlank())
                }
            }
        }
        assertEquals(SuggestionTexts.TRANSLATIONS.toSet(), bundleFile.members.keys)
    }

    @Test
    fun theBundleIsTakenFromTheAddressesTheDatasetGivesNow() {
        val dataset = json("src/main/assets/${Suggestions.ASSET}")
        val passages = (dataset["passages"] as JsonArray).items.map { it as JsonObject }
        SuggestionTexts.TRANSLATIONS.forEach { translation ->
            val bundled = bundleFile[translation] as JsonObject
            passages.forEach { row ->
                val id = (row["id"] as JsonString).value
                val override = (row["in"] as JsonObject?)?.get(translation)
                if (override == JsonNull) return@forEach
                val written = ((override ?: row["address"]) as JsonString).value
                val at = ((bundled[id] as JsonObject)["at"] as JsonString).value
                assertEquals("$translation $id: run scripts/bundleSuggestionTexts.mjs", written, at)
            }
        }
    }

    @Test
    fun everyBundledTextIsTypeableInItsLanguage() {
        SuggestionTexts.TRANSLATIONS.forEach { translation ->
            val language = ShippedTranslations.of(translation)?.language ?: error("$translation is not shipped")
            suggestions.passages.forEach { passage ->
                shipped.text(translation, passage)?.let {
                    assertEquals("$translation ${passage.id}", emptyList<String>(), Typeable.untypeable(it, language))
                }
            }
        }
    }

    @Test
    fun aPsalmsTextFollowsEachTranslationsNumbering() {
        val psalm = passage("psalm-23")
        assertEquals("The LORD is my shepherd", shipped.text("eng-kjv", psalm)?.take(23))
        assertEquals("Господь - Пастырь мой", shipped.text("rus-syn", psalm)?.take(21))
        assertTrue(shipped.text("ukr-ogi", passage("psalm-51-10")).orEmpty().startsWith("Серце чисте створи мені"))
    }

    @Test
    fun everyShippedTranslationButTheEsvIsBundled() {
        assertEquals(
            ShippedTranslations.ALL.map { it.id }.filter { it != TranslationText.ESV }.toSet(),
            SuggestionTexts.TRANSLATIONS.toSet(),
        )
    }

    @Test
    fun aTranslationWithoutABundleHasNoText() {
        assertNull(shipped.text("esv", passage("john-3-16")))
    }

    @Test
    fun aMalformedBundleIsRefused() {
        listOf(
            """{"eng-kjv": []}""",
            """{"eng-kjv": {"john-3-16": "For God"}}""",
            """{"eng-kjv": {"john-3-16": {"at": "John 3:16"}}}""",
        ).forEach { text ->
            assertThrows(text, StoredDataException::class.java) { SuggestionTexts.read(text, "{}") }
        }
    }

    @Test
    fun theKjvHasARememberedPartForEveryPassage() {
        assertEquals("God so loved the world", shipped.part("eng-kjv", passage("john-3-16")))
        suggestions.passages.forEach { passage ->
            assertTrue("eng-kjv ${passage.id} has no part", shipped.part("eng-kjv", passage) != null)
        }
    }

    @Test
    fun everyUkrainianTranslationHasARememberedPartForEveryPassageItHasTextFor() {
        assertEquals("Бог полюбив світ", shipped.part("ukr-turk", passage("john-3-16")))
        assertEquals("Господь то мій Пастир", shipped.part("ukr-ogi", passage("psalm-23")))
        assertEquals("Бог бо так полюбив світ", shipped.part("ukr-hom", passage("john-3-16")))
        assertEquals("Господь пастирь мій", shipped.part("ukr-kul", passage("psalm-23")))
        listOf("ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul").forEach { translation ->
            suggestions.passages.filter { shipped.text(translation, it) != null }.forEach { passage ->
                assertTrue("$translation ${passage.id} has no part", shipped.part(translation, passage) != null)
            }
        }
    }

    @Test
    fun theSynodalHasARememberedPartForEveryPassage() {
        assertEquals("так возлюбил Бог мир", shipped.part("rus-syn", passage("john-3-16")))
        assertEquals("Господь - Пастырь мой; я ни в чем не буду нуждаться", shipped.part("rus-syn", passage("psalm-23")))
        suggestions.passages.forEach { passage ->
            assertTrue("rus-syn ${passage.id} has no part", shipped.part("rus-syn", passage) != null)
        }
    }

    @Test
    fun aTranslationWithPartsHasOneForEachPassageItHasTextFor() {
        json("src/main/assets/${SuggestionTexts.PARTS_ASSET}").members.keys.forEach { translation ->
            suggestions.passages.filter { shipped.text(translation, it) != null }.forEach { passage ->
                assertTrue("$translation ${passage.id} has no part", shipped.part(translation, passage) != null)
            }
        }
    }

    @Test
    fun aRememberedPartIsShortAndStartsAndEndsWithALetter() {
        SuggestionTexts.TRANSLATIONS.forEach { translation ->
            suggestions.passages.forEach { passage ->
                shipped.part(translation, passage)?.let {
                    assertTrue("$translation ${passage.id}:  is long", it.length <= 80)
                    assertTrue("$translation ${passage.id}: ", it.first().isLetter() && it.last().isLetter())
                }
            }
        }
    }

    @Test
    fun aPartIsNullWhereNoneIsWritten() {
        assertNull(shipped.part("esv", passage("john-3-16")))
        assertNull(SuggestionTexts.read(KJV_JOHN_3_16, "{}").part("eng-kjv", passage("john-3-16")))
    }

    @Test
    fun aPartThatIsNotWholeWordsOfItsTextIsRefused() {
        assertEquals(
            "so loved",
            SuggestionTexts.read(KJV_JOHN_3_16, """{"eng-kjv": {"john-3-16": "so loved"}}""").part("eng-kjv", passage("john-3-16")),
        )
        listOf(
            """{"eng-kjv": {"john-3-16": "so love"}}""",
            """{"eng-kjv": {"john-3-16": "od so loved"}}""",
            """{"eng-kjv": {"john-3-16": "loved the world so"}}""",
            """{"eng-kjv": {"john-3-16": ""}}""",
            """{"eng-kjv": {"john-3-16": " so loved"}}""",
            """{"eng-kjv": {"john-3-16": "so loved the world,"}}""",
            """{"eng-kjv": {"john-3-16": 3}}""",
            """{"eng-kjv": {"romans-3-23": "For all"}}""",
            """{"ukr-turk": {"john-3-16": "so loved"}}""",
        ).forEach { parts ->
            assertThrows(parts, StoredDataException::class.java) { SuggestionTexts.read(KJV_JOHN_3_16, parts) }
        }
    }

    @Test
    fun anApostropheBelongsToItsWord() {
        val lords = """{"eng-kjv": {"john-3-16": {"at": "John 3:16", "text": "It is of the LORD's mercies"}}}"""
        val whole = """{"eng-kjv": {"john-3-16": "the LORD's mercies"}}"""
        assertEquals("the LORD's mercies", SuggestionTexts.read(lords, whole).part("eng-kjv", passage("john-3-16")))
        listOf("""{"eng-kjv": {"john-3-16": "the LORD"}}""", """{"eng-kjv": {"john-3-16": "s mercies"}}""").forEach { parts ->
            assertThrows(parts, StoredDataException::class.java) { SuggestionTexts.read(lords, parts) }
        }
    }

    private companion object {
        const val KJV_JOHN_3_16 = """{"eng-kjv": {"john-3-16": {"at": "John 3:16", "text": "For God so loved the world, that he gave"}}}"""
    }
}
