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
        SuggestionTexts.read(File("src/main/assets/${SuggestionTexts.ASSET}").readText())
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
            assertThrows(text, StoredDataException::class.java) { SuggestionTexts.read(text) }
        }
    }
}
