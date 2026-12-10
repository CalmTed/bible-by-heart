package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.settings.TagDetail
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** A passage's address is written in one book-name language on every screen that shows it. */
class AddressLanguageTest {
    private val address = Address(42, 3, 16)
    private val tag = Tag("t1", 0, name = "Faith")

    private fun passage(translationId: String?) = Passage(
        id = "p", updatedAt = 0, deleted = false, createdAt = 0, translationId = translationId,
        address = address, text = "", tagIds = listOf(tag.id),
    )

    private val translationIds: List<String?> = listOf(null, "gone") + ShippedTranslations.ALL.map { it.id }

    private fun listed(passage: Passage, language: BookNameLanguage): String =
        PassageList.items(listOf(passage), listOf(tag), language, { _, _ -> null }).single().title

    private fun inEditor(passage: Passage, language: BookNameLanguage): String =
        TranslationNames.title(address, SavedPassageEdit.of(passage).translationId, language)

    private fun onTagPage(passage: Passage, language: BookNameLanguage): String {
        val line = TagDetail.of(tag, listOf(passage), emptyList()).passages.single()
        return TranslationNames.title(line.address, line.translationId, language)
    }

    @Test
    fun theListTheEditorTheTagPageAndTheFinishWriteAnAddressAlike() {
        for (language in listOf(BookNameLanguage.ENGLISH, BookNameLanguage.UKRAINIAN)) {
            for (id in translationIds) {
                val passage = passage(id)
                val shown = listed(passage, language)
                assertEquals("editor, $id in $language", shown, inEditor(passage, language))
                assertEquals("tag page, $id in $language", shown, onTagPage(passage, language))
                assertEquals("finish, $id in $language", shown, FinishSummary.nameOf(language)(passage))
            }
        }
    }

    @Test
    fun ownTextFollowsTheInterfaceLanguage() {
        val own = passage(null)
        assertEquals(address.format(BookNameLanguage.UKRAINIAN), inEditor(own, BookNameLanguage.UKRAINIAN))
        assertEquals(address.format(BookNameLanguage.ENGLISH), listed(own, BookNameLanguage.ENGLISH))
    }

    @Test
    fun aTranslationsPassageOnTheTagPageIsInTheTranslationsLanguageNotTheInterfaces() {
        val turkonyak = passage(ShippedTranslations.TURKONIAK)
        assertEquals(address.format(BookNameLanguage.UKRAINIAN), onTagPage(turkonyak, BookNameLanguage.ENGLISH))
        assertNotEquals(address.format(BookNameLanguage.ENGLISH), onTagPage(turkonyak, BookNameLanguage.ENGLISH))
    }
}
