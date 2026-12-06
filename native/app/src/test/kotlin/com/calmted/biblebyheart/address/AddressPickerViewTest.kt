package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddressPickerViewTest {
    private val kjv = ShippedTranslations.KJV
    private val english = BookNameLanguage.ENGLISH

    @Test
    fun aPickedVerseCanBeAdded() {
        val pick = AddressPick().withBook(JOHN).withChapter(3).tap(16)
        assertEquals(Address(JOHN, 3, 16), AddressPickerView.addable(pick, kjv, english))
    }

    @Test
    fun nothingPickedCannotBeAdded() {
        assertNull(AddressPickerView.addable(AddressPick().withBook(JOHN).withChapter(3), kjv, english))
    }

    @Test
    fun aPickTooLongToLearnCannotBeAdded() {
        // Ruth has 85 verses in four chapters: from 1:1 into chapter 3 is over half the book.
        var pick = AddressPick().withBook(RUTH).withChapter(1).tap(1)
        repeat(2) { pick = pick.goOn(Numbering.KJV) }
        assertNull(AddressPickerView.addable(pick.tap(1), kjv, english))
    }

    private companion object {
        const val RUTH = 7
        const val JOHN = 42
    }
}
